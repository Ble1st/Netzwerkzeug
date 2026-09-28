package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.data.SavedTarget
import de.ble1st.netzwerkzeug.tools.data.SavedTargetTool
import de.ble1st.netzwerkzeug.tools.data.SavedTargetsRepository
import de.ble1st.netzwerkzeug.tools.net.PortScanResult
import de.ble1st.netzwerkzeug.tools.net.PortScanner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PortScanUiState(
    val host: String = "",
    val portsText: String = PortScanner.COMMON_PORTS.joinToString(","),
    val isRunning: Boolean = false,
    val results: List<PortScanResult> = emptyList(),
    val savedTargets: List<SavedTarget> = emptyList(),
)

/** Accepts comma-separated ports and/or ranges, e.g. "22,80,1000-1010". Invalid tokens are skipped. */
private fun parsePorts(text: String): List<Int> = text.split(",")
    .mapNotNull { it.trim().takeIf { token -> token.isNotEmpty() } }
    .flatMap { token ->
        val range = token.split("-")
        when {
            range.size == 2 -> {
                val start = range[0].trim().toIntOrNull()
                val end = range[1].trim().toIntOrNull()
                if (start != null && end != null && start <= end) (start..end).toList() else emptyList()
            }
            else -> token.toIntOrNull()?.let { listOf(it) } ?: emptyList()
        }
    }
    .filter { it in 1..65535 }
    .distinct()

class PortScanViewModel constructor(
    private val portScanner: PortScanner,
    private val savedTargetsRepository: SavedTargetsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PortScanUiState())
    val uiState: StateFlow<PortScanUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch {
            savedTargetsRepository.observeForTool(SavedTargetTool.PORT_SCAN).collect { targets ->
                _uiState.update { it.copy(savedTargets = targets) }
            }
        }
    }

    fun setHost(host: String) {
        _uiState.update { it.copy(host = host) }
    }

    fun selectSavedTarget(target: SavedTarget) {
        _uiState.update { it.copy(host = target.target) }
        viewModelScope.launch { savedTargetsRepository.touch(target.id) }
    }

    fun saveCurrentAsFavorite() {
        val host = _uiState.value.host.trim()
        if (host.isEmpty()) return
        viewModelScope.launch { savedTargetsRepository.save(SavedTargetTool.PORT_SCAN, host, host) }
    }

    fun deleteSavedTarget(target: SavedTarget) {
        viewModelScope.launch { savedTargetsRepository.delete(target.id) }
    }

    fun setPortsText(text: String) {
        _uiState.update { it.copy(portsText = text) }
    }

    fun start() {
        val state = _uiState.value
        val host = state.host.trim()
        val ports = parsePorts(state.portsText)
        if (host.isEmpty() || ports.isEmpty() || state.isRunning) return
        _uiState.update { it.copy(isRunning = true, results = emptyList()) }
        job = viewModelScope.launch {
            portScanner.scan(host, ports).collect { result ->
                _uiState.update { it.copy(results = (it.results + result).sortedBy { r -> r.port }) }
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
