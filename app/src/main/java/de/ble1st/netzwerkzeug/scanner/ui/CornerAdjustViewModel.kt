package de.ble1st.netzwerkzeug.scanner.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.scanner.cv.PerspectiveCorrector
import de.ble1st.netzwerkzeug.scanner.cv.Quad
import de.ble1st.netzwerkzeug.scanner.session.ScanSessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CornerAdjustViewModel constructor(
    private val sessionStore: ScanSessionStore,
) : ViewModel() {

    val pendingCapture: StateFlow<Bitmap?> = sessionStore.pendingCapture

    fun onCornersConfirmed(bitmap: Bitmap, quad: Quad, onDone: () -> Unit) {
        viewModelScope.launch {
            val corrected = withContext(Dispatchers.Default) { PerspectiveCorrector.correct(bitmap, quad) }
            sessionStore.setPendingCorrected(corrected)
            onDone()
        }
    }
}
