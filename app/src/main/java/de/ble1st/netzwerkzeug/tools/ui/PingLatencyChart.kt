package de.ble1st.netzwerkzeug.tools.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.tools.net.PingSample
import kotlin.math.ceil

// Same fixed, theme-independent chart chrome as WifiSpectrumChart.kt, for a consistent look
// across the module's charts and guaranteed contrast regardless of the device's dynamic
// Material-You accent.
private object PingChartColors {
    val surfaceLight = Color(0xFFFCFCFB)
    val surfaceDark = Color(0xFF1A1A19)
    val gridlineLight = Color(0xFFE1E0D9)
    val gridlineDark = Color(0xFF2C2C2A)
    val baselineLight = Color(0xFFC3C2B7)
    val baselineDark = Color(0xFF383835)
    val lossLight = Color(0xFFE34948)
    val lossDark = Color(0xFFE66767)
}

private const val LATENCY_STEP_MS = 50.0

/** Latency-over-time line for a ping monitoring run. A loss (`latencyMs == null`) breaks the
 * line into a new segment rather than interpolating across it, with a small marker dot on the
 * baseline so the gap reads as "no reply", not just "no data yet". Single series, so per the
 * dataviz rules no legend is needed — the card title above this chart already names it. */
@Composable
fun PingLatencyChart(samples: List<PingSample>, modifier: Modifier = Modifier) {
    val isDark = isSystemInDarkTheme()
    val surfaceColor = if (isDark) PingChartColors.surfaceDark else PingChartColors.surfaceLight
    val gridlineColor = if (isDark) PingChartColors.gridlineDark else PingChartColors.gridlineLight
    val baselineColor = if (isDark) PingChartColors.baselineDark else PingChartColors.baselineLight
    val lossColor = if (isDark) PingChartColors.lossDark else PingChartColors.lossLight
    val lineColor = networkColor(0, isDark)

    val maxLatency = remember(samples) {
        val observedMax = samples.mapNotNull { it.latencyMs }.maxOrNull() ?: LATENCY_STEP_MS
        (ceil(observedMax / LATENCY_STEP_MS) * LATENCY_STEP_MS).coerceAtLeast(LATENCY_STEP_MS)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
    ) {
        Box(modifier = Modifier.padding(12.dp)) {
            Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                val width = size.width
                val height = size.height
                if (samples.isEmpty()) return@Canvas

                fun xOf(index: Int): Float =
                    if (samples.size <= 1) 0f else index.toFloat() / (samples.size - 1) * width

                fun yOf(latencyMs: Double): Float =
                    height - (latencyMs / maxLatency).toFloat().coerceIn(0f, 1f) * height

                listOf(0.25f, 0.5f, 0.75f).forEach { fraction ->
                    val y = height - fraction * height
                    drawLine(gridlineColor, Offset(0f, y), Offset(width, y), strokeWidth = 1.dp.toPx())
                }
                drawLine(baselineColor, Offset(0f, height), Offset(width, height), strokeWidth = 1.dp.toPx())

                var runStart = -1

                fun flushRun(endExclusive: Int) {
                    if (runStart < 0) return
                    val strokePath = Path()
                    val fillPath = Path()
                    for (i in runStart until endExclusive) {
                        val x = xOf(i)
                        val y = yOf(samples[i].latencyMs!!)
                        if (i == runStart) {
                            strokePath.moveTo(x, y)
                            fillPath.moveTo(x, height)
                            fillPath.lineTo(x, y)
                        } else {
                            strokePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(xOf(endExclusive - 1), height)
                    fillPath.close()
                    drawPath(fillPath, color = lineColor.copy(alpha = 0.14f))
                    drawPath(strokePath, color = lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                    runStart = -1
                }

                samples.forEachIndexed { index, sample ->
                    if (sample.latencyMs != null) {
                        if (runStart < 0) runStart = index
                    } else {
                        flushRun(index)
                        drawCircle(color = lossColor, radius = 3.dp.toPx(), center = Offset(xOf(index), height))
                    }
                }
                flushRun(samples.size)
            }
        }
    }
}
