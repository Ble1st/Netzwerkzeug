package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import de.ble1st.netzwerkzeug.tools.net.Ipv6SubnetInfo
import de.ble1st.netzwerkzeug.tools.net.SubnetCalculator
import de.ble1st.netzwerkzeug.tools.net.SubnetInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SubnetUiState(
    val isIpv6: Boolean = false,
    val ip: String = "192.168.1.10", // NOSONAR
    val prefixText: String = "24",
    val result: SubnetInfo? = null,
    val ipv6Prefix: String = "64",
    val ipv6Result: Ipv6SubnetInfo? = null,
    val isInvalid: Boolean = false,
)

/** Pure math, no I/O — recalculates live on every keystroke rather than needing a Start button. */
class SubnetCalculatorViewModel constructor(
    private val calculator: SubnetCalculator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SubnetUiState())
    val uiState: StateFlow<SubnetUiState> = _uiState.asStateFlow()

    init {
        recalculate()
    }

    fun setIpv6Mode(enabled: Boolean) {
        _uiState.update {
            it.copy(isIpv6 = enabled, ip = if (enabled) "2001:db8::1" else "192.168.1.10") // NOSONAR
        }
        recalculate()
    }

    fun setIp(ip: String) {
        _uiState.update { it.copy(ip = ip) }
        recalculate()
    }

    fun setPrefixText(text: String) {
        _uiState.update { it.copy(prefixText = text) }
        recalculate()
    }

    fun setIpv6PrefixText(text: String) {
        _uiState.update { it.copy(ipv6Prefix = text) }
        recalculate()
    }

    private fun recalculate() {
        val state = _uiState.value
        if (state.isIpv6) {
            val prefix = state.ipv6Prefix.toIntOrNull()
            if (state.ip.isBlank() || prefix == null) {
                _uiState.update { it.copy(ipv6Result = null, isInvalid = state.ip.isNotBlank()) }
                return
            }
            val result = calculator.calculateIpv6(state.ip, prefix)
            _uiState.update { it.copy(ipv6Result = result, result = null, isInvalid = result == null) }
        } else {
            val prefix = state.prefixText.toIntOrNull()
            if (state.ip.isBlank() || prefix == null) {
                _uiState.update { it.copy(result = null, isInvalid = state.ip.isNotBlank() || state.prefixText.isNotBlank()) }
                return
            }
            val result = calculator.calculate(state.ip, prefix)
            _uiState.update { it.copy(result = result, ipv6Result = null, isInvalid = result == null) }
        }
    }
}
