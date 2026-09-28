package de.ble1st.netzwerkzeug.tools.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CaRootDao {

    @Insert
    suspend fun insert(entity: CaRootEntity): Long

    @Query("SELECT * FROM ca_root LIMIT 1")
    fun observe(): Flow<CaRootEntity?>

    @Query("SELECT * FROM ca_root LIMIT 1")
    suspend fun get(): CaRootEntity?

    @Query("DELETE FROM ca_root")
    suspend fun clear()
}
