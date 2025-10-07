package osaed.laserengraving.app

import GridSpacingItemDecoration
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.transition.*
import android.transition.TransitionManager
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowInsets
import android.widget.*
import kotlinx.coroutines.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.slider.Slider
import com.yalantis.ucrop.UCrop
import osaed.laserengraving.app.materials.MaterialType
import osaed.laserengraving.app.utils.ImagePickerHandler.prepareAndLaunchCrop
import osaed.laserengraving.app.utils.ImageProcessor.adjustBitmap
import osaed.laserengraving.app.utils.SettingsPrefs
import osaed.laserengraving.app.utils.Utils
import osaed.laserengraving.app.utils.applyMaterialOverlay
import osaed.laserengraving.app.utils.toCircularBitmapWithWhiteBg
import osaed.laserengraving.app.utils.toSoftwareBitmap
import androidx.lifecycle.lifecycleScope
import com.google.android.material.color.DynamicColors
import osaed.laserengraving.app.activities.FontsActivity
import osaed.laserengraving.app.activities.SettingsActivity
import osaed.laserengraving.app.activities.SvgActivity
import osaed.laserengraving.app.adapters.MaterialAdapter
import osaed.laserengraving.app.processor.ImageProcessor.imagRStyleDither
import osaed.laserengraving.app.utils.ImagePickerHandler.launchGalleryPicker
import osaed.laserengraving.app.utils.transformBitmapAsync
import osaed.laserengraving.app.utils.upscaleAndEnhanceAsync

class MainActivity : AppCompatActivity() {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private lateinit var imageView: ImageView
    private lateinit var convertButton: Button
    private lateinit var saveButton: Button
    private lateinit var cropButton: Button
    private lateinit var pickImageButton: Button
    private lateinit var brightnessSlider: Slider
    private lateinit var cropAndRotate: MaterialCardView
    private lateinit var engravingAdjustments: MaterialCardView
    private lateinit var materialPreview: MaterialCardView
    private lateinit var collapseCrop: LinearLayout
    private lateinit var collapseMaterial: LinearLayout
    private lateinit var collapseEngraving: LinearLayout
    private lateinit var scrollView: ScrollView
    private lateinit var collapsableCrop: LinearLayout
    private lateinit var collapsableEngraving: LinearLayout
    private lateinit var sharpnessSlider: Slider
    private lateinit var thresholdSlider: Slider
    private lateinit var emptyImage: LinearLayout
    private lateinit var toolbar: MaterialToolbar
    private lateinit var rotateButton: Button
    private lateinit var flipVertical: Button
    private lateinit var flipHorizontal: Button
    private lateinit var resetButton: Button
    private lateinit var AIButton: Button
    private lateinit var imageLoadingProgress: CircularProgressIndicator
    private var originalBitmap: Bitmap? = null
    private var engravingAdjustmentsBitmap: Bitmap? = null
    private var processingJob: Job? = null

    private var processedBitmap: Bitmap? = null
    private var currentImageUri: Uri? = null
    private lateinit var recyclerView: RecyclerView
    private lateinit var recyclerViewContainer: LinearLayout
    private var instantDitheringVal = true

    companion object {
        private const val IMAGE_PICK_CODE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivitiesIfAvailable(this@MainActivity.application)
        AppCompatDelegate.setDefaultNightMode(SettingsPrefs.getThemeMode(this@MainActivity).value)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        System.loadLibrary("opencv_java4")
        configureSystemBars()
        setupToolbar()
        initializeViews()
        initializeListeners()
    }

    private fun configureSystemBars() {
        val topInsetSpacing = findViewById<View>(R.id.topInsetSpacing)
        val bottomInsetSpacing = findViewById<View>(R.id.bottomInsetSpacing)
        val params = topInsetSpacing.layoutParams
        val bottomParams = bottomInsetSpacing.layoutParams

        val rootView = findViewById<View>(R.id.rootLayout)

        rootView.setOnApplyWindowInsetsListener { view, insets ->
            val statusBarHeight = insets.getInsets(WindowInsets.Type.statusBars()).top
            val bottomInsets = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            bottomParams.height = bottomInsets
            params.height = statusBarHeight
            WindowInsets.CONSUMED
        }
        topInsetSpacing.layoutParams = params
        bottomInsetSpacing.layoutParams = bottomParams
        window.statusBarColor = ContextCompat.getColor(this, R.color.md_theme_primary_variant)
    }

