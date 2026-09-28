package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.DnsLookup
import de.ble1st.netzwerkzeug.tools.net.DnsLookupResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DnsLookupUiState(
    val input: String = "",
    val isRunning: Boolean = false,
    val result: DnsLookupResult? = null,
)

class DnsLookupViewModel constructor(
    private val dnsLookup: DnsLookup,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DnsLookupUiState())
    val uiState: StateFlow<DnsLookupUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun setInput(input: String) {
        _uiState.update { it.copy(input = input) }
    }

    fun start() {
        val input = _uiState.value.input.trim()
        if (input.isEmpty() || _uiState.value.isRunning) return
        _uiState.update { it.copy(isRunning = true, result = null) }
        job = viewModelScope.launch {
            val result = dnsLookup.lookup(input)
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
