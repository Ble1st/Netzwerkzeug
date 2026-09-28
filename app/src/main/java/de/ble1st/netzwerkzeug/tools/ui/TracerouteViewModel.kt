package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.TracerouteHop
import de.ble1st.netzwerkzeug.tools.net.TracerouteTool
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TracerouteUiState(
    val host: String = "",
    val isRunning: Boolean = false,
    val hops: List<TracerouteHop> = emptyList(),
)

class TracerouteViewModel constructor(
    private val tracerouteTool: TracerouteTool,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TracerouteUiState())
    val uiState: StateFlow<TracerouteUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun setHost(host: String) {
        _uiState.update { it.copy(host = host) }
    }

    fun start() {
        val host = _uiState.value.host.trim()
        if (host.isEmpty() || _uiState.value.isRunning) return
        _uiState.update { it.copy(isRunning = true, hops = emptyList()) }
        job = viewModelScope.launch {
            tracerouteTool.traceroute(host).collect { hop ->
                _uiState.update { it.copy(hops = it.hops + hop) }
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
