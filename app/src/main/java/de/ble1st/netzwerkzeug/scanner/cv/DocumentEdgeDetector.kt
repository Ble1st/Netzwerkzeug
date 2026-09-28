package de.ble1st.netzwerkzeug.scanner.cv

import android.graphics.Bitmap
import android.graphics.PointF
import kotlin.math.hypot
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Size
import org.opencv.geometry.Geometry
import org.opencv.imgproc.Imgproc
import de.ble1st.netzwerkzeug.log.TLog

private const val LOG_TAG = "DocumentEdgeDetector"

/**
 * Finds the document-shaped boundary in a photographed page, for the initial guess handed to
 * manual corner adjustment. Returns null whenever no clean 4-point candidate is found — callers
 * must fail open (full-frame default) rather than guess a wrong quad.
 *
 * Works on a downscaled copy and maps results back to the original bitmap's coordinates —
 * both for speed and because fine background texture at full sensor resolution produces just as
 * much "edge" as the actual document boundary, making detection worse, not better.
 *
 * **Only exact 4-point polygons are trusted, deliberately.** An earlier version also accepted a
 * `minAreaRect` fit to any large-enough non-quad contour as a fallback candidate. Verified against
 * a real cluttered test photo (offline, replaying the exact same OpenCV calls in Python against
 * the saved capture) that this fallback is actively harmful: a sprawling, non-rectangular contour
 * (e.g. a cable running across the frame) can have a `minAreaRect` spanning nearly the whole
 * image, producing a confident-looking but wrong quad that is worse than the honest "nothing
 * found" the caller's full-frame fallback represents. Better to say "no" than to lie.
 *
 * **Candidates are scored by `area × centerCloseness`, not just picked by largest area** — users
 * naturally center the document they're photographing, so this prefers a real, moderately-sized,
 * centered quad over an accidental larger one nearer the frame's edge (background clutter).
 *
 * **Known real limitation** (confirmed with actual test photos, not assumed): a busy scene —
 * other objects near/touching the document in the 2D projection — can prevent the document's
 * own boundary from ever closing into a clean quad at all, no matter the morphological-closing
 * kernel size: too small leaves it fragmented, too large bridges it into neighboring objects
 * instead of isolating it. There is no single kernel size that fixes every scene. When this
 * happens the detector correctly returns null; manual corner adjustment is the reliable path for
 * cluttered scans, not a bug to keep chasing with more parameter tuning.
 */
object DocumentEdgeDetector {

    private const val MIN_AREA_FRACTION = 0.03
    private const val WORKING_MAX_DIMENSION = 900.0

    /** How strongly centered candidates are preferred over larger-but-off-center ones. */
    private const val CENTER_WEIGHT = 2.5

    fun findDocumentQuad(bitmap: Bitmap): Quad? {
        OpenCvInit.ensureInitialized()

        val source = Mat()
        Utils.bitmapToMat(bitmap, source)

        val scale = (WORKING_MAX_DIMENSION / maxOf(source.rows(), source.cols())).coerceAtMost(1.0)
        val working = if (scale < 1.0) {
            Mat().also { Imgproc.resize(source, it, Size(source.cols() * scale, source.rows() * scale)) }
        } else {
            source
        }

        val gray = Mat()
        Imgproc.cvtColor(working, gray, Imgproc.COLOR_RGBA2GRAY)
        Imgproc.GaussianBlur(gray, gray, Size(5.0, 5.0), 0.0)

        // Otsu-derived Canny thresholds instead of fixed constants — a fixed 75/200 pair that
        // works for one lighting condition routinely finds either no edges or an oversaturated
        // mess in another. Reuses the same THRESH_OTSU call already relied on in ImageFilters.
        val otsuScratch = Mat()
        val otsuThreshold = Imgproc.threshold(gray, otsuScratch, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)
        otsuScratch.release()

        val edges = Mat()
        Imgproc.Canny(gray, edges, otsuThreshold * 0.5, otsuThreshold)
        // Closes small gaps in the document's boundary (shadows, uneven lighting) so it forms one
        // continuous contour instead of several broken pieces findContours can't use. 15px (at the
        // working resolution) verified offline against a real photo to close a genuine document
        // boundary's own gaps without yet bridging it into unrelated nearby objects the way a much
        // larger kernel (25px+) was shown to.
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(15.0, 15.0))
        Imgproc.morphologyEx(edges, edges, Imgproc.MORPH_CLOSE, kernel)

        val contours = mutableListOf<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(edges, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

        val workingWidth = working.cols().toDouble()
        val workingHeight = working.rows().toDouble()
        val workingArea = workingWidth * workingHeight
        val centerX = workingWidth / 2.0
        val centerY = workingHeight / 2.0
        val maxCenterDistance = hypot(centerX, centerY)
        val minArea = workingArea * MIN_AREA_FRACTION

        TLog.d(LOG_TAG, "DocumentEdgeDetector: working=%dx%d otsu=%.1f canny=[%.1f,%.1f] contours=%d minArea=%.0f".format(working.cols(), working.rows(), otsuThreshold, otsuThreshold * 0.5, otsuThreshold, contours.size, minArea))

        var bestScore = 0.0
        var bestQuadPoints: List<PointF>? = null

        for (contour in contours) {
            val contour2f = MatOfPoint2f(*contour.toArray())
            val perimeter = Geometry.arcLength(contour2f, true)
            val approx = MatOfPoint2f()
            Geometry.approxPolyDP(contour2f, approx, 0.02 * perimeter, true)
            val approxPoints = approx.toArray()
            val area = Geometry.contourArea(MatOfPoint(*approxPoints))

            TLog.d(LOG_TAG, "DocumentEdgeDetector: contour rawPoints=%d approxPoints=%d area=%.0f".format(contour.toArray().size, approxPoints.size, area))

            if (approxPoints.size == 4 && area >= minArea) {
                val centroidX = approxPoints.sumOf { it.x } / 4.0
                val centroidY = approxPoints.sumOf { it.y } / 4.0
                val centerDistance = hypot(centroidX - centerX, centroidY - centerY)
                val centerCloseness = 1.0 - (centerDistance / maxCenterDistance).coerceIn(0.0, 1.0)
                val score = area * (1.0 + CENTER_WEIGHT * centerCloseness)

                if (score > bestScore) {
                    bestScore = score
                    bestQuadPoints = approxPoints.map { PointF(it.x.toFloat(), it.y.toFloat()) }
                }
            }
            contour2f.release()
            approx.release()
        }

        val result = bestQuadPoints?.let { points ->
            val invScale = 1.0 / scale
            Quad.fromUnorderedPoints(points.map { PointF((it.x * invScale).toFloat(), (it.y * invScale).toFloat()) })
        }

        TLog.d(LOG_TAG, "DocumentEdgeDetector: outcome=%s".format(if (result != null) "found, bestScore=$bestScore" else "nothing found, caller falls back to full frame"))

        source.release()
        if (working !== source) working.release()
        gray.release()
        edges.release()
        hierarchy.release()
        kernel.release()
        contours.forEach { it.release() }

        return result
    }
}
