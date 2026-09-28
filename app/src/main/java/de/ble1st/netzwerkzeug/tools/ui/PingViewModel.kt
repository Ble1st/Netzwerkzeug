package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.data.SavedTarget
import de.ble1st.netzwerkzeug.tools.data.SavedTargetTool
import de.ble1st.netzwerkzeug.tools.data.SavedTargetsRepository
import de.ble1st.netzwerkzeug.tools.net.PingTool
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PingUiState(
    val host: String = "",
    val isRunning: Boolean = false,
    val output: List<String> = emptyList(),
    val savedTargets: List<SavedTarget> = emptyList(),
)

class PingViewModel constructor(
    private val pingTool: PingTool,
    private val savedTargetsRepository: SavedTargetsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PingUiState())
    val uiState: StateFlow<PingUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch {
            savedTargetsRepository.observeForTool(SavedTargetTool.PING).collect { targets ->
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
        viewModelScope.launch { savedTargetsRepository.save(SavedTargetTool.PING, host, host) }
    }

    fun deleteSavedTarget(target: SavedTarget) {
        viewModelScope.launch { savedTargetsRepository.delete(target.id) }
    }

    fun start() {
        val host = _uiState.value.host.trim()
        if (host.isEmpty() || _uiState.value.isRunning) return
        _uiState.update { it.copy(isRunning = true, output = emptyList()) }
        job = viewModelScope.launch {
            pingTool.ping(host)
                .catch { e -> emit("Fehler: ${e.message}") }
                .collect { line -> _uiState.update { it.copy(output = it.output + line) } }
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
