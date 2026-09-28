package de.ble1st.netzwerkzeug.scanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.scanner.data.AUTO_TITLE_PREFIX
import de.ble1st.netzwerkzeug.scanner.data.PdfQuality
import de.ble1st.netzwerkzeug.scanner.data.ScanRepository
import de.ble1st.netzwerkzeug.scanner.session.CapturedPage
import de.ble1st.netzwerkzeug.scanner.session.ScanSessionStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PageListViewModel constructor(
    private val sessionStore: ScanSessionStore,
    private val repository: ScanRepository,
) : ViewModel() {

    val pages: StateFlow<List<CapturedPage>> = sessionStore.pages

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _quality = MutableStateFlow(PdfQuality.HIGH)
    val quality: StateFlow<PdfQuality> = _quality.asStateFlow()

    fun selectQuality(quality: PdfQuality) {
        _quality.value = quality
    }

    fun removePage(id: String) = sessionStore.removePage(id)

    fun moveUp(id: String) = sessionStore.moveUp(id)

    fun moveDown(id: String) = sessionStore.moveDown(id)

    fun rotatePage(id: String, degrees: Int) = sessionStore.rotatePage(id, degrees)

    /**
     * Saves the session either as a brand-new document (auto-titled; the user can rename it
     * afterwards from the detail screen), or appends it to an existing one if
     * [ScanSessionStore.appendTargetDocumentId] is set (see
     * [de.ble1st.netzwerkzeug.scanner.ui.ScanDetailViewModel.startAddingPages]) — then clears the
     * session either way. OCR itself now runs in the background (see
     * [ScanRepository.saveDocument]/[ScanRepository.appendPages]), so [isSaving] only covers the
     * fast bitmap/PDF I/O, not OCR.
     */
    fun finish(onSaved: (documentId: Long) -> Unit) {
        val currentPages = pages.value
        if (currentPages.isEmpty() || _isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val appendTarget = sessionStore.appendTargetDocumentId.value
                val documentId = if (appendTarget != null) {
                    repository.appendPages(appendTarget, currentPages)
                    appendTarget
                } else {
                    val title = "$AUTO_TITLE_PREFIX${TITLE_FORMAT.format(Date())}"
                    repository.saveDocument(title, currentPages, _quality.value)
                }
                sessionStore.clear()
                onSaved(documentId)
            } finally {
                _isSaving.value = false
            }
        }
    }

    private companion object {
        val TITLE_FORMAT = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY)
    }
}
