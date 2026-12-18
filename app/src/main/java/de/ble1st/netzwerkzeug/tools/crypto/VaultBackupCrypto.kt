package de.ble1st.netzwerkzeug.tools.crypto

import java.security.SecureRandom
import java.security.spec.KeySpec
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class VaultBackupEntry(
    val label: String,
    val username: String,
    val password: String,
    val url: String = "",
    val notes: String = "",
    val category: String = "",
    val expiresAtMillis: Long = 0,
)

@Serializable
private data class VaultBackupPayload(val entries: List<VaultBackupEntry>)

/**
 * Passphrase-protected export/import of the vault's *decrypted* entries — deliberately a
 * completely separate crypto path from [VaultKeyProvider]'s AndroidKeyStore key, which must never
 * leave the device and therefore can't back a portable file. Every export re-derives a fresh AES
 * key from the user's passphrase via PBKDF2 with a random per-export salt, and encrypts with a
 * random per-export IV — nothing here is device-bound, which is the whole point of a backup file
 * (restorable on a different device/reinstall, unlike the vault's own on-disk encryption).
 *
 * File format: `[salt (16 bytes)][iv (12 bytes)][AES/GCM ciphertext]` — self-contained, no separate
 * header/version needed for a v1 format.
 */
class VaultBackupCrypto {

    fun encrypt(entries: List<VaultBackupEntry>, passphrase: CharArray): ByteArray {
        val salt = ByteArray(SALT_LENGTH).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val plaintext = Json.encodeToString(VaultBackupPayload(entries)).toByteArray(Charsets.UTF_8)
        val ciphertext = cipher.doFinal(plaintext)
        return salt + cipher.iv + ciphertext
    }

    /** @throws javax.crypto.AEADBadTagException if [passphrase] is wrong or the file is corrupt —
     * GCM's authentication tag makes that indistinguishable, which is fine: both cases are "can't
     * restore this", not different user-facing outcomes. */
    fun decrypt(bytes: ByteArray, passphrase: CharArray): List<VaultBackupEntry> {
        require(bytes.size > SALT_LENGTH + IV_LENGTH) { "Ungültige Backup-Datei" }
        val salt = bytes.copyOfRange(0, SALT_LENGTH)
        val iv = bytes.copyOfRange(SALT_LENGTH, SALT_LENGTH + IV_LENGTH)
        val ciphertext = bytes.copyOfRange(SALT_LENGTH + IV_LENGTH, bytes.size)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv)) // nosemgrep
        val plaintext = cipher.doFinal(ciphertext)
        return Json.decodeFromString<VaultBackupPayload>(String(plaintext, Charsets.UTF_8)).entries
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray): SecretKeySpec {
        val spec: KeySpec = PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, KEY_BITS)
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    private companion object {
        const val SALT_LENGTH = 16
        const val IV_LENGTH = 12
        const val GCM_TAG_BITS = 128
        const val PBKDF2_ITERATIONS = 210_000
        const val KEY_BITS = 256
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
