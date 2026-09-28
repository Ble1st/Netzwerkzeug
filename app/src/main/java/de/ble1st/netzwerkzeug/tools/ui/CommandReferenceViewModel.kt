package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import de.ble1st.netzwerkzeug.tools.reference.CommandEntry
import de.ble1st.netzwerkzeug.tools.reference.CommandOs
import de.ble1st.netzwerkzeug.tools.reference.CommandReferenceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CommandReferenceUiState(
    val query: String = "",
    /** `null` = "Alle" (no OS filter). */
    val osFilter: CommandOs? = null,
    val results: List<CommandEntry> = emptyList(),
)

/** Pure in-memory search, no I/O — recalculates live on every keystroke/filter tap, same pattern
 * as [SubnetCalculatorViewModel]. */
class CommandReferenceViewModel constructor(
    private val repository: CommandReferenceRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CommandReferenceUiState())
    val uiState: StateFlow<CommandReferenceUiState> = _uiState.asStateFlow()

    init {
        search()
    }

    fun setQuery(query: String) {
        _uiState.update { it.copy(query = query) }
        search()
    }

    fun setOsFilter(filter: CommandOs?) {
        _uiState.update { it.copy(osFilter = filter) }
        search()
    }

    private fun search() {
        val state = _uiState.value
        val results = repository.search(state.query, state.osFilter)
        _uiState.update { it.copy(results = results) }
    }
}
