package de.ble1st.netzwerkzeug.tools.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

sealed interface MtuDiscoveryEvent {
    data class Probing(val packetSize: Int) : MtuDiscoveryEvent
    data class Result(val pathMtu: Int?) : MtuDiscoveryEvent
}

/**
 * Binary search over `ping -M do -s <payload>` ("Don't Fragment") payload sizes to find the
 * largest packet that reaches [host] unfragmented — the classic path-MTU-discovery technique,
 * confirmed against the real device: a payload whose packet size exceeds the *local* link MTU
 * fails immediately with "local error: Message too long" before ever reaching the network, so the
 * search is bounded above by the local interface's own MTU (via [NetworkInterfaceInspector])
 * rather than an arbitrary guess.
 */
class MtuDiscovery constructor(
    private val networkInterfaceInspector: NetworkInterfaceInspector,
) {
    // A ping packet on the wire is payload + 20-byte IPv4 header + 8-byte ICMP header.
    private val overheadBytes = 20 + 8

    fun discover(host: String): Flow<MtuDiscoveryEvent> = flow {
        val localMtu = networkInterfaceInspector.list()
            .filter { it.isUp && !it.isLoopback }
            .maxOfOrNull { it.mtu }
            ?.takeIf { it > 0 } ?: 1500

        var low = 508 - overheadBytes // RFC 791's minimum-reassembly-size floor, in payload terms
        var high = localMtu - overheadBytes
        var best: Int? = null

        while (low <= high) {
            val payload = (low + high) / 2
            emit(MtuDiscoveryEvent.Probing(payload + overheadBytes))
            if (probe(host, payload)) {
                best = payload
                low = payload + 1
            } else {
                high = payload - 1
            }
        }
        emit(MtuDiscoveryEvent.Result(best?.plus(overheadBytes)))
    }.flowOn(Dispatchers.IO)

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    private fun probe(host: String, payloadSize: Int): Boolean = try {
        val process = ProcessBuilder(
            "/system/bin/ping",
            "-n",
            "-c", "1",
            "-W", "2",
            "-M", "do",
            "-s", payloadSize.toString(),
            host,
        ).redirectErrorStream(true).start()
        process.inputStream.use { it.readBytes() }
        process.waitFor() == 0
    } catch (e: Exception) {
        false
    }
}
