package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.tools.net.WifiNetwork

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiInfoScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WifiInfoViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissionState() }

    // Covers returning from Android's Settings app too, not just the dialog result.
    LaunchedEffect(Unit) { viewModel.refreshPermissionState() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_wifi_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ReportPdfAction("WLAN", enabled = uiState.connectionInfo != null || uiState.networks.isNotEmpty()) { wifiReportLines(uiState) }
                    if (uiState.hasPermission) {
                        IconButton(onClick = viewModel::refreshScan) {
                            Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.fisi_wifi_refresh_action))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (!uiState.hasPermission) {
            Column(
                modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.fisi_wifi_permission_rationale))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }) {
                    Text(stringResource(R.string.fisi_wifi_permission_action))
                }
            }
            return@Scaffold
        }

        val bandsWithData = remember(uiState.networks) {
            SPECTRUM_BANDS.mapNotNull { band ->
                val inBand = uiState.networks.filter { bandFor(it.frequencyMhz) == band }
                if (inBand.isNotEmpty()) band to inBand else null
            }
        }

        // Assigned from a BSSID-sorted order, independent of the user-chosen sort mode below —
        // a network's color must not change just because the list got re-sorted by signal vs.
        // frequency (color follows the entity, never its current rank).
        val isDark = isSystemInDarkTheme()
        val networkColors = remember(uiState.networks.map { it.bssid }, isDark) {
            uiState.networks.map { it.bssid }.sorted()
                .mapIndexed { index, bssid -> bssid to networkColor(index, isDark) }
                .toMap()
        }

        LazyColumn(
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ConnectionInfoCard(uiState) }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.fisi_wifi_sort_label), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = uiState.sortMode == WifiSortMode.SIGNAL,
                        onClick = { viewModel.setSortMode(WifiSortMode.SIGNAL) },
                        label = { Text(stringResource(R.string.fisi_wifi_sort_signal)) },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = uiState.sortMode == WifiSortMode.FREQUENCY,
                        onClick = { viewModel.setSortMode(WifiSortMode.FREQUENCY) },
                        label = { Text(stringResource(R.string.fisi_wifi_sort_frequency)) },
                    )
                }
            }

            if (bandsWithData.isEmpty()) {
                item { Text(stringResource(R.string.fisi_wifi_no_networks)) }
            }

            items(bandsWithData, key = { it.first.label }) { (band, networksInBand) ->
                Column {
                    Text(band.label, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    WifiSpectrumChart(band = band, networks = networksInBand, networkColors = networkColors)
                }
            }

            item {
                Text(stringResource(R.string.fisi_wifi_networks_title), style = MaterialTheme.typography.titleSmall)
            }
            items(uiState.networks, key = { it.bssid }) { network ->
                NetworkRow(network, color = networkColors[network.bssid] ?: Color.Gray)
            }
        }
    }
}

@Composable
private fun ConnectionInfoCard(uiState: WifiInfoUiState) {
    val info = uiState.connectionInfo
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.fisi_wifi_connection_title), style = MaterialTheme.typography.titleSmall)
            if (info == null) {
                Text(stringResource(R.string.fisi_wifi_not_connected))
            } else {
                Text("${stringResource(R.string.fisi_wifi_label_ssid)}: ${info.ssid ?: "–"}")
                Text("${stringResource(R.string.fisi_wifi_label_ip)}: ${info.ipAddress ?: "–"}")
                Text(
                    "${stringResource(R.string.fisi_wifi_label_signal)}: " +
                        (info.rssiDbm?.let { "$it dBm" } ?: "–"),
                )
            }
        }
    }
}

@Composable
private fun NetworkRow(network: WifiNetwork, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = if (network.isSecured) Icons.Filled.Lock else Icons.Filled.LockOpen,
            contentDescription = null,
            modifier = Modifier.padding(end = 8.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(network.ssid ?: "(versteckt)", style = MaterialTheme.typography.bodyMedium)
            Text(
                "${network.frequencyMhz} MHz · ${network.channelWidthMhz} MHz breit",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("${network.rssiDbm} dBm", style = MaterialTheme.typography.bodyMedium)
    }
}
