package de.ble1st.netzwerkzeug.tools.net

import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import java.net.Inet4Address
import java.net.InetAddress

/**
 * Auflösen gefundener mDNS-Dienste über `registerServiceInfoCallback` (API 34) statt des veralteten
 * `resolveService`. Das alte API löst nur einen Dienst zur Zeit auf und scheitert sonst mit
 * FAILURE_ALREADY_ACTIVE – bei vielen gleichzeitig gefundenen Geräten gingen so Hosts verloren.
 *
 * Jeder Callback meldet sich nach der ersten brauchbaren Adresse selbst ab; [close] räumt den Rest
 * ab (z. B. wenn das Suchfenster endet, bevor ein Dienst geantwortet hat).
 */
class NsdResolveSession(private val nsdManager: NsdManager, private val tag: String) {
    private val executor = Dispatchers.IO.asExecutor()
    private val pending = mutableSetOf<NsdManager.ServiceInfoCallback>()

    /** [onResolved] bekommt den Dienst und seine Adresse (IPv4 bevorzugt). */
    fun resolve(serviceInfo: NsdServiceInfo, onResolved: (NsdServiceInfo, InetAddress) -> Unit) {
        val callback = object : NsdManager.ServiceInfoCallback {
            @Volatile
            private var done = false

            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                TLog.w(tag, "Auflösung von ${serviceInfo.serviceName} nicht möglich: Fehlercode $errorCode")
                synchronized(pending) { pending -= this }
            }

            override fun onServiceUpdated(info: NsdServiceInfo) {
                if (done) return
                val address = info.hostAddresses.firstOrNull { it is Inet4Address } ?: info.hostAddresses.firstOrNull() ?: return
                done = true
                onResolved(info, address)
                unregister(this)
            }

            override fun onServiceLost() = Unit
            override fun onServiceInfoCallbackUnregistered() = Unit
        }
        synchronized(pending) { pending += callback }
        runCatching { nsdManager.registerServiceInfoCallback(serviceInfo, executor, callback) }
            .onFailure {
                TLog.w(tag, "registerServiceInfoCallback für ${serviceInfo.serviceName} fehlgeschlagen", it)
                synchronized(pending) { pending -= callback }
            }
    }

    private fun unregister(callback: NsdManager.ServiceInfoCallback) {
        val wasPending = synchronized(pending) { pending.remove(callback) }
        if (wasPending) runCatching { nsdManager.unregisterServiceInfoCallback(callback) }
    }

    fun close() {
        val rest = synchronized(pending) { pending.toList().also { pending.clear() } }
        rest.forEach { runCatching { nsdManager.unregisterServiceInfoCallback(it) } }
        if (rest.isNotEmpty()) TLog.d(tag, "${rest.size} offene Auflösungen beim Schließen abgemeldet")
    }
}
