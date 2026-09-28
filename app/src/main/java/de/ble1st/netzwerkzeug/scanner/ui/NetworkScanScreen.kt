package de.ble1st.netzwerkzeug.scanner.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.scanner.network.DiscoveredScanner
import de.ble1st.netzwerkzeug.scanner.network.ScanColorMode
import de.ble1st.netzwerkzeug.scanner.network.ScanSource

/** Discover an eSCL network scanner, pick source/color, run the job, and return once pages arrive. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkScanScreen(
    onBack: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NetworkScanViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.scanCompleted.collect { onFinished() }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scanner_network_title)) },
                navigationIcon = {
                    IconButton(onClick = { if (uiState.selected != null) viewModel.deselectScanner() else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize().padding(16.dp)) {
            val selected = uiState.selected
            if (selected == null) {
                DiscoveryList(
                    isDiscovering = uiState.isDiscovering,
                    discovered = uiState.discovered,
                    manualIpError = uiState.manualIpError,
                    onRescan = viewModel::startDiscovery,
                    onSelect = viewModel::selectScanner,
                    onAddManual = viewModel::addManualScanner,
                )
            } else {
                ScanConfiguration(
                    scanner = selected,
                    uiState = uiState,
                    onSourceSelected = viewModel::selectSource,
                    onColorModeSelected = viewModel::selectColorMode,
                    onStartScan = viewModel::startScan,
                    onCancelScan = viewModel::cancelScan,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.DiscoveryList(
    isDiscovering: Boolean,
    discovered: List<DiscoveredScanner>,
    manualIpError: String?,
    onRescan: () -> Unit,
    onSelect: (DiscoveredScanner) -> Unit,
    onAddManual: (ipAddress: String, port: Int) -> Unit,
) {
    var manualIp by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("80") }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(
            if (isDiscovering) stringResource(R.string.scanner_network_searching) else stringResource(R.string.scanner_network_empty),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (isDiscovering) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            IconButton(onClick = onRescan) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.scanner_network_search_again))
            }
        }
    }
    LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(discovered) { scanner ->
            Card(onClick = { onSelect(scanner) }, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Icon(Icons.Filled.Print, contentDescription = null)
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(scanner.name, style = MaterialTheme.typography.titleMedium)
                        Text(scanner.host.hostAddress ?: "", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = manualIp,
                    onValueChange = { manualIp = it },
                    label = { Text(stringResource(R.string.scanner_network_manual_ip_hint)) },
                    modifier = Modifier.weight(2f),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = manualPort,
                    onValueChange = { manualPort = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.scanner_network_manual_port_hint)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }
            if (manualIpError != null) {
                Text(manualIpError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = { onAddManual(manualIp, manualPort.toIntOrNull() ?: 80) },
                enabled = manualIp.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Text(stringResource(R.string.scanner_network_manual_add))
            }
        }
    }
}

@Composable
private fun ScanConfiguration(
    scanner: DiscoveredScanner,
    uiState: NetworkScanUiState,
    onSourceSelected: (ScanSource) -> Unit,
    onColorModeSelected: (ScanColorMode) -> Unit,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
) {
    Text(scanner.name, style = MaterialTheme.typography.titleLarge)
    Text(scanner.host.hostAddress ?: "", style = MaterialTheme.typography.bodyMedium)

    if (uiState.isLoadingCapabilities) {
        Row(modifier = Modifier.padding(top = 16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(
                stringResource(R.string.scanner_network_loading_capabilities),
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        return
    }

    val capabilities = uiState.capabilities
    Row(modifier = Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = uiState.source == ScanSource.FLATBED,
            enabled = capabilities?.supportsFlatbed != false,
            onClick = { onSourceSelected(ScanSource.FLATBED) },
            label = { Text(stringResource(R.string.scanner_network_source_flatbed)) },
        )
        FilterChip(
            selected = uiState.source == ScanSource.FEEDER,
            enabled = capabilities?.supportsFeeder == true,
            onClick = { onSourceSelected(ScanSource.FEEDER) },
            label = { Text(stringResource(R.string.scanner_network_source_feeder)) },
        )
    }
    Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = uiState.colorMode == ScanColorMode.COLOR,
            onClick = { onColorModeSelected(ScanColorMode.COLOR) },
            label = { Text(stringResource(R.string.scanner_network_color_color)) },
        )
        FilterChip(
            selected = uiState.colorMode == ScanColorMode.GRAYSCALE,
            onClick = { onColorModeSelected(ScanColorMode.GRAYSCALE) },
            label = { Text(stringResource(R.string.scanner_network_color_grayscale)) },
        )
        FilterChip(
            selected = uiState.colorMode == ScanColorMode.BLACK_AND_WHITE,
            onClick = { onColorModeSelected(ScanColorMode.BLACK_AND_WHITE) },
            label = { Text(stringResource(R.string.scanner_network_color_bw)) },
        )
    }

    if (uiState.errorMessage != null) {
        Text(
            uiState.errorMessage,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 16.dp),
        )
    }

    if (uiState.isScanning) {
        Column(modifier = Modifier.padding(top = 24.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(
                    if (uiState.isCancelling) {
                        stringResource(R.string.scanner_network_cancelling)
                    } else {
                        pluralStringResource(R.plurals.scanner_network_scanning_progress, uiState.pagesScanned, uiState.pagesScanned)
                    },
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            if (uiState.source == ScanSource.FEEDER) {
                Text(
                    stringResource(R.string.scanner_network_feeder_cancel_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            OutlinedButton(
                onClick = onCancelScan,
                enabled = !uiState.isCancelling,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                Text(stringResource(R.string.scanner_action_cancel))
            }
        }
    } else {
        Button(onClick = onStartScan, modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
            Text(stringResource(R.string.scanner_network_start_scan))
        }
    }
}
