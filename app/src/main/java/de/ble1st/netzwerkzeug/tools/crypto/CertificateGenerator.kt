package de.ble1st.netzwerkzeug.tools.crypto

import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.io.StringWriter
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Date
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo
import org.bouncycastle.asn1.x509.BasicConstraints
import org.bouncycastle.asn1.x509.ExtendedKeyUsage
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.GeneralName
import org.bouncycastle.asn1.x509.GeneralNames
import org.bouncycastle.asn1.x509.KeyPurposeId
import org.bouncycastle.asn1.x509.KeyUsage
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.openssl.PEMKeyPair
import org.bouncycastle.openssl.PEMParser
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.bouncycastle.util.IPAddress
import org.bouncycastle.util.io.pem.PemObject
import org.bouncycastle.util.io.pem.PemWriter

enum class CertKeyAlgorithm(val label: String, val signatureAlgorithm: String) {
    RSA_2048("RSA 2048", "SHA256withRSA"),
    RSA_4096("RSA 4096", "SHA256withRSA"),
    EC_P256("EC P-256", "SHA256withECDSA"),
}

data class SelfSignedCertResult(val certPem: String, val privateKeyPem: String)

/**
 * Generates X.509 certificates + keypairs entirely locally — for internal test servers, homelab
 * services, IoT devices, not real CA-issued certificates. Two modes:
 * - **Self-signed** ([generateSelfSigned]): browsers will warn, as expected — there is no chain.
 * - **Signed by a locally generated root CA** ([generateRootCa] + [generateLeafSignedByCa]):
 *   install the root once on the target devices/browsers and every leaf it signs is trusted from
 *   then on, no more per-cert warnings.
 *
 * Deliberately **not** built from an AndroidKeyStore key, root included: that key can never be
 * exported, but the whole point of every key generated here — the root's too — is a private key
 * file the user can actually install on a different machine, or (for the root) needs to hand to
 * BouncyCastle's plain JCA signer rather than an opaque KeyStore-backed one — the opposite tradeoff
 * from [VaultKeyProvider], whose key must never leave the device.
 *
 * Key generation uses the platform's own [KeyPairGenerator] (Android's built-in provider already
 * does RSA/EC correctly) — BouncyCastle is only used for the things the platform has no public API
 * for at all: *building* an X.509 certificate structure and signing it, and building a PKCS#12
 * keystore file. The BC provider is passed explicitly to each builder
 * (`.setProvider(BouncyCastleProvider())`) rather than registered globally via
 * `Security.addProvider()`, since Android ships its own reduced provider already named "BC" and a
 * global registration under the same name can conflict with it.
 */
class CertificateGenerator {

    fun generateSelfSigned(
        commonName: String,
        sans: List<String>,
        validityDays: Int,
        keyAlgorithm: CertKeyAlgorithm,
    ): SelfSignedCertResult = buildCertificate(commonName, sans, validityDays, keyAlgorithm, issuer = null, isCa = false)

    /** A self-signed CA certificate: [BasicConstraints] CA=true, key usage restricted to
     * certificate/CRL signing, no SAN/EKU (those only make sense on the leafs it signs). */
    fun generateRootCa(commonName: String, validityDays: Int, keyAlgorithm: CertKeyAlgorithm): SelfSignedCertResult =
        buildCertificate(commonName, emptyList(), validityDays, keyAlgorithm, issuer = null, isCa = true)

    /** Issues a leaf certificate signed by a previously generated root ([caCertPem]/[caPrivateKeyPem],
     * as produced by [generateRootCa]) instead of self-signing. The signing algorithm is derived
     * from the *CA's* key type, not [keyAlgorithm] (which only governs the new leaf keypair) —
     * signing with e.g. an EC CA key requires an EC signature algorithm regardless of what key
     * type the leaf itself uses. */
    fun generateLeafSignedByCa(
        commonName: String,
        sans: List<String>,
        validityDays: Int,
        keyAlgorithm: CertKeyAlgorithm,
        caCertPem: String,
        caPrivateKeyPem: String,
    ): SelfSignedCertResult {
        val bcProvider = BouncyCastleProvider()
        val caCertificate = parseCertificatePem(caCertPem, bcProvider)
        val caPrivateKey = parsePrivateKeyPem(caPrivateKeyPem, bcProvider)
        return buildCertificate(
            commonName, sans, validityDays, keyAlgorithm,
            issuer = CaIssuer(caCertificate, caPrivateKey), isCa = false,
        )
    }

    /** Builds a PKCS#12 keystore (one private-key entry + its certificate chain of one) from a
     * PEM cert/key pair produced by any of the `generate*` functions above — for devices/browsers
     * that want a single importable file rather than separate cert/key PEMs. */
    fun exportPkcs12(certPem: String, privateKeyPem: String, password: CharArray, alias: String = "netzwerkzeug"): ByteArray {
        val bcProvider = BouncyCastleProvider()
        val certificate = parseCertificatePem(certPem, bcProvider)
        val privateKey = parsePrivateKeyPem(privateKeyPem, bcProvider)
        val keyStore = KeyStore.getInstance("PKCS12", bcProvider)
        keyStore.load(null, null)
        keyStore.setKeyEntry(alias, privateKey, password, arrayOf(certificate))
        return ByteArrayOutputStream().also { keyStore.store(it, password) }.toByteArray()
    }

