package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.crypto.CertKeyAlgorithm
import de.ble1st.netzwerkzeug.tools.crypto.CertificateGenerator
import de.ble1st.netzwerkzeug.tools.crypto.CertificateImporter
import de.ble1st.netzwerkzeug.tools.crypto.CertificateStatusChecker
import de.ble1st.netzwerkzeug.tools.crypto.CsrGenerator
import de.ble1st.netzwerkzeug.tools.crypto.CsrResult
import de.ble1st.netzwerkzeug.tools.crypto.ImportedCertificate
import de.ble1st.netzwerkzeug.tools.crypto.SelfSignedCertResult
import de.ble1st.netzwerkzeug.tools.data.CaRoot
import de.ble1st.netzwerkzeug.tools.data.CaRootRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A generated root CA is always EC P-256 with a 10-year validity — its algorithm/lifetime aren't
 * exposed as pickers, unlike a leaf cert's: a root is created rarely and reused for a long time,
 * so the extra UI surface isn't worth it. */
private const val ROOT_CA_VALIDITY_DAYS = 3650
private val ROOT_CA_KEY_ALGORITHM = CertKeyAlgorithm.EC_P256

data class CertificateGeneratorUiState(
    val commonName: String = "",
    val sansText: String = "",
    val validityDaysText: String = "365",
    val keyAlgorithm: CertKeyAlgorithm = CertKeyAlgorithm.RSA_2048,
    val result: SelfSignedCertResult? = null,
    val error: String? = null,
    val caRoot: CaRoot? = null,
    val signWithCa: Boolean = false,
    val rootCaCommonName: String = "Connectias Root CA",
    val isCreatingRootCa: Boolean = false,
    val csr: CsrResult? = null,
    val imported: ImportedCertificate? = null,
    val importError: String? = null,
    val status: CertificateStatusChecker.Status? = null,
    val isCheckingStatus: Boolean = false,
) {
    val canGenerate: Boolean
        get() = commonName.isNotBlank() && validityDaysText.toIntOrNull()?.let { it > 0 } == true
}

class CertificateGeneratorViewModel constructor(
    private val generator: CertificateGenerator,
    private val caRootRepository: CaRootRepository,
    private val csrGenerator: CsrGenerator = CsrGenerator(),
    private val importer: CertificateImporter = CertificateImporter(),
    private val statusChecker: CertificateStatusChecker = CertificateStatusChecker(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(CertificateGeneratorUiState())
    val uiState: StateFlow<CertificateGeneratorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            caRootRepository.observe().collect { root ->
                _uiState.update { it.copy(caRoot = root, signWithCa = it.signWithCa && root != null) }
            }
        }
    }

    fun setCommonName(value: String) = _uiState.update { it.copy(commonName = value) }
    fun setSansText(value: String) = _uiState.update { it.copy(sansText = value) }
    fun setValidityDaysText(value: String) = _uiState.update { it.copy(validityDaysText = value) }
    fun setKeyAlgorithm(value: CertKeyAlgorithm) = _uiState.update { it.copy(keyAlgorithm = value) }
    fun setSignWithCa(value: Boolean) = _uiState.update { it.copy(signWithCa = value) }
    fun setRootCaCommonName(value: String) = _uiState.update { it.copy(rootCaCommonName = value) }

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    fun generate() {
        val state = _uiState.value
        val validityDays = state.validityDaysText.toIntOrNull() ?: return
        val sans = state.sansText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        try {
            val caRoot = state.caRoot
            val result = if (state.signWithCa && caRoot != null) {
                generator.generateLeafSignedByCa(
                    state.commonName, sans, validityDays, state.keyAlgorithm,
                    caRoot.certPem, caRoot.privateKeyPem,
                )
            } else {
                generator.generateSelfSigned(state.commonName, sans, validityDays, state.keyAlgorithm)
            }
            _uiState.update { it.copy(result = result, error = null) }
        } catch (e: Exception) {
            _uiState.update { it.copy(error = e.message ?: e.javaClass.simpleName) }
        }
    }

    fun createRootCa() {
        val name = _uiState.value.rootCaCommonName
        if (name.isBlank()) return
        _uiState.update { it.copy(isCreatingRootCa = true) }
        viewModelScope.launch {
            try {
                caRootRepository.create(name, ROOT_CA_VALIDITY_DAYS, ROOT_CA_KEY_ALGORITHM)
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.message ?: e.javaClass.simpleName) }
            }
            _uiState.update { it.copy(isCreatingRootCa = false) }
        }
    }

    fun deleteRootCa() {
        viewModelScope.launch {
            caRootRepository.delete()
            _uiState.update { it.copy(signWithCa = false) }
        }
    }


    /** Erzeugt einen PKCS#10-Antrag; der private Schlüssel bleibt passend dazu im Ergebnis. */
    fun generateCsr() {
        val state = _uiState.value
        if (!state.canGenerate) return
        val sans = state.sansText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        runCatching { csrGenerator.generate(state.commonName, sans, state.keyAlgorithm) }
            .onSuccess { _uiState.update { st -> st.copy(csr = it, error = null) } }
            .onFailure { e -> _uiState.update { st -> st.copy(error = e.message ?: e.javaClass.simpleName) } }
    }

    fun importPemText(text: String) {
        if (text.isBlank()) return
        runCatching { importer.importPem(text) }
            .onSuccess { imported ->
                _uiState.update { it.copy(imported = imported, importError = null, status = null) }
            }
            .onFailure { e ->
                _uiState.update { it.copy(imported = null, importError = e.message ?: e.javaClass.simpleName) }
            }
    }

    fun importPkcs12(bytes: ByteArray, password: String) {
        runCatching { importer.importPkcs12(bytes, password.toCharArray()) }
            .onSuccess { imported ->
                _uiState.update { it.copy(imported = imported, importError = null, status = null) }
            }
            .onFailure { e ->
                _uiState.update { it.copy(imported = null, importError = e.message ?: e.javaClass.simpleName) }
            }
    }

    fun clearImported() = _uiState.update { it.copy(imported = null, importError = null, status = null) }

    /** Fragt OCSP bzw. die CRL ab; Aussteller ist die eigene Root-CA, falls vorhanden. */
    fun checkStatus() {
        val state = _uiState.value
        val certPem = state.imported?.certPem ?: state.result?.certPem ?: return
        val issuerPem = state.caRoot?.certPem
        _uiState.update { it.copy(isCheckingStatus = true) }
        viewModelScope.launch {
            val status = runCatching { statusChecker.check(certPem, issuerPem) }
                .getOrElse { e ->
                    CertificateStatusChecker.Status(null, "–", e.message ?: e.javaClass.simpleName)
                }
            _uiState.update { it.copy(status = status, isCheckingStatus = false) }
        }
    }

    /** Synchronous like [generate] — same tradeoff, key generation/signing is fast enough not to
     * need a coroutine dispatch. */
    fun exportPkcs12(password: String): ByteArray? {
        val result = _uiState.value.result ?: return null
        return try {
            generator.exportPkcs12(result.certPem, result.privateKeyPem, password.toCharArray())
        } catch (e: Exception) {
            _uiState.update { it.copy(error = e.message ?: e.javaClass.simpleName) }
            null
        }
    }
}
