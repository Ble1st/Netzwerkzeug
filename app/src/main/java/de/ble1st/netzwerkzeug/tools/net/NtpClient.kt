package de.ble1st.netzwerkzeug.tools.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class NtpResult(
    val serverTimeMillis: Long,
    val offsetMillis: Long,
    val roundTripMillis: Long,
)

/**
 * A hand-rolled minimal SNTP client (RFC 5905 §7.3 packet header, verified against the actual
 * RFC text rather than reconstructed from memory) — Android exposes no public NTP API. Sends a
 * client-mode (mode=3) request and computes offset/round-trip from the four classic NTP
 * timestamps (T1 origin, T2 receive, T3 transmit, T4 destination).
 */
class NtpClient {

    // NTP timestamps are seconds since 1900-01-01; Unix time is seconds since 1970-01-01.
    private val ntpEpochOffsetSeconds = 2_208_988_800L

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    suspend fun query(server: String, port: Int = 123, timeoutMs: Int = 5_000): NtpResult? =
        withContext(Dispatchers.IO) {
            try {
                DatagramSocket().use { socket ->
                    socket.soTimeout = timeoutMs
                    val address = InetAddress.getByName(server)

                    val request = ByteArray(48)
                    request[0] = 0x23 // LI=0, VN=4, Mode=3 (client)
                    val t1 = System.currentTimeMillis()
                    writeNtpTimestamp(request, 40, t1) // our own transmit timestamp

                    socket.send(DatagramPacket(request, request.size, address, port))

                    val response = ByteArray(48)
                    socket.receive(DatagramPacket(response, response.size))
                    val t4 = System.currentTimeMillis()

                    val t2 = readNtpTimestamp(response, 32) // server receive timestamp
                    val t3 = readNtpTimestamp(response, 40) // server transmit timestamp

                    NtpResult(
                        serverTimeMillis = t3,
                        offsetMillis = ((t2 - t1) + (t3 - t4)) / 2,
                        roundTripMillis = (t4 - t1) - (t3 - t2),
                    )
                }
            } catch (e: Exception) {
                null
            }
        }

    private fun writeNtpTimestamp(buffer: ByteArray, offset: Int, unixMillis: Long) {
        val seconds = unixMillis / 1000 + ntpEpochOffsetSeconds
        val fraction = ((unixMillis % 1000) * 0x100000000L) / 1000
        writeUInt32(buffer, offset, seconds)
        writeUInt32(buffer, offset + 4, fraction)
    }

    private fun readNtpTimestamp(buffer: ByteArray, offset: Int): Long {
        val seconds = readUInt32(buffer, offset)
        val fraction = readUInt32(buffer, offset + 4)
        val millisFraction = (fraction * 1000L) / 0x100000000L
        return (seconds - ntpEpochOffsetSeconds) * 1000 + millisFraction
    }

    private fun writeUInt32(buffer: ByteArray, offset: Int, value: Long) {
        buffer[offset] = (value shr 24 and 0xFF).toByte()
        buffer[offset + 1] = (value shr 16 and 0xFF).toByte()
        buffer[offset + 2] = (value shr 8 and 0xFF).toByte()
        buffer[offset + 3] = (value and 0xFF).toByte()
    }

    private fun readUInt32(buffer: ByteArray, offset: Int): Long =
        ((buffer[offset].toLong() and 0xFF) shl 24) or
            ((buffer[offset + 1].toLong() and 0xFF) shl 16) or
            ((buffer[offset + 2].toLong() and 0xFF) shl 8) or
            (buffer[offset + 3].toLong() and 0xFF)
}
