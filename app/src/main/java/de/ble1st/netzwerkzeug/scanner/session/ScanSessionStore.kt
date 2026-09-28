package de.ble1st.netzwerkzeug.scanner.session

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import de.ble1st.netzwerkzeug.scanner.cv.FilterMode
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** [imageFile] is written to disk as soon as the page is committed — see [commitPendingPage] —
 * rather than holding a decoded [Bitmap] for the whole session (a multi-page scan previously kept
 * every page's full-resolution bitmap alive simultaneously). */
data class CapturedPage(
    val id: String = UUID.randomUUID().toString(),
    val imageFile: File,
    val filterMode: FilterMode,
)

/**
 * In-memory (well — mostly on-disk now, see [CapturedPage]) state for the scan session currently
 * being assembled: pages accepted so far, plus whatever is mid-flight through capture ->
 * corner-adjust -> filter-preview. Scoped as a Hilt singleton so it survives navigation between
 * those screens without :app's NavHost needing to know about :scanner-internal types — unlike the
 * DVD player's UsbDevice (a platform type the NavHost already imports), a Bitmap/Quad pipeline has
 * no business leaking out of this module.
 *
 * Not persisted into Room/exported anywhere: an abandoned session (back button, process death)
 * simply loses its pages — [clear] deletes their temp files too, so nothing lingers in app
 * storage. Nothing becomes a real document until [de.ble1st.netzwerkzeug.scanner.data.ScanRepository]'s
 * "Fertig" export step runs.
 */
class ScanSessionStore constructor(
    private val context: Context,
) {
    private val sessionDir: File get() = File(context.filesDir, "scanner-session").apply { mkdirs() }

    private val _pages = MutableStateFlow<List<CapturedPage>>(emptyList())
    val pages: StateFlow<List<CapturedPage>> = _pages.asStateFlow()

    /** Set by [de.ble1st.netzwerkzeug.scanner.ui.ScanDetailViewModel.startAddingPages] right before
     * navigating into the capture flow to add pages to an *existing* saved document, instead of
     * starting a new one — held here (not a nav argument) for the same reason every other
     * cross-screen bit of session state lives in this singleton, see the class doc comment.
     * [PageListViewModel] reads this to decide whether "Fertig" calls
     * [de.ble1st.netzwerkzeug.scanner.data.ScanRepository.appendPages] instead of `saveDocument`. */
    private val _appendTargetDocumentId = MutableStateFlow<Long?>(null)
    val appendTargetDocumentId: StateFlow<Long?> = _appendTargetDocumentId.asStateFlow()

    fun startAppendingTo(documentId: Long) {
        _appendTargetDocumentId.value = documentId
    }

    private val _pendingCapture = MutableStateFlow<Bitmap?>(null)
    val pendingCapture: StateFlow<Bitmap?> = _pendingCapture.asStateFlow()

    private val _pendingCorrected = MutableStateFlow<Bitmap?>(null)
    val pendingCorrected: StateFlow<Bitmap?> = _pendingCorrected.asStateFlow()

    fun setPendingCapture(bitmap: Bitmap?) {
        _pendingCapture.value = bitmap
    }

    fun setPendingCorrected(bitmap: Bitmap?) {
        _pendingCorrected.value = bitmap
    }

    /** Encodes [bitmap] to a temp file immediately — [pendingCapture]/[pendingCorrected] still
     * hold a single in-memory bitmap at a time each, which is fine: there's never more than one of
     * those live regardless of how many pages the session already has. */
    fun commitPendingPage(bitmap: Bitmap, filterMode: FilterMode) {
        val file = File(sessionDir, "${UUID.randomUUID()}.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        _pages.value = _pages.value + CapturedPage(imageFile = file, filterMode = filterMode)
        _pendingCapture.value = null
        _pendingCorrected.value = null
    }

    fun removePage(id: String) {
        val removed = _pages.value.firstOrNull { it.id == id }
        _pages.value = _pages.value.filterNot { it.id == id }
        removed?.imageFile?.delete()
    }

    /**
     * Bakes a 90°-step rotation directly into the page's file, same "correct once, the pixels are
     * final afterwards" convention the camera path already uses for sensor rotation. Writes to a
     * *new* file (deleting the old one) rather than overwriting in place: [CapturedPage] is a data
     * class held in a [MutableStateFlow], and `StateFlow` only actually emits when the new value
     * is unequal to the old one — overwriting the same [File] path in place would leave the list
     * structurally identical (same id, same path, same filterMode) and silently fail to notify
     * collectors, even though the file's bytes changed underneath them.
     */
    fun rotatePage(id: String, degrees: Int) {
        _pages.value = _pages.value.map { page -> if (page.id == id) rotateToNewFile(page, degrees) else page }
    }

    private fun rotateToNewFile(page: CapturedPage, degrees: Int): CapturedPage {
        val original = BitmapFactory.decodeFile(page.imageFile.path) ?: return page
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
        val newFile = File(sessionDir, "${UUID.randomUUID()}.jpg")
        FileOutputStream(newFile).use { rotated.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        original.recycle()
        rotated.recycle()
        page.imageFile.delete()
        return page.copy(imageFile = newFile)
    }

    fun moveUp(id: String) {
        val current = _pages.value.toMutableList()
        val index = current.indexOfFirst { it.id == id }
        if (index <= 0) return
        current.add(index - 1, current.removeAt(index))
        _pages.value = current
    }

    fun moveDown(id: String) {
        val current = _pages.value.toMutableList()
        val index = current.indexOfFirst { it.id == id }
        if (index < 0 || index >= current.size - 1) return
        current.add(index + 1, current.removeAt(index))
        _pages.value = current
    }

    fun clear() {
        _pages.value.forEach { it.imageFile.delete() }
        _pages.value = emptyList()
        _pendingCapture.value = null
        _pendingCorrected.value = null
        _appendTargetDocumentId.value = null
    }
}
