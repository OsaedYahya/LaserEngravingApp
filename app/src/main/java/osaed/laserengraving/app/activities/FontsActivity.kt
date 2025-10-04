package osaed.laserengraving.app.activities

import android.content.ContentValues
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.applyCanvas
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.color.DynamicColors
import osaed.laserengraving.app.adapters.FontItem
import osaed.laserengraving.app.adapters.FontSpinnerAdapter
import osaed.laserengraving.app.R
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave

class FontsActivity : AppCompatActivity() {

    private lateinit var inputText: EditText
    private lateinit var fontSpinner: Spinner
    private lateinit var previewImage: ImageView
    private lateinit var saveButton: Button
    private lateinit var textSizeSeek: SeekBar
    private lateinit var textSizeLabel: TextView

    private val fontFiles = mutableListOf<String>()        // e.g. ["Roboto-Regular.ttf", ...]
    private val typefaces = mutableMapOf<String, Typeface>()

    private var currentBitmap: Bitmap? = null
    private var currentTypeface: Typeface? = null
    private var currentTextSizeSp: Float = 36f
    private lateinit var toolbar: MaterialToolbar
    private lateinit var root: View
    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivitiesIfAvailable(this@FontsActivity.application)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fonts)

        root = findViewById(R.id.root)
        toolbar = findViewById(R.id.toolbar)
        inputText = findViewById(R.id.inputText)
        fontSpinner = findViewById(R.id.fontSpinner)
        previewImage = findViewById(R.id.previewImage)
        saveButton = findViewById(R.id.saveButton)
        textSizeSeek = findViewById(R.id.textSizeSeek)
        textSizeLabel = findViewById(R.id.textSizeLabel)
        toolbar.setNavigationOnClickListener { finish() }
        applyInsets()
        loadFontsFromAssets()

        val fontItems = fontFiles.map { FontItem(fileName = it) }

        val spinnerAdapter = FontSpinnerAdapter(
            ctx = this,
            items = fontItems,
            typefaces = typefaces,
            sampleText = "Aa أبجد 123" // tweak as you like
        )
        fontSpinner.adapter = spinnerAdapter

        fontSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val file = fontItems[position].fileName
                currentTypeface = typefaces[file]
                updatePreview()
            }
        }

        inputText.addTextChangedListener(SimpleTextWatcher { updatePreview() })

        textSizeSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                val size = value.coerceIn(8, 200)
                currentTextSizeSp = size.toFloat()
                textSizeLabel.text = "Text size: ${size}sp"
                updatePreview()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        saveButton.setOnClickListener {
            val bmp = currentBitmap
            if (bmp == null) {
                Toast.makeText(this, "Nothing to save yet.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val saved = saveBitmapToGallery(bmp)
            if (saved != null) {
                Toast.makeText(this, "Saved to Photos", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Save failed", Toast.LENGTH_SHORT).show()
            }
        }

        if (fontFiles.isNotEmpty()) {
            fontSpinner.setSelection(0)
        }
        updatePreview()
    }

    private fun loadFontsFromAssets() {
        try {
            val files = assets.list("fonts") ?: emptyArray()
            files.sort()
            fontFiles.clear()
            fontFiles.addAll(files.filter { it.endsWith(".ttf", true) || it.endsWith(".otf", true) })
            fontFiles.forEach { file ->
                val tf = Typeface.createFromAsset(assets, "fonts/$file")
                typefaces[file] = tf
            }
        } catch (e: Exception) {
            Toast.makeText(this, "No fonts found in assets/fonts", Toast.LENGTH_LONG).show()
        }
    }

    private fun updatePreview() {
        val text = inputText.text?.toString().orEmpty().ifBlank { "Your text here" }
        val tf = currentTypeface ?: Typeface.SANS_SERIF
        val bmp = renderTextToBitmap(
            text = text,
            typeface = tf,
            textSizeSp = currentTextSizeSp,
            maxWidthPx = (resources.displayMetrics.widthPixels * 0.9f).toInt(),
            paddingPx = (16 * resources.displayMetrics.density).toInt()
        )
        currentBitmap = bmp
        previewImage.setImageBitmap(bmp)
    }

    private fun applyInsets() {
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
    private fun renderTextToBitmap(
        text: String,
        typeface: Typeface,
        textSizeSp: Float,
        maxWidthPx: Int,
        paddingPx: Int
    ): Bitmap {
        val dm = resources.displayMetrics
        val textSizePx = textSizeSp * dm.scaledDensity

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            this.typeface = typeface
            textSize = textSizePx
        }

        // CENTER alignment
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, maxWidthPx)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(true)
            .setLineSpacing(0f, 1f)
            .build()

        val width = layout.width + paddingPx * 2
        val height = layout.height + paddingPx * 2

        val bitmap = createBitmap(width.coerceAtLeast(2), height.coerceAtLeast(2))
        bitmap.applyCanvas {
            drawColor(Color.WHITE)
            withSave {
                translate(paddingPx.toFloat(), paddingPx.toFloat())
                layout.draw(this) // already centered within its given width
            }
        }
        return bitmap
    }
    /**
     * Saves bitmap to Pictures (visible in Gallery/Photos).
     * Returns the Uri if successful, null otherwise.
     */
    private fun saveBitmapToGallery(bitmap: Bitmap): Uri? {
        val filename = "TextImage_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/TextImages")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val resolver = contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues) ?: return null

        try {
            resolver.openOutputStream(uri)?.use { out: OutputStream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }
            return uri
        } catch (_: Exception) {
            try { resolver.delete(uri, null, null) } catch (_: Exception) {}
            return null
        }
    }
}

class SimpleTextWatcher(private val onTextChanged: (String) -> Unit) : TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
        onTextChanged(s?.toString().orEmpty())
    }
    override fun afterTextChanged(s: Editable?) {}
}
