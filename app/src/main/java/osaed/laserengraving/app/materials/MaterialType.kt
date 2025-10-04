package osaed.laserengraving.app.materials;

import androidx.core.graphics.toColorInt
import osaed.laserengraving.app.R

enum class MaterialType(
    val label: String,
    val description: String,
    val overlayResId: Int,
    val tintColor: Int,
    val overlayFactor: Double
) {
    Wood("Wood", "Wood grain pattern", R.drawable.oak, "#8B5A2B".toColorInt(), 0.3),
    Metal("Metal", "Brushed metal finish", R.drawable.metal, "#888888".toColorInt(), 0.3),
    Leather("Leather", "Natural leather texture", R.drawable.leather, "#4E342E".toColorInt(), 0.8),
    Acrylic("Acrylic", "Clear acrylic surface", R.drawable.tree, "#A0522D".toColorInt(), 0.3);

    override fun toString() = label
}