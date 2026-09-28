package de.ble1st.netzwerkzeug.tools.ui

import androidx.compose.ui.graphics.Color

// The validated 8-slot categorical order (see the dataviz reference palette) — fixed order,
// never reshuffled per screen.
private val CATEGORICAL_LIGHT = listOf(
    Color(0xFF2A78D6), // blue
    Color(0xFFEB6834), // orange
    Color(0xFF1BAF7A), // aqua
    Color(0xFFEDA100), // yellow
    Color(0xFFE87BA4), // magenta
    Color(0xFF008300), // green
    Color(0xFF4A3AA7), // violet
    Color(0xFFE34948), // red
)

private val CATEGORICAL_DARK = listOf(
    Color(0xFF3987E5),
    Color(0xFFD95926),
    Color(0xFF199E70),
    Color(0xFFC98500),
    Color(0xFFD55181),
    Color(0xFF008300),
    Color(0xFF9085E9),
    Color(0xFFE66767),
)

/**
 * Fixed-order categorical color per network, cycling past the 8th. A spectrum scan can list
 * dozens of nearby networks, so some hue reuse past slot 8 is an accepted tradeoff — frequency
 * position (the chart's x-axis) and the SSID/BSSID text stay the real identity source; color is
 * a visual aid on top, not the sole channel.
 */
fun networkColor(index: Int, isDark: Boolean): Color =
    (if (isDark) CATEGORICAL_DARK else CATEGORICAL_LIGHT)[index % CATEGORICAL_LIGHT.size]
