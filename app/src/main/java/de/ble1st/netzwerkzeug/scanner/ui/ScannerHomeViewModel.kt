package de.ble1st.netzwerkzeug.scanner.ui

import androidx.lifecycle.ViewModel
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.scanner.data.ScannerSettingsRepository
import kotlinx.coroutines.flow.StateFlow

/**
 * Start des Dokumentenscanners. Anders als in Connectias gibt es keinen ML-Kit-Weg mehr (proprietär,
 * braucht Play Services): „Neuer Scan“ führt immer in die eigene CameraX/OpenCV-Pipeline
 * (Aufnahme → Ecken → Filter).
 */
class ScannerHomeViewModel(
    private val settingsRepository: ScannerSettingsRepository,
) : ViewModel() {

    val ocrLanguage: StateFlow<String> = settingsRepository.ocrLanguage

    fun setOcrLanguage(tesseractCode: String) {
        TLog.i(TAG, "OCR-Sprache → $tesseractCode")
        settingsRepository.setOcrLanguage(tesseractCode)
    }

    private companion object {
        const val TAG = "ScannerHome"
    }
}
