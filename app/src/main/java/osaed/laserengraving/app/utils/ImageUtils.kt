package osaed.laserengraving.app.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import org.opencv.android.Utils
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import androidx.core.graphics.scale
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.graphics.set
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import osaed.laserengraving.app.materials.MaterialType

fun upscaleAndEnhance(
    bitmap: Bitmap,
    scaleFactor: Double = 2.0,
    maxWidth: Int = 1920,
    maxHeight: Int = 1080
): Bitmap {
    val srcMat = Mat()
    Utils.bitmapToMat(bitmap, srcMat)

    val newWidth = (srcMat.width() * scaleFactor).toInt()
    val newHeight = (srcMat.height() * scaleFactor).toInt()

    val resizedMat = Mat()

    Imgproc.resize(srcMat, resizedMat, Size(newWidth.toDouble(), newHeight.toDouble()), 0.0, 0.0, Imgproc.INTER_CUBIC)

    var finalMat = resizedMat
    if (resizedMat.width() > maxWidth || resizedMat.height() > maxHeight) {
        val widthRatio = maxWidth.toDouble() / resizedMat.width()
        val heightRatio = maxHeight.toDouble() / resizedMat.height()
        val scaleRatio = minOf(widthRatio, heightRatio)

        val limitedWidth = (resizedMat.width() * scaleRatio).toInt()
        val limitedHeight = (resizedMat.height() * scaleRatio).toInt()

        val limitedMat = Mat()
        Imgproc.resize(resizedMat, limitedMat, Size(limitedWidth.toDouble(), limitedHeight.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)

        resizedMat.release()
        finalMat = limitedMat
    }

    val kernel = Mat(3, 3, CvType.CV_32F)
    kernel.put(0, 0,
        0.0, -1.0, 0.0,
        -1.0, 5.0, -1.0,
        0.0, -1.0, 0.0
    )

    val sharpenedMat = Mat()
    Imgproc.filter2D(finalMat, sharpenedMat, -1, kernel)

    finalMat.release()
    kernel.release()
    srcMat.release()

    val outputBitmap = createBitmap(sharpenedMat.cols(), sharpenedMat.rows())
    Utils.matToBitmap(sharpenedMat, outputBitmap)
    sharpenedMat.release()

    return outputBitmap
}

fun applyMaterialOverlay(
    userBitmap: Bitmap,
    context: Context,
    material: MaterialType,
    tintStrength: Float = 0.3f
): Bitmap {
    val baseBitmap = BitmapFactory.decodeResource(context.resources, material.overlayResId)
        .copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(baseBitmap)

    val downscaleFactor = 1
    val lowResWidth = baseBitmap.width / downscaleFactor
    val lowResHeight = baseBitmap.height / downscaleFactor

    val resizedBitmap = userBitmap.scale(lowResWidth, lowResHeight)
    val tintedBitmap = createBitmap(resizedBitmap.width, resizedBitmap.height)

    for (x in 0 until resizedBitmap.width) {
        for (y in 0 until resizedBitmap.height) {
            val pixel = resizedBitmap[x, y]

            val r = Color.red(pixel)
            val g = Color.green(pixel)
            val b = Color.blue(pixel)

            if (r > 240 && g > 240 && b > 240) {
                tintedBitmap[x, y] = Color.TRANSPARENT
            } else {
                val tintR = Color.red(material.tintColor)
                val tintG = Color.green(material.tintColor)
                val tintB = Color.blue(material.tintColor)

                val newR = (r * (1 - tintStrength) + tintR * tintStrength).toInt().coerceIn(0, 255)
                val newG = (g * (1 - tintStrength) + tintG * tintStrength).toInt().coerceIn(0, 255)
                val newB = (b * (1 - tintStrength) + tintB * tintStrength).toInt().coerceIn(0, 255)

                tintedBitmap[x, y] = Color.argb(255, newR, newG, newB)
            }
        }
    }

    val scaledUserBitmap = tintedBitmap.scale(baseBitmap.width, baseBitmap.height)

    val paint = Paint().apply {
        isFilterBitmap = true
        alpha = 200
    }

    canvas.drawBitmap(scaledUserBitmap, 0f, 0f, paint)

    return baseBitmap
}
fun transformBitmap(
    source: Bitmap,
    flipHorizontal: Boolean = false,
    flipVertical: Boolean = false,
    rotateClockwise: Boolean = false
): Bitmap {
    val matrix = Matrix()

    val scaleX = if (flipHorizontal) -1f else 1f
    val scaleY = if (flipVertical) -1f else 1f
    matrix.postScale(scaleX, scaleY)

    if (flipHorizontal) matrix.postTranslate(source.width.toFloat(), 0f)
    if (flipVertical) matrix.postTranslate(0f, source.height.toFloat())

    if (rotateClockwise) {
        matrix.postRotate(90f)
        matrix.postTranslate(source.height.toFloat(), 0f) // Because width/height swap
    }

    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

suspend fun upscaleAndEnhanceAsync(
    bitmap: Bitmap,
    scaleFactor: Double = 2.0,
    maxWidth: Int = 1920,
    maxHeight: Int = 1080
): Bitmap = withContext(Dispatchers.Default) {
    upscaleAndEnhance(bitmap, scaleFactor, maxWidth, maxHeight)
}
suspend fun transformBitmapAsync(
    bitmap: Bitmap,
    flipHorizontal: Boolean = false,
    flipVertical: Boolean  =false,
    rotateClockwise: Boolean = false
): Bitmap = withContext(Dispatchers.Default) {
    transformBitmap(bitmap, flipHorizontal, flipVertical, rotateClockwise)
}