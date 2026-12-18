package de.ble1st.netzwerkzeug.audit.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.audit.AuditCheck
import de.ble1st.netzwerkzeug.audit.AuditPorts
import de.ble1st.netzwerkzeug.audit.AuditReport
import de.ble1st.netzwerkzeug.audit.AuditReportFormatter
import de.ble1st.netzwerkzeug.audit.Finding
import de.ble1st.netzwerkzeug.audit.PortProfile
import de.ble1st.netzwerkzeug.audit.Severity
import de.ble1st.netzwerkzeug.tools.pdf.ReportPdfExporter
import de.ble1st.netzwerkzeug.tools.ui.shareReportPdf
import de.ble1st.netzwerkzeug.ui.appViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditScreen(onBack: () -> Unit, initialTarget: String? = null, viewModel: AuditViewModel = appViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Aus dem Geräte-Detail: Ziel vorbelegen, aber nie automatisch starten (Erlaubnis-Dialog bleibt Pflicht).
    LaunchedEffect(initialTarget) {
        if (!initialTarget.isNullOrBlank() && state.target.isBlank()) viewModel.setTarget(initialTarget)
    }
    val history by viewModel.history.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exporter = remember { ReportPdfExporter() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.audit_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back)) }
                },
                actions = {
                    val report = state.report
                    if (report != null && !state.running) {
                        IconButton(onClick = {
                            shareReportPdf(context, exporter, "Sicherheits-Check ${report.target}", AuditReportFormatter.lines(report))
                        }) { Icon(Icons.Filled.PictureAsPdf, contentDescription = stringResource(R.string.audit_export_pdf)) }
                        IconButton(onClick = viewModel::closeReport) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.audit_close_report)) }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { NoticeCard() }
            item {
                InputSection(
                    state = state,
                    onTarget = viewModel::setTarget,
                    onToggle = viewModel::toggleCheck,
                    onProfile = viewModel::setProfile,
                    onCustomPorts = viewModel::setCustomPorts,
                    onStart = viewModel::requestStart,
                    onCancel = viewModel::cancel,
                )
            }
            state.error?.let { err ->
                item { Text(err, color = MaterialTheme.colorScheme.error) }
            }
            if (state.running) {
                item {
                    Column {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                        Text(listOfNotNull(state.phase, state.progress).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            val report = state.report
            if (report != null) {
                item { ReportHeader(report) }
                items(report.findings) { FindingCard(it) }
            } else if (state.liveFindings.isNotEmpty()) {
                items(state.liveFindings) { FindingCard(it) }
            }
            if (!state.running && report == null && history.isNotEmpty()) {
                item {
                    HorizontalDivider()
                    Text(stringResource(R.string.audit_history), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                }
                items(history, key = { it.id }) { saved ->
                    val fmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY) }
                    Card(Modifier.fillMaxWidth().clickable { viewModel.showSaved(saved) }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            GradeBadge(saved.report.grade)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(saved.report.target, style = MaterialTheme.typography.titleSmall)
                                Text("${fmt.format(Date(saved.report.startedAtMillis))} · ${saved.report.score}/100", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { viewModel.deleteSaved(saved) }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.audit_delete))
                            }
                        }
                    }
                }
            }
        }
    }

    state.pendingAuthorizationFor?.let { host ->
        AuthorizationDialog(host = host, onConfirm = viewModel::confirmAndStart, onDismiss = viewModel::dismissAuthorization)
    }
}

@Composable
private fun NoticeCard() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Row(Modifier.padding(12.dp)) {
            Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Text(
                stringResource(R.string.audit_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun InputSection(
    state: AuditUiState,
    onTarget: (String) -> Unit,
    onToggle: (AuditCheck) -> Unit,
    onProfile: (PortProfile) -> Unit,
    onCustomPorts: (String) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.target,
            onValueChange = onTarget,
            label = { Text(stringResource(R.string.audit_target)) },
            placeholder = { Text("192.168.1.10 / nas.fritz.box") }, // NOSONAR
            singleLine = true,
            enabled = !state.running,
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AuditCheck.entries.forEach { check ->
                FilterChip(
                    selected = check in state.checks,
                    onClick = { onToggle(check) },
                    enabled = !state.running,
                    label = { Text(stringResource(check.labelRes)) },
                )
            }
        }
        Text(stringResource(R.string.audit_port_profile), style = MaterialTheme.typography.labelLarge)
        PortProfile.entries.forEach { profile ->
            Row(
                Modifier.fillMaxWidth().clickable(enabled = !state.running) { onProfile(profile) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = state.profile == profile, onClick = null, enabled = !state.running)
                Text(
                    stringResource(profile.labelRes, AuditPorts.SERVER_PORTS.size),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        if (state.profile == PortProfile.CUSTOM) {
            OutlinedTextField(
                value = state.customPorts,
                onValueChange = onCustomPorts,
                label = { Text(stringResource(R.string.audit_custom_ports)) },
                placeholder = { Text("22, 80, 443, 8000-8010") },
                singleLine = true,
                enabled = !state.running,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.running) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_cancel)) }
        } else {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.audit_start)) }
        }
    }
}

