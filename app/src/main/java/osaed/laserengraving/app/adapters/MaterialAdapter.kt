package osaed.laserengraving.app.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import osaed.laserengraving.app.materials.MaterialType

class MaterialAdapter(
    private val materials: List<MaterialType>,
    private val onClick: (MaterialType) -> Unit
) : RecyclerView.Adapter<MaterialAdapter.MaterialViewHolder>() {

    inner class MaterialViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(_root_ide_package_.osaed.laserengraving.app.R.id.imageMaterial)
        val label: TextView = view.findViewById(_root_ide_package_.osaed.laserengraving.app.R.id.textLabel)
        val description: TextView = view.findViewById(_root_ide_package_.osaed.laserengraving.app.R.id.textDescription)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MaterialViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(_root_ide_package_.osaed.laserengraving.app.R.layout.material_item, parent, false)
        return MaterialViewHolder(view)
    }

    override fun onBindViewHolder(holder: MaterialViewHolder, position: Int) {
        val material = materials[position]
        holder.label.text = material.label
        holder.description.text = material.description
        holder.image.setImageResource(material.overlayResId)

        holder.itemView.setOnClickListener {
            onClick(material)
        }
    }

    override fun getItemCount() = materials.size
}
