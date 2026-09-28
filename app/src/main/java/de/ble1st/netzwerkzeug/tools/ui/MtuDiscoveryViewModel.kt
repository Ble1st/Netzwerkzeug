package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.MtuDiscovery
import de.ble1st.netzwerkzeug.tools.net.MtuDiscoveryEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MtuUiState(
    val host: String = "",
    val isRunning: Boolean = false,
    val currentProbeSize: Int? = null,
    val pathMtu: Int? = null,
    val finished: Boolean = false,
)

class MtuDiscoveryViewModel constructor(
    private val mtuDiscovery: MtuDiscovery,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MtuUiState())
    val uiState: StateFlow<MtuUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun setHost(host: String) {
        _uiState.update { it.copy(host = host) }
    }

    fun start() {
        val host = _uiState.value.host.trim()
        if (host.isEmpty() || _uiState.value.isRunning) return
        _uiState.update { it.copy(isRunning = true, currentProbeSize = null, pathMtu = null, finished = false) }
        job = viewModelScope.launch {
            mtuDiscovery.discover(host).collect { event ->
                when (event) {
                    is MtuDiscoveryEvent.Probing -> _uiState.update { it.copy(currentProbeSize = event.packetSize) }
                    is MtuDiscoveryEvent.Result -> _uiState.update { it.copy(pathMtu = event.pathMtu, finished = true) }
                }
            }
            _uiState.update { it.copy(isRunning = false) }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _uiState.update { it.copy(isRunning = false) }
    }

    override fun onCleared() {
        job?.cancel()
    }
}
