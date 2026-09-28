package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import de.ble1st.netzwerkzeug.tools.net.DmarcPolicy
import de.ble1st.netzwerkzeug.tools.net.DnsCheckType
import de.ble1st.netzwerkzeug.tools.net.DnsQueryResult
import de.ble1st.netzwerkzeug.tools.net.DnsRecordType
import de.ble1st.netzwerkzeug.tools.net.DnsStatus
import de.ble1st.netzwerkzeug.tools.net.DmarcCheckResult
import de.ble1st.netzwerkzeug.tools.net.ResolverComparisonRow
import de.ble1st.netzwerkzeug.tools.net.SpfCheckResult
import de.ble1st.netzwerkzeug.tools.net.TlsCertificateInfo
import de.ble1st.netzwerkzeug.tools.net.TlsChainResult
import de.ble1st.netzwerkzeug.tools.net.TlsProtocolSupportResult
import de.ble1st.netzwerkzeug.tools.pdf.ReportPdfExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DomainCheckScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DomainCheckViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val reportExporter = remember { ReportPdfExporter() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_domaincheck_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            shareReportPdf(context, reportExporter, "Domain-Check", domainCheckReportLines(uiState.report))
                        },
                        enabled = uiState.report != null,
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = stringResource(R.string.fisi_report_export_pdf))
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
        ) {
            item {
                Row {
                    OutlinedTextField(
                        value = uiState.domain,
                        onValueChange = viewModel::setDomain,
                        label = { Text(stringResource(R.string.fisi_domaincheck_domain_label)) },
                        singleLine = true,
                        enabled = !uiState.isRunning,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    if (uiState.isRunning) {
                        Button(onClick = viewModel::cancel) { Text(stringResource(R.string.fisi_action_cancel)) }
                    } else {
                        Button(
                            onClick = viewModel::start,
                            enabled = uiState.domain.isNotBlank() && uiState.hasAnyCheckSelected,
                        ) { Text(stringResource(R.string.fisi_action_start)) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.fisi_domaincheck_checks_header), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                CheckSelectionChips(uiState, viewModel)
                if (!uiState.hasAnyCheckSelected) {
                    Text(
                        stringResource(R.string.fisi_domaincheck_no_selection_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (uiState.includeResolverComparison) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.fisi_domaincheck_resolver_compare_type_label),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    ResolverCompareTypeChips(uiState.resolverComparisonType, viewModel::setResolverComparisonType)
                }
                Spacer(Modifier.height(16.dp))
                if (uiState.isRunning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
            }

            uiState.report?.let { report ->
                item { DnsCheckSection(stringResource(R.string.fisi_domaincheck_section_a), report.records[DnsCheckType.A]) }
                item { DnsCheckSection(stringResource(R.string.fisi_domaincheck_section_aaaa), report.records[DnsCheckType.AAAA]) }
                item { DnsCheckSection(stringResource(R.string.fisi_domaincheck_section_mx), report.records[DnsCheckType.MX]) }
                item { DnsCheckSection(stringResource(R.string.fisi_domaincheck_section_ns), report.records[DnsCheckType.NS]) }
                item { DnsCheckSection(stringResource(R.string.fisi_domaincheck_section_txt), report.records[DnsCheckType.TXT]) }
                item { DnsCheckSection(stringResource(R.string.fisi_domaincheck_section_caa), report.records[DnsCheckType.CAA]) }
                item { DnsCheckSection(stringResource(R.string.fisi_domaincheck_section_soa), report.records[DnsCheckType.SOA]) }
                report.spf?.let { item { SpfSection(it) } }
                report.dmarc?.let { item { DmarcSection(it) } }
            }

            uiState.tlsResult?.let { tlsResult ->
                item { TlsSection(tlsResult) }
            }
            uiState.tlsProtocolSupport?.let { protocols ->
                item { TlsProtocolSection(protocols) }
            }
            uiState.resolverComparison?.let { comparison ->
                item { ResolverComparisonSection(comparison) }
            }
        }
    }
}

@Composable
private fun CheckSelectionChips(uiState: DomainCheckUiState, viewModel: DomainCheckViewModel) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val recordChips = listOf(
            DnsCheckType.A to stringResource(R.string.fisi_domaincheck_section_a),
            DnsCheckType.AAAA to stringResource(R.string.fisi_domaincheck_section_aaaa),
            DnsCheckType.MX to stringResource(R.string.fisi_domaincheck_section_mx),
            DnsCheckType.NS to stringResource(R.string.fisi_domaincheck_section_ns),
            DnsCheckType.TXT to stringResource(R.string.fisi_domaincheck_section_txt),
            DnsCheckType.CAA to stringResource(R.string.fisi_domaincheck_section_caa),
            DnsCheckType.SOA to stringResource(R.string.fisi_domaincheck_section_soa),
            DnsCheckType.SPF to stringResource(R.string.fisi_domaincheck_section_spf),
            DnsCheckType.DMARC to stringResource(R.string.fisi_domaincheck_section_dmarc),
        )
        recordChips.forEach { (type, label) ->
            FilterChip(
                selected = type in uiState.selectedChecks,
                onClick = { viewModel.toggleCheck(type) },
                label = { Text(label) },
                enabled = !uiState.isRunning,
            )
        }
        FilterChip(
            selected = uiState.includeTlsChain,
            onClick = { viewModel.setIncludeTlsChain(!uiState.includeTlsChain) },
            label = { Text(stringResource(R.string.fisi_domaincheck_check_tls_chain)) },
            enabled = !uiState.isRunning,
        )
        FilterChip(
            selected = uiState.includeTlsProtocolMatrix,
            onClick = { viewModel.setIncludeTlsProtocolMatrix(!uiState.includeTlsProtocolMatrix) },
            label = { Text(stringResource(R.string.fisi_domaincheck_check_tls_protocols)) },
            enabled = !uiState.isRunning,
        )
        FilterChip(
            selected = uiState.includeResolverComparison,
            onClick = { viewModel.setIncludeResolverComparison(!uiState.includeResolverComparison) },
            label = { Text(stringResource(R.string.fisi_domaincheck_check_resolver_compare)) },
            enabled = !uiState.isRunning,
        )
    }
}

@Composable
private fun ResolverCompareTypeChips(selected: DnsRecordType, onSelect: (DnsRecordType) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DnsRecordType.entries.forEach { type ->
            FilterChip(
                selected = type == selected,
                onClick = { onSelect(type) },
                label = { Text(type.name) },
            )
        }
    }
}

