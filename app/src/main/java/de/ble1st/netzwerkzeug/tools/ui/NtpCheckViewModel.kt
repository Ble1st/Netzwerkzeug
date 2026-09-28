package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.NtpClient
import de.ble1st.netzwerkzeug.tools.net.NtpResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NtpUiState(
    val server: String = "pool.ntp.org",
    val isRunning: Boolean = false,
    val result: NtpResult? = null,
    val failed: Boolean = false,
)

class NtpCheckViewModel constructor(
    private val ntpClient: NtpClient,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NtpUiState())
    val uiState: StateFlow<NtpUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun setServer(server: String) {
        _uiState.update { it.copy(server = server) }
    }

    fun start() {
        val server = _uiState.value.server.trim()
        if (server.isEmpty() || _uiState.value.isRunning) return
        _uiState.update { it.copy(isRunning = true, result = null, failed = false) }
        job = viewModelScope.launch {
            val result = ntpClient.query(server)
            _uiState.update { it.copy(isRunning = false, result = result, failed = result == null) }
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
