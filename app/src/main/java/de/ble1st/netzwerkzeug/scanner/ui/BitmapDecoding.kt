package de.ble1st.netzwerkzeug.scanner.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/** Decodes [file] downsampled to roughly [reqWidth]x[reqHeight] — standard Android two-pass
 * recipe (bounds-only decode to read dimensions, then a real decode at the computed sample size)
 * so a page-list thumbnail never holds a full-resolution [Bitmap] just to show it at 64dp. */
fun decodeSampledBitmap(file: File, reqWidth: Int, reqHeight: Int): Bitmap? {
    val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, boundsOptions)

    val options = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(boundsOptions.outWidth, boundsOptions.outHeight, reqWidth, reqHeight)
    }
    return BitmapFactory.decodeFile(file.path, options)
}

private fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
    var inSampleSize = 1
    if (height > reqHeight || width > reqWidth) {
        val halfHeight = height / 2
        val halfWidth = width / 2
        while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}
