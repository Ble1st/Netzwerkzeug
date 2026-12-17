package de.ble1st.netzwerkzeug.tools.net

import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

data class BandwidthSample(
    val bytesTransferred: Long,
    val elapsedMs: Long,
    val instantMbps: Double,
    val averageMbps: Double,
)

class BandwidthTester {

    /**
     * Downloads the given URL and emits periodic throughput samples. Deliberately not tied to
     * any specific speedtest provider — works against any reachable HTTP(S) URL, including one
     * on the local network, which a fixed vendor endpoint couldn't measure.
     */
    fun downloadTest(url: String, sampleIntervalMs: Long = 500): Flow<BandwidthSample> = flow {
        val connection = URL(normalizeUrl(url)).openConnection() as HttpURLConnection // nosemgrep
        connection.connectTimeout = 5_000
        connection.readTimeout = 10_000
        connection.instanceFollowRedirects = true
        try {
            connection.connect()
            connection.inputStream.use { stream ->
                val buffer = ByteArray(64 * 1024)
                val startTime = System.currentTimeMillis()
                var totalBytes = 0L
                var lastSampleTime = startTime
                var lastSampleBytes = 0L

                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    totalBytes += read
                    val now = System.currentTimeMillis()
                    if (now - lastSampleTime >= sampleIntervalMs) {
                        emit(sample(totalBytes, totalBytes - lastSampleBytes, now - startTime, now - lastSampleTime))
                        lastSampleTime = now
                        lastSampleBytes = totalBytes
                    }
                }
                val now = System.currentTimeMillis()
                emit(sample(totalBytes, totalBytes - lastSampleBytes, now - startTime, now - lastSampleTime))
            }
        } finally {
            connection.disconnect()
        }
    }.flowOn(Dispatchers.IO)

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

    private fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
    }
}
