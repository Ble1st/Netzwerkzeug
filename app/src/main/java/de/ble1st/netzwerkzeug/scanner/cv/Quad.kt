package de.ble1st.netzwerkzeug.scanner.cv

import android.graphics.PointF

/** Four corners of a detected/adjusted document boundary, in image pixel coordinates. */
data class Quad(
    val topLeft: PointF,
    val topRight: PointF,
    val bottomRight: PointF,
    val bottomLeft: PointF,
) {
    fun toList(): List<PointF> = listOf(topLeft, topRight, bottomRight, bottomLeft)

    companion object {
        fun fullFrame(width: Int, height: Int): Quad = Quad(
            topLeft = PointF(0f, 0f),
            topRight = PointF(width.toFloat(), 0f),
            bottomRight = PointF(width.toFloat(), height.toFloat()),
            bottomLeft = PointF(0f, height.toFloat()),
        )

        /**
         * Orders four arbitrary points (contour output has no defined winding order) into
         * TL/TR/BR/BL: sum (x+y) is smallest at top-left and largest at bottom-right; among the
         * two remaining points, the one with the larger (x-y) is top-right.
         */
        fun fromUnorderedPoints(points: List<PointF>): Quad {
            require(points.size == 4) { "Expected exactly 4 points, got ${points.size}" }
            val bySum = points.sortedBy { it.x + it.y }
            val topLeft = bySum.first()
            val bottomRight = bySum.last()
            val remaining = points.filter { it !== topLeft && it !== bottomRight }
            val topRight = remaining.maxByOrNull { it.x - it.y }!!
            val bottomLeft = remaining.minByOrNull { it.x - it.y }!!
            return Quad(topLeft, topRight, bottomRight, bottomLeft)
        }
    }
}
