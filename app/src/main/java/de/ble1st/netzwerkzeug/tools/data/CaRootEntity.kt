package de.ble1st.netzwerkzeug.tools.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Single-row table: at most one root CA exists at a time (matches the Zertifikatsgenerator's
 * "one optional root, used to sign leafs" UX — not a general-purpose CA store). Key material here
 * is a plain software keypair, not AndroidKeyStore-bound: the whole point of this feature is a
 * private key the user can install elsewhere, same tradeoff already documented on
 * [de.ble1st.netzwerkzeug.tools.crypto.CertificateGenerator]. */
@Entity(tableName = "ca_root")
data class CaRootEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val commonName: String,
    val certPem: String,
    val privateKeyPem: String,
    val createdAtMillis: Long,
)
