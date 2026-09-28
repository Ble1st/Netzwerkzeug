package de.ble1st.netzwerkzeug.tools.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedTargetDao {

    @Query("SELECT * FROM saved_targets WHERE toolType = :toolType ORDER BY lastUsedAtMillis DESC")
    fun observeForTool(toolType: String): Flow<List<SavedTargetEntity>>

    @Insert
    suspend fun insert(entity: SavedTargetEntity): Long

    @Query("UPDATE saved_targets SET lastUsedAtMillis = :timestampMillis WHERE id = :id")
    suspend fun touch(id: Long, timestampMillis: Long)

    @Query("DELETE FROM saved_targets WHERE id = :id")
    suspend fun delete(id: Long)
}
