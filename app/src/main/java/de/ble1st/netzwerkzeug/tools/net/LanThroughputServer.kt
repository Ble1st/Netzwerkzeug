package de.ble1st.netzwerkzeug.tools.net

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

sealed interface LanThroughputEvent {
    data class ClientConnected(val remoteAddress: String) : LanThroughputEvent
    data class Sample(val sample: BandwidthSample) : LanThroughputEvent
}

/** The listening side of the local throughput test. Accepts connections one at a time, reads a
 * one-line mode request ("UPLOAD"/"DOWNLOAD", as chosen by the connecting client), then either
 * receives or sends a continuous byte stream and reports throughput samples for that direction
 * too, so the hosting device shows live numbers as well. */
class LanThroughputServer {

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var clientSocket: Socket? = null

    fun start(port: Int = LanThroughputClient.DEFAULT_PORT): Flow<LanThroughputEvent> = channelFlow {
        val socket = ServerSocket() // nosemgrep
        socket.reuseAddress = true
        socket.bind(InetSocketAddress(port)) // nosemgrep
        serverSocket = socket
        try {
            while (isActive) {
                val client = try {
                    socket.accept()
                } catch (e: IOException) {
                    break // stop() closed the socket, or the coroutine is shutting down
                }
                clientSocket = client
                send(LanThroughputEvent.ClientConnected(client.inetAddress.hostAddress ?: "?"))
                try {
                    handleClient(client, this)
                } catch (e: IOException) {
                    // peer disconnected mid-transfer — go back to accepting the next one
                } finally {
                    client.close()
                    clientSocket = null
                }
            }
        } finally {
            socket.close()
            serverSocket = null
        }
    }.flowOn(Dispatchers.IO)

    /** Closes both the listening socket (unblocks a pending `accept()`) and any currently
     * connected client (unblocks a pending `read()`/`write()`) — coroutine cancellation alone
     * cannot interrupt blocking socket I/O. */
    fun stop() {
        serverSocket?.close()
        clientSocket?.close()
    }

    private suspend fun handleClient(client: Socket, scope: ProducerScope<LanThroughputEvent>) {
        val input = client.getInputStream()
        val output = client.getOutputStream()
        when (readModeLine(input).trim().uppercase()) {
            LanThroughputMode.UPLOAD.name -> receiveLoop(input, scope)
            LanThroughputMode.DOWNLOAD.name -> sendLoop(output, scope)
        }
    }

    /** Reads only the mode line byte-by-byte rather than via a BufferedReader, which would read
     * ahead into the socket's internal buffer and swallow part of the binary throughput data
     * that immediately follows the newline. */
    private fun readModeLine(input: InputStream): String {
        val builder = StringBuilder()
        while (true) {
            val b = input.read()
            if (b == -1 || b == '\n'.code) break
            if (b != '\r'.code) builder.append(b.toChar())
        }
        return builder.toString()
    }

    private suspend fun receiveLoop(input: InputStream, scope: ProducerScope<LanThroughputEvent>) {
        val buffer = ByteArray(BUFFER_SIZE)
        val startTime = System.currentTimeMillis()
        var totalBytes = 0L
        var lastSampleTime = startTime
        var lastSampleBytes = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            totalBytes += read
            val now = System.currentTimeMillis()
            if (now - lastSampleTime >= SAMPLE_INTERVAL_MS) {
                scope.send(sampleEvent(totalBytes, totalBytes - lastSampleBytes, now - startTime, now - lastSampleTime))
                lastSampleTime = now
                lastSampleBytes = totalBytes
            }
        }
        val now = System.currentTimeMillis()
        scope.send(sampleEvent(totalBytes, totalBytes - lastSampleBytes, now - startTime, now - lastSampleTime))
    }

    private suspend fun sendLoop(output: OutputStream, scope: ProducerScope<LanThroughputEvent>) {
        val buffer = ByteArray(BUFFER_SIZE)
        val startTime = System.currentTimeMillis()
        var totalBytes = 0L
        var lastSampleTime = startTime
        var lastSampleBytes = 0L
        try {
            while (true) {
                output.write(buffer)
                totalBytes += buffer.size
                val now = System.currentTimeMillis()
                if (now - lastSampleTime >= SAMPLE_INTERVAL_MS) {
                    scope.send(sampleEvent(totalBytes, totalBytes - lastSampleBytes, now - startTime, now - lastSampleTime))
                    lastSampleTime = now
                    lastSampleBytes = totalBytes
                }
            }
        } catch (e: IOException) {
            // client closed the connection once its own duration elapsed — normal end of test
        }
    }

    private fun sampleEvent(totalBytes: Long, intervalBytes: Long, totalElapsedMs: Long, intervalElapsedMs: Long): LanThroughputEvent.Sample {
        val elapsed = max(1L, totalElapsedMs)
        val intervalElapsed = max(1L, intervalElapsedMs)
        return LanThroughputEvent.Sample(
            BandwidthSample(
                bytesTransferred = totalBytes,
                elapsedMs = elapsed,
                instantMbps = bytesToMbps(intervalBytes, intervalElapsed),
                averageMbps = bytesToMbps(totalBytes, elapsed),
            ),
        )
    }

    private fun bytesToMbps(bytes: Long, ms: Long): Double = (bytes * 8.0 / 1_000_000.0) / (ms / 1000.0)

    companion object {
        private const val BUFFER_SIZE = 64 * 1024
        private const val SAMPLE_INTERVAL_MS = 500L
    }
}
