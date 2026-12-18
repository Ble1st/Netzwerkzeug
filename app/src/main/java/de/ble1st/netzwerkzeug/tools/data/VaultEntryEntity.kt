package de.ble1st.netzwerkzeug.tools.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** [encryptedPassword]/[iv] are always written and read together (see
 * [de.ble1st.netzwerkzeug.tools.crypto.VaultKeyProvider]'s AES/GCM contract) — never store or read
 * one without the other. */
@Entity(tableName = "vault_entries")
data class VaultEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val username: String,
    val encryptedPassword: ByteArray,
    val iv: ByteArray,
    val createdAtMillis: Long,
    val url: String = "",
    val notes: String = "",
    val category: String = "",
    /** 0 bedeutet: kein Ablaufdatum. */
    val expiresAtMillis: Long = 0,
)
