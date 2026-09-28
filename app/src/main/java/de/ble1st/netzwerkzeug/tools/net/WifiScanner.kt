package de.ble1st.netzwerkzeug.tools.net

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class WifiNetwork(
    val ssid: String?,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channelWidthMhz: Int,
    val isSecured: Boolean,
)

private const val TAG = "WifiScanner"

class WifiScanner constructor(
    private val context: Context,
) {
    private val wifiManager = context.getSystemService<WifiManager>()!!

    /**
     * Emits the OS's current scan-result cache immediately, then again every time Android
     * delivers a fresh scan (our own [requestScan] or, since apps are throttled to only a
     * handful of scans per hour since API 28, the periodic background scans Android already
     * runs anyway).
     */
    fun observeScans(): Flow<List<WifiNetwork>> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                trySend(currentResults())
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        trySend(currentResults())
        awaitClose { context.unregisterReceiver(receiver) }
    }

    /**
     * Best-effort trigger for a fresh scan. Returns false if the OS throttled it — that's not
     * an error, just means the next update will come from a background scan instead.
     */
    @Suppress("DEPRECATION")
    fun requestScan(): Boolean = wifiManager.startScan()

    /** Ohne Standort-Recht wirft Android eine SecurityException – dann leer statt Absturz. */
    private fun currentResults(): List<WifiNetwork> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            TLog.w(TAG, "WLAN-Scan-Ergebnisse ohne Standort-Recht nicht lesbar")
            return emptyList()
        }
        val results = try {
            wifiManager.scanResults
        } catch (e: SecurityException) {
            TLog.w(TAG, "WLAN-Scan-Ergebnisse verweigert", e)
            return emptyList()
        }
        TLog.d(TAG, "WLAN-Scan: ${results.size} Netze")
        return results.map { result -> toNetwork(result) }
    }

    private fun toNetwork(result: ScanResult): WifiNetwork =
        WifiNetwork(
            ssid = result.wifiSsid?.toString()?.trim('"')?.takeIf { it.isNotEmpty() },
            bssid = result.BSSID,
            rssiDbm = result.level,
            frequencyMhz = result.frequency,
            channelWidthMhz = channelWidthMhz(result.channelWidth),
            isSecured = result.capabilities.let {
                it.contains("WEP") || it.contains("WPA") || it.contains("PSK") || it.contains("EAP")
            },
        )

    private fun channelWidthMhz(channelWidth: Int): Int = when (channelWidth) {
        ScanResult.CHANNEL_WIDTH_40MHZ -> 40
        ScanResult.CHANNEL_WIDTH_80MHZ, ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 80
        ScanResult.CHANNEL_WIDTH_160MHZ -> 160
        ScanResult.CHANNEL_WIDTH_320MHZ -> 320
        else -> 20
    }
}
