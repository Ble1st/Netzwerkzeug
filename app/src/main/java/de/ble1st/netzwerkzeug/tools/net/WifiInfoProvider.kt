package de.ble1st.netzwerkzeug.tools.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import androidx.core.content.getSystemService
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class WifiConnectionInfo(
    val ssid: String?,
    val bssid: String?,
    val rssiDbm: Int?,
    val linkSpeedMbps: Int?,
    val frequencyMhz: Int?,
    val ipAddress: String?,
)

class WifiInfoProvider constructor(
    private val context: Context,
) {
    private val connectivityManager = context.getSystemService<ConnectivityManager>()!!

    /**
     * Emits the current WLAN connection info, updating live, or null while not on WLAN.
     * Uses `ConnectivityManager`/`NetworkCapabilities.getTransportInfo()` rather than the
     * deprecated `WifiManager.connectionInfo` (deprecated since API 31) — this is the API
     * Android currently documents as the replacement.
     */
    fun observe(): Flow<WifiConnectionInfo?> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(toConnectionInfo(network, capabilities))
            }

            override fun onLost(network: Network) {
                trySend(null)
            }
        }
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        connectivityManager.registerNetworkCallback(request, callback)
        awaitClose { connectivityManager.unregisterNetworkCallback(callback) }
    }

    private fun toConnectionInfo(network: Network, capabilities: NetworkCapabilities): WifiConnectionInfo? {
        val wifiInfo = capabilities.transportInfo as? WifiInfo ?: return null
        // Without ACCESS_FINE_LOCATION, ssid/bssid come back as masked placeholders
        // ("<unknown ssid>" / "02:00:00:00:00:00") rather than throwing — filtered out here so
        // the UI can show "–" instead of Android's internal placeholder strings.
        val ipAddress = connectivityManager.getLinkProperties(network)
            ?.linkAddresses
            ?.firstOrNull { it.address.hostAddress?.contains(':') == false }
            ?.address?.hostAddress
        return WifiConnectionInfo(
            ssid = wifiInfo.ssid?.trim('"')?.takeIf { it.isNotEmpty() && it != "<unknown ssid>" },
            bssid = wifiInfo.bssid?.takeIf { it != "02:00:00:00:00:00" },
            rssiDbm = wifiInfo.rssi,
            linkSpeedMbps = wifiInfo.linkSpeed,
            frequencyMhz = wifiInfo.frequency,
            ipAddress = ipAddress,
        )
    }
}
