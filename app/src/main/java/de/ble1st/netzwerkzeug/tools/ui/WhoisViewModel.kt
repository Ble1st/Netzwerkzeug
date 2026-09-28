package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.WhoisClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WhoisUiState(
    val domain: String = "",
    val isRunning: Boolean = false,
    val result: String = "",
)

class WhoisViewModel constructor(
    private val whoisClient: WhoisClient,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WhoisUiState())
    val uiState: StateFlow<WhoisUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun setDomain(domain: String) {
        _uiState.update { it.copy(domain = domain) }
    }

    fun start() {
        val domain = _uiState.value.domain.trim()
        if (domain.isEmpty() || _uiState.value.isRunning) return
        _uiState.update { it.copy(isRunning = true, result = "") }
        job = viewModelScope.launch {
            val result = whoisClient.lookup(domain)
            _uiState.update { it.copy(isRunning = false, result = result) }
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
