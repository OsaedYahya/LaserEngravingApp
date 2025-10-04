package osaed.laserengraving.app.utils

import android.graphics.*
import java.io.File
import android.content.Context
import android.net.Uri
import androidx.core.graphics.createBitmap

fun replaceTransparencyWithWhite(bitmap: Bitmap): Bitmap {
    val result = createBitmap(bitmap.width, bitmap.height)
    val canvas = Canvas(result)
    canvas.drawColor(Color.WHITE)
    canvas.drawBitmap(bitmap, 0f, 0f, null)
    return result
}

fun saveBitmapToCache(bitmap: Bitmap, filename: String, context: Context): Uri {
    val file = File(context.cacheDir, filename)
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return Uri.fromFile(file)
}
