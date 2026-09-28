package de.ble1st.netzwerkzeug.scanner.ocr

import android.content.Context
import java.io.File

/**
 * Copies bundled `assets/tessdata/<lang>.traineddata` into `filesDir/tessdata/` on first use —
 * Tesseract needs a real filesystem path, not an APK asset stream.
 *
 * `TessBaseAPI.init(datapath, lang)` expects `datapath` to be the *parent* directory of a
 * `tessdata/` folder, not the tessdata folder itself — a classic Tesseract-on-Android footgun.
 * [ensureInstalled] returns that parent path ([Context.filesDir]), already guaranteeing every
 * constituent language's file exists under it.
 *
 * [language] may be a Tesseract combined-language string (e.g. `"deu+eng"`, see [OCR_LANGUAGES])
 * — Tesseract itself splits that on `+` internally when loading models, but there is no single
 * `deu+eng.traineddata` asset to copy; each `+`-separated part names its own bundled file and
 * must be installed individually.
 */
class TrainedDataInstaller constructor(
    private val context: Context,
) {
    fun ensureInstalled(language: String): String {
        val tessdataDir = File(context.filesDir, "tessdata").apply { mkdirs() }
        language.split("+").forEach { singleLanguage ->
            val target = File(tessdataDir, "$singleLanguage.traineddata")
            if (!target.exists()) {
                context.assets.open("tessdata/$singleLanguage.traineddata").use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
        return context.filesDir.absolutePath
    }
}
