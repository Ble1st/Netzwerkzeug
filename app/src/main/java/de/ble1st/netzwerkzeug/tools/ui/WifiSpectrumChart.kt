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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.ble1st.netzwerkzeug.tools.net.WifiNetwork
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

data class SpectrumBand(val label: String, val startMhz: Int, val endMhz: Int)

val SPECTRUM_BANDS = listOf(
    SpectrumBand("2,4 GHz", 2390, 2495),
    SpectrumBand("5 GHz", 5150, 5900),
    SpectrumBand("6 GHz", 5925, 7125),
)

/** Which of [SPECTRUM_BANDS] a network's frequency falls into, or null if it fits none. */
fun bandFor(frequencyMhz: Int): SpectrumBand? = SPECTRUM_BANDS.firstOrNull { frequencyMhz in it.startMhz..it.endMhz }

// Fixed chart chrome, deliberately independent of the app's dynamic Material-You theme: contrast
// against the chart surface needs to hold on every device, which a per-wallpaper dynamic color
// can't guarantee. Per-network curve color comes from networkColor() (see NetworkColors.kt).
private object ChartColors {
    val surfaceLight = Color(0xFFFCFCFB)
    val surfaceDark = Color(0xFF1A1A19)
    val mutedInk = Color(0xFF898781)
    val gridlineLight = Color(0xFFE1E0D9)
    val gridlineDark = Color(0xFF2C2C2A)
    val baselineLight = Color(0xFFC3C2B7)
    val baselineDark = Color(0xFF383835)
}

private const val NOISE_FLOOR_DBM = -100f
private const val STRONG_SIGNAL_DBM = -30f
private val GRID_DBM_LINES = listOf(-40, -60, -80)
private const val MAX_LABELED_PEAKS = 3

/** A simplified WiFi occupancy chart: each network drawn as a bump centered on its frequency,
 * width from its channel width, height from its signal strength — overlapping bumps darken
 * naturally where the wash stacks, which is exactly "how crowded is this part of the spectrum". */
@Composable
fun WifiSpectrumChart(
    band: SpectrumBand,
    networks: List<WifiNetwork>,
    networkColors: Map<String, Color>,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val surfaceColor = if (isDark) ChartColors.surfaceDark else ChartColors.surfaceLight
    val gridlineColor = if (isDark) ChartColors.gridlineDark else ChartColors.gridlineLight
    val baselineColor = if (isDark) ChartColors.baselineDark else ChartColors.baselineLight
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = remember(isDark) { TextStyle(color = ChartColors.mutedInk, fontSize = 11.sp) }

    val peaksToLabel = remember(networks) {
        networks.sortedByDescending { it.rssiDbm }.take(MAX_LABELED_PEAKS)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
    ) {
        Box(modifier = Modifier.padding(12.dp)) {
            Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                val width = size.width
                val height = size.height

                fun xOf(freqMhz: Int): Float =
                    (freqMhz - band.startMhz).toFloat() / (band.endMhz - band.startMhz) * width

                fun yOf(dbm: Float): Float =
                    height - (dbm - NOISE_FLOOR_DBM) / (STRONG_SIGNAL_DBM - NOISE_FLOOR_DBM) * height

                // Gridlines
                GRID_DBM_LINES.forEach { dbm ->
                    val y = yOf(dbm.toFloat())
                    drawLine(
                        color = gridlineColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "$dbm",
                        topLeft = Offset(2.dp.toPx(), y - 12.dp.toPx()),
                        style = labelStyle,
                    )
                }
                // Baseline
                drawLine(
                    color = baselineColor,
                    start = Offset(0f, height),
                    end = Offset(width, height),
                    strokeWidth = 1.dp.toPx(),
                )

                networks.forEach { network ->
                    val curveColor = networkColors[network.bssid] ?: ChartColors.mutedInk
                    val sigma = (network.channelWidthMhz / 2f) / sqrt(2f * ln(2f))
                    val step = maxOf(1, (band.endMhz - band.startMhz) / 200)
                    val path = Path()
                    var started = false
                    var f = band.startMhz
                    while (f <= band.endMhz) {
                        val gaussian = exp(-((f - network.frequencyMhz).toFloat().pow(2)) / (2 * sigma.pow(2)))
                        val dbm = NOISE_FLOOR_DBM + (network.rssiDbm - NOISE_FLOOR_DBM) * gaussian
                        val x = xOf(f)
                        val y = yOf(dbm)
                        if (!started) {
                            path.moveTo(x, height)
                            path.lineTo(x, y)
                            started = true
                        } else {
                            path.lineTo(x, y)
                        }
                        f += step
                    }
                    path.lineTo(xOf(band.endMhz), height)
                    path.close()

                    drawPath(path = path, color = curveColor.copy(alpha = 0.16f))
                    drawPath(
                        path = path,
                        color = curveColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                peaksToLabel.forEach { network ->
                    val x = xOf(network.frequencyMhz)
                    val y = yOf(network.rssiDbm.toFloat())
                    val label = network.ssid ?: "(versteckt)"
                    val measured = textMeasurer.measure(label, style = labelStyle)
                    val swatchSize = 8.dp.toPx()
                    val totalWidth = swatchSize + 4.dp.toPx() + measured.size.width
                    val labelY = (y - measured.size.height - 4.dp.toPx()).coerceAtLeast(0f)
                    val labelX = (x - totalWidth / 2f).coerceIn(0f, width - totalWidth)
                    drawRect(
                        color = networkColors[network.bssid] ?: ChartColors.mutedInk,
                        topLeft = Offset(labelX, labelY + (measured.size.height - swatchSize) / 2f),
                        size = Size(swatchSize, swatchSize),
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(labelX + swatchSize + 4.dp.toPx(), labelY),
                    )
                }
            }
        }
    }
}
