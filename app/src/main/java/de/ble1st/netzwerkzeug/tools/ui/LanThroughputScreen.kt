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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.tools.net.LanThroughputMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanThroughputScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LanThroughputViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_lanthroughput_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = { ReportPdfAction("LAN-Durchsatz", enabled = uiState.latestSample != null) { lanThroughputReportLines(uiState) } },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = uiState.role == LanThroughputRole.SERVER,
                    onClick = { viewModel.setRole(LanThroughputRole.SERVER) },
                    enabled = !uiState.isRunning,
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) { Text(stringResource(R.string.fisi_lanthroughput_role_server)) }
                SegmentedButton(
                    selected = uiState.role == LanThroughputRole.CLIENT,
                    onClick = { viewModel.setRole(LanThroughputRole.CLIENT) },
                    enabled = !uiState.isRunning,
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) { Text(stringResource(R.string.fisi_lanthroughput_role_client)) }
            }
            Spacer(Modifier.height(16.dp))

            if (uiState.role == LanThroughputRole.SERVER) {
                Text(
                    "${stringResource(R.string.fisi_lanthroughput_own_address)}: " +
                        "${uiState.ownAddress ?: "–"}:${uiState.port}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))
            } else {
                OutlinedTextField(
                    value = uiState.host,
                    onValueChange = viewModel::setHost,
                    label = { Text(stringResource(R.string.fisi_lanthroughput_host_label)) },
                    singleLine = true,
                    enabled = !uiState.isRunning,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = uiState.mode == LanThroughputMode.DOWNLOAD,
                        onClick = { viewModel.setMode(LanThroughputMode.DOWNLOAD) },
                        enabled = !uiState.isRunning,
                        label = { Text(stringResource(R.string.fisi_lanthroughput_mode_download)) },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = uiState.mode == LanThroughputMode.UPLOAD,
                        onClick = { viewModel.setMode(LanThroughputMode.UPLOAD) },
                        enabled = !uiState.isRunning,
                        label = { Text(stringResource(R.string.fisi_lanthroughput_mode_upload)) },
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = uiState.durationSeconds,
                    onValueChange = viewModel::setDuration,
                    label = { Text(stringResource(R.string.fisi_lanthroughput_duration_label)) },
                    singleLine = true,
                    enabled = !uiState.isRunning,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }

            Row {
                OutlinedTextField(
                    value = uiState.port,
                    onValueChange = viewModel::setPort,
                    label = { Text(stringResource(R.string.fisi_lanthroughput_port_label)) },
                    singleLine = true,
                    enabled = !uiState.isRunning,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                if (uiState.isRunning) {
                    Button(onClick = viewModel::stop) { Text(stringResource(R.string.fisi_action_cancel)) }
                } else {
                    val canStart = uiState.role == LanThroughputRole.SERVER || uiState.host.isNotBlank()
                    Button(onClick = viewModel::start, enabled = canStart) {
                        Text(stringResource(R.string.fisi_action_start))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            uiState.connectedClient?.let { address ->
                Text(
                    "${stringResource(R.string.fisi_lanthroughput_client_connected)}: $address",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
            }

            uiState.latestSample?.let { sample ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        ResultRow(stringResource(R.string.fisi_bandwidth_current), formatMbps(sample.instantMbps))
                        ResultRow(stringResource(R.string.fisi_bandwidth_average), formatMbps(sample.averageMbps))
                        ResultRow(stringResource(R.string.fisi_bandwidth_transferred), formatBytes(sample.bytesTransferred))
                        ResultRow(stringResource(R.string.fisi_bandwidth_duration), "${sample.elapsedMs / 1000.0} s")
                    }
                }
            }

            uiState.error?.let { error ->
                Spacer(Modifier.height(8.dp))
                Text(error, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
