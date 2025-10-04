package osaed.laserengraving.app

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import org.opencv.imgproc.CLAHE
import kotlin.math.roundToInt

data class DitherParams(
    val preGamma: Double = 0.5,          // your current defaults
    val claheClip: Double = 2.0,
    val claheTiles: Size = Size(8.0, 8.0),
    val unsharpAmount: Double = 4.4,
    val unsharpRadius: Int = 1,
    val bilateralD: Int = 3,
    val bilateralSigmaColor: Double = 25.0,
    val bilateralSigmaSpace: Double = 25.0,
    val scaleBeforeDither: Double = 1.0, // if you use >1.0, see return scaling note below
    val whiteOnBlack: Boolean = false
)

fun imagRStyleDither(src: Bitmap, p: DitherParams = DitherParams()): Bitmap {
    // Enable OpenCV CPU optimizations (safe to call repeatedly)
    Core.setUseOptimized(true)
    Core.setNumThreads(0) // let OpenCV decide

    // 1) Bitmap -> GRAY8
    val rgba = Mat()
    Utils.bitmapToMat(src, rgba)
    val gray8 = Mat()
    Imgproc.cvtColor(rgba, gray8, Imgproc.COLOR_RGBA2GRAY)

    // 2) Fast gamma via LUT (avoids float pow on entire image)
    val gammaLut = DitherCache.gammaLut(p.preGamma)
    Core.LUT(gray8, gammaLut, gray8)

    // 3) CLAHE on 8-bit
    val clahe = DitherCache.clahe(p.claheClip, p.claheTiles)
    val claheOut = Mat()
    clahe.apply(gray8, claheOut)

    // 4) Edge-preserving smooth + unsharp mask
    val smooth = Mat()
    Imgproc.bilateralFilter(
        claheOut, smooth,
        p.bilateralD, p.bilateralSigmaColor, p.bilateralSigmaSpace
    )
    val blur = Mat()
    Imgproc.GaussianBlur(smooth, blur, Size(0.0, 0.0), p.unsharpRadius.toDouble())
    val unsharp = Mat()
    Core.addWeighted(smooth, 1.0 + p.unsharpAmount, blur, -p.unsharpAmount, 0.0, unsharp)

    // 5) Optional upscale before dithering (for smaller dots)
    var work = unsharp
    if (p.scaleBeforeDither != 1.0) {
        val scaled = Mat()
        Imgproc.resize(unsharp, scaled, Size(), p.scaleBeforeDither, p.scaleBeforeDither, Imgproc.INTER_CUBIC)
        work = scaled
    }

    // 6) JJN error-diffusion (fast), vertical look (via rotate hack)
    val out = jjnDitherFast(
        gray8 = work,
        invert = p.whiteOnBlack,
        threshold = 128.0,
        serpentine = true,
        verticalScan = true
    )

    // 7) Back to Bitmap (NOTE: if you upscaled, this returns the *upscaled* size)
    val bmp = Bitmap.createBitmap(out.cols(), out.rows(), Bitmap.Config.ARGB_8888)
    Utils.matToBitmap(out, bmp)

    // Keep your previous sizing behavior: if you scaled before dither, scale *again* by factor.
    // (If you'd rather return to original size, change target to src.width/src.height)
    return if (p.scaleBeforeDither != 1.0) {
        Bitmap.createScaledBitmap(
            bmp,
            (src.width * p.scaleBeforeDither).roundToInt(),
            (src.height * p.scaleBeforeDither).roundToInt(),
            true
        )
    } else bmp
}

/* --------------------- Optimized JJN (array-based + rotate) --------------------- */

