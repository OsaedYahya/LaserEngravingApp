package osaed.laserengraving.app.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.RectF
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView
import kotlin.math.roundToInt

/**
 * Crops the bottom N% of the displayed drawable area (not the whole view),
 * so it works with scale types like fitCenter, centerInside, etc.
 */
class BottomCropImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    /** Static crop percent (5% = 0.05f) */
    var cropBottomPercent: Float = 0.065f

    private val tmpRect = RectF()
    private val tmpMatrix = Matrix()

    override fun onDraw(canvas: Canvas) {
        val d = drawable
        if (d == null || cropBottomPercent <= 0f) {
            super.onDraw(canvas)
            return
        }

        // 1) Compute the displayed drawable rect inside this ImageView
        val pl = paddingLeft
        val pt = paddingTop
        val pr = paddingRight
        val pb = paddingBottom

        val availW = width - pl - pr
        val availH = height - pt - pb
        if (availW <= 0 || availH <= 0) {
            super.onDraw(canvas)
            return
        }

        // Drawable's intrinsic size (fallback to bounds if missing)
        val dw = if (d.intrinsicWidth > 0) d.intrinsicWidth.toFloat() else d.bounds.width().toFloat()
        val dh = if (d.intrinsicHeight > 0) d.intrinsicHeight.toFloat() else d.bounds.height().toFloat()
        if (dw <= 0f || dh <= 0f) {
            super.onDraw(canvas)
            return
        }

        // Get the actual matrix ImageView uses to draw the drawable
        imageMatrix?.let { tmpMatrix.set(it) } ?: tmpMatrix.reset()

        // Map drawable's rect through the matrix into view space
        tmpRect.set(0f, 0f, dw, dh)
        tmpMatrix.mapRect(tmpRect)

        // Add the view's padding offset to get final on-canvas rect
        tmpRect.offset(pl.toFloat(), pt.toFloat())

        // 2) Build a clip rect that trims bottom N% of the displayed drawable area
        val cropH = tmpRect.height() * cropBottomPercent
        val clipBottom = (tmpRect.bottom - cropH).coerceAtLeast(tmpRect.top)

        // 3) Clip and draw
        val save = canvas.save()
        canvas.clipRect(tmpRect.left, tmpRect.top, tmpRect.right, clipBottom)
        super.onDraw(canvas)
        canvas.restoreToCount(save)
    }
}
