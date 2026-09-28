package de.ble1st.netzwerkzeug.tools.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import de.ble1st.netzwerkzeug.log.TLog

private const val LOG_TAG = "MdnsHostResolver"

data class MdnsHost(val ipAddress: String, val name: String)

private val COMMON_SERVICE_TYPES = listOf(
    "_http._tcp", "_ipp._tcp", "_airplay._tcp", "_ssh._tcp", "_smb._tcp",
)
private const val DISCOVERY_WINDOW_MS = 4_000L

/**
 * Best-effort hostname discovery for a LAN scan. Android's [NsdManager] only supports mDNS
 * *service-type* browsing, not arbitrary reverse-IP-to-hostname resolution — there is no API to
 * ask "what is host X.Y.Z.W's mDNS name". Instead this browses a handful of common service types
 * in parallel (web UI, IPP printers, AirPlay, SSH, SMB) and reports whatever hostnames those
 * services resolve to; [NetworkScanner] matches them back to scanned IPs by address. Real-world
 * hostnames on a home network mostly come from this path — reverse-DNS (`InetAddress`) practically
 * never resolves anything there.
 *
 * Same pattern as [de.ble1st.netzwerkzeug.scanner.network.EsclDiscovery]: bounded discovery window,
 * [WifiManager.MulticastLock] held for its duration so WLAN power-save doesn't silently drop
 * responses.
 */
class MdnsHostResolver constructor(
    private val context: Context,
) {
    /** Emits every host resolved via any of [COMMON_SERVICE_TYPES] within a bounded window, then
     * completes on its own. */
    fun discover(): Flow<MdnsHost> = callbackFlow {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        if (nsdManager == null) {
            TLog.w(LOG_TAG, "NsdManager nicht verfügbar auf diesem Gerät")
            close()
            return@callbackFlow
        }
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifiManager?.createMulticastLock("netzwerkzeug-mdns-hosts")?.apply {
            setReferenceCounted(true)
            acquire()
        }

        val activeListeners = mutableListOf<NsdManager.DiscoveryListener>()

        fun startFor(serviceType: String) {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) = Unit

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    nsdManager.resolveService(
                        serviceInfo,
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit

                            override fun onServiceResolved(info: NsdServiceInfo) {
                                val address = info.host?.hostAddress ?: return
                                trySend(MdnsHost(address, info.serviceName))
                            }
                        },
                    )
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            }
            activeListeners += listener
            runCatching { nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener) }
                .onFailure { TLog.w(LOG_TAG, "Konnte mDNS-Discovery für %s nicht starten".format(serviceType), it) }
        }

        COMMON_SERVICE_TYPES.forEach(::startFor)

        val timeoutJob = launch {
            delay(DISCOVERY_WINDOW_MS)
            close()
        }

        awaitClose {
            timeoutJob.cancel()
            activeListeners.forEach { listener ->
                runCatching { nsdManager.stopServiceDiscovery(listener) }
                    .onFailure { TLog.w(LOG_TAG, "Fehler beim Stoppen der mDNS-Discovery", it) }
            }
            if (multicastLock?.isHeld == true) multicastLock.release()
        }
    }
}