@Composable
private fun DnsCheckSection(title: String, result: DnsQueryResult?) {
    if (result == null) return
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.width(8.dp))
            Text(
                "${result.durationMs}${stringResource(R.string.fisi_domaincheck_ms_suffix)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val statusMessage = statusMessageFor(result.status)
        if (statusMessage != null) {
            Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        } else if (result.records.isEmpty()) {
            Text(
                stringResource(R.string.fisi_domaincheck_no_records),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            result.records.forEach { record ->
                Text(
                    "${record.text}  (${stringResource(R.string.fisi_domaincheck_ttl_suffix)}: ${record.ttl}s)",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun statusMessageFor(status: DnsStatus): String? = when (status) {
    DnsStatus.NOERROR -> null
    DnsStatus.NXDOMAIN -> stringResource(R.string.fisi_domaincheck_status_nxdomain)
    DnsStatus.SERVFAIL -> stringResource(R.string.fisi_domaincheck_status_servfail)
    DnsStatus.REFUSED -> stringResource(R.string.fisi_domaincheck_status_refused)
    DnsStatus.NOTIMP -> stringResource(R.string.fisi_domaincheck_status_notimp)
    DnsStatus.FORMERR -> stringResource(R.string.fisi_domaincheck_status_formerr)
    DnsStatus.TIMEOUT -> stringResource(R.string.fisi_domaincheck_status_timeout)
    DnsStatus.ERROR -> stringResource(R.string.fisi_domaincheck_status_error)
}

@Composable
private fun SpfSection(spf: SpfCheckResult) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(stringResource(R.string.fisi_domaincheck_section_spf), style = MaterialTheme.typography.titleSmall)
        val statusMessage = statusMessageFor(spf.query.status)
        Text(
            statusMessage ?: spf.record ?: stringResource(R.string.fisi_domaincheck_spf_missing),
            style = MaterialTheme.typography.bodyMedium,
            color = when {
                statusMessage != null -> MaterialTheme.colorScheme.error
                spf.record == null -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@Composable
private fun DmarcSection(dmarc: DmarcCheckResult) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(stringResource(R.string.fisi_domaincheck_section_dmarc), style = MaterialTheme.typography.titleSmall)
        val statusMessage = statusMessageFor(dmarc.query.status)
        when {
            statusMessage != null -> Text(statusMessage, color = MaterialTheme.colorScheme.error)
            dmarc.policy == null -> Text(
                stringResource(R.string.fisi_domaincheck_dmarc_missing),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                dmarc.policy.policy?.let { Text("${stringResource(R.string.fisi_domaincheck_dmarc_policy)}: $it") }
                dmarc.policy.subdomainPolicy?.let { Text("${stringResource(R.string.fisi_domaincheck_dmarc_subdomain_policy)}: $it") }
                dmarc.policy.percentage?.let { Text("${stringResource(R.string.fisi_domaincheck_dmarc_percentage)}: $it%") }
                dmarc.policy.aggregateReportUri?.let { Text("${stringResource(R.string.fisi_domaincheck_dmarc_report_uri)}: $it") }
            }
        }
    }
}

@Composable
private fun TlsSection(result: TlsChainResult) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(stringResource(R.string.fisi_domaincheck_section_tls), style = MaterialTheme.typography.titleSmall)
        if (result.error != null) {
            Text(
                "${stringResource(R.string.fisi_domaincheck_tls_error)}: ${result.error}",
                color = MaterialTheme.colorScheme.error,
            )
            return
        }
        if (result.negotiatedProtocol != null) {
            Text(
                "${stringResource(R.string.fisi_domaincheck_tls_connection)}: ${result.negotiatedProtocol}, ${result.negotiatedCipherSuite}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        result.trusted?.let { trusted ->
            Text(
                if (trusted) {
                    stringResource(R.string.fisi_domaincheck_tls_trusted)
                } else {
                    "${stringResource(R.string.fisi_domaincheck_tls_untrusted)}${result.trustError?.let { ": $it" } ?: ""}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (trusted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
            )
        }
        result.hostnameMatches?.let { matches ->
            Text(
                if (matches) {
                    stringResource(R.string.fisi_domaincheck_tls_hostname_match)
                } else {
                    stringResource(R.string.fisi_domaincheck_tls_hostname_mismatch)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (matches) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
            )
        }
        result.chain.forEach { cert -> CertCard(cert) }
    }
}

@Composable
private fun CertCard(cert: TlsCertificateInfo) {
    Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    cert.subject,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                CertExpiryBadge(cert)
            }
            Text(
                cert.issuer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (cert.subjectAlternativeNames.isNotEmpty()) {
                Text(
                    "${stringResource(R.string.fisi_domaincheck_cert_san)}: ${cert.subjectAlternativeNames.joinToString()}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                "${stringResource(R.string.fisi_domaincheck_cert_valid_from)}: ${cert.validFrom}  " +
                    "${stringResource(R.string.fisi_domaincheck_cert_valid_until)}: ${cert.validUntil}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "${stringResource(R.string.fisi_domaincheck_cert_pubkey)}: ${cert.publicKeyAlgorithm}" +
                    (cert.publicKeyBits?.let { " ($it bit)" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "${stringResource(R.string.fisi_domaincheck_cert_sigalg)}: ${cert.signatureAlgorithm}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** Always-visible expiry status, promoted from a small text line into a prominent badge at the
 * top of [CertCard] — a healthy certificate now gets a clear positive confirmation instead of
 * silence, not just a warning when something's wrong. */
@Composable
private fun CertExpiryBadge(cert: TlsCertificateInfo) {
    val (containerColor, contentColor, text) = when {
        cert.isExpired -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            stringResource(R.string.fisi_domaincheck_cert_expired),
        )
        cert.expiresInDays in 0..30 -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            "${stringResource(R.string.fisi_domaincheck_cert_expiring_soon)} (${cert.expiresInDays} Tage)",
        )
        else -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            stringResource(R.string.fisi_domaincheck_cert_valid),
        )
    }
    Surface(color = containerColor, contentColor = contentColor, shape = RoundedCornerShape(50)) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun TlsProtocolSection(protocols: List<TlsProtocolSupportResult>) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(stringResource(R.string.fisi_domaincheck_section_tls_protocols), style = MaterialTheme.typography.titleSmall)
        protocols.forEach { support ->
            val statusText = if (support.supported) {
                stringResource(R.string.fisi_domaincheck_protocol_supported)
            } else {
                stringResource(R.string.fisi_domaincheck_protocol_unsupported)
            }
            Text(
                "${support.protocol}: $statusText",
                color = if (support.supported) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ResolverComparisonSection(comparison: List<ResolverComparisonRow>) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(stringResource(R.string.fisi_domaincheck_section_resolver_compare), style = MaterialTheme.typography.titleSmall)
        comparison.forEach { row ->
            Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(row.resolver.label, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${row.resolver.host} · ${row.result.durationMs}${stringResource(R.string.fisi_domaincheck_ms_suffix)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val statusMessage = statusMessageFor(row.result.status)
                    when {
                        statusMessage != null -> Text(statusMessage, color = MaterialTheme.colorScheme.error)
                        row.result.records.isEmpty() -> Text(
                            stringResource(R.string.fisi_domaincheck_no_records),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else -> row.result.records.forEach { Text(it.text) }
                    }
                }
            }
        }
    }
}
