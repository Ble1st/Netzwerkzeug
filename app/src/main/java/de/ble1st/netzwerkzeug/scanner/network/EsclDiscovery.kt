package de.ble1st.netzwerkzeug.scanner.network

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

private const val LOG_TAG = "EsclDiscovery"

private const val SERVICE_TYPE_UNENCRYPTED = "_uscan._tcp"
private const val SERVICE_TYPE_TLS = "_uscans._tcp"
private const val DISCOVERY_WINDOW_MS = 8_000L

/**
 * mDNS-based discovery of eSCL network scanners via Android's [NsdManager] — no hand-rolled
 * multicast socket, since Android already provides this. A [WifiManager.MulticastLock] is held
 * for the discovery window so responses aren't silently dropped by WLAN power-save filtering,
 * which is otherwise a common cause of "the scanner is right there but nothing shows up".
 */
class EsclDiscovery constructor(
    private val context: Context,
) {

    /** Emits every scanner found within a bounded ~8s window, then completes on its own. */
    fun discover(): Flow<DiscoveredScanner> = callbackFlow {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        if (nsdManager == null) {
            TLog.w(LOG_TAG, "NsdManager nicht verfügbar auf diesem Gerät")
            close()
            return@callbackFlow
        }
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifiManager?.createMulticastLock("netzwerkzeug-escl-discovery")?.apply {
            setReferenceCounted(true)
            acquire()
        }

        val activeListeners = mutableListOf<NsdManager.DiscoveryListener>()

        fun startFor(serviceType: String, useTls: Boolean) {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    TLog.d(LOG_TAG, "eSCL-Discovery gestartet: $regType")
                }

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    TLog.d(LOG_TAG, "eSCL-Gerät gefunden: ${serviceInfo.serviceName}")
                    nsdManager.resolveService(
                        serviceInfo,
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                                TLog.w(LOG_TAG, "eSCL-Auflösung fehlgeschlagen für ${info.serviceName}: Fehlercode $errorCode")
                            }

                            override fun onServiceResolved(info: NsdServiceInfo) {
                                val host = info.host
                                if (host == null) {
                                    TLog.w(LOG_TAG, "eSCL-Gerät ${info.serviceName} ohne Host-Adresse aufgelöst")
                                    return
                                }
                                trySend(DiscoveredScanner(info.serviceName, host, info.port, useTls))
                            }
                        },
                    )
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    TLog.d(LOG_TAG, "eSCL-Gerät verschwunden: ${serviceInfo.serviceName}")
                }

                override fun onDiscoveryStopped(serviceType: String) {
                    TLog.d(LOG_TAG, "eSCL-Discovery gestoppt: $serviceType")
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    TLog.w(LOG_TAG, "eSCL-Discovery-Start fehlgeschlagen für $serviceType: Fehlercode $errorCode")
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    TLog.w(LOG_TAG, "eSCL-Discovery-Stopp fehlgeschlagen für $serviceType: Fehlercode $errorCode")
                }
            }
            activeListeners += listener
            runCatching { nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener) }
                .onFailure { TLog.w(LOG_TAG, "Konnte eSCL-Discovery für $serviceType nicht starten", it) }
        }

        startFor(SERVICE_TYPE_UNENCRYPTED, useTls = false)
        startFor(SERVICE_TYPE_TLS, useTls = true)

        val timeoutJob = launch {
            delay(DISCOVERY_WINDOW_MS)
            close()
        }

        awaitClose {
            timeoutJob.cancel()
            activeListeners.forEach { listener ->
                runCatching { nsdManager.stopServiceDiscovery(listener) }
                    .onFailure { TLog.w(LOG_TAG, "Fehler beim Stoppen der eSCL-Discovery", it) }
            }
            if (multicastLock?.isHeld == true) multicastLock.release()
        }
    }
}
