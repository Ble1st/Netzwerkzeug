package de.ble1st.netzwerkzeug.audit.checks

import de.ble1st.netzwerkzeug.audit.AuditCheck
import de.ble1st.netzwerkzeug.audit.AuditTarget
import de.ble1st.netzwerkzeug.audit.Finding
import de.ble1st.netzwerkzeug.audit.Severity
import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Liest ausschließlich die SSH-Identifikationszeile, die der Server nach dem Verbindungsaufbau von
 * sich aus sendet. Es wird nichts gesendet, kein Benutzername, kein Passwort, kein Schlüssel
 * probiert — bewertet werden nur Protokollversion und die Preisgabe der Softwareversion.
 */
class SshAuditCheck {

    suspend fun check(target: AuditTarget, port: Int): List<Finding> = withContext(Dispatchers.IO) {
        val findings = mutableListOf<Finding>()
        fun add(sev: Severity, title: String, detail: String, rec: String? = null) {
            findings += Finding(AuditCheck.SSH, sev, "[$port] $title", detail, rec)
        }
        val banner = readBanner(target, port)
        TLog.i(TAG, "SSH ${target.ip}:$port Banner=${banner ?: "–"}")
        if (banner == null) {
            add(Severity.INFO, "Keine SSH-Identifikation", "Port $port hat keine Zeile gesendet.")
            return@withContext findings
        }
        when {
            banner.startsWith("SSH-1.") -> add(
                Severity.HIGH, "SSH-Protokoll 1 aktiv",
                "Der Server meldet „$banner“.",
                "SSH-Protokoll 1 abschalten, nur SSH-2 zulassen.",
            )
            banner.startsWith("SSH-2.0") -> add(Severity.OK, "SSH-2.0", banner)
            else -> add(Severity.INFO, "Unbekannte SSH-Kennung", banner)
        }
        if (banner.contains("OpenSSH", ignoreCase = true)) {
            add(Severity.INFO, "SSH-Version preisgegeben", "Der Server nennt „$banner“.")
        }
        findings
    }

    private fun readBanner(target: AuditTarget, port: Int): String? = try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(target.address, port), CONNECT_TIMEOUT_MS)
            socket.soTimeout = READ_TIMEOUT_MS
            val buffer = ByteArray(MAX_BANNER_BYTES)
            val read = socket.getInputStream().read(buffer)
            if (read <= 0) null else String(buffer, 0, read).lineSequence().firstOrNull()?.trim()
        }
    } catch (e: Exception) {
        TLog.t(TAG, "SSH ${target.ip}:$port keine Antwort (${e.javaClass.simpleName})")
        null
    }

    private companion object {
        const val TAG = "AuditSsh"
        const val CONNECT_TIMEOUT_MS = 4_000
        const val READ_TIMEOUT_MS = 3_000
        const val MAX_BANNER_BYTES = 512
    }
}
