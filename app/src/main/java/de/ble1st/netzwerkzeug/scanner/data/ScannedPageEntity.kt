package de.ble1st.netzwerkzeug.scanner.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "scanned_pages",
    foreignKeys = [
        ForeignKey(
            entity = ScannedDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("documentId")],
)
data class ScannedPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val orderIndex: Int,
    val imageFilePath: String,
    /** [de.ble1st.netzwerkzeug.scanner.cv.FilterMode] name, kept as a plain string to avoid a Room type converter for a one-field enum. */
    val filterMode: String,
    /** Populated by Phase 2's OCR step; null for pages scanned before OCR existed or not yet processed. */
    val ocrText: String? = null,
)
