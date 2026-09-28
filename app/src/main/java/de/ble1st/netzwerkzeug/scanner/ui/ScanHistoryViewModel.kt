package de.ble1st.netzwerkzeug.scanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.scanner.data.DocumentWithPages
import de.ble1st.netzwerkzeug.scanner.data.ScanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ScanHistoryUiState(
    val documents: List<DocumentWithPages> = emptyList(),
    val query: String = "",
)

class ScanHistoryViewModel constructor(
    repository: ScanRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    /**
     * Client-side `contains`-based filter over title + each page's OCR text — matches the
     * plan's "LIKE first, Room FTS later if it feels slow" call, reasonable for a personal
     * scan history rather than a large document corpus.
     */
    val uiState: StateFlow<ScanHistoryUiState> = combine(repository.observeDocuments(), query) { documents, q ->
        val filtered = if (q.isBlank()) {
            documents
        } else {
            documents.filter { entry ->
                entry.document.title.contains(q, ignoreCase = true) ||
                    entry.pages.any { it.ocrText?.contains(q, ignoreCase = true) == true }
            }
        }
        ScanHistoryUiState(documents = filtered, query = q)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScanHistoryUiState(),
    )

    fun setQuery(value: String) {
        query.value = value
    }
}
