package osaed.laserengraving.app.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import com.yalantis.ucrop.UCrop
import osaed.laserengraving.app.processor.ImageProcessor.addWhitePaddingToMakeSquare
import java.io.File

object ImagePickerHandler {

    const val IMAGE_PICK_CODE = 1001

    interface Callback {
        fun onImagePicked(bitmap: Bitmap, uri: Uri)
        fun onImagePickFailed(message: String = "Failed to pick image")
    }

    fun launchGalleryPicker(activity: Activity) {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
            type = "image/*"
        }
        activity.startActivityForResult(intent, IMAGE_PICK_CODE)
    }

    fun prepareAndLaunchCrop(activity: Activity, sourceUri: Uri) {
        val original = MediaStore.Images.Media.getBitmap(activity.contentResolver, sourceUri)
        val softwareSafe = original.toSoftwareBitmap()
        val whiteBgBitmap = replaceTransparencyWithWhite(softwareSafe)
        val padded = addWhitePaddingToMakeSquare(whiteBgBitmap, 0)
        val paddedUri = saveBitmapToCache(padded, "padded_image.png", activity)
        launchCrop(activity, paddedUri)
    }

    private fun launchCrop(activity: Activity, sourceUri: Uri) {
        val destUri = Uri.fromFile(File(activity.cacheDir, "cropped_image.jpg"))
        UCrop.of(sourceUri, destUri)
            .withAspectRatio(1f, 1f)
            .withMaxResultSize(1200, 1200)
            .withOptions(getUCropOptions(activity))
            .start(activity)
    }

    private fun getUCropOptions(context: Context): UCrop.Options = UCrop.Options().apply {
        setCircleDimmedLayer(true)
        setShowCropGrid(false)
        setHideBottomControls(true)
        setCompressionFormat(Bitmap.CompressFormat.PNG)
        setFreeStyleCropEnabled(false)
        setToolbarColor(context.getColor(osaed.laserengraving.app.R.color.md_theme_primary_variant))
        setStatusBarColor(context.getColor(osaed.laserengraving.app.R.color.md_theme_primary_variant))
        setToolbarWidgetColor(context.getColor(osaed.laserengraving.app.R.color.white))
    }
}
