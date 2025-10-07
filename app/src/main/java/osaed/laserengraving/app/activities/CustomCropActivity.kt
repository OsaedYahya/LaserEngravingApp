package osaed.laserengraving.app.activities

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.SeekBar
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.slider.Slider
import com.yalantis.ucrop.UCrop
import com.yalantis.ucrop.view.GestureCropImageView
import com.yalantis.ucrop.view.OverlayView
import com.yalantis.ucrop.view.TransformImageView
import com.yalantis.ucrop.view.UCropView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import osaed.laserengraving.app.R
import osaed.laserengraving.app.ui.CropRadiusMaskView
import osaed.laserengraving.app.utils.decodeBitmapFrom
import osaed.laserengraving.app.utils.maskRoundedBitmap
import osaed.laserengraving.app.utils.writeBitmapTo
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.core.graphics.toColorInt

class CustomCropActivity : AppCompatActivity() {

    private lateinit var uCropView: UCropView
    private lateinit var cropImageView: GestureCropImageView
    private lateinit var overlayView: OverlayView
    private lateinit var maskView: CropRadiusMaskView

    private lateinit var inputUri: Uri
    private lateinit var outputUri: Uri

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_custom_crop)

        uCropView = findViewById(R.id.uCropView)
        cropImageView = uCropView.cropImageView
        overlayView = uCropView.overlayView
        maskView = findViewById(R.id.cropRadiusMask)

        // Provide OverlayView to mask so it can read crop rect
        maskView.overlayViewProvider = { overlayView }

        // Keep crop square; this is crucial for a true “circle at 100%”
        cropImageView.setTargetAspectRatio(1f)

        // (Optional) Hide UCrop's dim so only our mask shows
        overlayView.setDimmedColor("#80FFFFFF".toColorInt())
        overlayView.setCircleDimmedLayer(false)

        // Load image (your existing code)

        // Radius slider (0..100)
        val radiusSlider = findViewById<Slider>(R.id.radiusSlider)
        radiusSlider.valueFrom = 0f
        radiusSlider.valueTo = 100f
        radiusSlider.stepSize = 10f
        radiusSlider.value = 0f // start as square

        radiusSlider.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            maskView.radiusPercent = value / 100f
        }
        cropImageView.setMaxScaleMultiplier(100f)
        cropImageView.setTransformImageListener(object : TransformImageView.TransformImageListener {
            override fun onLoadComplete() {
                lifecycleScope.launch(Dispatchers.Default) {
                    val paddedUri = createPaddedInput(contentResolver, inputUri, padFraction = 0.33f)
                    withContext(Dispatchers.Main) {
                        // feed padded image to UCrop → now you can zoom out into the white
                        inputUri = paddedUri
                        try {
                            cropImageView.setImageUri(inputUri, outputUri)
                            maskView.radiusPercent = 0f
                        }
                        catch (e: Exception) { setResult(RESULT_CANCELED, Intent().putExtra("error", e)); finish() }
                    }
                }
                maskView.invalidate()
            }
            override fun onLoadFailure(e: Exception) {}
            override fun onScale(currentScale: Float) { maskView.invalidate() }
            override fun onRotate(currentAngle: Float) { maskView.invalidate() }
        })
        inputUri = createInputWithPadding(contentResolver, intent.getParcelableExtra("input_uri")!!)

        outputUri = intent.getParcelableExtra("output_uri")
            ?: createCacheOutputUri("cropped_${System.currentTimeMillis()}.jpg")

        // Configure crop behavior
        cropImageView.isScaleEnabled = true
        cropImageView.setMaxResultImageSizeX(2048)         // clamp output size if you want
        cropImageView.setMaxResultImageSizeY(2048)         // clamp output size if you want
        cropImageView.setTargetAspectRatio(1f)                  // 1:1 to start
        cropImageView.isRotateEnabled = false
        overlayView.freestyleCropMode =
            OverlayView.FREESTYLE_CROP_MODE_ENABLE_WITH_PASS_THROUGH               // allow handles
        val rotateSeek = findViewById<Slider>(R.id.rotateSeek)

        rotateSeek.valueFrom = -180f
        rotateSeek.valueTo = 180f
        rotateSeek.stepSize = 1f            // 1° increments (or 0f for continuous)
        rotateSeek.setLabelFormatter { v -> "${v.roundToInt()}°" }

        var lastApplied = cropImageView.currentAngle
        rotateSeek.value = lastApplied

        rotateSeek.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val delta = value - lastApplied
            if (delta != 0f) {
                cropImageView.postRotate(delta)
                cropImageView.setImageToWrapCropBounds()
                lastApplied = value
            }
        }

        // Load the image (EXIF orientation handled internally)
        cropImageView.setTransformImageListener(object : TransformImageView.TransformImageListener {
            override fun onLoadComplete() {}

            override fun onLoadFailure(e: Exception) {
                setResult(RESULT_CANCELED, Intent().putExtra("error", e))
                finish()
            }

            override fun onScale(currentScale: Float) {}
            override fun onRotate(currentAngle: Float) {}
        })

        try {
            cropImageView.setImageUri(inputUri, outputUri) // ✅ 2-arg version
        } catch (e: Exception) {
            // synchronous URI/permission issues will land here
            setResult(RESULT_CANCELED, Intent().putExtra("error", e))
            finish()
        }
        // Your controls
        findViewById<Button>(R.id.btnRotate).setOnClickListener {
            cropImageView.postRotate(90f) // rotate by 90°
            cropImageView.setImageToWrapCropBounds()
        }

        findViewById<Button>(R.id.btnAspect).setOnClickListener {
            // toggle example: 1:1 -> 3:4 -> free
            val current = cropImageView.targetAspectRatio // or: cropImageView.targetAspectRatio
            when {
                current == 1f -> {
                    cropImageView.setTargetAspectRatio(3f / 4f)
                }

                current == 3f / 4f -> {
                    cropImageView.setTargetAspectRatio(0f)
                } // free
                else -> {
                    cropImageView.setTargetAspectRatio(1f)
                }
            }
            cropImageView.setImageToWrapCropBounds()
        }

        findViewById<Button>(R.id.btnDone).setOnClickListener {
            // Start crop & save to outputUri
            cropImageView.cropAndSaveImage(
                Bitmap.CompressFormat.JPEG,
                90,
                object : com.yalantis.ucrop.callback.BitmapCropCallback {
                    override fun onBitmapCropped(
                        resultUri: Uri,
                        offsetX: Int,
                        offsetY: Int,
                        imageWidth: Int,
                        imageHeight: Int
                    ) {
                        val rp = maskView.radiusPercent   // 0f..1f from your slider

                        if (rp <= 0f) {
                            // Square/rectangle -> nothing to do
                            setResult(RESULT_OK, Intent().putExtra(UCrop.EXTRA_OUTPUT_URI, resultUri))
                            finish()
                            return
                        }

                        // Decode the freshly cropped (already-rotated) bitmap
                        val cropped = decodeBitmapFrom(contentResolver, resultUri)

                        // Apply rounded mask (transparent corners)
                        val masked = maskRoundedBitmap(
                            src = cropped,
                            radiusPercent = rp,
                            transparentOutside = true     // set to false for white corners (and use JPEG below)
                        )

                        // Save as PNG to a new file (so the extension matches the content)
                        val outFile = File(cacheDir, "cropped_masked_${System.currentTimeMillis()}.png")
                        val outUri = FileProvider.getUriForFile(this@CustomCropActivity, "${packageName}.fileprovider", outFile)
                        writeBitmapTo(contentResolver,outUri, masked, Bitmap.CompressFormat.PNG, 100)

                        setResult(RESULT_OK, Intent().putExtra(UCrop.EXTRA_OUTPUT_URI, outUri))
                        finish()
                    }

                    // on error:
                    override fun onCropFailure(t: Throwable) {
                        setResult(UCrop.RESULT_ERROR, Intent().apply {
                            putExtra(UCrop.EXTRA_ERROR, t) // 👈 same key UCrop.getError() reads
                        })
                        finish()
                    }
                }
            )
        }
    }

    private fun createCacheOutputUri(name: String): Uri {
        // Use FileProvider so the result is a content:// Uri
        val file = File(cacheDir, name)
        return FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
    }

    suspend fun createPaddedInput(
        contentResolver: android.content.ContentResolver,
        src: Uri,
        padFraction: Float = 2.25f,      // 25% padding around the shorter side
        maxSide: Int = 4096              // keep memory sane
    ): Uri = withContext(kotlinx.coroutines.Dispatchers.Default) {
        val bmp = decodeBitmapFrom(contentResolver, src)
        val s = minOf(bmp.width, bmp.height).toFloat()
        val pad = (s * padFraction).toInt()

        val outW = bmp.width + pad * 2
        val outH = bmp.height + pad * 2

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        c.drawBitmap(bmp, pad.toFloat(), pad.toFloat(), null)

        bmp.recycle()

        val outFile = File(cacheDir, "padded_${System.currentTimeMillis()}.jpg")
        val outUri = FileProvider.getUriForFile(this@CustomCropActivity, "${packageName}.fileprovider", outFile)
        osaed.laserengraving.app.utils.writeBitmapTo(contentResolver, outUri, out, Bitmap.CompressFormat.JPEG, 95)
        out.recycle()
        outUri
    }

    fun createInputWithPadding(
        contentResolver: android.content.ContentResolver,
        src: Uri,
        padFraction: Float = 0.25f,      // 25% padding around the shorter side
        maxSide: Int = 4096              // keep memory sane
    ): Uri {
        val bmp = decodeBitmapFrom(contentResolver, src)
        val s = minOf(bmp.width, bmp.height).toFloat()
        val pad = (s * padFraction).toInt()

        val outW = bmp.width + pad * 2
        val outH = bmp.height + pad * 2

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        c.drawBitmap(bmp, pad.toFloat(), pad.toFloat(), null)

        bmp.recycle()

        val outFile = File(cacheDir, "padded_${System.currentTimeMillis()}.jpg")
        val outUri = FileProvider.getUriForFile(this@CustomCropActivity, "${packageName}.fileprovider", outFile)
        osaed.laserengraving.app.utils.writeBitmapTo(contentResolver, outUri, out, Bitmap.CompressFormat.JPEG, 95)
        out.recycle()
        return outUri
    }

}


