package osaed.laserengraving.app.adapters

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.drawToBitmap
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.decode.SvgDecoder
import coil.load
import com.google.android.material.button.MaterialButton
import osaed.laserengraving.app.components.BottomCropImageView
import osaed.laserengraving.app.utils.upscaleAndEnhance

data class SvgItem(
    val assetPath: String,     // e.g., "svgs/cat.svg"
    val name: String,          // "cat"
    var isFavorite: Boolean = false,
    var showOverlay: Boolean = false
)

class SvgAdapter(
    private val onToggleOverlay: (SvgItem) -> Unit,
    private val onDownloadBitmap: (name: String, bmp: Bitmap) -> Unit,
    private val onToggleFavorite: (SvgItem) -> Unit
) : ListAdapter<SvgItem, SvgAdapter.SvgVH>(Diff) {

    object Diff : DiffUtil.ItemCallback<SvgItem>() {
        override fun areItemsTheSame(a: SvgItem, b: SvgItem) = a.assetPath == b.assetPath
        override fun areContentsTheSame(a: SvgItem, b: SvgItem) = a == b
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SvgVH {
        val v = LayoutInflater.from(parent.context).inflate(osaed.laserengraving.app.R.layout.item_svg, parent, false)
        return SvgVH(v)
    }

    override fun onBindViewHolder(holder: SvgVH, position: Int) {
        val item = getItem(position)
        holder.bind(item, onToggleOverlay, onDownloadBitmap, onToggleFavorite)
    }

    class SvgVH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val img: BottomCropImageView = itemView.findViewById(osaed.laserengraving.app.R.id.svgImage)
        private val overlay: View = itemView.findViewById(osaed.laserengraving.app.R.id.overlay)
        private val btnDownload: MaterialButton = itemView.findViewById(osaed.laserengraving.app.R.id.btnDownload)
        private val btnFavorite: MaterialButton = itemView.findViewById(osaed.laserengraving.app.R.id.btnFavorite)
        private val favBadge: TextView = itemView.findViewById(osaed.laserengraving.app.R.id.favBadge)

        fun bind(
            item: SvgItem,
            onToggleOverlay: (SvgItem) -> Unit,
            onDownloadBitmap: (name: String, bmp: Bitmap) -> Unit,
            onToggleFavorite: (SvgItem) -> Unit
        ) {
            // Load from assets with Coil (SVG)
            img.load("file:///android_asset/${item.assetPath}") {
                decoderFactory(SvgDecoder.Factory())
            }
            overlay.visibility = if (item.showOverlay) View.VISIBLE else View.GONE
            favBadge.visibility = if (item.isFavorite) View.VISIBLE else View.GONE

            itemView.setOnClickListener { onToggleOverlay(item) }
            overlay.setOnClickListener { onToggleOverlay(item) }

            btnDownload.setOnClickListener {
                // 👇 Grab EXACTLY what's drawn (with your 5% crop)
                val bmp = img.drawToBitmap(Bitmap.Config.ARGB_8888)

                onDownloadBitmap(item.name, upscaleAndEnhance(bmp))
            }
            btnFavorite.setOnClickListener { onToggleFavorite(item) }
        }
    }
}
