package de.ble1st.netzwerkzeug.devices.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.devices.PublicIpInfo
import de.ble1st.netzwerkzeug.devices.PublicIpLookup
import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface PublicIpState {
    data object Idle : PublicIpState
    data object Loading : PublicIpState
    data class Loaded(val info: PublicIpInfo) : PublicIpState
    data class Failed(val message: String) : PublicIpState
}

class PublicIpViewModel(private val lookup: PublicIpLookup) : ViewModel() {
    private val _state = MutableStateFlow<PublicIpState>(PublicIpState.Idle)
    val state: StateFlow<PublicIpState> = _state.asStateFlow()

    fun load() {
        if (_state.value == PublicIpState.Loading) return
        _state.value = PublicIpState.Loading
        viewModelScope.launch {
            _state.value = runCatching { PublicIpState.Loaded(lookup.lookup()) }.getOrElse {
                TLog.w("PublicIp", "Abfrage fehlgeschlagen", it)
                PublicIpState.Failed(it.message ?: it.javaClass.simpleName)
            }
        }
    }
}
