package de.ble1st.netzwerkzeug.tools.net

import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn

data class PortScanResult(val port: Int, val isOpen: Boolean)

class PortScanner {

    /** A plain TCP connect scan (no SYN-only scanning — that needs raw sockets, unavailable to apps). */
    fun scan(host: String, ports: List<Int>): Flow<PortScanResult> = channelFlow {
        val dispatcher = Dispatchers.IO.limitedParallelism(MAX_CONCURRENCY)
        ports.map { port ->
            async(dispatcher) { send(PortScanResult(port, isOpen(host, port))) }
        }.awaitAll()
    }.flowOn(Dispatchers.IO)

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    private fun isOpen(host: String, port: Int): Boolean = try {
        Socket().use { socket -> // nosemgrep
            socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS) // nosemgrep
            true
        }
    } catch (e: Exception) {
        false
    }

    companion object {
        val COMMON_PORTS = listOf(21, 22, 23, 25, 53, 80, 110, 143, 443, 445, 3306, 3389, 8080)
        private const val MAX_CONCURRENCY = 32
        private const val CONNECT_TIMEOUT_MS = 800
    }
}
