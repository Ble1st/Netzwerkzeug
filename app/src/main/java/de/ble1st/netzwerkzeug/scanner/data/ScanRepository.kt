package de.ble1st.netzwerkzeug.scanner.data

import androidx.core.graphics.scale
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import kotlin.math.max
import androidx.core.content.FileProvider
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import de.ble1st.netzwerkzeug.scanner.cv.FilterMode
import de.ble1st.netzwerkzeug.scanner.cv.ImageFilters
import de.ble1st.netzwerkzeug.scanner.ocr.OcrWorker
import de.ble1st.netzwerkzeug.scanner.ocr.TesseractEngine
import de.ble1st.netzwerkzeug.scanner.pdf.PdfExporter
import de.ble1st.netzwerkzeug.scanner.session.CapturedPage
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import de.ble1st.netzwerkzeug.log.TLog

private const val LOG_TAG = "ScanRepository"

/** Sole owner of scanner file I/O — DAO access and Bitmap/PDF-file writes only ever happen here, never directly from UI/ViewModel code. */
class ScanRepository constructor(
    private val dao: ScannerDao,
    private val pdfExporter: PdfExporter,
    private val tesseractEngine: TesseractEngine,
    private val settingsRepository: ScannerSettingsRepository,
    private val context: Context,
) {

    fun observeDocuments(): Flow<List<DocumentWithPages>> = dao.observeAllWithPages()

    fun observeDocument(documentId: Long): Flow<DocumentWithPages?> = dao.observeDocument(documentId)

    /**
     * Saves the session's pages and a plain image-only PDF immediately — no inline OCR, so
     * "Fertig" is as fast as the bitmap I/O itself, unlike this function's previous inline-OCR
     * version. The document is visible right away with [OcrStatus.PENDING]; a background
     * [OcrWorker] (enqueued below) fills in OCR text and rebuilds a real searchable PDF once it
     * runs, surviving the app being closed in the meantime.
     */
    suspend fun saveDocument(title: String, pages: List<CapturedPage>, quality: PdfQuality = PdfQuality.HIGH): Long =
        withContext(Dispatchers.IO) {
            // Each page already exists as a JPEG on disk (ScanSessionStore writes it immediately
            // on capture) — decoded here once and downscaled if needed, reused for both the saved
            // JPEG and the fast-path plain-image PDF page.
            val pagesDir = File(context.filesDir, "scanner-pages").apply { mkdirs() }
            val processedBitmaps = mutableListOf<Bitmap>()
            val pageEntities = pages.mapIndexed { index, page ->
                val bitmap = downscaleIfNeeded(BitmapFactory.decodeFile(page.imageFile.path), quality.maxDimensionPx)
                processedBitmaps += bitmap

                val imageFile = File(pagesDir, "${UUID.randomUUID()}.jpg")
                FileOutputStream(imageFile).use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, it) }
                page.imageFile.delete() // the session's temp copy is superseded by the permanent one above

                ScannedPageEntity(
                    documentId = 0,
                    orderIndex = index,
                    imageFilePath = imageFile.absolutePath,
                    filterMode = page.filterMode.name,
                    ocrText = null,
                )
            }

            val exportsDir = File(context.cacheDir, "scanner-exports").apply { mkdirs() }
            val pdfFile = File(exportsDir, "scan-${System.currentTimeMillis()}.pdf")
            pdfExporter.export(processedBitmaps, pdfFile)

            val documentId = dao.insertDocumentWithPages(
                ScannedDocumentEntity(
                    title = title,
                    createdAtMillis = System.currentTimeMillis(),
                    pdfFilePath = pdfFile.absolutePath,
                    pageCount = pages.size,
                    ocrStatus = OcrStatus.PENDING.name,
                ),
                pageEntities,
            )
            enqueueOcr(documentId)
            documentId
        }

    /** Enqueues (or re-enqueues, replacing any still-pending run) the background OCR pass for
     * [documentId] — used both right after [saveDocument] and by the manual "OCR erneut
     * ausführen" action, so both paths go through the same worker and leave [OcrStatus] accurate
     * either way. */
    fun enqueueOcr(documentId: Long) {
        val request = OneTimeWorkRequestBuilder<OcrWorker>()
            .setInputData(workDataOf(OcrWorker.KEY_DOCUMENT_ID to documentId))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(OcrWorker.uniqueWorkName(documentId), ExistingWorkPolicy.REPLACE, request)
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDimensionPx: Int?): Bitmap {
        if (maxDimensionPx == null) return bitmap
        val longestSide = max(bitmap.width, bitmap.height)
        if (longestSide <= maxDimensionPx) return bitmap
        val scale = maxDimensionPx.toFloat() / longestSide
        val targetWidth = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return bitmap.scale(targetWidth, targetHeight)
    }

    /**
     * Runs OCR + searchable-PDF generation for an already-saved document — called by [OcrWorker]
     * right after every [saveDocument], and doubles as the manual "OCR erneut ausführen" action
     * (re-enqueued the same way via [enqueueOcr]). Tracks progress via [OcrStatus] so the UI can
     * show a document is still being processed rather than just looking stuck.
     */
    suspend fun runOcr(documentId: Long): Unit = withContext(Dispatchers.IO) {
        dao.updateOcrStatus(documentId, OcrStatus.RUNNING.name)
        val current = dao.observeDocument(documentId).first()
        if (current == null) {
            dao.updateOcrStatus(documentId, OcrStatus.FAILED.name)
            return@withContext
        }
        val language = settingsRepository.ocrLanguage.first()
        val sortedPages = current.pages.sortedBy { it.orderIndex }
        val bitmaps = sortedPages.map { BitmapFactory.decodeFile(it.imageFilePath) }

        val updatedPages = sortedPages.mapIndexed { index, page ->
            val ocrText = runCatching { tesseractEngine.recognizeText(bitmaps[index], language) }
                .onFailure { TLog.w(LOG_TAG, "Re-OCR failed for page %d of document %d".format(page.orderIndex, documentId), it) }
                .getOrNull()
            page.copy(ocrText = ocrText)
        }
        dao.updatePages(updatedPages)

        val success = rebuildDocumentPdf(documentId)
        dao.updateOcrStatus(documentId, if (success) OcrStatus.DONE.name else OcrStatus.FAILED.name)

        // Only touches the title if it still looks auto-generated — a user-chosen title is
        // never overwritten by a background job.
        if (current.document.title.startsWith(AUTO_TITLE_PREFIX)) {
            updatedPages.sortedBy { it.orderIndex }.firstOrNull()?.ocrText
                ?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }
                ?.take(60)
                ?.let { autoTitle -> dao.renameDocument(documentId, autoTitle) }
        }
    }

    /** Reorders a saved document's pages to match [orderedPageIds] and rebuilds its PDF to match. */
    suspend fun reorderPages(documentId: Long, orderedPageIds: List<Long>) = withContext(Dispatchers.IO) {
        val current = dao.observeDocument(documentId).first() ?: return@withContext
        val byId = current.pages.associateBy { it.id }
        val updated = orderedPageIds.mapIndexedNotNull { index, pageId -> byId[pageId]?.copy(orderIndex = index) }
        dao.updatePages(updated)
        rebuildDocumentPdf(documentId)
    }

    /** Bakes a 90°-step rotation into [pageId]'s file — writes to a *new* file rather than
     * overwriting in place, same reason as [de.ble1st.netzwerkzeug.scanner.session.ScanSessionStore.rotatePage]:
     * [DocumentWithPages] is observed as a Room [Flow], and the page-list Compose code keys its
     * decoded thumbnail on the file path, so an in-place overwrite wouldn't reliably show the new
     * pixels even though the database row itself would still re-emit. */
    suspend fun rotatePage(pageId: Long) = withContext(Dispatchers.IO) {
        val page = dao.getPageById(pageId) ?: return@withContext
        val original = BitmapFactory.decodeFile(page.imageFilePath)
        val matrix = Matrix().apply { postRotate(90f) }
        val rotated = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
        val newFile = File(File(page.imageFilePath).parentFile, "${UUID.randomUUID()}.jpg")
        FileOutputStream(newFile).use { rotated.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        original.recycle()
        rotated.recycle()
        File(page.imageFilePath).delete()
        dao.updatePages(listOf(page.copy(imageFilePath = newFile.absolutePath)))
        rebuildDocumentPdf(page.documentId)
    }

    /**
     * Re-applies [newMode] to [pageId]'s already-saved image. **Known tradeoff**: only the
     * already-filtered image is ever stored (no separate pristine perspective-corrected copy per
     * page), so re-filtering a page that was saved as [FilterMode.DOCUMENT_BW] (already a binary
     * black/white threshold) with a different mode re-processes an already-thresholded image
     * rather than the original photo — can look visibly off for that specific transition.
     * Accepted for v1 rather than doubling per-page storage with a second "pristine" file.
     */
    suspend fun changePageFilter(pageId: Long, newMode: FilterMode) = withContext(Dispatchers.IO) {
        val page = dao.getPageById(pageId) ?: return@withContext
        val original = BitmapFactory.decodeFile(page.imageFilePath)
        val filtered = ImageFilters.apply(original, newMode)
        val newFile = File(File(page.imageFilePath).parentFile, "${UUID.randomUUID()}.jpg")
        FileOutputStream(newFile).use { filtered.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        original.recycle()
        if (filtered !== original) filtered.recycle()
        File(page.imageFilePath).delete()
        dao.updatePages(listOf(page.copy(imageFilePath = newFile.absolutePath, filterMode = newMode.name)))
        rebuildDocumentPdf(page.documentId)
    }

    /** Deletes a single page from an already-saved document, renumbering the rest and rebuilding
     * the PDF — or deletes the whole document if it was the last remaining page. */
    suspend fun deletePage(pageId: Long) = withContext(Dispatchers.IO) {
        val page = dao.getPageById(pageId) ?: return@withContext
        val current = dao.observeDocument(page.documentId).first() ?: return@withContext
        if (current.pages.size <= 1) {
            delete(current.document)
            return@withContext
        }
        File(page.imageFilePath).delete()
        dao.deletePageById(pageId)
        val remaining = current.pages.filterNot { it.id == pageId }
            .sortedBy { it.orderIndex }
            .mapIndexed { index, remainingPage -> remainingPage.copy(orderIndex = index) }
        dao.updatePages(remaining)
        dao.updatePageCount(page.documentId, remaining.size)
        rebuildDocumentPdf(page.documentId)
    }

    /** Appends newly captured pages to an already-saved document — mirrors [saveDocument]'s
     * per-page processing, then re-enqueues OCR so the new pages get recognized text too and
     * [OcrStatus] reflects that the document needs (re-)processing again. */
    suspend fun appendPages(documentId: Long, newPages: List<CapturedPage>, quality: PdfQuality = PdfQuality.HIGH) =
        withContext(Dispatchers.IO) {
            val current = dao.observeDocument(documentId).first() ?: return@withContext
            val pagesDir = File(context.filesDir, "scanner-pages").apply { mkdirs() }
            val nextIndexStart = current.pages.size
            val newEntities = newPages.mapIndexed { offset, page ->
                val bitmap = downscaleIfNeeded(BitmapFactory.decodeFile(page.imageFile.path), quality.maxDimensionPx)
                val imageFile = File(pagesDir, "${UUID.randomUUID()}.jpg")
                FileOutputStream(imageFile).use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, it) }
                page.imageFile.delete()
                ScannedPageEntity(
                    documentId = documentId,
                    orderIndex = nextIndexStart + offset,
                    imageFilePath = imageFile.absolutePath,
                    filterMode = page.filterMode.name,
                    ocrText = null,
                )
            }
            dao.insertPages(newEntities)
            dao.updatePageCount(documentId, current.pages.size + newEntities.size)
            rebuildDocumentPdf(documentId)
            enqueueOcr(documentId)
        }

    /** Rebuilds [documentId]'s PDF from its current pages, in order — used by every edit that
     * changes page order/rotation/filter/count (reorder/rotate/re-filter/delete/append) as well
     * as by [runOcr] itself. Always tries the OCR-embedded searchable renderer first, same one
     * [runOcr] uses, so an edit made *after* OCR already completed doesn't silently downgrade the
     * document back to a plain non-searchable image PDF; only falls back to the plain renderer if
     * that fails (e.g. the document was never OCR'd, or Tesseract throws). Returns whether the
     * searchable renderer succeeded, which [runOcr] uses to decide [OcrStatus.DONE] vs
     * [OcrStatus.FAILED]. */
    private suspend fun rebuildDocumentPdf(documentId: Long): Boolean {
        val current = dao.observeDocument(documentId).first() ?: return false
        val language = settingsRepository.ocrLanguage.first()
        val sortedPages = current.pages.sortedBy { it.orderIndex }
        val bitmaps = sortedPages.map { BitmapFactory.decodeFile(it.imageFilePath) }
        val pdfFile = File(current.document.pdfFilePath)
        val searchableResult = runCatching { tesseractEngine.buildSearchablePdf(bitmaps, language, outputFile = pdfFile) }
        if (searchableResult.isSuccess) return true
        TLog.w(LOG_TAG, "Searchable PDF rebuild failed for document %d, falling back to plain image PDF".format(documentId), searchableResult.exceptionOrNull())
        return runCatching { pdfExporter.export(bitmaps, pdfFile) }.isSuccess
    }

    fun pdfUriFor(document: ScannedDocumentEntity): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        File(document.pdfFilePath),
    )

    fun pageImageUriFor(page: ScannedPageEntity): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        File(page.imageFilePath),
    )

    suspend fun rename(documentId: Long, title: String) = dao.renameDocument(documentId, title)

    suspend fun delete(document: ScannedDocumentEntity) = withContext(Dispatchers.IO) {
        dao.deleteDocument(document.id)
        File(document.pdfFilePath).delete()
    }

}
