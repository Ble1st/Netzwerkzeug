package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.NetworkInterfaceInfo
import de.ble1st.netzwerkzeug.tools.net.NetworkInterfaceInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class NetworkInterfacesUiState(
    val isLoading: Boolean = false,
    val interfaces: List<NetworkInterfaceInfo> = emptyList(),
)

class NetworkInterfacesViewModel constructor(
    private val inspector: NetworkInterfaceInspector,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NetworkInterfacesUiState())
    val uiState: StateFlow<NetworkInterfacesUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val interfaces = withContext(Dispatchers.IO) { inspector.list() }
            _uiState.update { it.copy(isLoading = false, interfaces = interfaces) }
        }
    }
}
