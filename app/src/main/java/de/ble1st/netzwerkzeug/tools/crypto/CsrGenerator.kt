package de.ble1st.netzwerkzeug.tools.crypto

import org.bouncycastle.asn1.DERSet
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.ExtensionsGenerator
import org.bouncycastle.asn1.x509.GeneralName
import org.bouncycastle.asn1.x509.GeneralNames
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequestBuilder
import java.io.StringWriter
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import org.bouncycastle.util.io.pem.PemObject
import org.bouncycastle.util.io.pem.PemWriter

data class CsrResult(val csrPem: String, val privateKeyPem: String)

/**
 * Erzeugt einen PKCS#10-Zertifikatsantrag (CSR) samt passendem Schlüsselpaar — für den Fall, dass
 * die eigentliche CA woanders läuft (Unternehmens-CA, ACME, Testumgebung) und nur der Antrag von
 * diesem Gerät kommen soll. Es wird nichts signiert; der CSR enthält nur den öffentlichen Schlüssel.
 */
class CsrGenerator {

    private companion object {
        const val CSR_LABEL_CSR = "CERTIFICATE REQUEST"
        const val PKCS8_LABEL = "PRIVATE KEY"
    }

    fun generate(commonName: String, sans: List<String>, keyAlgorithm: CertKeyAlgorithm): CsrResult {
        val keyPair = generateKeyPair(keyAlgorithm)
        val subject = X500Name("CN=$commonName")
        val builder = JcaPKCS10CertificationRequestBuilder(subject, keyPair.public)
        if (sans.isNotEmpty()) {
            val names = GeneralNames(
                sans.map { entry ->
                    // Eine IP-Adresse als dNSName wäre ungültig; die Prüfung ist reiner Text.
                    val type = if (isIpLiteral(entry)) GeneralName.iPAddress else GeneralName.dNSName
                    GeneralName(type, entry)
                }.toTypedArray(),
            )
            val extensions = ExtensionsGenerator().apply {
                addExtension(Extension.subjectAlternativeName, false, names)
            }.generate()
            builder.addAttribute(PKCSObjectIdentifiers.pkcs_9_at_extensionRequest, DERSet(extensions))
        }
        val signer = JcaContentSignerBuilder(keyAlgorithm.signatureAlgorithm)
            .setProvider(org.bouncycastle.jce.provider.BouncyCastleProvider())
            .build(keyPair.private)
        val csr = builder.build(signer)
        return CsrResult(
            csrPem = toPem(CSR_LABEL_CSR, csr.encoded),
            // PKCS#8-DER des erzeugten Schlüssels; das PEM-Label setzt der PemWriter selbst zusammen.
            privateKeyPem = toPem(PKCS8_LABEL, keyPair.private.encoded),
        )
    }

    private fun toPem(label: String, der: ByteArray): String =
        StringWriter().also { out -> PemWriter(out).use { it.writeObject(PemObject(label, der)) } }.toString()

    private fun isIpLiteral(value: String): Boolean =
        Regex("""^\d{1,3}(\.\d{1,3}){3}$""").matches(value) || (':' in value)

    private fun generateKeyPair(algorithm: CertKeyAlgorithm): KeyPair = when (algorithm) {
        CertKeyAlgorithm.RSA_2048 -> KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        CertKeyAlgorithm.RSA_4096 -> KeyPairGenerator.getInstance("RSA").apply { initialize(4096) }.generateKeyPair()
        CertKeyAlgorithm.EC_P256 -> KeyPairGenerator.getInstance("EC")
            .apply { initialize(ECGenParameterSpec("secp256r1"), SecureRandom()) }
            .generateKeyPair()
    }
}
