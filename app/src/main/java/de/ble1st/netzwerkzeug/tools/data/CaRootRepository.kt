package de.ble1st.netzwerkzeug.tools.data

import de.ble1st.netzwerkzeug.tools.crypto.CertKeyAlgorithm
import de.ble1st.netzwerkzeug.tools.crypto.CertificateGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class CaRoot(
    val id: Long,
    val commonName: String,
    val certPem: String,
    val privateKeyPem: String,
    val createdAtMillis: Long,
)

/** [CaRootEntity] is a single-row table: at most one root CA exists at a time, matching the
 * Zertifikatsgenerator's "one optional root, used to sign leafs" UX. Creating a new one replaces
 * whatever root existed before. */
class CaRootRepository constructor(
    private val dao: CaRootDao,
    private val generator: CertificateGenerator,
) {
    fun observe(): Flow<CaRoot?> = dao.observe().map { it?.toDomain() }

    suspend fun create(commonName: String, validityDays: Int, keyAlgorithm: CertKeyAlgorithm): CaRoot =
        withContext(Dispatchers.Default) {
            val result = generator.generateRootCa(commonName, validityDays, keyAlgorithm)
            val createdAtMillis = System.currentTimeMillis()
            dao.clear()
            val id = dao.insert(
                CaRootEntity(
                    commonName = commonName,
                    certPem = result.certPem,
                    privateKeyPem = result.privateKeyPem,
                    createdAtMillis = createdAtMillis,
                ),
            )
            CaRoot(id, commonName, result.certPem, result.privateKeyPem, createdAtMillis)
        }

    suspend fun delete() = dao.clear()

    private fun CaRootEntity.toDomain() = CaRoot(id, commonName, certPem, privateKeyPem, createdAtMillis)
}
