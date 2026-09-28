package de.ble1st.netzwerkzeug.scanner.data

import androidx.room.Embedded
import androidx.room.Relation

data class DocumentWithPages(
    @Embedded val document: ScannedDocumentEntity,
    @Relation(parentColumn = "id", entityColumn = "documentId")
    val pages: List<ScannedPageEntity>,
)
