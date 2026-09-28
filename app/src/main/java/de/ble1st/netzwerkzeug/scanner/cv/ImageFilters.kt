package de.ble1st.netzwerkzeug.scanner.cv

import androidx.core.graphics.createBitmap
import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/** Applies a [FilterMode] to a (typically already perspective-corrected) page bitmap. */
object ImageFilters {

    private const val ADAPTIVE_BLOCK_SIZE = 25
    private const val ADAPTIVE_C = 15.0

    fun apply(bitmap: Bitmap, mode: FilterMode): Bitmap {
        if (mode == FilterMode.PHOTO) return bitmap
        OpenCvInit.ensureInitialized()

        val source = Mat()
        Utils.bitmapToMat(bitmap, source)

        val gray = Mat()
        Imgproc.cvtColor(source, gray, Imgproc.COLOR_RGBA2GRAY)

        val output = when (mode) {
            FilterMode.GRAYSCALE -> gray
            FilterMode.DOCUMENT_BW -> documentBlackAndWhite(gray)
            FilterMode.WHITEBOARD -> whiteboard(gray)
            FilterMode.PHOTO -> gray // unreachable, handled by the early return above
        }

        val result = createBitmap(output.cols(), output.rows())
        Utils.matToBitmap(output, result)

        source.release()
        if (output !== gray) {
            gray.release()
            output.release()
        } else {
            gray.release()
        }

        return result
    }

    private fun documentBlackAndWhite(gray: Mat): Mat {
        val output = Mat()
        Imgproc.adaptiveThreshold(
            gray,
            output,
            255.0,
            Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
            Imgproc.THRESH_BINARY,
            ADAPTIVE_BLOCK_SIZE,
            ADAPTIVE_C,
        )
        return output
    }

    /**
     * Normalizes uneven lighting/glare before a binary threshold — tuned against a handful of
     * test photos, not a universally "correct" whiteboard recipe; revisit with real whiteboard
     * photos if results look off (see connectias-fisi-network-tools's spirit of flagging
     * empirically-tuned, not spec-derived, logic).
     */
    private fun whiteboard(gray: Mat): Mat {
        val background = Mat()
        Imgproc.GaussianBlur(gray, background, Size(55.0, 55.0), 0.0)
        val output = Mat()
        Core.absdiff(gray, background, output)
        Core.bitwise_not(output, output)
        Imgproc.threshold(output, output, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)
        background.release()
        return output
    }
}
