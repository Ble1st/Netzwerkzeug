package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import de.ble1st.netzwerkzeug.tools.net.VlsmAllocation
import de.ble1st.netzwerkzeug.tools.net.VlsmPlanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VlsmUiState(
    val baseIp: String = "192.168.0.0", // NOSONAR
    val basePrefixText: String = "24",
    val requirementsText: String = "50,20,10,4",
    val allocations: List<VlsmAllocation>? = null,
    val error: String? = null,
)

class VlsmPlannerViewModel constructor(
    private val planner: VlsmPlanner,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VlsmUiState())
    val uiState: StateFlow<VlsmUiState> = _uiState.asStateFlow()

    fun setBaseIp(value: String) = _uiState.update { it.copy(baseIp = value) }
    fun setBasePrefixText(value: String) = _uiState.update { it.copy(basePrefixText = value) }
    fun setRequirementsText(value: String) = _uiState.update { it.copy(requirementsText = value) }

    fun plan() {
        val state = _uiState.value
        val prefix = state.basePrefixText.toIntOrNull()
        val requirements = state.requirementsText.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
        if (prefix == null || requirements.isEmpty()) {
            _uiState.update { it.copy(allocations = null, error = "Ungültige Eingabe") }
            return
        }
        val labeled = requirements.mapIndexed { index, count -> "Netz ${index + 1} ($count)" to count }
        val result = planner.plan(state.baseIp, prefix, labeled)
        _uiState.update {
            it.copy(allocations = result, error = if (result == null) "Passt nicht in das Basisnetz" else null)
        }
    }
}
