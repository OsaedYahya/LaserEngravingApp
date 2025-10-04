package osaed.laserengraving.app.overlay

import android.content.Context
import android.graphics.*
import osaed.laserengraving.app.materials.MaterialType
import androidx.core.graphics.scale

fun applyMaterialOverlay(
    userBitmap: Bitmap,
    context: Context,
    material: MaterialType
): Bitmap {
    val baseBitmap = BitmapFactory.decodeResource(context.resources, material.overlayResId)
        .copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(baseBitmap)

    val downscaleFactor = 1
    val lowResBitmap =
        userBitmap.scale(baseBitmap.width / downscaleFactor, baseBitmap.height / downscaleFactor)
    val scaledBitmap = lowResBitmap.scale(baseBitmap.width, baseBitmap.height)

    val paint = Paint().apply {
        isFilterBitmap = true
        alpha = 100 // Transparency
        colorFilter = PorterDuffColorFilter(material.tintColor, PorterDuff.Mode.SRC_ATOP)
    }

    canvas.drawBitmap(scaledBitmap, 0f, 0f, paint)
    return baseBitmap
}
