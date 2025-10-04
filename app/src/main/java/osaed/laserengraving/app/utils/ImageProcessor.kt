package osaed.laserengraving.app.utils

import android.graphics.Bitmap
import osaed.laserengraving.app.processor.ImageProcessor.adjustBrightness
import osaed.laserengraving.app.processor.ImageProcessor.sharpenImageBlended

object  ImageProcessor {
    fun adjustBitmap(bitmap: Bitmap, brightness: Int, sharpness: Int): Bitmap {
        val brightness = (brightness - 100)
        val sharpness = sharpness

        var result = adjustBrightness(bitmap, brightness)
        if (sharpness > 0) {
            result = sharpenImageBlended(result, sharpness, 0.6f)
        }

        return result
    }
}