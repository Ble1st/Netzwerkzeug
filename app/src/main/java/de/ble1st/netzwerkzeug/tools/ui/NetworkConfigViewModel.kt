package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import de.ble1st.netzwerkzeug.tools.net.NetworkConfigInfo
import de.ble1st.netzwerkzeug.tools.net.NetworkConfigInspector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class NetworkConfigUiState(val info: NetworkConfigInfo? = null)

class NetworkConfigViewModel constructor(
    private val inspector: NetworkConfigInspector,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NetworkConfigUiState(info = inspector.current()))
    val uiState: StateFlow<NetworkConfigUiState> = _uiState.asStateFlow()

    fun refresh() {
        _uiState.update { it.copy(info = inspector.current()) }
    }
}
