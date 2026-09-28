package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.data.SavedTarget
import de.ble1st.netzwerkzeug.tools.data.SavedTargetTool
import de.ble1st.netzwerkzeug.tools.data.SavedTargetsRepository
import de.ble1st.netzwerkzeug.tools.net.WakeOnLanSender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WakeOnLanUiState(
    val macAddress: String = "",
    val isSending: Boolean = false,
    val lastResult: Boolean? = null,
    val savedTargets: List<SavedTarget> = emptyList(),
)

class WakeOnLanViewModel constructor(
    private val wakeOnLanSender: WakeOnLanSender,
    private val savedTargetsRepository: SavedTargetsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WakeOnLanUiState())
    val uiState: StateFlow<WakeOnLanUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            savedTargetsRepository.observeForTool(SavedTargetTool.WAKE_ON_LAN).collect { targets ->
                _uiState.update { it.copy(savedTargets = targets) }
            }
        }
    }

    fun setMacAddress(mac: String) {
        _uiState.update { it.copy(macAddress = mac, lastResult = null) }
    }

    fun selectSavedTarget(target: SavedTarget) {
        _uiState.update { it.copy(macAddress = target.target, lastResult = null) }
        viewModelScope.launch { savedTargetsRepository.touch(target.id) }
    }

    fun saveCurrentAsFavorite() {
        val mac = _uiState.value.macAddress.trim()
        if (mac.isEmpty()) return
        viewModelScope.launch { savedTargetsRepository.save(SavedTargetTool.WAKE_ON_LAN, mac, mac) }
    }

    fun deleteSavedTarget(target: SavedTarget) {
        viewModelScope.launch { savedTargetsRepository.delete(target.id) }
    }

    fun send() {
        val mac = _uiState.value.macAddress.trim()
        if (mac.isEmpty() || _uiState.value.isSending) return
        _uiState.update { it.copy(isSending = true, lastResult = null) }
        viewModelScope.launch {
            val success = wakeOnLanSender.send(mac)
            _uiState.update { it.copy(isSending = false, lastResult = success) }
        }
    }
}
