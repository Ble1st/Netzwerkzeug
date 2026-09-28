package de.ble1st.netzwerkzeug.devices.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.devices.DeviceHints
import de.ble1st.netzwerkzeug.tools.ui.ReportPdfAction
import de.ble1st.netzwerkzeug.ui.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailScreen(
    onBack: () -> Unit,
    onOpenSecurityCheck: (ip: String) -> Unit,
    viewModel: DeviceDetailViewModel = appViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(s.reverseDns ?: s.hostname ?: s.ip) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back)) } },
                actions = {
                    ReportPdfAction("Gerät ${s.ip}", enabled = s.scanned) {
                        buildList {
                            add("IP: ${s.ip}")
                            (s.reverseDns ?: s.hostname)?.let { add("Name: $it") }
                            add("Einordnung: ${s.guess} (Hinweis, keine sichere Erkennung)")
                            add("")
                            add("Offene Ports:")
                            if (s.openPorts.isEmpty()) add("  keine")
                            s.openPorts.forEach { add("  %5d  %s".format(it, DeviceHints.serviceName(it))) }
                            if (s.pingOutput.isNotEmpty()) {
                                add("")
                                addAll(s.pingOutput)
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        SelectionContainer { Text(s.ip, style = MaterialTheme.typography.titleLarge) }
                        (s.reverseDns ?: s.hostname)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        Text("${stringResource(R.string.devices_guess)}: ${if (s.scanned) s.guess else "…"}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                        Text(stringResource(R.string.devices_guess_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Text(stringResource(R.string.devices_ports), style = MaterialTheme.typography.titleMedium)
                if (s.scanning) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
            }
            if (s.scanned && s.openPorts.isEmpty()) {
                item { Text(stringResource(R.string.devices_no_open_ports), style = MaterialTheme.typography.bodySmall) }
            }
            items(s.openPorts) { port ->
                Row(Modifier.fillMaxWidth()) {
                    Text("$port", fontFamily = FontFamily.Monospace, modifier = Modifier.weight(0.25f))
                    Text(DeviceHints.serviceName(port), modifier = Modifier.weight(0.75f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::scanPorts, enabled = !s.scanning) { Text(stringResource(R.string.devices_rescan)) }
                    Button(onClick = viewModel::ping, enabled = !s.pinging) { Text(stringResource(R.string.devices_ping)) }
                }
            }
            if (s.pingOutput.isNotEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        SelectionContainer {
                            Text(s.pingOutput.joinToString("\n"), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
            item {
                TextButton(onClick = { onOpenSecurityCheck(s.ip) }) { Text(stringResource(R.string.devices_open_security_check)) }
            }
        }
    }
}

/** Öffentliche IP/Provider – lädt erst auf Knopfdruck (fremde Server, siehe PublicIpLookup). */
@Composable
fun PublicIpCard(viewModel: PublicIpViewModel = appViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Public, contentDescription = null)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                when (val st = state) {
                    PublicIpState.Idle -> Text(stringResource(R.string.devices_public_ip_hint), style = MaterialTheme.typography.bodySmall)
                    PublicIpState.Loading -> CircularProgressIndicator(Modifier.padding(4.dp))
                    is PublicIpState.Failed -> Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    is PublicIpState.Loaded -> {
                        SelectionContainer { Text(st.info.ip, style = MaterialTheme.typography.titleSmall) }
                        listOfNotNull(st.info.organisation, st.info.networkName, st.info.country).joinToString(" · ").ifBlank { null }?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                        st.info.range?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            TextButton(onClick = viewModel::load, enabled = state != PublicIpState.Loading) { Text(stringResource(R.string.devices_public_ip_load)) }
        }
    }
}
