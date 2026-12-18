package de.ble1st.netzwerkzeug.tools.crypto

import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.ocsp.BasicOCSPResp
import org.bouncycastle.cert.ocsp.CertificateID
import org.bouncycastle.cert.ocsp.OCSPReqBuilder
import org.bouncycastle.cert.ocsp.OCSPResp
import org.bouncycastle.cert.ocsp.RevokedStatus
import org.bouncycastle.cert.ocsp.UnknownStatus
import org.bouncycastle.cert.ocsp.jcajce.JcaCertificateID
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.openssl.PEMParser
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter
import org.bouncycastle.operator.jcajce.JcaContentVerifierProviderBuilder
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo
import java.io.ByteArrayInputStream
import java.io.StringReader
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.CertificateFactory
import java.security.cert.X509CRL
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Was aus einer importierten Datei bzw. einem eingefügten PEM-Text herauskommt. */
data class ImportedCertificate(
    val certPem: String,
    val privateKeyPem: String?,
    val details: CertificateDetails,
)

data class CertificateDetails(
    val subject: String,
    val issuer: String,
    val validFrom: String,
    val validUntil: String,
    val expiresInDays: Long,
    val sans: List<String>,
    val keyInfo: String,
    val signatureAlgorithm: String,
    val sha256Fingerprint: String,
    val isCa: Boolean,
    val crlUrls: List<String>,
    val ocspUrls: List<String>,
    val selfSigned: Boolean,
)

/**
 * Liest vorhandene Zertifikate und Schlüssel ein — PEM (Zertifikat und/oder PKCS#8-Schlüssel in
 * einer Datei, auch mehrere Blöcke) sowie PKCS#12 mit Passwort. Es wird nichts gespeichert: der
 * Import dient zum Ansehen, Prüfen und Weitergeben.
 */
class CertificateImporter {

    private val bcProvider = BouncyCastleProvider()

    /** Nimmt beliebigen PEM-Text und liest Zertifikate plus optional den ersten privaten Schlüssel. */
    fun importPem(text: String): ImportedCertificate {
        val material = readPemObjects(text)
        require(!material.encryptedKey) {
            "Verschlüsselter Schlüssel: bitte die PKCS#12-Datei mit Passwort importieren"
        }
        val cert = material.certificate ?: error("Kein Zertifikat im Text gefunden")
        return ImportedCertificate(
            certPem = toPem(LABEL_CERT, cert.encoded),
            privateKeyPem = material.privateKey?.let { toPem(LABEL_PKCS8, it.encoded) },
            details = describe(cert),
        )
    }

    private data class PemMaterial(
        val certificate: X509Certificate?,
        val privateKey: PrivateKey?,
        val encryptedKey: Boolean,
    )

    /** Liest alle PEM-Blöcke; das erste Zertifikat und der erste Schlüssel zählen. */
    private fun readPemObjects(text: String): PemMaterial {
        var certificate: X509Certificate? = null
        var privateKey: PrivateKey? = null
        var encryptedKey = false
        PEMParser(StringReader(text)).use { parser ->
            generateSequence { parser.readObject() }.forEach { obj ->
                when (obj) {
                    is X509CertificateHolder -> certificate = certificate ?: toCertificate(obj)
                    is org.bouncycastle.asn1.pkcs.PrivateKeyInfo ->
                        privateKey = privateKey ?: JcaPEMKeyConverter().setProvider(bcProvider).getPrivateKey(obj)
                    is PKCS8EncryptedPrivateKeyInfo -> encryptedKey = true
                    else -> Unit
                }
            }
        }
        return PemMaterial(certificate, privateKey, encryptedKey)
    }

    private fun toCertificate(holder: X509CertificateHolder): X509Certificate =
        JcaX509CertificateConverter().setProvider(bcProvider).getCertificate(holder)

