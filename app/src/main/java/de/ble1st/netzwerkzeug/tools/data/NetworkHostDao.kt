package de.ble1st.netzwerkzeug.tools.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface NetworkHostDao {

    @Query("SELECT * FROM network_hosts WHERE subnetCidr = :subnetCidr")
    suspend fun getForSubnet(subnetCidr: String): List<NetworkHostEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(host: NetworkHostEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(hosts: List<NetworkHostEntity>)
}
