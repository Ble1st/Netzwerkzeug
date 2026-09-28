package de.ble1st.netzwerkzeug.tools.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

data class PingSample(val timestampMs: Long, val latencyMs: Double?)

class PingMonitor constructor(
    private val pingTool: PingTool,
) {

    /** Runs single-packet pings back-to-back forever, one sample per interval, until the
     * collecting coroutine is cancelled. A `null` [PingSample.latencyMs] means that interval's
     * ping got no reply (packet loss), not an error — the caller keeps counting it as a sample. */
    fun monitor(host: String, intervalMs: Long = 1_000): Flow<PingSample> = flow {
        while (true) {
            val start = System.currentTimeMillis()
            val result = pingTool.checkHost(host, timeoutSeconds = 1)
            emit(PingSample(start, result.latencyMs))
            val elapsed = System.currentTimeMillis() - start
            val remaining = intervalMs - elapsed
            if (remaining > 0) delay(remaining)
        }
    }.flowOn(Dispatchers.IO)
}
