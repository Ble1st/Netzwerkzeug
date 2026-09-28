package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.tools.net.DnsLookupResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DnsLookupScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DnsLookupViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_dns_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = { ReportPdfAction("DNS ${uiState.input}", enabled = uiState.result != null) { dnsReportLines(uiState) } },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            OutlinedTextField(
                value = uiState.input,
                onValueChange = viewModel::setInput,
                label = { Text(stringResource(R.string.fisi_dns_input_label)) },
                singleLine = true,
                enabled = !uiState.isRunning,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row {
                if (uiState.isRunning) {
                    Button(onClick = viewModel::cancel) { Text(stringResource(R.string.fisi_action_cancel)) }
                } else {
                    Button(onClick = viewModel::start, enabled = uiState.input.isNotBlank()) {
                        Text(stringResource(R.string.fisi_action_start))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (uiState.isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
            when (val result = uiState.result) {
                is DnsLookupResult.Forward -> {
                    Text(stringResource(R.string.fisi_dns_forward_result), style = MaterialTheme.typography.titleSmall)
                    LazyColumn { items(result.addresses) { Text(it) } }
                }
                is DnsLookupResult.Reverse -> {
                    Text(stringResource(R.string.fisi_dns_reverse_result), style = MaterialTheme.typography.titleSmall)
                    Text(result.hostname)
                }
                is DnsLookupResult.Error -> {
                    Text(result.message, color = MaterialTheme.colorScheme.error)
                }
                null -> Unit
            }
        }
    }
}
