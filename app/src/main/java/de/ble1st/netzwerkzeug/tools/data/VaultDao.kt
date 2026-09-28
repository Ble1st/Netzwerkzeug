package de.ble1st.netzwerkzeug.tools.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {

    @Insert
    suspend fun insert(entry: VaultEntryEntity): Long

    @Update
    suspend fun update(entry: VaultEntryEntity)

    @Query("SELECT * FROM vault_entries ORDER BY label")
    fun observeAll(): Flow<List<VaultEntryEntity>>

    /** One-shot bulk read for [de.ble1st.netzwerkzeug.tools.data.VaultRepository.exportEncrypted] —
     * everything else goes through [observeAll]. */
    @Query("SELECT * FROM vault_entries ORDER BY label")
    suspend fun getAll(): List<VaultEntryEntity>

    @Query("SELECT * FROM vault_entries WHERE id = :id")
    suspend fun getById(id: Long): VaultEntryEntity?

    @Query("DELETE FROM vault_entries WHERE id = :id")
    suspend fun delete(id: Long)
}
