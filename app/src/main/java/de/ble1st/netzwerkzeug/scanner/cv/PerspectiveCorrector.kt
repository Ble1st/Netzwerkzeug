package de.ble1st.netzwerkzeug.scanner.cv

import androidx.core.graphics.createBitmap
import android.graphics.Bitmap
import android.graphics.PointF
import kotlin.math.hypot
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.geometry.Geometry
import org.opencv.imgproc.Imgproc

/**
 * Warps the region inside [Quad] into a flat, rectified image. Output size is derived from the
 * quad's own side lengths (like Office Lens), not forced to a fixed paper size — a document
 * photographed at an angle still has a real width/height worth preserving.
 */
object PerspectiveCorrector {

    fun correct(bitmap: Bitmap, quad: Quad): Bitmap {
        OpenCvInit.ensureInitialized()

        val source = Mat()
        Utils.bitmapToMat(bitmap, source)

        val widthTop = distance(quad.topLeft, quad.topRight)
        val widthBottom = distance(quad.bottomLeft, quad.bottomRight)
        val heightLeft = distance(quad.topLeft, quad.bottomLeft)
        val heightRight = distance(quad.topRight, quad.bottomRight)

        val outputWidth = maxOf(widthTop, widthBottom).toInt().coerceAtLeast(1)
        val outputHeight = maxOf(heightLeft, heightRight).toInt().coerceAtLeast(1)

        val src = MatOfPoint2f(
            Point(quad.topLeft.x.toDouble(), quad.topLeft.y.toDouble()),
            Point(quad.topRight.x.toDouble(), quad.topRight.y.toDouble()),
            Point(quad.bottomRight.x.toDouble(), quad.bottomRight.y.toDouble()),
            Point(quad.bottomLeft.x.toDouble(), quad.bottomLeft.y.toDouble()),
        )
        val dst = MatOfPoint2f(
            Point(0.0, 0.0),
            Point(outputWidth.toDouble(), 0.0),
            Point(outputWidth.toDouble(), outputHeight.toDouble()),
            Point(0.0, outputHeight.toDouble()),
        )

        val transform = Geometry.getPerspectiveTransform(src, dst)
        val warped = Mat()
        Imgproc.warpPerspective(source, warped, transform, Size(outputWidth.toDouble(), outputHeight.toDouble()))

        val result = createBitmap(outputWidth, outputHeight)
        Utils.matToBitmap(warped, result)

        source.release()
        warped.release()
        transform.release()
        src.release()
        dst.release()

        return result
    }

    private fun distance(a: PointF, b: PointF): Double = hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())
}
