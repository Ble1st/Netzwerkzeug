package de.ble1st.netzwerkzeug.scanner.ocr

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import de.ble1st.netzwerkzeug.AppGraph
import de.ble1st.netzwerkzeug.scanner.data.ScanRepository
import de.ble1st.netzwerkzeug.log.TLog

private const val LOG_TAG = "OcrWorker"

/**
 * Runs OCR + searchable-PDF generation for a document that [ScanRepository.saveDocument] already
 * saved with a plain image-only PDF — WorkManager (not a bare application-scoped coroutine) so the
 * job survives the app being closed while it's still running, and the app doesn't have to build
 * its own persistence/retry story for that.
 */
class OcrWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    // Kein Hilt-Work: WorkManagers Standard-Factory ruft den (Context, WorkerParameters)-Konstruktor
    // auf, das Repository kommt aus dem AppGraph.
    private val scanRepository: ScanRepository get() = AppGraph.get().scanRepository

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    override suspend fun doWork(): Result {
        val documentId = inputData.getLong(KEY_DOCUMENT_ID, -1L)
        if (documentId < 0) return Result.failure()
        TLog.i(LOG_TAG, "OCR-Job startet für Dokument $documentId (Versuch $runAttemptCount)")
        return try {
            val started = System.nanoTime()
            scanRepository.runOcr(documentId)
            TLog.i(LOG_TAG, "OCR-Job fertig für Dokument $documentId in ${(System.nanoTime() - started) / 1_000_000} ms")
            Result.success()
        } catch (e: Exception) {
            TLog.w(LOG_TAG, "OcrWorker failed for document %d".format(documentId), e)
            Result.failure()
        }
    }

    companion object {
        const val KEY_DOCUMENT_ID = "documentId"
        fun uniqueWorkName(documentId: Long) = "ocr-$documentId"
    }
}