    private data class CaIssuer(val certificate: X509Certificate, val privateKey: PrivateKey)

    private fun buildCertificate(
        commonName: String,
        sans: List<String>,
        validityDays: Int,
        keyAlgorithm: CertKeyAlgorithm,
        issuer: CaIssuer?,
        isCa: Boolean,
    ): SelfSignedCertResult {
        val keyPair = generateKeyPair(keyAlgorithm)
        val bcProvider = BouncyCastleProvider()

        val now = System.currentTimeMillis()
        val subject = X500Name("CN=$commonName")
        val issuerName = issuer?.let { JcaX509CertificateHolder(it.certificate).subject } ?: subject
        val serial = BigInteger(SERIAL_BITS, SecureRandom())

        val certBuilder = JcaX509v3CertificateBuilder(
            issuerName,
            serial,
            Date(now),
            Date(now + validityDays * MILLIS_PER_DAY),
            subject,
            keyPair.public,
        )

        // IP-literal SANs (for reaching a device by its LAN address) need GeneralName.iPAddress,
        // not dNSName — IPAddress.isValid is a pure string check, no DNS lookup involved.
        if (sans.isNotEmpty()) {
            val generalNames = GeneralNames(
                sans.map { entry ->
                    val type = if (IPAddress.isValid(entry)) GeneralName.iPAddress else GeneralName.dNSName
                    GeneralName(type, entry)
                }.toTypedArray(),
            )
            certBuilder.addExtension(Extension.subjectAlternativeName, false, generalNames)
        }

        certBuilder.addExtension(Extension.basicConstraints, true, BasicConstraints(isCa))
        certBuilder.addExtension(
            Extension.keyUsage,
            true,
            if (isCa) KeyUsage(KeyUsage.keyCertSign or KeyUsage.cRLSign) else KeyUsage(KeyUsage.digitalSignature or KeyUsage.keyEncipherment),
        )
        if (!isCa) {
            certBuilder.addExtension(
                Extension.extendedKeyUsage,
                false,
                ExtendedKeyUsage(arrayOf(KeyPurposeId.id_kp_serverAuth, KeyPurposeId.id_kp_clientAuth)),
            )
        }

        val signingKey = issuer?.privateKey ?: keyPair.private
        val signatureAlgorithm = issuer?.let { signatureAlgorithmFor(it.privateKey) } ?: keyAlgorithm.signatureAlgorithm
        val signer = JcaContentSignerBuilder(signatureAlgorithm)
            .setProvider(bcProvider)
            .build(signingKey)
        val certHolder = certBuilder.build(signer)
        val certificate = JcaX509CertificateConverter().setProvider(bcProvider).getCertificate(certHolder)

        return SelfSignedCertResult(
            certPem = toPem("CERTIFICATE", certificate.encoded),
            // .getEncoded() on a standard-provider PrivateKey is PKCS#8 DER — the correct pairing
            // for the "PRIVATE KEY" PEM label (as opposed to the older PKCS#1 "RSA PRIVATE KEY").
            privateKeyPem = toPem("PRIVATE KEY", keyPair.private.encoded),
        )
    }

    private fun signatureAlgorithmFor(privateKey: PrivateKey): String = when (privateKey.algorithm) {
        "EC", "ECDSA" -> "SHA256withECDSA"
        "RSA" -> "SHA256withRSA"
        else -> error("Nicht unterstützter CA-Schlüsseltyp: ${privateKey.algorithm}")
    }

    private fun parseCertificatePem(pem: String, bcProvider: BouncyCastleProvider): X509Certificate {
        PEMParser(StringReader(pem)).use { parser ->
            val holder = parser.readObject() as org.bouncycastle.cert.X509CertificateHolder
            return JcaX509CertificateConverter().setProvider(bcProvider).getCertificate(holder)
        }
    }

    private fun parsePrivateKeyPem(pem: String, bcProvider: BouncyCastleProvider): PrivateKey {
        PEMParser(StringReader(pem)).use { parser ->
            val keyInfo = when (val obj = parser.readObject()) {
                is PrivateKeyInfo -> obj
                is PEMKeyPair -> obj.privateKeyInfo
                else -> error("Nicht unterstütztes Private-Key-PEM-Format")
            }
            return JcaPEMKeyConverter().setProvider(bcProvider).getPrivateKey(keyInfo)
        }
    }

    private fun generateKeyPair(algorithm: CertKeyAlgorithm): KeyPair = when (algorithm) {
        CertKeyAlgorithm.RSA_2048 -> rsaKeyPair(2048)
        CertKeyAlgorithm.RSA_4096 -> rsaKeyPair(4096)
        CertKeyAlgorithm.EC_P256 -> {
            val generator = KeyPairGenerator.getInstance("EC")
            generator.initialize(ECGenParameterSpec("secp256r1"))
            generator.generateKeyPair()
        }
    }

    private fun rsaKeyPair(bits: Int): KeyPair {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(bits)
        return generator.generateKeyPair()
    }

    private fun toPem(type: String, bytes: ByteArray): String {
        val writer = StringWriter()
        PemWriter(writer).use { it.writeObject(PemObject(type, bytes)) }
        return writer.toString()
    }

    private companion object {
        const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000
        const val SERIAL_BITS = 64
    }
}
