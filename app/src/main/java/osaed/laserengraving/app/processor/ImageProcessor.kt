package osaed.laserengraving.app.processor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.graphics.set
import androidx.core.graphics.get
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.CLAHE
import org.opencv.imgproc.Imgproc
import kotlin.math.pow
import kotlin.math.roundToInt

data class DitherParams(
    val preGamma: Double = 0.5,
    val claheClip: Double = 2.0,
    val claheTiles: Size = Size(8.0, 8.0),
    val unsharpAmount: Double = 4.4,
    val unsharpRadius: Int = 1,
    val bilateralD: Int = 3,
    val bilateralSigmaColor: Double = 25.0,
    val bilateralSigmaSpace: Double = 25.0,
    val scaleBeforeDither: Double = 1.0,
    val whiteOnBlack: Boolean = false
)

object ImageProcessor {
    fun addWhitePaddingToMakeSquare(bitmap: Bitmap, extraPaddingPx: Int = 0): Bitmap {
        val originalWidth = bitmap.width
        val originalHeight = bitmap.height

        val maxSize = maxOf(originalWidth, originalHeight) + extraPaddingPx * 2

        val offsetX = (maxSize - originalWidth) / 2
        val offsetY = (maxSize - originalHeight) / 2

        val outputBitmap = createBitmap(maxSize, maxSize)
        val canvas = Canvas(outputBitmap)
        canvas.drawColor(Color.WHITE) // Fill background with white

        // Draw original bitmap centered
        canvas.drawBitmap(bitmap, offsetX.toFloat(), offsetY.toFloat(), null)

        return outputBitmap
    }


    fun adjustBrightness(bitmap: Bitmap, brightness: Int): Bitmap {
        val result = createBitmap(bitmap.width, bitmap.height, bitmap.config!!)

        for (x in 0 until bitmap.width) {
            for (y in 0 until bitmap.height) {
                val pixel = bitmap[x, y]
                val r = (Color.red(pixel) + brightness).coerceIn(0, 255)
                val g = (Color.green(pixel) + brightness).coerceIn(0, 255)
                val b = (Color.blue(pixel) + brightness).coerceIn(0, 255)
                result[x, y] = Color.rgb(r, g, b)
            }
        }

        return result
    }

