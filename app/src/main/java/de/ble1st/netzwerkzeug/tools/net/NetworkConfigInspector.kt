package de.ble1st.netzwerkzeug.tools.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import androidx.core.content.getSystemService

data class NetworkConfigInfo(
    val interfaceName: String?,
    val ipAddresses: List<String>,
    val gateway: String?,
    val dnsServers: List<String>,
    val searchDomains: String?,
    val privateDnsActive: Boolean,
    val privateDnsServerName: String?,
    val isWifi: Boolean,
    val dhcpServer: String?,
    val dhcpLeaseSeconds: Int?,
)

class NetworkConfigInspector constructor(
    private val context: Context,
) {
    private val connectivityManager = context.getSystemService<ConnectivityManager>()!!
    private val wifiManager = context.getSystemService<WifiManager>()!!

    /** Reads gateway/DNS/search-domain straight from the active network's LinkProperties — the
     * same source Android itself uses, no guessing. DHCP server address and lease duration are
     * only available via the older `WifiManager.dhcpInfo` API (deprecated, but there is no
     * replacement for lease duration specifically) and only meaningful on WiFi. */
    @Suppress("DEPRECATION")
    fun current(): NetworkConfigInfo? {
        val network = connectivityManager.activeNetwork ?: return null
        val linkProperties = connectivityManager.getLinkProperties(network) ?: return null
        val isWifi = connectivityManager.getNetworkCapabilities(network)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        val gateway = linkProperties.routes.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress

        var dhcpServer: String? = null
        var dhcpLeaseSeconds: Int? = null
        if (isWifi) {
            val dhcpInfo = runCatching { wifiManager.dhcpInfo }.getOrNull()
            if (dhcpInfo != null) {
                dhcpServer = intToIpv4(dhcpInfo.serverAddress)
                dhcpLeaseSeconds = dhcpInfo.leaseDuration
            }
        }

        return NetworkConfigInfo(
            interfaceName = linkProperties.interfaceName,
            ipAddresses = linkProperties.linkAddresses.mapNotNull { it.address.hostAddress },
            gateway = gateway,
            dnsServers = linkProperties.dnsServers.mapNotNull { it.hostAddress },
            searchDomains = linkProperties.domains,
            privateDnsActive = linkProperties.isPrivateDnsActive,
            privateDnsServerName = linkProperties.privateDnsServerName,
            isWifi = isWifi,
            dhcpServer = dhcpServer,
            dhcpLeaseSeconds = dhcpLeaseSeconds,
        )
    }

    /** DhcpInfo's address fields are 32-bit ints in little-endian byte order (a long-standing
     * Android quirk, unlike the big-endian order InetAddress expects) — a manual byte-order
     * reversal instead of the deprecated `Formatter.formatIpAddress()`. */
    private fun intToIpv4(value: Int): String =
        "${value and 0xff}.${(value shr 8) and 0xff}.${(value shr 16) and 0xff}.${(value shr 24) and 0xff}"
}