    /** Liest eine PKCS#12-Datei (Zertifikat, Kette und privater Schlüssel) mit Passwort. */
    fun importPkcs12(bytes: ByteArray, password: CharArray): ImportedCertificate {
        val keyStore = KeyStore.getInstance("PKCS12", bcProvider)
        keyStore.load(ByteArrayInputStream(bytes), password)
        val alias = keyStore.aliases().toList().firstOrNull { keyStore.isKeyEntry(it) }
            ?: error("Kein Schlüsseleintrag in der PKCS#12-Datei")
        val certificate = keyStore.getCertificate(alias) as? X509Certificate
            ?: error("Kein Zertifikat zum Schlüssel in der PKCS#12-Datei")
        val key = keyStore.getKey(alias, password) as? PrivateKey
        return ImportedCertificate(
            certPem = toPem(LABEL_CERT, certificate.encoded),
            privateKeyPem = key?.let { toPem(LABEL_PKCS8, it.encoded) },
            details = describe(certificate),
        )
    }

    fun describe(certificate: X509Certificate): CertificateDetails {
        val keyInfo = buildString {
            append(certificate.publicKey.algorithm)
            when (val key = certificate.publicKey) {
                is java.security.interfaces.RSAPublicKey -> append(" ${key.modulus.bitLength()} Bit")
                is java.security.interfaces.ECPublicKey -> append(" (${key.params.curve.field.fieldSize} Bit)")
            }
        }
        val urls = certificate.getExtensionValue(Extension.authorityInfoAccess.id).asUrls() +
            certificate.getExtensionValue(Extension.cRLDistributionPoints.id).asUrls()
        return CertificateDetails(
            subject = certificate.subjectX500Principal.name,
            issuer = certificate.issuerX500Principal.name,
            validFrom = format(certificate.notBefore),
            validUntil = format(certificate.notAfter),
            expiresInDays = (certificate.notAfter.time - System.currentTimeMillis()) / 86_400_000L,
            sans = certificate.subjectAlternativeNames.orEmpty().mapNotNull { it.getOrNull(1)?.toString() },
            keyInfo = keyInfo,
            signatureAlgorithm = certificate.sigAlgName,
            sha256Fingerprint = java.security.MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
                .joinToString(":") { "%02X".format(it) },
            isCa = certificate.basicConstraints >= 0,
            crlUrls = certificate.getExtensionValue(Extension.cRLDistributionPoints.id).asUrls(),
            ocspUrls = certificate.getExtensionValue(Extension.authorityInfoAccess.id).asUrls(),
            selfSigned = certificate.subjectX500Principal == certificate.issuerX500Principal,
        )
    }

    private fun format(date: Date): String = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY).format(date)

    private fun ByteArray?.extensionValue(oid: org.bouncycastle.asn1.ASN1ObjectIdentifier): ByteArray? {
        if (this == null) return null
        return runCatching { org.bouncycastle.asn1.ASN1OctetString.getInstance(this).octets }.getOrNull()
    }

    /**
     * Zieht URLs aus einem Erweiterungswert. Die DER-Struktur wird dafür nicht vollständig
     * geparst: AIA- und CRL-Verteilungspunkte enthalten die URLs als ASCII, ein Muster reicht und
     * ist robuster gegenüber den Varianten der beiden Erweiterungen.
     */
    private fun ByteArray?.asUrls(): List<String> {
        if (this == null) return emptyList()
        return Regex("""https?://[A-Za-z0-9._~:/?#\[\]@!$&'()*+,;=%+-]+""")
            .findAll(String(this, Charsets.ISO_8859_1))
            .map { it.value.trimEnd('.', ',', ')') }
            .distinct()
            .toList()
    }

    private fun toPem(type: String, der: ByteArray): String {
        val base64 = java.util.Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(der)
        return "-----BEGIN $type-----\n$base64\n-----END $type-----\n"
    }

    companion object {
        private const val LABEL_CERT = "CERTIFICATE"
        private const val LABEL_PKCS8 = "PRIVATE KEY"

        /** Für [CertificateStatusChecker], damit beide denselben Parser nutzen. */
        fun parseCertificate(pem: String): X509Certificate =
            CertificateFactory.getInstance("X.509").generateCertificate(pem.byteInputStream()) as X509Certificate
    }
}

