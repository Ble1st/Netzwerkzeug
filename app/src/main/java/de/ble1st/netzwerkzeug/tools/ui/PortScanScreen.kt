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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import de.ble1st.netzwerkzeug.tools.net.PortScanResult
import de.ble1st.netzwerkzeug.tools.pdf.ReportPdfExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortScanScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PortScanViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val reportExporter = remember { ReportPdfExporter() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_portscan_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            shareReportPdf(
                                context, reportExporter, "Portscan",
                                portScanReportLines(uiState.host, uiState.results),
                            )
                        },
                        enabled = uiState.results.isNotEmpty(),
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = stringResource(R.string.fisi_report_export_pdf))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            OutlinedTextField(
                value = uiState.host,
                onValueChange = viewModel::setHost,
                label = { Text(stringResource(R.string.fisi_host_label)) },
                singleLine = true,
                enabled = !uiState.isRunning,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.portsText,
                onValueChange = viewModel::setPortsText,
                label = { Text(stringResource(R.string.fisi_portscan_ports_label)) },
                singleLine = true,
                enabled = !uiState.isRunning,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row {
                IconButton(onClick = viewModel::saveCurrentAsFavorite, enabled = uiState.host.isNotBlank()) {
                    Icon(Icons.Filled.BookmarkAdd, contentDescription = stringResource(R.string.fisi_saved_targets_add))
                }
                if (uiState.isRunning) {
                    Button(onClick = viewModel::cancel) { Text(stringResource(R.string.fisi_action_cancel)) }
                } else {
                    Button(
                        onClick = viewModel::start,
                        enabled = uiState.host.isNotBlank() && uiState.portsText.isNotBlank(),
                    ) { Text(stringResource(R.string.fisi_action_start)) }
                }
            }
            SavedTargetsRow(
                targets = uiState.savedTargets,
                onSelect = viewModel::selectSavedTarget,
                onDelete = viewModel::deleteSavedTarget,
                modifier = Modifier.padding(top = 8.dp),
            )
            Spacer(Modifier.height(16.dp))
            if (uiState.isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(uiState.results, key = { it.port }) { result ->
                    PortResultRow(result)
                }
            }
        }
    }
}

@Composable
private fun PortResultRow(result: PortScanResult) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            text = "Port ${result.port}",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(
                if (result.isOpen) R.string.fisi_portscan_open else R.string.fisi_portscan_closed,
            ),
            color = if (result.isOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
