package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.BandwidthSample
import de.ble1st.netzwerkzeug.tools.net.LanThroughputClient
import de.ble1st.netzwerkzeug.tools.net.LanThroughputEvent
import de.ble1st.netzwerkzeug.tools.net.LanThroughputMode
import de.ble1st.netzwerkzeug.tools.net.LanThroughputServer
import de.ble1st.netzwerkzeug.tools.net.NetworkConfigInspector
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import de.ble1st.netzwerkzeug.log.TLog

private const val LOG_TAG = "LanThroughputViewModel"

enum class LanThroughputRole { SERVER, CLIENT }

data class LanThroughputUiState(
    val role: LanThroughputRole = LanThroughputRole.CLIENT,
    val ownAddress: String? = null,
    val port: String = LanThroughputClient.DEFAULT_PORT.toString(),
    val host: String = "",
    val mode: LanThroughputMode = LanThroughputMode.DOWNLOAD,
    val durationSeconds: String = "10",
    val isRunning: Boolean = false,
    val latestSample: BandwidthSample? = null,
    val connectedClient: String? = null,
    val error: String? = null,
)

class LanThroughputViewModel constructor(
    private val server: LanThroughputServer,
    private val client: LanThroughputClient,
    private val networkConfigInspector: NetworkConfigInspector,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LanThroughputUiState(ownAddress = ownAddress()))
    val uiState: StateFlow<LanThroughputUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun setRole(role: LanThroughputRole) {
        if (_uiState.value.isRunning) return
        _uiState.update {
            it.copy(role = role, ownAddress = ownAddress(), latestSample = null, error = null, connectedClient = null)
        }
    }

    fun setPort(port: String) {
        _uiState.update { it.copy(port = port) }
    }

    fun setHost(host: String) {
        _uiState.update { it.copy(host = host) }
    }

    fun setMode(mode: LanThroughputMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun setDuration(duration: String) {
        _uiState.update { it.copy(durationSeconds = duration) }
    }

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    fun start() {
        val state = _uiState.value
        if (state.isRunning) return
        if (state.role == LanThroughputRole.CLIENT && state.host.isBlank()) return
        val port = state.port.toIntOrNull() ?: LanThroughputClient.DEFAULT_PORT

        _uiState.update { it.copy(isRunning = true, latestSample = null, error = null, connectedClient = null) }
        job = viewModelScope.launch {
            try {
                when (state.role) {
                    LanThroughputRole.SERVER -> {
                        server.start(port).collect { event ->
                            when (event) {
                                is LanThroughputEvent.ClientConnected ->
                                    _uiState.update { it.copy(connectedClient = event.remoteAddress) }
                                is LanThroughputEvent.Sample ->
                                    _uiState.update { it.copy(latestSample = event.sample) }
                            }
                        }
                    }
                    LanThroughputRole.CLIENT -> {
                        val duration = state.durationSeconds.toIntOrNull() ?: 10
                        client.run(state.host.trim(), port, state.mode, duration).collect { sample ->
                            _uiState.update { it.copy(latestSample = sample) }
                        }
                    }
                }
            } catch (e: Exception) {
                TLog.e(LOG_TAG, "LAN-Durchsatztest fehlgeschlagen", e)
                _uiState.update { it.copy(error = e.message ?: e.javaClass.simpleName) }
            }
            _uiState.update { it.copy(isRunning = false) }
        }
    }

    fun stop() {
        when (_uiState.value.role) {
            LanThroughputRole.SERVER -> server.stop()
            LanThroughputRole.CLIENT -> client.cancel()
        }
        job?.cancel()
        job = null
        _uiState.update { it.copy(isRunning = false) }
    }

    private fun ownAddress(): String? = networkConfigInspector.current()?.ipAddresses?.firstOrNull()

    override fun onCleared() {
        job?.cancel()
        server.stop()
        client.cancel()
    }
}
