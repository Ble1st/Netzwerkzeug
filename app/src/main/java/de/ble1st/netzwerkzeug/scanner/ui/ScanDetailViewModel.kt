package de.ble1st.netzwerkzeug.scanner.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.scanner.cv.FilterMode
import de.ble1st.netzwerkzeug.scanner.data.DocumentWithPages
import de.ble1st.netzwerkzeug.scanner.data.ScanRepository
import de.ble1st.netzwerkzeug.scanner.data.ScannedPageEntity
import de.ble1st.netzwerkzeug.scanner.print.PrintLauncher
import de.ble1st.netzwerkzeug.scanner.session.ScanSessionStore
import java.io.File
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ScanDetailViewModel constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ScanRepository,
    private val printLauncher: PrintLauncher,
    private val sessionStore: ScanSessionStore,
) : ViewModel() {

    private val documentId: Long = checkNotNull(savedStateHandle["documentId"])

    val document: StateFlow<DocumentWithPages?> = repository.observeDocument(documentId).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    fun rename(title: String) {
        viewModelScope.launch { repository.rename(documentId, title) }
    }

    fun delete(onDeleted: () -> Unit) {
        val current = document.value?.document ?: return
        viewModelScope.launch {
            repository.delete(current)
            onDeleted()
        }
    }

    fun shareUri(): Uri? = document.value?.document?.let { repository.pdfUriFor(it) }

    fun pageImageUri(page: ScannedPageEntity): Uri = repository.pageImageUriFor(page)

    /** [context] must be an Activity context (e.g. `LocalContext.current` from the Composable) — see [PrintLauncher]. */
    fun print(context: Context) {
        val doc = document.value?.document ?: return
        printLauncher.print(context, File(doc.pdfFilePath), doc.title, doc.pageCount)
    }

    /** Re-enqueues the same background worker [de.ble1st.netzwerkzeug.scanner.data.ScanRepository.saveDocument]
     * already uses — a manual "redo" goes through the identical path as the automatic post-save
     * run, so [de.ble1st.netzwerkzeug.scanner.data.OcrStatus] stays accurate either way and the UI
     * doesn't need a separate "running" concept for the manual case. */
    fun runOcr() {
        repository.enqueueOcr(documentId)
    }

    /** Seeds the (empty, between sessions) [ScanSessionStore] with this document's target id —
     * the caller then navigates into the normal capture flow, whose "Fertig" step reads this back
     * to append rather than create a new document. */
    fun startAddingPages() {
        sessionStore.startAppendingTo(documentId)
    }

    fun reorderPages(orderedPageIds: List<Long>) {
        viewModelScope.launch { repository.reorderPages(documentId, orderedPageIds) }
    }

    fun rotatePage(pageId: Long) {
        viewModelScope.launch { repository.rotatePage(pageId) }
    }

    fun changePageFilter(pageId: Long, mode: FilterMode) {
        viewModelScope.launch { repository.changePageFilter(pageId, mode) }
    }

    fun deletePage(pageId: Long) {
        viewModelScope.launch { repository.deletePage(pageId) }
    }
}
