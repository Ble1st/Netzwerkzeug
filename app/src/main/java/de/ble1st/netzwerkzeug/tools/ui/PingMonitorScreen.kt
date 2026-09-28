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
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PingMonitorScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PingMonitorViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_pingmonitor_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = { ReportPdfAction("Ping-Monitoring ${uiState.host}", enabled = uiState.samples.isNotEmpty()) { pingMonitorReportLines(uiState) } },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            Row {
                OutlinedTextField(
                    value = uiState.host,
                    onValueChange = viewModel::setHost,
                    label = { Text(stringResource(R.string.fisi_host_label)) },
                    singleLine = true,
                    enabled = !uiState.isRunning,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                if (uiState.isRunning) {
                    Button(onClick = viewModel::stop) { Text(stringResource(R.string.fisi_action_cancel)) }
                } else {
                    Button(onClick = viewModel::start, enabled = uiState.host.isNotBlank()) {
                        Text(stringResource(R.string.fisi_action_start))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            if (uiState.samples.isNotEmpty()) {
                PingLatencyChart(samples = uiState.samples)
                Spacer(Modifier.height(16.dp))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        val lossPercent = if (uiState.sentCount == 0) 0 else uiState.lostCount * 100 / uiState.sentCount
                        ResultRow(stringResource(R.string.fisi_pingmonitor_sent), uiState.sentCount.toString())
                        ResultRow(stringResource(R.string.fisi_pingmonitor_lost), "${uiState.lostCount} ($lossPercent%)")
                        ResultRow(stringResource(R.string.fisi_pingmonitor_min), formatMs(uiState.minMs))
                        ResultRow(stringResource(R.string.fisi_pingmonitor_avg), formatMs(uiState.avgMs))
                        ResultRow(stringResource(R.string.fisi_pingmonitor_max), formatMs(uiState.maxMs))
                    }
                }
            }
        }
    }
}

private fun formatMs(value: Double?): String = value?.let { "${(it * 10).roundToInt() / 10.0} ms" } ?: "–"
