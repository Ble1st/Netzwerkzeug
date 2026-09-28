package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.HttpChecker
import de.ble1st.netzwerkzeug.tools.net.HttpCheckResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HttpCheckUiState(
    val url: String = "",
    val isRunning: Boolean = false,
    val result: HttpCheckResult? = null,
)

class HttpCheckViewModel constructor(
    private val httpChecker: HttpChecker,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HttpCheckUiState())
    val uiState: StateFlow<HttpCheckUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun setUrl(url: String) {
        _uiState.update { it.copy(url = url) }
    }

    fun start() {
        val url = _uiState.value.url.trim()
        if (url.isEmpty() || _uiState.value.isRunning) return
        _uiState.update { it.copy(isRunning = true, result = null) }
        job = viewModelScope.launch {
            val result = httpChecker.check(url)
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