/**
 * Pflicht vor jedem Lauf: Häkchen plus Grundlage. Ohne beides bleibt „Prüfung starten“ deaktiviert.
 */
@Composable
private fun AuthorizationDialog(host: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var owner by remember { mutableStateOf(true) }
    var permissionFrom by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }
    val basis = if (owner) "Eigentümer/Administrator des Systems" else "Schriftliche Erlaubnis von: ${permissionFrom.trim()}"
    val valid = confirmed && (owner || permissionFrom.isNotBlank())

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Shield, contentDescription = null) },
        title = { Text(stringResource(R.string.audit_auth_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.audit_auth_body, host), style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth().clickable { owner = true }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = owner, onClick = null)
                    Text(stringResource(R.string.audit_auth_owner), modifier = Modifier.padding(start = 8.dp))
                }
                Row(Modifier.fillMaxWidth().clickable { owner = false }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = !owner, onClick = null)
                    Text(stringResource(R.string.audit_auth_written), modifier = Modifier.padding(start = 8.dp))
                }
                if (!owner) {
                    OutlinedTextField(
                        value = permissionFrom,
                        onValueChange = { permissionFrom = it },
                        label = { Text(stringResource(R.string.audit_auth_from)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(Modifier.fillMaxWidth().clickable { confirmed = !confirmed }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = confirmed, onCheckedChange = null)
                    Text(stringResource(R.string.audit_auth_confirm), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onConfirm(basis) }) { Text(stringResource(R.string.audit_start)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ReportHeader(report: AuditReport) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            GradeBadge(report.grade, big = true)
            Column(Modifier.padding(start = 16.dp)) {
                Text(report.target, style = MaterialTheme.typography.titleMedium)
                val scopeRes = if (report.isPrivateTarget) {
                    R.string.audit_report_scope_private
                } else {
                    R.string.audit_report_scope_public
                }
                val scope = stringResource(scopeRes)
                Text("${report.resolvedAddress ?: ""} · $scope", style = MaterialTheme.typography.bodySmall)
                val openPorts = report.openPorts.size
                Text(
                    pluralStringResource(
                        R.plurals.audit_report_summary,
                        openPorts,
                        report.score,
                        openPorts,
                        report.durationMs / 1000,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                val counts = Severity.entries.filter { it.penalty > 0 }
                    .map { sev -> stringResource(sev.labelRes) to report.findings.count { it.severity == sev } }
                    .filter { it.second > 0 }
                if (counts.isNotEmpty()) {
                    Text(
                        counts.joinToString { "${it.second}× ${it.first}" },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun GradeBadge(grade: String, big: Boolean = false) {
    val color = when (grade) {
        "A" -> Color(0xFF2E7D32)
        "B" -> Color(0xFF689F38)
        "C" -> Color(0xFFF9A825)
        "D" -> Color(0xFFEF6C00)
        else -> Color(0xFFC62828)
    }
    Surface(shape = CircleShape, color = color, modifier = Modifier.size(if (big) 56.dp else 36.dp)) {
        Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(grade, color = Color.White, fontWeight = FontWeight.Bold, style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun FindingCard(finding: Finding) {
    val color = when (finding.severity) {
        Severity.HIGH -> Color(0xFFC62828)
        Severity.MEDIUM -> Color(0xFFEF6C00)
        Severity.LOW -> Color(0xFFF9A825)
        Severity.INFO -> MaterialTheme.colorScheme.outline
        Severity.OK -> Color(0xFF2E7D32)
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = color, shape = MaterialTheme.shapes.small) {
                    Text(
                        stringResource(finding.severity.labelRes),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    stringResource(finding.check.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(finding.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
            Text(finding.detail, style = MaterialTheme.typography.bodySmall)
            finding.recommendation?.let {
                Text("→ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
