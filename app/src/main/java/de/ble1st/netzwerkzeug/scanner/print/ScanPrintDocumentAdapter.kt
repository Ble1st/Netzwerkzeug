package de.ble1st.netzwerkzeug.scanner.print

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import de.ble1st.netzwerkzeug.log.TLog

private const val LOG_TAG = "ScanPrintDocumentAdapter"

/**
 * Wraps an already-exported multi-page PDF file for Android's print framework.
 * `androidx.print.PrintHelper` only supports printing a single bitmap/image, not a multi-page
 * document, so a custom [PrintDocumentAdapter] streaming the PDF's bytes is the correct shape
 * for a scanned document. WLAN printer discovery itself is the OS's job (the system print
 * dialog surfaces whatever Mopria/vendor print service is installed) — this adapter's only
 * responsibility is handing over well-formed page content.
 */
class ScanPrintDocumentAdapter(
    private val pdfFile: File,
    private val documentName: String,
    private val pageCount: Int,
) : PrintDocumentAdapter() {

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(documentName)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pageCount)
            .build()
        callback.onLayoutFinished(info, oldAttributes != newAttributes)
    }

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        try {
            FileInputStream(pdfFile).use { input ->
                FileOutputStream(destination.fileDescriptor).use { output ->
                    input.copyTo(output)
                }
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            TLog.e(LOG_TAG, "Failed to hand scanned PDF to the print framework", e)
            callback.onWriteFailed(e.message)
        }
    }
}
