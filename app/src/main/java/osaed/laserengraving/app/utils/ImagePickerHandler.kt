package osaed.laserengraving.app.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.yalantis.ucrop.UCrop
import osaed.laserengraving.app.activities.CustomCropActivity
import java.io.File

object ImagePickerHandler {

    const val IMAGE_PICK_CODE = 1001

    fun launchGalleryPicker(activity: Activity) {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
            type = "image/*"
        }
        activity.startActivityForResult(intent, IMAGE_PICK_CODE)
    }

    fun prepareAndLaunchCrop(activity: Activity, input: Uri) {
        val out = File(activity.cacheDir, "crop_${System.currentTimeMillis()}.jpg")
        val outUri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", out)

        val intent = Intent(activity, CustomCropActivity::class.java).apply {
            putExtra("input_uri", input)
            putExtra("output_uri", outUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        activity.startActivityForResult(intent, UCrop.REQUEST_CROP) // reuse your existing result code
    }
}
