package de.ble1st.netzwerkzeug.tools.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One row per host ever seen on a given subnet — not a snapshot-per-scan log, which would grow
 * unbounded. [lastSeenAtMillis] is what a fresh scan updates; comparing "was this row touched by
 * the scan that just finished" is how [de.ble1st.netzwerkzeug.tools.net.NetworkScanHistoryRepository]
 * derives new/vanished hosts without a separate history table. */
@Entity(
    tableName = "network_hosts",
    indices = [Index(value = ["subnetCidr", "ipAddress"], unique = true)],
)
data class NetworkHostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subnetCidr: String,
    val ipAddress: String,
    val hostname: String?,
    val firstSeenAtMillis: Long,
    val lastSeenAtMillis: Long,
    val reachableVia: String,
)
