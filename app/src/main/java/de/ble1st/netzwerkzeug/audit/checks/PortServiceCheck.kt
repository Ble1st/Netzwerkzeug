package de.ble1st.netzwerkzeug.audit.checks

import de.ble1st.netzwerkzeug.audit.AuditPorts
import de.ble1st.netzwerkzeug.audit.AuditTarget
import de.ble1st.netzwerkzeug.audit.OpenPort
import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger

/**
 * TCP-Connect-Scan mit begrenzter Parallelität und passivem Banner-Lesen: Nach dem Verbindungsaufbau
 * wird nur gelesen, was der Dienst von sich aus schickt (SSH, FTP, SMTP, POP3, IMAP, MySQL …) –
 * es wird nichts gesendet. Dienste, die zuerst auf den Client warten (HTTP, TLS), liefern keinen
 * Banner; TLS-Ports bewertet [TlsAuditCheck].
 */
class PortServiceCheck {

    suspend fun scan(
        target: AuditTarget,
        ports: List<Int>,
        onProgress: (done: Int, total: Int) -> Unit,
    ): List<OpenPort> = coroutineScope {
        val dispatcher = Dispatchers.IO.limitedParallelism(MAX_CONCURRENCY)
        val done = AtomicInteger()
        TLog.i(TAG, "Port-Scan ${target.ip}: ${ports.size} Ports, max. $MAX_CONCURRENCY parallel, Timeout $CONNECT_TIMEOUT_MS ms")
        ports.distinct().sorted().map { port ->
            async(dispatcher) {
                ensureActive()
                val result = probe(target, port)
                onProgress(done.incrementAndGet(), ports.size)
                result
            }
        }.awaitAll().filterNotNull().also { open ->
            TLog.i(TAG, "Port-Scan ${target.ip} fertig: offen=${open.map { it.port }}")
        }
    }

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    private fun probe(target: AuditTarget, port: Int): OpenPort? = try {
        Socket().use { socket -> // nosemgrep
            socket.connect(InetSocketAddress(target.address, port), CONNECT_TIMEOUT_MS) // nosemgrep
            socket.soTimeout = BANNER_TIMEOUT_MS
            val banner = if (port in AuditPorts.DIRECT_TLS_PORTS) null else readBanner(socket)
            TLog.d(TAG, "Port $port offen, Banner=${banner?.take(120)}")
            OpenPort(port, AuditPorts.serviceName(port), banner)
        }
    } catch (e: Exception) {
        TLog.t(TAG, "Port $port zu/gefiltert (${e.javaClass.simpleName})")
        null
    }

    /** Liest höchstens [MAX_BANNER_BYTES] bzw. bis zum Timeout; nicht druckbare Bytes werden ersetzt. */
    private fun readBanner(socket: Socket): String? {
        val buf = ByteArray(MAX_BANNER_BYTES)
        val n = try {
            socket.getInputStream().read(buf)
        } catch (_: SocketTimeoutException) {
            return null
        }
        if (n <= 0) return null
        return sanitizeBanner(buf.copyOf(n))
    }

    companion object {
        private const val TAG = "AuditPorts"
        const val MAX_CONCURRENCY = 32
        private const val CONNECT_TIMEOUT_MS = 1_500
        private const val BANNER_TIMEOUT_MS = 2_000
        private const val MAX_BANNER_BYTES = 512

        /** Nur druckbares ASCII behalten, Zeilenumbrüche zu " | " – Banner sind fremde Eingaben. */
        fun sanitizeBanner(bytes: ByteArray): String? {
            val text = buildString {
                for (b in bytes) {
                    val c = b.toInt() and 0xFF
                    when {
                        c == '\n'.code -> append(" | ")
                        c == '\r'.code -> {}
                        c in 0x20..0x7E -> append(c.toChar())
                        else -> append('·')
                    }
                }
            }.trim().trimEnd('|', ' ')
            return text.ifBlank { null }?.take(300)
        }
    }
}
