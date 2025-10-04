// file: CropUtils.kt
package osaed.laserengraving.app.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import androidx.core.graphics.createBitmap

fun Context.saveBitmapToCache(bitmap: Bitmap, fileName: String): Uri {
    val file = File(cacheDir, fileName)
    FileOutputStream(file).use {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
    }
    return Uri.fromFile(file)
}

fun Bitmap.toCircularBitmapWithWhiteBg(): Bitmap {
    val size = minOf(width, height)
    val output = createBitmap(size, size)

    val canvas = Canvas(output)

    // Fill canvas with white background
    canvas.drawColor(Color.WHITE)

    // Create circular clip
    val path = Path().apply {
        addOval(RectF(0f, 0f, size.toFloat(), size.toFloat()), Path.Direction.CCW)
    }
    canvas.clipPath(path)

    // Calculate source crop rect to center the image
    val srcRect = if (width == height) {
        Rect(0, 0, width, height)
    } else {
        val left = (width - size) / 2
        val top = (height - size) / 2
        Rect(left, top, left + size, top + size)
    }

    // Draw bitmap into clipped circle area
    val destRect = Rect(0, 0, size, size)
    canvas.drawBitmap(this, srcRect, destRect, null)

    return output
}
fun Bitmap.toSoftwareBitmap(): Bitmap {
    // If the bitmap is already safe to use, return as-is
    if (this.config != Bitmap.Config.HARDWARE) return this

    // Convert to a mutable software bitmap using .copy()
    return this.copy(Bitmap.Config.ARGB_8888, true)
}