    fun sharpenImageBlended(bitmap: Bitmap, strength: Int, blendRatio: Float = 0.6f): Bitmap {
        // Constrain blend ratio
        val ratio = blendRatio.coerceIn(0f, 1f)

        // Define sharpening kernel
        val kernel = arrayOf(
            floatArrayOf(0f, -1f, 0f),
            floatArrayOf(-1f, 5f + strength / 40f, -1f),
            floatArrayOf(0f, -1f, 0f)
        )

        val width = bitmap.width
        val height = bitmap.height
        val sharpened = createBitmap(width, height, bitmap.config!!)

        for (x in 1 until width - 1) {
            for (y in 1 until height - 1) {
                var r = 0f
                var g = 0f
                var b = 0f

                for (i in -1..1) {
                    for (j in -1..1) {
                        val pixel = bitmap[x + i, y + j]
                        val weight = kernel[i + 1][j + 1]
                        r += Color.red(pixel) * weight
                        g += Color.green(pixel) * weight
                        b += Color.blue(pixel) * weight
                    }
                }

                val sr = r.toInt().coerceIn(0, 255)
                val sg = g.toInt().coerceIn(0, 255)
                val sb = b.toInt().coerceIn(0, 255)

                sharpened[x, y] = Color.rgb(sr, sg, sb)
            }
        }

        val result = createBitmap(width, height, bitmap.config!!)
        for (x in 0 until width) {
            for (y in 0 until height) {
                val origPixel = bitmap[x, y]
                val sharpPixel = sharpened[x, y]

                val r = (Color.red(origPixel) * (1 - ratio) + Color.red(sharpPixel) * ratio).toInt().coerceIn(
                    0,
                    255
                )
                val g = (Color.green(origPixel) * (1 - ratio) + Color.green(sharpPixel) * ratio).toInt().coerceIn(0, 255)
                val b = (Color.blue(origPixel) * (1 - ratio) + Color.blue(sharpPixel) * ratio).toInt().coerceIn(0, 255)

                result[x, y] = Color.rgb(r, g, b)
            }
        }

        return result
    }
    fun imagRStyleDither(src: Bitmap, p: DitherParams = DitherParams()): Bitmap {
        Core.setUseOptimized(true)
        Core.setNumThreads(0)

        val rgba = Mat()
        Utils.bitmapToMat(src, rgba)
        val gray8 = Mat()
        Imgproc.cvtColor(rgba, gray8, Imgproc.COLOR_RGBA2GRAY)

        val gammaLut = DitherCache.gammaLut(p.preGamma)
        Core.LUT(gray8, gammaLut, gray8)

        val clahe = DitherCache.clahe(p.claheClip, p.claheTiles)
        val claheOut = Mat()
        clahe.apply(gray8, claheOut)

        val smooth = Mat()
        Imgproc.bilateralFilter(
            claheOut, smooth,
            p.bilateralD, p.bilateralSigmaColor, p.bilateralSigmaSpace
        )
        val blur = Mat()
        Imgproc.GaussianBlur(smooth, blur, Size(0.0, 0.0), p.unsharpRadius.toDouble())
        val unsharp = Mat()
        Core.addWeighted(smooth, 1.0 + p.unsharpAmount, blur, -p.unsharpAmount, 0.0, unsharp)

        var work = unsharp
        if (p.scaleBeforeDither != 1.0) {
            val scaled = Mat()
            Imgproc.resize(unsharp, scaled, Size(), p.scaleBeforeDither, p.scaleBeforeDither, Imgproc.INTER_CUBIC)
            work = scaled
        }

        val out = jjnDitherFast(
            gray8 = work,
            invert = p.whiteOnBlack
        )

        val bmp = createBitmap(out.cols(), out.rows())
        Utils.matToBitmap(out, bmp)

        return if (p.scaleBeforeDither != 1.0) {
            bmp.scale(
                (src.width * p.scaleBeforeDither).roundToInt(),
                (src.height * p.scaleBeforeDither).roundToInt()
            )
        } else bmp
    }
    private fun jjnDitherFast(
        gray8: Mat,
        invert: Boolean,
        threshold: Double = 128.0,
        serpentine: Boolean = true,
        verticalScan: Boolean = true
    ): Mat {
        require(gray8.type() == CvType.CV_8U)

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

                    if (x + 1 < w) buf[idx + 1] += err * (7f / norm)
                    if (x + 2 < w) buf[idx + 2] += err * (5f / norm)
                    if (y + 1 < h) {
                        val b1 = idx + w
                        if (x - 2 >= 0) buf[b1 - 2] += err * (1f / norm)
                        if (x - 1 >= 0) buf[b1 - 1] += err * (3f / norm)
                        buf[b1] += err * (5f / norm)
                        if (x + 1 < w) buf[b1 + 1] += err * (3f / norm)
                        if (x + 2 < w) buf[b1 + 2] += err * (1f / norm)
                    }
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

                    if (x - 1 >= 0) buf[idx - 1] += err * (7f / norm)
                    if (x - 2 >= 0) buf[idx - 2] += err * (5f / norm)
                    if (y + 1 < h) {
                        val b1 = idx + w
                        if (x + 2 < w) buf[b1 + 2] += err * (1f / norm)
                        if (x + 1 < w) buf[b1 + 1] += err * (3f / norm)
                        buf[b1] += err * (5f / norm)
                        if (x - 1 >= 0) buf[b1 - 1] += err * (3f / norm)
                        if (x - 2 >= 0) buf[b1 - 2] += err * (1f / norm)
                    }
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

}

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
            val v = (i / 255.0).pow(gamma) * 255.0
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
