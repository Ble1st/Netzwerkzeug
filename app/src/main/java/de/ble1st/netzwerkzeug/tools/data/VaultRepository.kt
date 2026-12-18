package de.ble1st.netzwerkzeug.tools.data

import de.ble1st.netzwerkzeug.tools.crypto.EncryptedBlob
import de.ble1st.netzwerkzeug.tools.crypto.VaultBackupCrypto
import de.ble1st.netzwerkzeug.tools.crypto.VaultBackupEntry
import de.ble1st.netzwerkzeug.tools.crypto.VaultKeyProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Never carries a decrypted password — only [VaultRepository.revealPassword] ever produces one,
 * on demand, for exactly as long as the caller needs it. */
/** Die optionalen Felder eines Eintrags – gebündelt, damit die Signaturen kurz bleiben. */
data class VaultFields(
    val url: String = "",
    val notes: String = "",
    val category: String = "",
    /** 0 bedeutet: kein Ablaufdatum. */
    val expiresAtMillis: Long = 0,
)

data class VaultEntry(
    val id: Long,
    val label: String,
    val username: String,
    val createdAtMillis: Long,
    val url: String = "",
    val notes: String = "",
    val category: String = "",
    val expiresAtMillis: Long = 0,
)

/** Sole owner of vault I/O — every encrypt/decrypt of a stored password goes through here, same
 * "one repository = one I/O owner" convention as
 * [de.ble1st.netzwerkzeug.scanner.data.ScanRepository]. */
class VaultRepository constructor(
    private val dao: VaultDao,
    private val keyProvider: VaultKeyProvider,
    private val backupCrypto: VaultBackupCrypto,
) {
    fun observeEntries(): Flow<List<VaultEntry>> = dao.observeAll().map { entities ->
        entities.map {
            VaultEntry(
                id = it.id,
                label = it.label,
                username = it.username,
                createdAtMillis = it.createdAtMillis,
                url = it.url,
                notes = it.notes,
                category = it.category,
                expiresAtMillis = it.expiresAtMillis,
            )
        }
    }

    suspend fun addEntry(
        label: String,
        username: String,
        password: String,
        fields: VaultFields = VaultFields(),
    ) {
        withContext(Dispatchers.Default) {
            val blob = keyProvider.encrypt(password.toByteArray(Charsets.UTF_8))
            dao.insert(
                VaultEntryEntity(
                    label = label,
                    username = username,
                    encryptedPassword = blob.ciphertext,
                    iv = blob.iv,
                    createdAtMillis = System.currentTimeMillis(),
                    url = fields.url,
                    notes = fields.notes,
                    category = fields.category,
                    expiresAtMillis = fields.expiresAtMillis,
                ),
            )
        }
    }

    /** [password] `null` keeps the entry's existing encrypted password unchanged — the edit
     * dialog leaves its password field blank rather than re-revealing/re-typing it every time. */
    suspend fun updateEntry(
        id: Long,
        label: String,
        username: String,
        password: String?,
        fields: VaultFields = VaultFields(),
    ) {
        withContext(Dispatchers.Default) {
            val existing = dao.getById(id) ?: return@withContext
            val (encryptedPassword, iv) = if (password != null) {
                val blob = keyProvider.encrypt(password.toByteArray(Charsets.UTF_8))
                blob.ciphertext to blob.iv
            } else {
                existing.encryptedPassword to existing.iv
            }
            dao.update(
                existing.copy(
                    label = label,
                    username = username,
                    encryptedPassword = encryptedPassword,
                    iv = iv,
                    url = fields.url,
                    notes = fields.notes,
                    category = fields.category,
                    expiresAtMillis = fields.expiresAtMillis,
                ),
            )
        }
    }

    suspend fun revealPassword(id: Long): String? = withContext(Dispatchers.Default) {
        val entity = dao.getById(id) ?: return@withContext null
        val plaintext = keyProvider.decrypt(EncryptedBlob(entity.iv, entity.encryptedPassword))
        String(plaintext, Charsets.UTF_8)
    }

    suspend fun deleteEntry(id: Long) {
        dao.delete(id)
    }

    /** Portable, passphrase-encrypted snapshot of every entry's plaintext password — entirely
     * separate from [keyProvider]'s device-bound AndroidKeyStore key (see [VaultBackupCrypto]). */
    suspend fun exportEncrypted(passphrase: CharArray): ByteArray = withContext(Dispatchers.Default) {
        val backupEntries = dao.getAll().map { entity ->
            val plaintext = keyProvider.decrypt(EncryptedBlob(entity.iv, entity.encryptedPassword))
            VaultBackupEntry(
                label = entity.label,
                username = entity.username,
                password = String(plaintext, Charsets.UTF_8),
                url = entity.url,
                notes = entity.notes,
                category = entity.category,
                expiresAtMillis = entity.expiresAtMillis,
            )
        }
        backupCrypto.encrypt(backupEntries, passphrase)
    }

    /** Inserts every entry from the backup as a new row — does not overwrite/merge with existing
     * entries by label, so re-importing the same backup twice produces duplicates the user can
     * see and delete, rather than silently guessing which of two same-labeled entries should win. */
    suspend fun importEncrypted(bytes: ByteArray, passphrase: CharArray): Int = withContext(Dispatchers.Default) {
        val entries = backupCrypto.decrypt(bytes, passphrase)
        entries.forEach { entry ->
            addEntry(
                label = entry.label,
                username = entry.username,
                password = entry.password,
                fields = VaultFields(entry.url, entry.notes, entry.category, entry.expiresAtMillis),
            )
        }
        entries.size
    }
}
