package de.ble1st.netzwerkzeug.tools.net

import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class PingTool {

    /**
     * Streams the raw output of the platform `ping` binary line by line. Uses the toybox
     * ping already present on the device (no root/raw-socket permission needed) rather than
     * a custom ICMP implementation, since Android apps cannot open raw sockets themselves.
     */
    fun ping(host: String, count: Int = 4, timeoutSeconds: Int = 2): Flow<String> = flow {
        // Passed as separate ProcessBuilder args, never through a shell, so no injection risk
        // from user-supplied host text.
        val process = ProcessBuilder(
            "/system/bin/ping",
            "-c", count.toString(),
            "-W", timeoutSeconds.toString(),
            host,
        ).redirectErrorStream(true).start()
        try {
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    emit(line)
                }
            }
            process.waitFor()
        } finally {
            process.destroy()
        }
    }.flowOn(Dispatchers.IO)

    data class HostCheckResult(val reachable: Boolean, val latencyMs: Double?)

    private val latencyRegex = Regex("""time[=<]([\d.]+)""")

    /** Fast single-packet reachability check for a host-discovery sweep. `ping`'s own exit code
     * already tells us whether at least one reply came back (0 = reply received, 1 = no reply,
     * 2 = usage/resolution error) — the output is only parsed for the round-trip time, not to
     * determine reachability. Not `suspend`+`flowOn` since callers (e.g. a bounded-parallelism
     * sweep) already run this off the main thread. */
    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    fun checkHost(host: String, timeoutSeconds: Int = 1): HostCheckResult = try {
        val process = ProcessBuilder(
            "/system/bin/ping",
            "-n", // skip reverse-DNS on the ping binary's own side, we do our own lookup
            "-c", "1",
            "-W", timeoutSeconds.toString(),
            host,
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        val reachable = process.waitFor() == 0
        val latencyMs = if (reachable) latencyRegex.find(output)?.groupValues?.get(1)?.toDoubleOrNull() else null
        HostCheckResult(reachable, latencyMs)
    } catch (e: Exception) {
        HostCheckResult(false, null)
    }
}
