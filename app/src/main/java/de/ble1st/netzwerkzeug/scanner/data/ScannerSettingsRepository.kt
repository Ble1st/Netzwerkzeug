package de.ble1st.netzwerkzeug.scanner.data

import android.content.Context
import androidx.core.content.edit
import de.ble1st.netzwerkzeug.scanner.ocr.OCR_LANGUAGES
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Only bundled languages are valid here — [de.ble1st.netzwerkzeug.scanner.ocr.TrainedDataInstaller]
 * copies from `assets/tessdata/`, which currently only ships `deu`/`eng`, so those (and their
 * combination) are the only real choices; no on-demand download exists. */
enum class OcrLanguageOption(val tesseractCode: String, val label: String) {
    GERMAN_AND_ENGLISH(OCR_LANGUAGES, "Deutsch + Englisch"),
    GERMAN_ONLY("deu", "Nur Deutsch"),
    ENGLISH_ONLY("eng", "Nur Englisch"),
}

/** Eine einzelne Einstellung – SharedPreferences statt DataStore, eine Abhängigkeit weniger. */
class ScannerSettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("scanner_settings", Context.MODE_PRIVATE)
    private val _ocrLanguage = MutableStateFlow(prefs.getString(KEY_OCR_LANGUAGE, null) ?: OCR_LANGUAGES)
    val ocrLanguage: StateFlow<String> = _ocrLanguage.asStateFlow()

    /** Aktueller Wert ohne Flow – für den OCR-Worker. */
    fun currentOcrLanguage(): String = _ocrLanguage.value

    fun setOcrLanguage(tesseractCode: String) {
        prefs.edit { putString(KEY_OCR_LANGUAGE, tesseractCode) }
        _ocrLanguage.value = tesseractCode
    }

    private companion object {
        const val KEY_OCR_LANGUAGE = "ocr_language"
    }
}
