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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NtpCheckScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NtpCheckViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_ntp_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = { ReportPdfAction("NTP ${uiState.server}", enabled = uiState.result != null || uiState.failed) { ntpReportLines(uiState) } },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            Row {
                OutlinedTextField(
                    value = uiState.server,
                    onValueChange = viewModel::setServer,
                    label = { Text(stringResource(R.string.fisi_ntp_server_label)) },
                    singleLine = true,
                    enabled = !uiState.isRunning,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                if (uiState.isRunning) {
                    Button(onClick = viewModel::cancel) { Text(stringResource(R.string.fisi_action_cancel)) }
                } else {
                    Button(onClick = viewModel::start, enabled = uiState.server.isNotBlank()) {
                        Text(stringResource(R.string.fisi_action_start))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (uiState.isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
            if (uiState.failed) {
                Text(stringResource(R.string.fisi_ntp_failed), color = MaterialTheme.colorScheme.error)
            }
            uiState.result?.let { result ->
                val format = remember { SimpleDateFormat("dd.MM.yyyy HH:mm:ss.SSS", Locale.GERMANY) }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("${stringResource(R.string.fisi_ntp_offset)}: ${result.offsetMillis} ms")
                        Text("${stringResource(R.string.fisi_ntp_round_trip)}: ${result.roundTripMillis} ms")
                        Text("${stringResource(R.string.fisi_ntp_server_time)}: ${format.format(Date(result.serverTimeMillis))}")
                    }
                }
            }
        }
    }
}
