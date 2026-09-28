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
import de.ble1st.netzwerkzeug.tools.net.HttpCheckHop

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HttpCheckScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HttpCheckViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_httpcheck_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = { ReportPdfAction("HTTP-Check ${uiState.url}", enabled = uiState.result != null) { httpCheckReportLines(uiState) } },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            Row {
                OutlinedTextField(
                    value = uiState.url,
                    onValueChange = viewModel::setUrl,
                    label = { Text(stringResource(R.string.fisi_httpcheck_url_label)) },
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

            val result = uiState.result
            if (result != null) {
                Text(
                    "${stringResource(R.string.fisi_httpcheck_response_time)}: ${result.responseTimeMs} ms",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))

                if (result.hops.isNotEmpty()) {
                    Text(stringResource(R.string.fisi_httpcheck_redirect_chain), style = MaterialTheme.typography.titleSmall)
                    result.hops.forEach { hop -> HopRow(hop) }
                    Spacer(Modifier.height(8.dp))
                }

                result.tlsInfo?.let { tls ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.fisi_httpcheck_tls_title), style = MaterialTheme.typography.titleSmall)
                            Text("${stringResource(R.string.fisi_httpcheck_tls_subject)} ${tls.subject}")
                            Text("${stringResource(R.string.fisi_httpcheck_tls_issuer)}: ${tls.issuer}")
                            Text("${stringResource(R.string.fisi_httpcheck_tls_valid_from)}: ${tls.validFrom}")
                            Text("${stringResource(R.string.fisi_httpcheck_tls_valid_until)}: ${tls.validUntil}")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                result.error?.let { error ->
                    Text(
                        "${stringResource(R.string.fisi_httpcheck_error)}: $error",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun HopRow(hop: HttpCheckHop) {
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text("${hop.statusCode} · ${hop.url}", style = MaterialTheme.typography.bodyMedium)
        hop.location?.let {
            Text("→ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
