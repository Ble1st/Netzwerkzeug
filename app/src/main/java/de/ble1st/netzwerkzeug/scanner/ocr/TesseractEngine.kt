package de.ble1st.netzwerkzeug.scanner.ocr

import android.graphics.Bitmap
import com.googlecode.leptonica.android.ReadFile
import com.googlecode.tesseract.android.TessBaseAPI
import com.googlecode.tesseract.android.TessPdfRenderer
import java.io.File

/** "deu+eng" combined-language mode — good enough for a personal-use app without a language picker; revisit if OCR quality on non-German/English documents becomes a real complaint. */
const val OCR_LANGUAGES = "deu+eng"

/**
 * Wraps Tesseract4Android's `TessBaseAPI`. Every method here is blocking/CPU-heavy — callers
 * must run these off the main thread (`Dispatchers.Default`/`IO`).
 */
class TesseractEngine constructor(
    private val trainedDataInstaller: TrainedDataInstaller,
) {

    fun recognizeText(bitmap: Bitmap, language: String = OCR_LANGUAGES): String {
        val dataPath = trainedDataInstaller.ensureInstalled(language)
        val api = TessBaseAPI()
        return try {
            check(api.init(dataPath, language)) { "Tesseract init failed for language $language" }
            api.setImage(bitmap)
            api.getUTF8Text().orEmpty()
        } finally {
            api.recycle()
        }
    }

    /**
     * Builds a real multi-page PDF with an embedded, selectable OCR text layer using Tesseract's
     * own native PDF renderer (`TessPdfRenderer` + `beginDocument`/`addPageToDocument`/
     * `endDocument`) — not a hand-rolled invisible-text hack. This turned out to be directly
     * available (confirmed by decompiling the actual resolved Tesseract4Android jar, the same
     * diligence as the OpenCV 5 API surface check) rather than the "unverified stretch idea"
     * the original plan expected to need. Overwrites [outputFile] in place, replacing whatever
     * [de.ble1st.netzwerkzeug.scanner.pdf.PdfExporter]'s plain image-only PDF was there before.
     */
    fun buildSearchablePdf(pages: List<Bitmap>, language: String = OCR_LANGUAGES, outputFile: File) {
        val dataPath = trainedDataInstaller.ensureInstalled(language)
        val api = TessBaseAPI()
        try {
            check(api.init(dataPath, language)) { "Tesseract init failed for language $language" }
            val outputBase = outputFile.absolutePath.removeSuffix(".pdf")
            val renderer = TessPdfRenderer(api, outputBase)
            try {
                check(api.beginDocument(renderer, outputFile.nameWithoutExtension)) { "beginDocument failed" }
                pages.forEachIndexed { index, bitmap ->
                    val pix = ReadFile.readBitmap(bitmap)
                    api.setImage(pix)
                    check(api.addPageToDocument(pix, "page$index.jpg", renderer)) { "addPageToDocument failed for page $index" }
                    pix.recycle()
                }
                check(api.endDocument(renderer)) { "endDocument failed" }
            } finally {
                renderer.recycle()
            }
        } finally {
            api.recycle()
        }
    }
}
