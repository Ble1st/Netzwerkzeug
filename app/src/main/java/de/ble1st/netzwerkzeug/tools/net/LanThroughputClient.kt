package de.ble1st.netzwerkzeug.tools.net

import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

enum class LanThroughputMode { UPLOAD, DOWNLOAD }

/**
 * Connects to a [LanThroughputServer] listening elsewhere on the local network and measures
 * throughput for a fixed duration — a local, device-to-device replacement for the internet
 * bandwidth test, which a carrier's traffic shaping made unreliable (see [BandwidthTester]).
 * Since both ends are on the same LAN, no external host or DNS is involved at all.
 */
class LanThroughputClient {

    @Volatile
    private var activeSocket: Socket? = null

    /** [LanThroughputMode.UPLOAD] writes a continuous byte stream to the peer (tests this
     * device's upload path); [LanThroughputMode.DOWNLOAD] reads one from the peer instead. */
    fun run(host: String, port: Int, mode: LanThroughputMode, durationSeconds: Int): Flow<BandwidthSample> = flow {
        val socket = Socket() // nosemgrep
        activeSocket = socket
        try {
            socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS) // nosemgrep
            socket.getOutputStream().apply {
                write("${mode.name}\n".toByteArray())
                flush()
            }
            when (mode) {
                LanThroughputMode.UPLOAD -> uploadLoop(socket, durationSeconds)
                LanThroughputMode.DOWNLOAD -> downloadLoop(socket, durationSeconds)
            }
        } finally {
            socket.close()
            activeSocket = null
        }
    }.flowOn(Dispatchers.IO)

    /** Closing the socket is what actually unblocks a pending read/write — coroutine
     * cancellation alone does not interrupt a thread stuck in blocking socket I/O. */
    fun cancel() {
        activeSocket?.close()
    }

    private suspend fun FlowCollector<BandwidthSample>.uploadLoop(socket: Socket, durationSeconds: Int) {
        val buffer = ByteArray(BUFFER_SIZE)
        val output = socket.getOutputStream()
        val startTime = System.currentTimeMillis()
        val endTime = startTime + durationSeconds * 1_000L
        var totalBytes = 0L
        var lastSampleTime = startTime
        var lastSampleBytes = 0L
        while (System.currentTimeMillis() < endTime) {
            output.write(buffer)
            totalBytes += buffer.size
            val now = System.currentTimeMillis()
            if (now - lastSampleTime >= SAMPLE_INTERVAL_MS) {
                emit(sample(totalBytes, totalBytes - lastSampleBytes, now - startTime, now - lastSampleTime))
                lastSampleTime = now
                lastSampleBytes = totalBytes
            }
        }
        val now = System.currentTimeMillis()
        emit(sample(totalBytes, totalBytes - lastSampleBytes, now - startTime, now - lastSampleTime))
    }

    private suspend fun FlowCollector<BandwidthSample>.downloadLoop(socket: Socket, durationSeconds: Int) {
        val buffer = ByteArray(BUFFER_SIZE)
        val input = socket.getInputStream()
        val startTime = System.currentTimeMillis()
        val endTime = startTime + durationSeconds * 1_000L
        var totalBytes = 0L
        var lastSampleTime = startTime
        var lastSampleBytes = 0L
        while (System.currentTimeMillis() < endTime) {
            val read = input.read(buffer)
            if (read == -1) break
            totalBytes += read
            val now = System.currentTimeMillis()
            if (now - lastSampleTime >= SAMPLE_INTERVAL_MS) {
                emit(sample(totalBytes, totalBytes - lastSampleBytes, now - startTime, now - lastSampleTime))
                lastSampleTime = now
                lastSampleBytes = totalBytes
            }
        }
        val now = System.currentTimeMillis()
        emit(sample(totalBytes, totalBytes - lastSampleBytes, now - startTime, now - lastSampleTime))
    }

    private fun sample(totalBytes: Long, intervalBytes: Long, totalElapsedMs: Long, intervalElapsedMs: Long): BandwidthSample {
        val elapsed = max(1L, totalElapsedMs)
        val intervalElapsed = max(1L, intervalElapsedMs)
        return BandwidthSample(
            bytesTransferred = totalBytes,
            elapsedMs = elapsed,
            instantMbps = bytesToMbps(intervalBytes, intervalElapsed),
            averageMbps = bytesToMbps(totalBytes, elapsed),
        )
    }

    private fun bytesToMbps(bytes: Long, ms: Long): Double = (bytes * 8.0 / 1_000_000.0) / (ms / 1000.0)

    companion object {
        const val DEFAULT_PORT = 5201
        private const val BUFFER_SIZE = 64 * 1024
        private const val SAMPLE_INTERVAL_MS = 500L
        private const val CONNECT_TIMEOUT_MS = 5_000
    }
}
