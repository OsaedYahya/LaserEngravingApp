// osaed/laserengraving/app/ui/CropRadiusMaskView.kt
package osaed.laserengraving.app.ui

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.yalantis.ucrop.view.OverlayView

class CropRadiusMaskView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    /** 0f..1f where 1f => full circle (cornerRadius = 0.5 * side). */
    var radiusPercent: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }

    /** Hook this up from the Activity: the UCrop OverlayView to read the crop rect. */
    var overlayViewProvider: (() -> OverlayView?) = { null }

    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x8A000000.toInt() // ~54% black; tweak
        style = Paint.Style.FILL
    }

    private val path = Path()
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val ov = overlayViewProvider() ?: return

        // Full-screen dim
        path.reset()
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        path.addRect(rect, Path.Direction.CW)

        // Rounded hole aligned to UCrop's current crop rect
        val crop = ov.cropViewRect
        val side = minOf(crop.width(), crop.height())
        val corner = 0.5f * side * radiusPercent  // 0 -> square, 0.5*side -> circle

        val radii = floatArrayOf(
            corner, corner,  // top-left
            corner, corner,  // top-right
            corner, corner,  // bottom-right
            corner, corner   // bottom-left
        )
        path.addRoundRect(crop, radii, Path.Direction.CW)
        path.fillType = Path.FillType.EVEN_ODD

        canvas.drawPath(path, dimPaint)
    }
}
