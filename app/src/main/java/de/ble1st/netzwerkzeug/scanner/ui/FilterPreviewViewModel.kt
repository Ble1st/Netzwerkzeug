package de.ble1st.netzwerkzeug.scanner.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import de.ble1st.netzwerkzeug.scanner.cv.FilterMode
import de.ble1st.netzwerkzeug.scanner.session.ScanSessionStore
import kotlinx.coroutines.flow.StateFlow

class FilterPreviewViewModel constructor(
    private val sessionStore: ScanSessionStore,
) : ViewModel() {

    val pendingCorrected: StateFlow<Bitmap?> = sessionStore.pendingCorrected

    fun onConfirmed(bitmap: Bitmap, mode: FilterMode) {
        sessionStore.commitPendingPage(bitmap, mode)
    }
}
