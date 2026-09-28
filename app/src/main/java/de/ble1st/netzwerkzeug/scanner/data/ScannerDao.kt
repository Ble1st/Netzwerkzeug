package de.ble1st.netzwerkzeug.scanner.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScannerDao {

    @Insert
    suspend fun insertDocument(document: ScannedDocumentEntity): Long

    @Insert
    suspend fun insertPages(pages: List<ScannedPageEntity>)

    @Update
    suspend fun updatePages(pages: List<ScannedPageEntity>)

    @Transaction
    suspend fun insertDocumentWithPages(document: ScannedDocumentEntity, pages: List<ScannedPageEntity>): Long {
        val documentId = insertDocument(document)
        insertPages(pages.map { it.copy(documentId = documentId) })
        return documentId
    }

    @Transaction
    @Query("SELECT * FROM scanned_documents ORDER BY createdAtMillis DESC")
    fun observeAllWithPages(): Flow<List<DocumentWithPages>>

    @Transaction
    @Query("SELECT * FROM scanned_documents WHERE id = :documentId")
    fun observeDocument(documentId: Long): Flow<DocumentWithPages?>

    @Query("UPDATE scanned_documents SET title = :title WHERE id = :documentId")
    suspend fun renameDocument(documentId: Long, title: String)

    @Query("UPDATE scanned_documents SET ocrStatus = :status WHERE id = :documentId")
    suspend fun updateOcrStatus(documentId: Long, status: String)

    @Query("UPDATE scanned_documents SET pageCount = :count WHERE id = :documentId")
    suspend fun updatePageCount(documentId: Long, count: Int)

    @Query("SELECT * FROM scanned_pages WHERE id = :pageId")
    suspend fun getPageById(pageId: Long): ScannedPageEntity?

    @Query("DELETE FROM scanned_pages WHERE id = :pageId")
    suspend fun deletePageById(pageId: Long)

    @Query("DELETE FROM scanned_documents WHERE id = :documentId")
    suspend fun deleteDocument(documentId: Long)
}
