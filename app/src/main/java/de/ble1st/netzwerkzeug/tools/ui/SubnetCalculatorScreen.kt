package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubnetCalculatorScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SubnetCalculatorViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_subnet_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = { ReportPdfAction("Subnetz ${uiState.ip}", enabled = uiState.result != null || uiState.ipv6Result != null) { subnetReportLines(uiState) } },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            Row {
                FilterChip(
                    selected = !uiState.isIpv6,
                    onClick = { viewModel.setIpv6Mode(false) },
                    label = { Text("IPv4") },
                )
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = uiState.isIpv6,
                    onClick = { viewModel.setIpv6Mode(true) },
                    label = { Text("IPv6") },
                )
            }
            Spacer(Modifier.height(16.dp))
            Row {
                OutlinedTextField(
                    value = uiState.ip,
                    onValueChange = viewModel::setIp,
                    label = { Text(stringResource(R.string.fisi_subnet_ip_label)) },
                    singleLine = true,
                    modifier = Modifier.weight(2f),
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = if (uiState.isIpv6) uiState.ipv6Prefix else uiState.prefixText,
                    onValueChange = if (uiState.isIpv6) viewModel::setIpv6PrefixText else viewModel::setPrefixText,
                    label = { Text(stringResource(R.string.fisi_subnet_prefix_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(16.dp))

            if (uiState.isInvalid) {
                Text(stringResource(R.string.fisi_subnet_invalid), color = MaterialTheme.colorScheme.error)
            } else if (uiState.isIpv6) {
                uiState.ipv6Result?.let { result ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            ResultRow(stringResource(R.string.fisi_subnet_network), result.networkAddress)
                            ResultRow(
                                stringResource(R.string.fisi_subnet_range),
                                "${result.firstAddress} – ${result.lastAddress}",
                            )
                            ResultRow(stringResource(R.string.fisi_subnet_host_count), result.totalAddresses.toString())
                        }
                    }
                }
            } else {
                uiState.result?.let { result ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            ResultRow(stringResource(R.string.fisi_subnet_network), result.networkAddress)
                            ResultRow(stringResource(R.string.fisi_subnet_broadcast), result.broadcastAddress)
                            ResultRow(stringResource(R.string.fisi_subnet_mask), result.subnetMask)
                            ResultRow(stringResource(R.string.fisi_subnet_wildcard), result.wildcardMask)
                            ResultRow(
                                stringResource(R.string.fisi_subnet_range),
                                if (result.firstUsableHost != null && result.lastUsableHost != null) {
                                    "${result.firstUsableHost} – ${result.lastUsableHost}"
                                } else {
                                    "–"
                                },
                            )
                            ResultRow(stringResource(R.string.fisi_subnet_host_count), result.usableHostCount.toString())
                        }
                    }
                }
            }
        }
    }
}
