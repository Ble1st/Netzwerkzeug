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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.tools.net.TracerouteHop

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TracerouteScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TracerouteViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_traceroute_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = { ReportPdfAction("Traceroute ${uiState.host}", enabled = uiState.hops.isNotEmpty() && !uiState.isRunning) { tracerouteReportLines(uiState) } },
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
                    Button(onClick = viewModel::cancel) { Text(stringResource(R.string.fisi_action_cancel)) }
                } else {
                    Button(onClick = viewModel::start, enabled = uiState.host.isNotBlank()) {
                        Text(stringResource(R.string.fisi_action_start))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (uiState.isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(uiState.hops, key = { it.ttl }) { hop ->
                    HopRow(hop)
                }
            }
        }
    }
}

@Composable
private fun HopRow(hop: TracerouteHop) {
    val text = when {
        hop.address == null -> "${hop.ttl}. *"
        hop.reachedDestination -> "${hop.ttl}. ${hop.address} (${hop.timeMs} ms)"
        else -> "${hop.ttl}. ${hop.address}"
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    )
}
