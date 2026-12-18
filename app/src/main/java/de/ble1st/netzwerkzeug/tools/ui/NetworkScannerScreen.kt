package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.ui.Alignment
import de.ble1st.netzwerkzeug.devices.ui.PublicIpCard
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.tools.net.ScannedHost
import de.ble1st.netzwerkzeug.tools.pdf.ReportPdfExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkScannerScreen(
    onBack: () -> Unit,
    onOpenHost: (ip: String, hostname: String?, isGateway: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NetworkScannerViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val reportExporter = remember { ReportPdfExporter() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_scanner_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            shareReportPdf(context, reportExporter, "Netzwerk-Scan", networkScanReportLines(uiState.foundHosts))
                        },
                        enabled = uiState.foundHosts.isNotEmpty(),
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = stringResource(R.string.fisi_report_export_pdf))
                    }
                    IconButton(onClick = { viewModel.setViewMode(TopologyViewMode.LIST) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ViewList,
                            contentDescription = stringResource(R.string.fisi_scanner_view_list),
                            tint = if (uiState.viewMode == TopologyViewMode.LIST) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(onClick = { viewModel.setViewMode(TopologyViewMode.DIAGRAM) }) {
                        Icon(
                            Icons.Filled.Hub,
                            contentDescription = stringResource(R.string.fisi_scanner_view_diagram),
                            tint = if (uiState.viewMode == TopologyViewMode.DIAGRAM) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            val subnet = uiState.subnet
            if (subnet == null) {
                Text(stringResource(R.string.fisi_scanner_no_subnet), color = MaterialTheme.colorScheme.error)
            } else {
                Text("${stringResource(R.string.fisi_scanner_own_ip)}: ${subnet.ownIp}/${subnet.prefixLength}")
                Text(
                    "${stringResource(R.string.fisi_scanner_range)}: " +
                        "${subnet.info.firstUsableHost} – ${subnet.info.lastUsableHost}",
                )
                uiState.gateway?.let { Text("${stringResource(R.string.devices_gateway)}: $it") }
                if (uiState.ipv6Addresses.isNotEmpty()) {
                    uiState.ipv6Addresses.forEach { v6 ->
                        val scope = if (v6.linkLocal) {
                            " (${stringResource(R.string.fisi_scanner_ipv6_linklocal)})"
                        } else {
                            ""
                        }
                        Text("IPv6: ${v6.address}/${v6.prefixLength}$scope")
                    }
                    Text(
                        stringResource(R.string.fisi_scanner_ipv6_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                PublicIpCard()
                Spacer(Modifier.height(8.dp))

                if (uiState.subnetTooLarge) {
                    Text(stringResource(R.string.fisi_scanner_too_large), color = MaterialTheme.colorScheme.error)
                } else {
                    Row {
                        if (uiState.isScanning) {
                            Button(onClick = viewModel::cancel) { Text(stringResource(R.string.fisi_action_cancel)) }
                        } else {
                            Button(onClick = viewModel::start) { Text(stringResource(R.string.fisi_action_start)) }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (uiState.isScanning) {
                        Text(stringResource(R.string.fisi_scanner_scanning))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        "${stringResource(R.string.fisi_scanner_found_count)}: ${uiState.foundHosts.size}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (!uiState.isScanning && uiState.newSinceLastScan.isNotEmpty()) {
                        Text(
                            "${stringResource(R.string.fisi_scanner_new_since_last)}: ${uiState.newSinceLastScan.joinToString()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (!uiState.isScanning && uiState.vanishedSinceLastScan.isNotEmpty()) {
                        Text(
                            "${stringResource(R.string.fisi_scanner_vanished_since_last)}: ${uiState.vanishedSinceLastScan.joinToString()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    when (uiState.viewMode) {
                        TopologyViewMode.LIST -> {
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(uiState.foundHosts, key = { it.ipAddress }) { host ->
                                    HostCard(
                                        host = host,
                                        isGateway = host.ipAddress == uiState.gateway,
                                        isSelf = host.ipAddress == subnet.ownIp,
                                        onClick = { onOpenHost(host.ipAddress, host.hostname, host.ipAddress == uiState.gateway) },
                                    )
                                }
                            }
                        }
                        TopologyViewMode.DIAGRAM -> {
                            NetworkTopologyChart(
                                ownIp = subnet.ownIp,
                                hosts = uiState.foundHosts,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HostCard(host: ScannedHost, isGateway: Boolean, isSelf: Boolean, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when {
                        isGateway -> Icons.Filled.Router
                        isSelf -> Icons.Filled.Smartphone
                        else -> Icons.Filled.Devices
                    },
                    contentDescription = null,
                    tint = if (isGateway || isSelf) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                Text(host.ipAddress, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (isGateway || isSelf) {
                    Text(
                        stringResource(if (isGateway) R.string.devices_label_gateway else R.string.devices_label_self),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
                if (host.latencyMs != null) {
                    Text("${host.latencyMs} ms", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        "via ${host.reachableVia.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            host.hostname?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