private fun jjnDitherFast(
    gray8: Mat,
    invert: Boolean,
    threshold: Double = 128.0,
    serpentine: Boolean = true,
    verticalScan: Boolean = true
): Mat {
    require(gray8.type() == CvType.CV_8U)

    // Keep inner loop row-major by rotating for vertical diffusion
    var work = gray8
    var rotated = false
    if (verticalScan) {
        val tmp = Mat()
        Core.rotate(gray8, tmp, Core.ROTATE_90_CLOCKWISE)
        work = tmp
        rotated = true
    }

    val w = work.cols()
    val h = work.rows()

    // Pull entire image into a float buffer once
    val f32 = Mat()
    work.convertTo(f32, CvType.CV_32F)
    val buf = FloatArray(w * h)
    f32.get(0, 0, buf)

    val outBytes = ByteArray(w * h)
    val th = threshold.toFloat()
    val norm = 48f

    for (y in 0 until h) {
        val ltr = !serpentine || (y % 2 == 0)
        if (ltr) {
            var idx = y * w
            for (x in 0 until w) {
                var old = buf[idx]
                if (invert) old = 255f - old
                val newV = if (old >= th) 255f else 0f
                val write = if (invert) 255f - newV else newV
                outBytes[idx] = write.toInt().toByte()

                val err = old - newV

                // same row
                if (x + 1 < w) buf[idx + 1] += err * (7f / norm)
                if (x + 2 < w) buf[idx + 2] += err * (5f / norm)
                // row +1
                if (y + 1 < h) {
                    val b1 = idx + w
                    if (x - 2 >= 0) buf[b1 - 2] += err * (1f / norm)
                    if (x - 1 >= 0) buf[b1 - 1] += err * (3f / norm)
                    buf[b1] += err * (5f / norm)
                    if (x + 1 < w) buf[b1 + 1] += err * (3f / norm)
                    if (x + 2 < w) buf[b1 + 2] += err * (1f / norm)
                }
                // row +2
                if (y + 2 < h) {
                    val b2 = idx + 2 * w
                    if (x - 2 >= 0) buf[b2 - 2] += err * (1f / norm)
                    if (x - 1 >= 0) buf[b2 - 1] += err * (3f / norm)
                    buf[b2] += err * (5f / norm)
                    if (x + 1 < w) buf[b2 + 1] += err * (3f / norm)
                    if (x + 2 < w) buf[b2 + 2] += err * (1f / norm)
                }
                idx++
            }
        } else {
            var idx = y * w + (w - 1)
            for (x in w - 1 downTo 0) {
                var old = buf[idx]
                if (invert) old = 255f - old
                val newV = if (old >= th) 255f else 0f
                val write = if (invert) 255f - newV else newV
                outBytes[idx] = write.toInt().toByte()

                val err = old - newV

                // same row (right-to-left)
                if (x - 1 >= 0) buf[idx - 1] += err * (7f / norm)
                if (x - 2 >= 0) buf[idx - 2] += err * (5f / norm)
                // row +1
                if (y + 1 < h) {
                    val b1 = idx + w
                    if (x + 2 < w) buf[b1 + 2] += err * (1f / norm)
                    if (x + 1 < w) buf[b1 + 1] += err * (3f / norm)
                    buf[b1] += err * (5f / norm)
                    if (x - 1 >= 0) buf[b1 - 1] += err * (3f / norm)
                    if (x - 2 >= 0) buf[b1 - 2] += err * (1f / norm)
                }
                // row +2
                if (y + 2 < h) {
                    val b2 = idx + 2 * w
                    if (x + 2 < w) buf[b2 + 2] += err * (1f / norm)
                    if (x + 1 < w) buf[b2 + 1] += err * (3f / norm)
                    buf[b2] += err * (5f / norm)
                    if (x - 1 >= 0) buf[b2 - 1] += err * (3f / norm)
                    if (x - 2 >= 0) buf[b2 - 2] += err * (1f / norm)
                }
                idx--
            }
        }
    }

    val outGray = Mat(h, w, CvType.CV_8U)
    outGray.put(0, 0, outBytes)

    val rgba = Mat()
    Imgproc.cvtColor(outGray, rgba, Imgproc.COLOR_GRAY2RGBA)

    if (rotated) {
        val rotBack = Mat()
        Core.rotate(rgba, rotBack, Core.ROTATE_90_COUNTERCLOCKWISE)
        return rotBack
    }
    return rgba
}

/* ------------------------------- Small cache ------------------------------- */

private object DitherCache {
    private var lastGamma: Double = Double.NaN
    private var gammaMat: Mat? = null

    private var lastClip: Double = Double.NaN
    private var lastTiles: Size = Size()
    private var clahe: CLAHE? = null

    fun gammaLut(gamma: Double): Mat {
        if (gammaMat != null && gamma == lastGamma) return gammaMat!!
        val lut = Mat(1, 256, CvType.CV_8U)
        val arr = ByteArray(256)
        for (i in 0..255) {
            val v = Math.pow(i / 255.0, gamma) * 255.0
            arr[i] = v.toInt().coerceIn(0, 255).toByte()
        }
        lut.put(0, 0, arr)
        gammaMat?.release()
        gammaMat = lut
        lastGamma = gamma
        return gammaMat!!
    }

    fun clahe(clip: Double, tiles: Size): CLAHE {
        if (clahe != null && clip == lastClip && tiles == lastTiles) return clahe!!
        clahe = Imgproc.createCLAHE(clip, tiles)
        lastClip = clip
        lastTiles = tiles
        return clahe!!
    }
}
