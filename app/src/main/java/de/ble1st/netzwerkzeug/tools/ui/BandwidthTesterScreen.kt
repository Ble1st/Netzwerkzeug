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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BandwidthTesterScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BandwidthTesterViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_bandwidth_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ReportPdfAction(
                        "Bandbreitentest",
                        enabled = uiState.latestSample != null || uiState.error != null,
                    ) { bandwidthReportLines(uiState) }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            Row {
                OutlinedTextField(
                    value = uiState.url,
                    onValueChange = viewModel::setUrl,
                    label = { Text(stringResource(R.string.fisi_bandwidth_url_label)) },
                    singleLine = true,
                    enabled = !uiState.isRunning,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                if (uiState.isRunning) {
                    Button(onClick = viewModel::cancel) { Text(stringResource(R.string.fisi_action_cancel)) }
                } else {
                    Button(onClick = viewModel::start, enabled = uiState.url.isNotBlank()) {
                        Text(stringResource(R.string.fisi_action_start))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (uiState.isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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

