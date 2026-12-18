package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.tools.net.NetworkConfigInspector
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.LocalIpv6
import de.ble1st.netzwerkzeug.tools.net.LocalSubnet
import de.ble1st.netzwerkzeug.tools.net.NetworkScanHistoryRepository
import de.ble1st.netzwerkzeug.tools.net.NetworkScanner
import de.ble1st.netzwerkzeug.tools.net.ScannedHost
import de.ble1st.netzwerkzeug.tools.net.ipv4ToLong
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TopologyViewMode { LIST, DIAGRAM }

data class NetworkScannerUiState(
    val subnet: LocalSubnet? = null,
    val isScanning: Boolean = false,
    val foundHosts: List<ScannedHost> = emptyList(),
    val viewMode: TopologyViewMode = TopologyViewMode.LIST,
    val newSinceLastScan: List<String> = emptyList(),
    /** Standard-Gateway des aktiven Netzes – wird in der Liste als Router markiert. */
    val gateway: String? = null,
    val ipv6Addresses: List<LocalIpv6> = emptyList(),
    /** Mindestens ein Scan in dieser Sitzung gelaufen (steuert den Auto-Start beim Öffnen). */
    val hasScanned: Boolean = false,
    val vanishedSinceLastScan: List<String> = emptyList(),
) {
    val subnetTooLarge: Boolean
        get() = (subnet?.info?.usableHostCount ?: 0) > NetworkScanner.MAX_HOSTS
}

class NetworkScannerViewModel constructor(
    private val networkScanner: NetworkScanner,
    private val historyRepository: NetworkScanHistoryRepository,
    private val networkConfigInspector: NetworkConfigInspector,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NetworkScannerUiState())
    val uiState: StateFlow<NetworkScannerUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    init {
        refreshSubnet()
        // Der Auto-Start beim Öffnen sitzt im Screen: Der holt zuerst die Local-Network-Permission
        // ein (ab Android 17 Pflicht, sonst blockt das OS jeden LAN-Zugriff), erst danach darf
        // der Scan loslaufen.
    }

    fun refreshSubnet() {
        val subnet = networkScanner.currentSubnet()
        val gateway = runCatching { networkConfigInspector.current()?.gateway }.getOrNull()
        TLog.i(TAG, "Subnetz: ${subnet?.ownIp}/${subnet?.prefixLength}, Gateway=$gateway, Hosts=${subnet?.info?.usableHostCount}")
        val ipv6 = runCatching { networkScanner.localIpv6Addresses() }.getOrDefault(emptyList())
        TLog.i(TAG, "IPv6 am Gerät: ${ipv6.map { "${it.address}/${it.prefixLength}" }}")
        _uiState.update { it.copy(subnet = subnet, gateway = gateway, ipv6Addresses = ipv6) }
    }

    fun start() {
        val subnet = _uiState.value.subnet ?: return
        if (_uiState.value.isScanning || _uiState.value.subnetTooLarge) return
        _uiState.update {
            it.copy(isScanning = true, foundHosts = emptyList(), newSinceLastScan = emptyList(), vanishedSinceLastScan = emptyList())
        }
        TLog.i(TAG, "Geräte-Scan START ${subnet.info.networkAddress}/${subnet.prefixLength}")
        val started = System.nanoTime()
        job = viewModelScope.launch {
            networkScanner.scan(subnet).collect { host ->
                TLog.d(TAG, "Host gefunden: ${host.ipAddress} via ${host.reachableVia} (${host.latencyMs} ms) name=${host.hostname}")
                _uiState.update {
                    it.copy(foundHosts = (it.foundHosts + host).sortedBy { h -> ipv4ToLong(h.ipAddress) })
                }
            }
            val subnetCidr = "${subnet.info.networkAddress}/${subnet.prefixLength}"
            val diff = historyRepository.recordScan(subnetCidr, _uiState.value.foundHosts)
            TLog.i(TAG, "Geräte-Scan ENDE: ${_uiState.value.foundHosts.size} Hosts in ${(System.nanoTime() - started) / 1_000_000} ms, neu=${diff.newIps}, verschwunden=${diff.vanishedIps}")
            _uiState.update {
                it.copy(isScanning = false, hasScanned = true, newSinceLastScan = diff.newIps, vanishedSinceLastScan = diff.vanishedIps)
            }
        }
    }

    fun setViewMode(mode: TopologyViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun cancel() {
        TLog.i(TAG, "Geräte-Scan abgebrochen")
        job?.cancel()
        job = null
        _uiState.update { it.copy(isScanning = false) }
    }

    override fun onCleared() {
        job?.cancel()
    }

    private companion object {
        const val TAG = "DeviceScan"
    }
}
