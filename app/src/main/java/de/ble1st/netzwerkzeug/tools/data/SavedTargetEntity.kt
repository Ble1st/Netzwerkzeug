package de.ble1st.netzwerkzeug.tools.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** [toolType] is a plain discriminator string (e.g. "ping", "portscan", "wol") rather than three
 * separate tables — Ping/PortScan/WakeOnLan's saved-target shape (a label + a target string) is
 * identical, only the tool differs. */
@Entity(tableName = "saved_targets")
data class SavedTargetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val toolType: String,
    val label: String,
    val target: String,
    val lastUsedAtMillis: Long,
)
