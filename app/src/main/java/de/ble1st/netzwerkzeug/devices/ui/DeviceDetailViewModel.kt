package de.ble1st.netzwerkzeug.devices.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.devices.DeviceHints
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.tools.net.DnsLookup
import de.ble1st.netzwerkzeug.tools.net.DnsLookupResult
import de.ble1st.netzwerkzeug.tools.net.PingTool
import de.ble1st.netzwerkzeug.tools.net.PortScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DeviceDetailState(
    val ip: String,
    val hostname: String?,
    val isGateway: Boolean,
    val reverseDns: String? = null,
    val pingOutput: List<String> = emptyList(),
    val pinging: Boolean = false,
    val openPorts: List<Int> = emptyList(),
    val scanning: Boolean = false,
    val scanned: Boolean = false,
) {
    val guess: String get() = DeviceHints.guess(openPorts.toSet(), isGateway, reverseDns ?: hostname)
}

/** Geräte-Detail wie bei Vernet: Name, Ping, Ports mit Dienstnamen und eine grobe Einordnung. */
class DeviceDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val portScanner: PortScanner,
    private val pingTool: PingTool,
    private val dnsLookup: DnsLookup,
) : ViewModel() {

    private val _state = MutableStateFlow(
        DeviceDetailState(
            ip = checkNotNull(savedStateHandle.get<String>(ARG_IP)),
            hostname = savedStateHandle.get<String>(ARG_HOST)?.ifBlank { null },
            isGateway = savedStateHandle.get<Boolean>(ARG_GATEWAY) ?: false,
        ),
    )
    val state: StateFlow<DeviceDetailState> = _state.asStateFlow()

    init {
        TLog.i(TAG, "Geräte-Detail ${_state.value.ip} (gateway=${_state.value.isGateway})")
        viewModelScope.launch {
            val reverse = (dnsLookup.lookup(_state.value.ip) as? DnsLookupResult.Reverse)?.hostname?.takeIf { it != _state.value.ip }
            _state.update { it.copy(reverseDns = reverse) }
        }
        scanPorts()
    }

    fun ping() {
        if (_state.value.pinging) return
        _state.update { it.copy(pinging = true, pingOutput = emptyList()) }
        viewModelScope.launch {
            pingTool.ping(_state.value.ip).collect { line -> _state.update { it.copy(pingOutput = it.pingOutput + line) } }
            _state.update { it.copy(pinging = false) }
        }
    }

    fun scanPorts() {
        if (_state.value.scanning) return
        _state.update { it.copy(scanning = true, openPorts = emptyList()) }
        viewModelScope.launch {
            val open = mutableListOf<Int>()
            withContext(Dispatchers.IO) {
                portScanner.scan(_state.value.ip, DeviceHints.DETAIL_PORTS).collect { r ->
                    if (r.isOpen) {
                        open += r.port
                        _state.update { it.copy(openPorts = open.sorted()) }
                    }
                }
            }
            TLog.i(TAG, "Ports ${_state.value.ip}: offen=${open.sorted()} → ${_state.value.guess}")
            _state.update { it.copy(scanning = false, scanned = true) }
        }
    }

    companion object {
        private const val TAG = "DeviceDetail"
        const val ARG_IP = "ip"
        const val ARG_HOST = "host"
        const val ARG_GATEWAY = "gateway"
    }
}
