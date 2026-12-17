package de.ble1st.netzwerkzeug.tools.ui

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.tools.net.DomainReport
import de.ble1st.netzwerkzeug.tools.net.PortScanResult
import de.ble1st.netzwerkzeug.tools.net.ScannedHost
import de.ble1st.netzwerkzeug.tools.pdf.ReportPdfExporter
import java.io.File

/** Builds [lines] into a PDF via [exporter] and hands it to the system share sheet — the one
 * piece of Context-touching plumbing shared by every "Als PDF exportieren" button, so each
 * screen only needs to supply a title and its own report-to-text formatting. */
internal fun shareReportPdf(context: Context, exporter: ReportPdfExporter, title: String, lines: List<String>) {
    val dir = File(context.cacheDir, "fisi-reports").apply { mkdirs() }
    // Titel enthalten Hosts/URLs – für den Dateinamen nur sichere Zeichen.
    val safe = title.replace(Regex("[^A-Za-z0-9._-]+"), "-").trim('-').take(60)
    val file = File(dir, "$safe-${System.currentTimeMillis()}.pdf")
    exporter.export(title, lines, file)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, null))
}

internal fun networkScanReportLines(foundHosts: List<ScannedHost>): List<String> =
    foundHosts.map { host ->
        val latency = host.latencyMs?.let { "$it ms" } ?: "via ${host.reachableVia.name}"
        "${host.ipAddress}  ${host.hostname ?: ""}  $latency"
    }

internal fun portScanReportLines(host: String, results: List<PortScanResult>): List<String> =
    listOf("Host: $host") + results.map { "Port ${it.port}: ${if (it.isOpen) "offen" else "geschlossen"}" }

internal fun domainCheckReportLines(report: DomainReport?): List<String> {
    if (report == null) return emptyList()
    val lines = mutableListOf("Domain: ${report.domain}", "Resolver: ${report.resolver}", "")
    report.records.forEach { (type, result) ->
        lines += "$type (${result.status}):"
        if (result.records.isEmpty()) {
            lines += "  –"
        } else {
            result.records.forEach { lines += "  ${it.text}" }
        }
    }
    report.spf?.let { spf -> lines += "SPF: ${spf.record ?: "kein Eintrag gefunden"}" }
    report.dmarc?.let { dmarc -> lines += "DMARC: ${dmarc.policy?.toString() ?: "kein Eintrag gefunden"}" }
    return lines
}

/** PDF-Knopf für die Top-Bar jedes Werkzeugs; [lines] wird erst beim Tippen gebaut. */
@Composable
// Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
@Suppress("TooGenericExceptionCaught")
fun ReportPdfAction(title: String, enabled: Boolean, lines: () -> List<String>) {
    val context = LocalContext.current
    val exporter = remember { ReportPdfExporter() }
    IconButton(
        enabled = enabled,
        onClick = {
            try {
                shareReportPdf(context, exporter, title, lines())
            } catch (e: Exception) {
                TLog.e("ReportPdf", "PDF-Export „$title“ fehlgeschlagen", e)
            }
        },
    ) {
        Icon(Icons.Filled.PictureAsPdf, contentDescription = stringResource(R.string.fisi_report_export_pdf))
    }
}
