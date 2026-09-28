package de.ble1st.netzwerkzeug.tools.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// Shared between BandwidthTesterScreen, LanThroughputScreen and NetworkConfigScreen.

/**
 * Both texts carry a weight so neither is measured at its unconstrained intrinsic width. Without
 * this, an unweighted [value] with a long string (e.g. several joined IPv6 addresses in
 * NetworkConfigScreen) claims nearly the whole row before the weighted [label] is measured,
 * leaving it only a sliver of width — Compose then wraps the label one character per line rather
 * than refusing to render. Short values (durations, Mbit/s) never triggered this, which is why it
 * went unnoticed in this row's original two consumers.
 */
@Composable
internal fun ResultRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, modifier = Modifier.weight(0.4f), style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            modifier = Modifier.weight(0.6f),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
        )
    }
}

internal fun formatMbps(mbps: Double): String = "${(mbps * 100).roundToInt() / 100.0} Mbit/s"

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "${(bytes / 1_000_000_00) / 10.0} GB"
    bytes >= 1_000_000 -> "${(bytes / 100_000) / 10.0} MB"
    bytes >= 1_000 -> "${(bytes / 100) / 10.0} KB"
    else -> "$bytes B"
}
