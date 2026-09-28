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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.ble1st.netzwerkzeug.tools.net.ScannedHost
import kotlin.math.cos
import kotlin.math.sin

// Same fixed-chrome reasoning as WifiSpectrumChart.kt: contrast against the chart surface must
// hold on every device, independent of the app's dynamic Material-You theme.
private object TopologyColors {
    val surfaceLight = Color(0xFFFCFCFB)
    val surfaceDark = Color(0xFF1A1A19)
    val mutedInk = Color(0xFF898781)
    val edgeLight = Color(0xFFC3C2B7)
    val edgeDark = Color(0xFF383835)
}

/**
 * A simple star/radial diagram of the local subnet: the own device sits in the center, every host
 * that answered [de.ble1st.netzwerkzeug.tools.net.NetworkScanner.scan] is placed on a circle around
 * it, connected by a line. This is deliberately not a real Layer-2 topology — without root there
 * is no ARP/MAC access on Android (see `NetworkScanner.kt`'s own doc comment), so there is no way
 * to know which host is a switch, which is behind which port, or actual physical wiring. What this
 * *can* show honestly is "who answered on this subnet, and how", which is still useful at a glance.
 *
 * Host color follows the same rule as [WifiSpectrumChart]'s "color follows the entity, never its
 * rank": the index used for [networkColor] is the host's position in [hosts], which the caller
 * already keeps IP-sorted (see `NetworkScannerViewModel.start()`) — so switching between list and
 * diagram view never reshuffles which host has which color.
 */
@Composable
fun NetworkTopologyChart(
    ownIp: String,
    hosts: List<ScannedHost>,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val surfaceColor = if (isDark) TopologyColors.surfaceDark else TopologyColors.surfaceLight
    val edgeColor = if (isDark) TopologyColors.edgeDark else TopologyColors.edgeLight
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = remember(isDark) { TextStyle(color = TopologyColors.mutedInk, fontSize = 11.sp) }
    val centerLabelStyle = remember(isDark) {
        TextStyle(color = if (isDark) Color.White else Color.Black, fontSize = 12.sp)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
    ) {
        Box(modifier = Modifier.padding(12.dp)) {
            Canvas(modifier = Modifier.fillMaxWidth().height(280.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val ringRadius = (minOf(size.width, size.height) / 2f) * 0.62f
                val centerNodeRadius = 10.dp.toPx()
                val hostNodeRadius = 7.dp.toPx()

                if (hosts.isNotEmpty()) {
                    val angleStep = (2 * Math.PI / hosts.size).toFloat()
                    hosts.forEachIndexed { index, host ->
                        val angle = -(Math.PI / 2).toFloat() + index * angleStep
                        val position = Offset(
                            center.x + ringRadius * cos(angle),
                            center.y + ringRadius * sin(angle),
                        )
                        drawLine(
                            color = edgeColor,
                            start = center,
                            end = position,
                            strokeWidth = 1.5.dp.toPx(),
                        )
                        val color = networkColor(index, isDark)
                        drawCircle(color = color, radius = hostNodeRadius, center = position)

                        val label = host.hostname ?: host.ipAddress
                        val measured = textMeasurer.measure(label, style = labelStyle)
                        val labelX = (position.x - measured.size.width / 2f)
                            .coerceIn(0f, size.width - measured.size.width)
                        val labelY = if (position.y < center.y) {
                            position.y - hostNodeRadius - measured.size.height - 2.dp.toPx()
                        } else {
                            position.y + hostNodeRadius + 2.dp.toPx()
                        }
                        drawText(textLayoutResult = measured, topLeft = Offset(labelX, labelY))
                    }
                }

                drawCircle(color = edgeColor, radius = centerNodeRadius + 2.dp.toPx(), center = center)
                drawCircle(
                    color = if (isDark) TopologyColors.surfaceDark else TopologyColors.surfaceLight,
                    radius = centerNodeRadius,
                    center = center,
                )
                val ownLabel = textMeasurer.measure(ownIp, style = centerLabelStyle)
                drawText(
                    textLayoutResult = ownLabel,
                    topLeft = Offset(
                        (center.x - ownLabel.size.width / 2f).coerceIn(0f, size.width - ownLabel.size.width),
                        center.y + centerNodeRadius + 4.dp.toPx(),
                    ),
                )
            }
        }
    }
}