    private fun setupToolbar() {
        toolbar = findViewById(R.id.topAppBar)
        setSupportActionBar(toolbar)
        toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {


                else -> false
            }
        }
    }

    private fun initializeViews() {
        imageView = findViewById(R.id.imageView)
        convertButton = findViewById(R.id.convertButton)
        saveButton = findViewById(R.id.saveButton)
        cropButton = findViewById(R.id.cropButton)
        pickImageButton = findViewById(R.id.pickImageButton)
        resetButton = findViewById(R.id.resetButton)
        AIButton = findViewById(R.id.AI_Button)
        brightnessSlider = findViewById(R.id.brightnessSlider)
        cropAndRotate = findViewById(R.id.cropAndRotate)
        sharpnessSlider = findViewById(R.id.sharpnessSlider)
        thresholdSlider = findViewById(R.id.thresholdSlider)
        emptyImage = findViewById(R.id.emptyImage)
        engravingAdjustments = findViewById(R.id.engravingAdjustments)
        materialPreview = findViewById(R.id.materialPreview)
        materialPreview = findViewById(R.id.materialPreview)
        collapseCrop = findViewById(R.id.collapseCrop)
        collapseMaterial = findViewById(R.id.collapseMaterial)
        collapsableCrop = findViewById(R.id.collapsableCrop)
        collapseEngraving = findViewById(R.id.collapseEngraving)
        scrollView = findViewById(R.id.scrollView)
        collapsableEngraving = findViewById(R.id.collapsableEngraving)
        imageLoadingProgress = findViewById(R.id.imageLoadingProgress)
        recyclerView = findViewById(R.id.recyclerViewMaterials)
        recyclerViewContainer = findViewById(R.id.recyclerViewContainer)
        rotateButton = findViewById(R.id.btn_rotate)
        flipVertical = findViewById(R.id.btn_flip_v)
        flipHorizontal = findViewById(R.id.btn_flip_h)
        var isCropExpanded = false
        var isMaterialExpanded = false
        var isEngravingExpanded = false
        findViewById<TextView>(R.id.brightnessValue).text = brightnessSlider.value.toString()
        findViewById<TextView>(R.id.sharpnessValue).text = sharpnessSlider.value.toString()
        findViewById<TextView>(R.id.thresholdValue).text = thresholdSlider.value.toString()
        val cropChevron = findViewById<ImageView>(R.id.collapseChevron)
        val materialChevron = findViewById<ImageView>(R.id.materialCollapseChevron)
        val engravingChevron = findViewById<ImageView>(R.id.engravingCollapseChevron)
        collapseCrop.setOnClickListener {
            toggleExpand(collapsableCrop, !isCropExpanded)

            val rotation = if (isCropExpanded) 0f else -90f
            cropChevron.animate().rotation(rotation).setDuration(200).start()

            isCropExpanded = !isCropExpanded
        }
        collapseMaterial.setOnClickListener {
            toggleExpand(recyclerViewContainer, !isMaterialExpanded)

            val rotation = if (isMaterialExpanded) 0f else -90f
            materialChevron.animate().rotation(rotation).setDuration(200).start()

            isMaterialExpanded = !isMaterialExpanded
        }
        collapseEngraving.setOnClickListener {
            toggleExpand(collapsableEngraving, !isEngravingExpanded)

            val rotation = if (isEngravingExpanded) 0f else -90f
            engravingChevron.animate().rotation(rotation).setDuration(200).start()

            isEngravingExpanded = !isEngravingExpanded
        }
    }

    private fun manipulateImage(
        flipHorizontal: Boolean = false,
        flipVertical: Boolean = false,
        rotateClockwise: Boolean = true
    ) {
        lifecycleScope.launch {
            val x = transformBitmapAsync(
                originalBitmap!!,
                flipHorizontal,
                flipVertical,
                rotateClockwise
            )
            originalBitmap = x
            imageView.setImageBitmap(x)
        }
    }

    private fun initializeListeners() {
        pickImageButton.setOnClickListener { pickImageFromGallery() }
        rotateButton.setOnClickListener { manipulateImage(false, false, true) }
        flipVertical.setOnClickListener { manipulateImage(false, true, false) }
        flipHorizontal.setOnClickListener { manipulateImage(true, false, false) }

        brightnessSlider.addOnChangeListener { slider, value, fromUser ->
            findViewById<TextView>(R.id.brightnessValue).text = value.toString()
            if (instantDitheringVal) {
                processImage()
            } else {
                if (fromUser)
                    applyLiveAdjustments()
            }
        }
        sharpnessSlider.addOnChangeListener { slider, value, fromUser ->
            findViewById<TextView>(R.id.sharpnessValue).text = value.toString()
            if (instantDitheringVal) {
                processImage()
            } else {
                if (fromUser)
                    applyLiveAdjustments()
            }
        }
        thresholdSlider.addOnChangeListener { slider, value, fromUser ->
            findViewById<TextView>(R.id.thresholdValue).text = value.toString()
            if (instantDitheringVal) {
                processImage()
            } else {
                if (fromUser)
                    applyLiveAdjustments()
            }
        }

        val previewButton = findViewById<MaterialButton>(R.id.preview)
        previewButton.setOnClickListener {
            showPreviewDialog()
        }

        recyclerView.layoutManager = GridLayoutManager(this, 2)
        val spacingInPixels = resources.getDimensionPixelSize(R.dimen.card_spacing)
        recyclerView.addItemDecoration(GridSpacingItemDecoration(2, spacingInPixels))
        val adapter = MaterialAdapter(MaterialType.entries) { selected ->
            if (processedBitmap == null) {
                Toast.makeText(this, "Please load an image first", Toast.LENGTH_SHORT).show()
                return@MaterialAdapter
            }

            val dialogView = layoutInflater.inflate(R.layout.dialog_preview_image, null)
            val previewImage = dialogView.findViewById<ImageView>(R.id.previewImage)

            val withOverlay = applyMaterialOverlay(
                processedBitmap!!,
                context = this,
                selected
            )
            previewImage.setImageBitmap(withOverlay)

            AlertDialog.Builder(this)
                .setTitle(selected.label)
                .setView(dialogView)
                .setPositiveButton("OK", null)
                .create()
                .show()
        }

        recyclerView.adapter = adapter

        convertButton.setOnClickListener { processImage() }

        cropButton.setOnClickListener {
            currentImageUri?.let { uri -> prepareAndLaunchCrop(this@MainActivity, uri) }
                ?: Toast.makeText(this, "Pick an image first", Toast.LENGTH_SHORT).show()
        }

        saveButton.setOnClickListener {
            val imageToSave = processedBitmap ?: originalBitmap

            if (imageToSave == null) {
                Toast.makeText(this, "No image to save", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            imageToSave.let {
                val filename = "engraved_image_${System.currentTimeMillis()}"
                val uri = Utils.saveBitmapToDownloads(this, it, filename)
                val msg = if (uri != null) "Saved to Photos: $uri" else "Failed to save image"
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        }
        resetButton.setOnClickListener {
            resetAll()
        }
        AIButton.setOnClickListener {
            lifecycleScope.launch {
                val bitmap = engravingAdjustmentsBitmap ?: originalBitmap!!
                val upscaledImage = upscaleAndEnhanceAsync(bitmap)
                imageView.setImageBitmap(upscaledImage)
                processedBitmap = upscaledImage
                engravingAdjustmentsBitmap = upscaledImage
            }
        }
    }

    private fun applyLiveAdjustments() {
        val bitmap = engravingAdjustmentsBitmap ?: originalBitmap ?: return

        imageLoadingProgress.visibility = View.VISIBLE

        scope.launch {
            val adjusted = withContext(Dispatchers.Default) {
                adjustBitmap(
                    bitmap,
                    brightnessSlider.value.toInt(),
                    sharpnessSlider.value.toInt()
                )
            }
            imageView.setImageBitmap(adjusted)
            engravingAdjustmentsBitmap = adjusted
            imageLoadingProgress.visibility = View.GONE
        }
    }

    private fun showPreviewDialog() {
        if (processedBitmap == null) {
            Toast.makeText(this, "Please load an image first", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = layoutInflater.inflate(R.layout.dialog_preview, null)
        val previewMaterialSpinner = dialogView.findViewById<Spinner>(R.id.previewMaterialSpinner)
        val previewImage = dialogView.findViewById<ImageView>(R.id.previewImage)

        val adapter = ArrayAdapter(
            this,
            R.layout.material_spinner_dropdown_item,
            MaterialType.entries.toTypedArray()
        ).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        previewMaterialSpinner.adapter = adapter

        val initialMaterial = MaterialType.entries[0]
        val withOverlay = applyMaterialOverlay(
            processedBitmap!!,
            context = this,
            initialMaterial
        )
        previewImage.setImageBitmap(withOverlay)

        previewMaterialSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    val selectedMaterial = MaterialType.entries[position]
                    val updated = applyMaterialOverlay(
                        processedBitmap!!,
                        context = this@MainActivity,
                        selectedMaterial
                    )
                    previewImage.setImageBitmap(updated)
                }

                override fun onNothingSelected(parent: AdapterView<*>) {}
            }

        AlertDialog.Builder(this)
            .setTitle("Preview with Material")
            .setView(dialogView)
            .setPositiveButton("OK", null)
            .create()
            .show()
    }

    private fun processImage() {
        scrollView.post {
            scrollView.fullScroll(ScrollView.FOCUS_UP)
        }
        processingJob?.cancel()
        imageLoadingProgress.visibility = View.VISIBLE
        convertButton.isEnabled = false
        processingJob = scope.launch(Dispatchers.IO) {
            engravingAdjustmentsBitmap?.let { bitmap ->
                val result = imagRStyleDither(bitmap)
                withContext(Dispatchers.Main) {
                    processedBitmap = result
                    imageView.setImageBitmap(result)
                    imageLoadingProgress.visibility = View.GONE
                    convertButton.isEnabled = true
                }
            } ?: withContext(Dispatchers.Main) {
                imageLoadingProgress.visibility = View.GONE
                convertButton.isEnabled = true
            }
        }
    }

    private fun pickImageFromGallery() {
        launchGalleryPicker(this@MainActivity)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode != RESULT_OK || data == null) return

        when (requestCode) {
            IMAGE_PICK_CODE -> {
                data.data?.let {
                    currentImageUri = it
                    prepareAndLaunchCrop(this, it)
                }
            }

            UCrop.REQUEST_CROP -> {
                val outputUri = UCrop.getOutput(data)
                if (outputUri == null) {
                    Toast.makeText(this, "Image crop failed. Try again.", Toast.LENGTH_SHORT).show()
                    return
                }

                try {
                    val source = ImageDecoder.createSource(contentResolver, outputUri)
                    val bitmap = ImageDecoder.decodeBitmap(source)
                    val softwareSafe = bitmap.toSoftwareBitmap()
                    val circularBitmap = softwareSafe.toCircularBitmapWithWhiteBg()

                    sharpnessSlider.isEnabled = true
                    thresholdSlider.isEnabled = true
                    brightnessSlider.isEnabled = true

                    expand(cropAndRotate)
                    expand(engravingAdjustments)
                    expand(materialPreview)

                    lifecycleScope.launch {
                        val upscaledImage = upscaleAndEnhanceAsync(circularBitmap)
                        processedBitmap = upscaledImage
                        engravingAdjustmentsBitmap = upscaledImage
                    }
                    originalBitmap = circularBitmap
                    imageView.setImageBitmap(circularBitmap)
                    emptyImage.visibility = View.GONE
                } catch (e: Exception) {
                    e.printStackTrace()
                    Toast.makeText(this, "Error loading cropped image", Toast.LENGTH_SHORT).show()
                }
            }

            UCrop.RESULT_ERROR -> {
                val cropError = UCrop.getError(data)
                cropError?.printStackTrace()
                Toast.makeText(
                    this,
                    "Crop error: ${cropError?.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)

        toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_more) {
                showOverflow(anchor = findActionView(anchorId = R.id.action_more) ?: toolbar)
                true
            } else false
        }
        return true
    }

    private fun showOverflow(anchor: View) {
        val themed = ContextThemeWrapper(this, R.style.MyPopupMenu)
        val popup = PopupMenu(themed, anchor, Gravity.END, 0, R.style.MyPopupMenu)
        popup.menuInflater.inflate(R.menu.menu_overflow, popup.menu)

        forceShowIcons(popup)

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_settings -> {
                    val intent = Intent(this, SettingsActivity::class.java)
                    startActivity(intent)
                    true
                }

                R.id.action_font_generator -> {
                    val intent = Intent(this, FontsActivity::class.java)
                    startActivity(intent)
                    true
                }

                R.id.action_svg -> {
                    val intent = Intent(this, SvgActivity::class.java)
                    startActivity(intent)
                    true
                }

                R.id.action_save_image -> {
                    val imageToSave = processedBitmap ?: originalBitmap

                    imageToSave?.let {
                        imageToSave.let {
                            val filename = "engraved_image_${System.currentTimeMillis()}"
                            val uri = Utils.saveBitmapToDownloads(this, it, filename)
                            val msg =
                                if (uri != null) "Saved to Photos: $uri" else "Failed to save image"
                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                        }
                    } ?: run {
                        Toast.makeText(this, "No image to save", Toast.LENGTH_SHORT).show()
                    }

                    true
                }

                else -> false
            }
        }
        popup.show()
    }

    private fun findActionView(anchorId: Int): View? {
        return toolbar.findViewById(anchorId)
    }

    private fun forceShowIcons(popup: PopupMenu) {
        try {
            val fields = PopupMenu::class.java.getDeclaredField("mPopup")
            fields.isAccessible = true
            val helper = fields.get(popup)
            val cls = helper.javaClass
            val setForceShowIcon =
                cls.getDeclaredMethod("setForceShowIcon", Boolean::class.javaPrimitiveType)
            setForceShowIcon.isAccessible = true
            setForceShowIcon.invoke(helper, true)
        } catch (_: Exception) {
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> true
            R.id.action_save_image -> true
            R.id.action_font_generator -> true
            R.id.action_svg -> true
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun resetAll() {
        if (originalBitmap == null) {
            Toast.makeText(this, "No image to reset", Toast.LENGTH_SHORT).show()
            return
        }

        brightnessSlider.value = 100f
        sharpnessSlider.value = 0f
        thresholdSlider.value = 128f

        processedBitmap = originalBitmap
        engravingAdjustmentsBitmap = originalBitmap

        imageView.setImageBitmap(originalBitmap)
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    override fun onResume() {
        super.onResume()
        val instantDithering = runCatching {
            SettingsPrefs.getInstantDithering(this)
        }.getOrDefault(true)
        instantDitheringVal = instantDithering
        convertButton.visibility =
            if (instantDithering || originalBitmap === null) View.GONE else View.VISIBLE
    }

    fun toggleExpand(view: View, isExpanded: Boolean, animated: Boolean = true) {
        val rootLayout = findViewById<LinearLayout>(R.id.rootLayout)
        if (animated) TransitionManager.beginDelayedTransition(
            rootLayout,
            createFadeExpandTransition()
        )

        if (isExpanded) {
            collapse(view)
        } else {
            expand(view)
        }
    }

    fun expand(view: View) {
        view.visibility = View.VISIBLE
    }

    fun collapse(view: View) {
        view.visibility = View.GONE

    }


    fun createFadeExpandTransition(): Transition {
        val transitionSet = TransitionSet()

        val fade = Fade()
        fade.duration = 300

        val changeBounds = ChangeBounds()
        changeBounds.duration = 300

        transitionSet.ordering = TransitionSet.ORDERING_TOGETHER
        transitionSet.addTransition(fade)
        transitionSet.addTransition(changeBounds)

        return transitionSet
    }

}
