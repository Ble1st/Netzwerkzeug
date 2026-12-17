package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.PingMonitor
import de.ble1st.netzwerkzeug.tools.net.PingSample
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PingMonitorUiState(
    val host: String = "8.8.8.8", // NOSONAR
    val isRunning: Boolean = false,
    val samples: List<PingSample> = emptyList(),
    val sentCount: Int = 0,
    val lostCount: Int = 0,
    val minMs: Double? = null,
    val avgMs: Double? = null,
    val maxMs: Double? = null,
)

class PingMonitorViewModel constructor(
    private val pingMonitor: PingMonitor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PingMonitorUiState())
    val uiState: StateFlow<PingMonitorUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun setHost(host: String) {
        _uiState.update { it.copy(host = host) }
    }

    fun start() {
        val host = _uiState.value.host.trim()
        if (host.isEmpty() || _uiState.value.isRunning) return
        _uiState.update {
            it.copy(
                isRunning = true,
                samples = emptyList(),
                sentCount = 0,
                lostCount = 0,
                minMs = null,
                avgMs = null,
                maxMs = null,
            )
        }
        job = viewModelScope.launch {
            pingMonitor.monitor(host).collect { sample ->
                _uiState.update { state ->
                    val samples = (state.samples + sample).takeLast(WINDOW_SIZE)
                    val latencies = samples.mapNotNull { it.latencyMs }
                    state.copy(
                        samples = samples,
                        sentCount = state.sentCount + 1,
                        lostCount = state.lostCount + if (sample.latencyMs == null) 1 else 0,
                        minMs = latencies.minOrNull(),
                        avgMs = latencies.takeIf { it.isNotEmpty() }?.average(),
                        maxMs = latencies.maxOrNull(),
                    )
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _uiState.update { it.copy(isRunning = false) }
    }

    override fun onCleared() {
        job?.cancel()
    }

    companion object {
        private const val WINDOW_SIZE = 60
    }
}
