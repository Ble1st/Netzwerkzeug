package de.ble1st.netzwerkzeug.scanner.pdf

import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream

/**
 * Bundles an ordered list of already-decoded page bitmaps into a single multi-page PDF. Each page
 * is sized to its own bitmap's pixel dimensions rather than a fixed paper size —
 * [de.ble1st.netzwerkzeug.scanner.cv.PerspectiveCorrector] already derived a real width/height from
 * the document's own proportions, so re-fitting it into e.g. A4 here would just reintroduce the
 * letterboxing that step was meant to avoid. Takes plain [Bitmap]s rather than
 * [de.ble1st.netzwerkzeug.scanner.session.CapturedPage] — [de.ble1st.netzwerkzeug.scanner.data.ScanRepository]
 * is the only caller and already has to decode each page's file for OCR/downscaling anyway, so
 * this stays a pure "bitmaps in, PDF out" utility rather than depending on the session-specific type.
 *
 * [PdfDocument] is a plain Canvas-drawing API: it can only write visible pixels, not a real
 * selectable PDF text layer — see the project plan's "durchsuchbares PDF" section for why OCR
 * text is a separate, in-app-searchable feature (Phase 2) rather than embedded in the PDF itself.
 */
class PdfExporter {

    fun export(pages: List<Bitmap>, outputFile: File) {
        require(pages.isNotEmpty()) { "Cannot export a document with no pages" }

        val document = PdfDocument()
        pages.forEachIndexed { index, bitmap ->
            writePage(document, bitmap, pageNumber = index + 1)
        }

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { document.writeTo(it) }
        document.close()
    }

    private fun writePage(document: PdfDocument, bitmap: Bitmap, pageNumber: Int) {
        val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, pageNumber).create()
        val page = document.startPage(pageInfo)
        page.canvas.drawBitmap(bitmap, 0f, 0f, null)
        document.finishPage(page)
    }
}
