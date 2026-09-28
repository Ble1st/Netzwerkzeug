package de.ble1st.netzwerkzeug.tools.net

import java.net.NetworkInterface
import java.net.SocketException
import java.util.Collections

data class NetworkInterfaceInfo(
    val name: String,
    val displayName: String,
    val isUp: Boolean,
    val isLoopback: Boolean,
    val mtu: Int,
    val addresses: List<String>,
)

class NetworkInterfaceInspector {

    /** Java's NetworkInterface.isUp()/getMTU() can throw SocketException per-interface on some
     * devices/drivers; failing the whole listing over one flaky interface would hide every
     * other, working one, so each interface is read defensively. */
    fun list(): List<NetworkInterfaceInfo> {
        val interfaces = try {
            Collections.list(NetworkInterface.getNetworkInterfaces())
        } catch (e: SocketException) {
            return emptyList()
        }
        return interfaces.map { iface ->
            NetworkInterfaceInfo(
                name = iface.name,
                displayName = iface.displayName ?: iface.name,
                isUp = runCatching { iface.isUp }.getOrDefault(false),
                isLoopback = runCatching { iface.isLoopback }.getOrDefault(false),
                mtu = runCatching { iface.mtu }.getOrDefault(-1),
                addresses = Collections.list(iface.inetAddresses).mapNotNull { it.hostAddress },
            )
        }
    }
}
