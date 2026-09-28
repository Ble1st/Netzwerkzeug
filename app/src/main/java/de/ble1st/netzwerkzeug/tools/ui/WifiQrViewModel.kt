package de.ble1st.netzwerkzeug.tools.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import de.ble1st.netzwerkzeug.tools.net.QrCodeGenerator
import de.ble1st.netzwerkzeug.tools.net.WifiQrEncoder
import de.ble1st.netzwerkzeug.tools.net.WifiSecurityType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class WifiQrUiState(
    val ssid: String = "",
    val password: String = "",
    val security: WifiSecurityType = WifiSecurityType.WPA,
    val qrBitmap: Bitmap? = null,
) {
    val canGenerate: Boolean
        get() = ssid.isNotBlank() && (security == WifiSecurityType.NONE || password.isNotBlank())
}

class WifiQrViewModel constructor(
    private val qrCodeGenerator: QrCodeGenerator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WifiQrUiState())
    val uiState: StateFlow<WifiQrUiState> = _uiState.asStateFlow()

    fun setSsid(value: String) {
        _uiState.update { it.copy(ssid = value) }
        regenerate()
    }

    fun setPassword(value: String) {
        _uiState.update { it.copy(password = value) }
        regenerate()
    }

    fun setSecurity(value: WifiSecurityType) {
        _uiState.update { it.copy(security = value) }
        regenerate()
    }

    private fun regenerate() {
        val state = _uiState.value
        if (!state.canGenerate) {
            _uiState.update { it.copy(qrBitmap = null) }
            return
        }
        val payload = WifiQrEncoder.buildPayload(state.ssid, state.password, state.security)
        _uiState.update { it.copy(qrBitmap = qrCodeGenerator.generate(payload)) }
    }
}
