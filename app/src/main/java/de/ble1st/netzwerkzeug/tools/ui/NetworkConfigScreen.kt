package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkConfigScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NetworkConfigViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_networkconfig_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ReportPdfAction("Netzwerk-Konfiguration", enabled = true) { networkConfigReportLines(uiState) }
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.fisi_action_refresh))
                    }
                },
            )
        },
    ) { innerPadding ->
        val info = uiState.info
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            if (info == null) {
                Text(stringResource(R.string.fisi_networkconfig_no_network))
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        ResultRow(stringResource(R.string.fisi_networkconfig_label_interface), info.interfaceName ?: "–")
                        ResultRow(stringResource(R.string.fisi_networkconfig_label_ip), info.ipAddresses.joinToString().ifEmpty { "–" })
                        ResultRow(stringResource(R.string.fisi_networkconfig_label_gateway), info.gateway ?: "–")
                        ResultRow(stringResource(R.string.fisi_networkconfig_label_dns), info.dnsServers.joinToString().ifEmpty { "–" })
                        ResultRow(stringResource(R.string.fisi_networkconfig_label_domains), info.searchDomains ?: "–")
                        ResultRow(
                            stringResource(R.string.fisi_networkconfig_label_private_dns),
                            if (info.privateDnsActive) {
                                "${stringResource(R.string.fisi_networkconfig_value_active)} (${info.privateDnsServerName ?: "–"})"
                            } else {
                                stringResource(R.string.fisi_networkconfig_value_inactive)
                            },
                        )
                        if (info.isWifi) {
                            ResultRow(stringResource(R.string.fisi_networkconfig_label_dhcp_server), info.dhcpServer ?: "–")
                            ResultRow(
                                stringResource(R.string.fisi_networkconfig_label_dhcp_lease),
                                formatLease(info.dhcpLeaseSeconds),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatLease(seconds: Int?): String {
    if (seconds == null || seconds <= 0) return "–"
    val minutes = seconds / 60
    return if (minutes > 0) "$seconds s (~$minutes min)" else "$seconds s"
}
