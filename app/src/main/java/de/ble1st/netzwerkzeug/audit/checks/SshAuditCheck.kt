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

    suspend fun check(target: AuditTarget, port: Int): List<Finding> {
        val banner = withContext(Dispatchers.IO) { readBanner(target, port) }
        TLog.i(TAG, "SSH ${target.ip}:$port Banner=${banner ?: "–"}")
        return if (banner == null) {
            listOf(info(port, "Keine SSH-Identifikation", "Port $port hat keine Zeile gesendet."))
        } else {
            findingsForBanner(port, banner)
        }
    }

    private fun findingsForBanner(port: Int, banner: String): List<Finding> = buildList {
        when {
            banner.startsWith("SSH-1.") -> add(
                Finding(
                    AuditCheck.SSH, Severity.HIGH, "[$port] SSH-Protokoll 1 aktiv",
                    "Der Server meldet „$banner“.",
                    "SSH-Protokoll 1 abschalten, nur SSH-2 zulassen.",
                ),
            )
            banner.startsWith("SSH-2.0") -> add(Finding(AuditCheck.SSH, Severity.OK, "[$port] SSH-2.0", banner))
            else -> add(info(port, "Unbekannte SSH-Kennung", banner))
        }
        if (banner.contains("OpenSSH", ignoreCase = true)) {
            add(info(port, "SSH-Version preisgegeben", "Der Server nennt „$banner“."))
        }
    }

    private fun info(port: Int, title: String, detail: String) =
        Finding(AuditCheck.SSH, Severity.INFO, "[$port] $title", detail)

    /** Nur lesen: Der Socket wird ausschließlich für die vom Server gesendete Zeile geöffnet. */
    @Suppress("TooGenericExceptionCaught")
    private fun readBanner(target: AuditTarget, port: Int): String? = try {
        Socket().use { socket -> // nosemgrep
            socket.connect(InetSocketAddress(target.address, port), CONNECT_TIMEOUT_MS) // nosemgrep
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
