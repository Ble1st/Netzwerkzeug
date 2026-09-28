package de.ble1st.netzwerkzeug.tools.net

import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

data class TracerouteHop(
    val ttl: Int,
    val address: String?,
    val timeMs: Double?,
    val reachedDestination: Boolean,
)

class TracerouteTool {

    // Confirmed against the real device: an intermediate hop replies
    // "From <ip>: icmp_seq=1 Time to live exceeded"; the destination replies
    // "64 bytes from <ip>: icmp_seq=1 ttl=<n> time=<ms> ms".
    private val reachedRegex = Regex("""bytes from ([0-9a-fA-F.:]+).*?time=([\d.]+)""")
    private val exceededRegex = Regex("""From ([0-9a-fA-F.:]+).*?Time to live exceeded""")

    /**
     * A traceroute built from repeated single pings with increasing TTL — apps can't open raw
     * ICMP sockets on Android without root, so there is no real traceroute syscall path
     * available; this is the same trick classic userspace tools without CAP_NET_RAW use.
     */
    fun traceroute(host: String, maxHops: Int = 30, timeoutSeconds: Int = 2): Flow<TracerouteHop> = flow {
        for (ttl in 1..maxHops) {
            val process = ProcessBuilder(
                "/system/bin/ping",
                "-n",
                "-c", "1",
                "-W", timeoutSeconds.toString(),
                "-t", ttl.toString(),
                host,
            ).redirectErrorStream(true).start()

            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            process.waitFor()

            val reached = reachedRegex.find(output)
            val exceeded = exceededRegex.find(output)
            val hop = when {
                reached != null -> TracerouteHop(
                    ttl = ttl,
                    address = reached.groupValues[1],
                    timeMs = reached.groupValues[2].toDoubleOrNull(),
                    reachedDestination = true,
                )
                exceeded != null -> TracerouteHop(ttl = ttl, address = exceeded.groupValues[1], timeMs = null, reachedDestination = false)
                else -> TracerouteHop(ttl = ttl, address = null, timeMs = null, reachedDestination = false)
            }
            emit(hop)
            if (hop.reachedDestination) break
        }
    }.flowOn(Dispatchers.IO)
}
