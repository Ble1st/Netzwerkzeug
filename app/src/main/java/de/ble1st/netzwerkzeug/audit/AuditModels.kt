package de.ble1st.netzwerkzeug.audit

import androidx.annotation.StringRes
import de.ble1st.netzwerkzeug.R
import kotlinx.serialization.Serializable

/** Schwere eines Befunds. [penalty] geht vom Punktwert (100) ab, siehe [AuditReport.score]. */
@Serializable
enum class Severity(@StringRes val labelRes: Int, val penalty: Int) {
    HIGH(R.string.audit_severity_high, 25),
    MEDIUM(R.string.audit_severity_medium, 10),
    LOW(R.string.audit_severity_low, 3),
    INFO(R.string.audit_severity_info, 0),
    OK(R.string.audit_severity_ok, 0),
}

/**
 * Einzeln wählbare Prüfbereiche. Alle Prüfungen sind rein lesend: Ports verbinden, Banner und
 * Zertifikate lesen, HTTP-Header und DNS-Einträge abfragen. Keine Exploits, kein Brute-Force,
 * keine Umgehung von Schutzmaßnahmen.
 */
@Serializable
enum class AuditCheck(@StringRes val labelRes: Int, val descriptionRes: Int) {
    PORTS(R.string.audit_check_ports, R.string.audit_check_ports_description),
    TLS(R.string.audit_check_tls, R.string.audit_check_tls_description),
    HTTP(R.string.audit_check_http, R.string.audit_check_http_description),
    SSH(R.string.audit_check_ssh, R.string.audit_check_ssh_description),
    DNS(R.string.audit_check_dns, R.string.audit_check_dns_description),
}

/** Welche Ports [AuditCheck.PORTS] prüft. */
enum class PortProfile(@StringRes val labelRes: Int) {
    SERVER(R.string.audit_profile_server),
    WEB(R.string.audit_profile_web),
    CUSTOM(R.string.audit_profile_custom),
}

@Serializable
data class Finding(
    val check: AuditCheck,
    val severity: Severity,
    val title: String,
    val detail: String,
    val recommendation: String? = null,
)

/**
 * Nachweis der Erlaubnis. Ohne ihn startet [AuditEngine] nicht – er steht im Log und im Bericht.
 * [basis] ist der Freitext „Eigentümer“ bzw. „Schriftliche Erlaubnis von …“.
 */
@Serializable
data class Authorization(
    val target: String,
    val basis: String,
    val confirmedAtMillis: Long,
)

@Serializable
data class AuditReport(
    val target: String,
    val resolvedAddress: String?,
    val isPrivateTarget: Boolean,
    val checks: List<AuditCheck>,
    val authorization: Authorization,
    val startedAtMillis: Long,
    val durationMs: Long,
    val openPorts: List<OpenPort>,
    val findings: List<Finding>,
    val cancelled: Boolean = false,
) {
    /** 100 minus Abzüge; nie unter 0. OK/Info zählen nicht. */
    val score: Int get() = (100 - findings.sumOf { it.severity.penalty }).coerceAtLeast(0)

    val grade: String get() = when {
        findings.any { it.severity == Severity.HIGH } && score < 50 -> "F"
        score >= 90 -> "A"
        score >= 75 -> "B"
        score >= 60 -> "C"
        score >= 40 -> "D"
        else -> "F"
    }
}

@Serializable
data class OpenPort(val port: Int, val service: String, val banner: String?)

/** Fortschritt für die UI; [AuditEngine.run] endet immer mit [Done]. */
sealed interface AuditEvent {
    data class Phase(val check: AuditCheck, val text: String) : AuditEvent
    data class Progress(val text: String) : AuditEvent
    data class FindingAdded(val finding: Finding) : AuditEvent
    data class Done(val report: AuditReport) : AuditEvent
}
