package de.ble1st.netzwerkzeug.scanner.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scanned_documents")
data class ScannedDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAtMillis: Long,
    val pdfFilePath: String,
    val pageCount: Int,
    /** [OcrStatus.name] — background OCR runs after the document is already saved and visible
     * (see [de.ble1st.netzwerkzeug.scanner.data.ScanRepository.saveDocument]), so this tracks
     * whether the searchable-PDF/OCR-text pass has caught up yet. */
    val ocrStatus: String,
)
