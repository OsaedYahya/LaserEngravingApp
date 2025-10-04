package osaed.laserengraving.app.activities

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.color.DynamicColors
import osaed.laserengraving.app.R
import osaed.laserengraving.app.adapters.SvgAdapter
import osaed.laserengraving.app.adapters.SvgItem

class SvgActivity : AppCompatActivity() {

    private lateinit var recycler: RecyclerView
    private lateinit var toolbar: MaterialToolbar
    private val adapter = SvgAdapter(
        onToggleOverlay = { item -> toggleOverlay(item) },
        onDownloadBitmap = { name, bmp -> savePngToGallery(name, bmp) },
        onToggleFavorite = { item -> toggleFavorite(item) }
    )

    private val items = mutableListOf<SvgItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivitiesIfAvailable(this@SvgActivity.application)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_svg)

        toolbar = findViewById(R.id.toolbar)
        recycler = findViewById(R.id.svgRecycler)

        toolbar.setNavigationOnClickListener { finish() }

        applyInsets()

        recycler.layoutManager = GridLayoutManager(this, 2)
        recycler.adapter = adapter

        loadSvgAssets()
        publishList()
    }

    private fun applyInsets() {
        val root = findViewById<View>(R.id.rootLayout)
        val topInsetSpacing = findViewById<View>(R.id.topInsetSpacing)
        val bottomInsetSpacing = findViewById<View>(R.id.bottomInsetSpacing)
        val params = topInsetSpacing.layoutParams
        val bottomParams = bottomInsetSpacing.layoutParams
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            bottomParams.height = systemBars.bottom
            params.height = systemBars.top
            WindowInsetsCompat.CONSUMED
        }
        bottomInsetSpacing.layoutParams = bottomParams
        topInsetSpacing.layoutParams = params
    }

    private fun loadSvgAssets() {
        // Reads all files in assets/svgs/
        val arr = assets.list("svgs") ?: emptyArray()
        items.clear()
        arr.sorted().filter { it.endsWith(".svg", ignoreCase = true) }.forEach { file ->
            items.add(
                SvgItem(
                    assetPath = "svgs/$file",
                    name = file.substringBeforeLast('.'),
                    isFavorite = false,
                    showOverlay = false
                )
            )
        }
    }

    private fun publishList() {
        // Favorites first, then alphabetical by name
        val sorted = items.sortedWith(
            compareByDescending<SvgItem> { it.isFavorite }.thenBy { it.name.lowercase() }
        )
        adapter.submitList(sorted)
    }

    private fun toggleOverlay(item: SvgItem) {
        // Close any other open overlays; toggle current one
        items.replaceAll {
            if (it.assetPath == item.assetPath) it.copy(showOverlay = !it.showOverlay)
            else if (it.showOverlay) it.copy(showOverlay = false) else it
        }
        publishList()
    }

    private fun toggleFavorite(item: SvgItem) {
        items.replaceAll {
            if (it.assetPath == item.assetPath) it.copy(isFavorite = !it.isFavorite, showOverlay = false)
            else it
        }
        publishList()
        Toast.makeText(this, if (item.isFavorite) "Removed from favorites" else "Added to favorites", Toast.LENGTH_SHORT).show()
    }
    private fun savePngToGallery(name: String, bitmap: Bitmap) {
        val filename = "$name.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SVGs")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val resolver = contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            Toast.makeText(this, "Save failed", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            Toast.makeText(this, "Saved to Pictures/SVGs", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            Toast.makeText(this, "Save failed", Toast.LENGTH_SHORT).show()
        }
    }
}
