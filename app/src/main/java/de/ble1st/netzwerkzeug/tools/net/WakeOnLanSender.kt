package de.ble1st.netzwerkzeug.tools.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sends a standard Wake-on-LAN "magic packet" (6 bytes of 0xFF followed by the target MAC
 * repeated 16 times, 102 bytes total) via UDP broadcast. There is no way to auto-discover a
 * host's MAC without root on Android (`/proc/net/arp` is blocked for app UIDs — confirmed via
 * `run-as`), so the MAC has to be entered manually, same as any standalone WoL utility. */
class WakeOnLanSender {

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    suspend fun send(macAddress: String, port: Int = 9): Boolean = withContext(Dispatchers.IO) {
        val macBytes = parseMac(macAddress) ?: return@withContext false
        try {
            val packet = ByteArray(6 + 16 * 6)
            for (i in 0 until 6) packet[i] = 0xFF.toByte()
            for (i in 0 until 16) System.arraycopy(macBytes, 0, packet, 6 + i * 6, 6)

            DatagramSocket().use { socket ->
                socket.broadcast = true
                val address = InetAddress.getByName("255.255.255.255")
                socket.send(DatagramPacket(packet, packet.size, address, port))
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun parseMac(mac: String): ByteArray? {
        val parts = mac.trim().replace('-', ':').replace('.', ':').split(":")
        if (parts.size != 6) return null
        return try {
            ByteArray(6) { i -> parts[i].toInt(16).toByte() }
        } catch (e: NumberFormatException) {
            null
        }
    }
}