/**
 * Prüft, ob ein Zertifikat zurückgezogen wurde: zuerst OCSP (AIA-Eintrag), sonst die CRL aus dem
 * CRLDistributionPoints-Eintrag. Beide Wege sind rein lesend und brauchen genau eine Anfrage.
 * Ohne Ausstellerzertifikat ist keine OCSP-Anfrage möglich (die braucht den Aussteller-Hash).
 */
class CertificateStatusChecker {

    /** Ergebnis einer Zurückziehungsprüfung; [revoked] ist null, wenn nichts erreichbar war. */
    data class Status(val revoked: Boolean?, val source: String, val detail: String)

    private val bcProvider = BouncyCastleProvider()

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    fun check(certPem: String, issuerPem: String?): Status {
        val leaf = CertificateImporter.parseCertificate(certPem)
        val issuer = issuerPem?.let { CertificateImporter.parseCertificate(it) }
        val details = CertificateImporter().describe(leaf)
        if (issuer != null) {
            details.ocspUrls.firstOrNull()?.let { url ->
                runCatching { ocsp(leaf, issuer, url) }.getOrNull()?.let { return it }
            }
        }
        details.crlUrls.firstOrNull()?.let { url ->
            runCatching { crl(leaf, issuer, url) }.getOrNull()?.let { return it }
        }
        return Status(
            revoked = null,
            source = "–",
            detail = "Weder OCSP-Antwort noch CRL erreichbar (oder kein Endpunkt im Zertifikat eingetragen).",
        )
    }

    private fun ocsp(leaf: X509Certificate, issuer: X509Certificate, url: String): Status {
        val request = OCSPReqBuilder().apply {
            addRequest(
                JcaCertificateID(
                    JcaDigestCalculatorProviderBuilder().setProvider(bcProvider).build().get(CertificateID.HASH_SHA1),
                    issuer,
                    leaf.serialNumber,
                ),
            )
        }.build()
        val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/ocsp-request")
            setRequestProperty("Accept", "application/ocsp-response")
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        val responseBytes = connection.outputStream.use { out ->
            out.write(request.encoded)
            out.flush()
            connection.inputStream.use { it.readBytes() }
        }
        val response = OCSPResp(responseBytes)
        require(response.status == OCSPResp.SUCCESSFUL) { "OCSP-Status ${response.status}" }
        val basic = response.responseObject as BasicOCSPResp
        val single = basic.responses.firstOrNull() ?: error("Leere OCSP-Antwort")
        val signatureOk = basic.certs.orEmpty().any { holder ->
            runCatching { basic.isSignatureValid(verifier(holder)) }.getOrDefault(false)
        }
        val state = single.certStatus
        val detail = when (state) {
            is RevokedStatus -> "Zurückgezogen am " + SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY)
                .format(state.revocationTime)
            is UnknownStatus -> "Der Antwortende kennt das Zertifikat nicht"
            else -> "Nicht zurückgezogen"
        } + " (OCSP, Signatur ${if (signatureOk) "geprüft" else "nicht geprüft"})"
        return Status(revoked = state is RevokedStatus, source = "OCSP", detail = detail)
    }

    private fun verifier(holder: X509CertificateHolder) =
        JcaContentVerifierProviderBuilder().setProvider(bcProvider).build(holder)

    private fun crl(leaf: X509Certificate, issuer: X509Certificate?, url: String): Status {
        val bytes = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", "Netzwerkzeug-Zertifikatspruefung")
        }.inputStream.use { it.readBytes() }
        val crl = CertificateFactory.getInstance("X.509")
            .generateCRL(ByteArrayInputStream(bytes)) as X509CRL
        val verified = if (issuer == null) false else runCatching { crl.verify(issuer.publicKey) }.isSuccess
        val revoked = crl.isRevoked(leaf)
        val detail = if (revoked) {
            "Zertifikat steht in der Sperrliste (Stand ${crl.thisUpdate})"
        } else {
            "Nicht gesperrt (CRL-Stand ${crl.thisUpdate}, Signatur ${if (verified) "geprüft" else "nicht geprüft"})"
        }
        return Status(revoked = revoked, source = "CRL", detail = detail)
    }

    private companion object {
        const val TIMEOUT_MS = 8_000
    }
}
