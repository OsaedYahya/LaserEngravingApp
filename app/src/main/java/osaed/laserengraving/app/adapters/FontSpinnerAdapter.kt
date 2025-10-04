package osaed.laserengraving.app.adapters

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.ArrayAdapter
import android.widget.TextView

data class FontItem(
    val fileName: String,          // e.g., "Cairo-Regular.ttf"
    val displayName: String = fileName.substringBeforeLast('.')
)
class FontSpinnerAdapter(
    private val ctx: Context,
    private val items: List<FontItem>,
    private val typefaces: Map<String, Typeface>, // key = fileName
    private val sampleText: String = "Aa • أبجد • 123"
) : android.widget.ArrayAdapter<FontItem>(ctx, android.R.layout.simple_spinner_item, items) {

    init {
        // Make default layouts valid; we'll override both anyway
        setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    }

    private fun makeRowView(convertView: View?, parent: ViewGroup?, isDropdown: Boolean): View {
        val tv = (convertView as? TextView) ?: TextView(ctx).apply {
            // Base row styling – adjust to your taste
            val padH = (16 * ctx.resources.displayMetrics.density).toInt()
            val padV = (12 * ctx.resources.displayMetrics.density).toInt()
            setPadding(padH, padV, padH, padV)
            textSize = if (isDropdown) 18f else 16f
            isSingleLine = !isDropdown
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = AbsListView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        return tv
    }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val item = getItem(position)!!
        val v = makeRowView(convertView, parent, isDropdown = false) as TextView
        val tf = typefaces[item.fileName] ?: Typeface.SANS_SERIF
        v.typeface = tf
        // Show the font name in its font
        v.text = item.displayName
        return v
    }

    override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
        val item = getItem(position)!!
        val v = makeRowView(convertView, parent, isDropdown = true) as TextView
        val tf = typefaces[item.fileName] ?: Typeface.SANS_SERIF
        v.typeface = tf
        // Show both name and sample glyphs to visualize
        v.text = "${item.displayName}   —   $sampleText"
        return v
    }
}