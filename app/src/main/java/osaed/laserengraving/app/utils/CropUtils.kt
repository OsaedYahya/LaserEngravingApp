// file: CropUtils.kt
package osaed.laserengraving.app.utils

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import androidx.core.graphics.createBitmap
import kotlin.math.min
import androidx.core.graphics.withClip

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

// --- helpers (put in the same file or a utils file) ---
fun maskRoundedBitmap(
    src: Bitmap,
    radiusPercent: Float,           // 0f..1f (1f => circle)
    transparentOutside: Boolean = true
): Bitmap {
    val w = src.width
    val h = src.height
    val out = createBitmap(w, h)
    val canvas = Canvas(out)

    if (transparentOutside) {
        // fully transparent background
        canvas.drawARGB(0, 0, 0, 0)
    } else {
        // white background (outside the rounded shape)
        canvas.drawColor(Color.WHITE)
    }

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val path = Path()

    val side = min(w, h).toFloat()
    val corner = 0.5f * side * radiusPercent   // 0 -> square, 0.5*side -> circle

    val rect = RectF(
        ((w - side) / 2f),
        ((h - side) / 2f),
        ((w + side) / 2f),
        ((h + side) / 2f)
    )
    path.addRoundRect(rect, corner, corner, Path.Direction.CW)

    // Keep only the area inside the rounded rect
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    // Draw the source bitmap through the rounded path mask
    canvas.withClip(path) {
        canvas.drawBitmap(src, 0f, 0f, null)
    }

    return out
}

fun decodeBitmapFrom(contentResolver: ContentResolver, contentUri: Uri): Bitmap {
    contentResolver.openInputStream(contentUri).use { input ->
        return BitmapFactory.decodeStream(input!!)
    }
}

fun writeBitmapTo(contentResolver: ContentResolver, contentUri: Uri, bmp: Bitmap, format: Bitmap.CompressFormat, quality: Int = 100) {
    contentResolver.openOutputStream(contentUri, "rwt").use { out ->
        bmp.compress(format, quality, out!!)
    }
}
