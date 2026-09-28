package de.ble1st.netzwerkzeug.audit.checks

import de.ble1st.netzwerkzeug.audit.AuditCheck
import de.ble1st.netzwerkzeug.audit.AuditTarget
import de.ble1st.netzwerkzeug.audit.Finding
import de.ble1st.netzwerkzeug.audit.Severity
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.tools.net.TlsInspector

/**
 * Bewertet einen TLS-Port mit dem vorhandenen [TlsInspector]: ein Handshake zum Auslesen der Kette
 * plus je ein Handshake pro Protokollversion. Mehr Verbindungen braucht es nicht.
 *
 * Grenze: Android bietet TLS 1.0/1.1 teils selbst nicht mehr an – dann meldet der Inspector „vom
 * Gerät nicht unterstützt“, und das landet als Info im Bericht statt als „Server lehnt ab“.
 */
class TlsAuditCheck(private val inspector: TlsInspector) {

    suspend fun check(target: AuditTarget, port: Int): List<Finding> {
        val findings = mutableListOf<Finding>()
        fun add(sev: Severity, title: String, detail: String, rec: String? = null) {
            findings += Finding(AuditCheck.TLS, sev, "[$port] $title", detail, rec)
        }
        val sni = target.hostName
        TLog.i(TAG, "TLS ${target.ip}:$port (SNI=${sni ?: "–"})")
        val chain = inspector.inspect(target.ip, port, sni)
        if (chain.error != null) {
            TLog.w(TAG, "TLS-Handshake ${target.ip}:$port fehlgeschlagen: ${chain.error}")
            add(Severity.INFO, "Kein TLS-Handshake möglich", chain.error)
            return findings
        }
        TLog.i(TAG, "TLS ${target.ip}:$port → ${chain.negotiatedProtocol} ${chain.negotiatedCipherSuite}, trusted=${chain.trusted}, hostname=${chain.hostnameMatches}")

        // --- Zertifikat ---
        val leaf = chain.chain.firstOrNull()
        if (leaf != null) {
            val selfSigned = chain.chain.size == 1 && leaf.subject == leaf.issuer
            when {
                leaf.isExpired -> add(Severity.HIGH, "Zertifikat abgelaufen", "Gültig bis ${leaf.validUntil}.", "Zertifikat erneuern (z. B. automatisiert per ACME/Let's Encrypt).")
                leaf.expiresInDays < 14 -> add(Severity.MEDIUM, "Zertifikat läuft in ${leaf.expiresInDays} Tagen ab", "Gültig bis ${leaf.validUntil}.", "Erneuerung prüfen bzw. automatisieren.")
                leaf.expiresInDays < 30 -> add(Severity.LOW, "Zertifikat läuft in ${leaf.expiresInDays} Tagen ab", "Gültig bis ${leaf.validUntil}.", "Erneuerung einplanen.")
                else -> add(Severity.OK, "Zertifikat gültig", "Noch ${leaf.expiresInDays} Tage (bis ${leaf.validUntil}).")
            }
            if (chain.trusted == false) {
                val sev = if (target.isPrivate) Severity.LOW else Severity.MEDIUM
                add(sev, if (selfSigned) "Selbstsigniertes Zertifikat" else "Zertifikatskette nicht vertrauenswürdig",
                    chain.trustError ?: "Die Kette lässt sich nicht gegen den System-Trust-Store prüfen.",
                    if (target.isPrivate) "Im LAN: eigene CA verteilen oder ein öffentliches Zertifikat nutzen." else "Zertifikat einer öffentlichen CA verwenden und die vollständige Kette (inkl. Zwischenzertifikate) ausliefern.")
            } else if (chain.trusted == true) {
                add(Severity.OK, "Kette vertrauenswürdig", "Aussteller: ${leaf.issuer}")
            }
            if (chain.hostnameMatches == false && sni != null) {
                add(Severity.MEDIUM, "Hostname passt nicht zum Zertifikat", "„$sni“ steht nicht in den SANs (${leaf.subjectAlternativeNames.joinToString().ifEmpty { "keine" }}).",
                    "Zertifikat mit passendem SAN ausstellen.")
            }
            val bits = leaf.publicKeyBits
            if (leaf.publicKeyAlgorithm == "RSA" && bits != null && bits < 2048) {
                add(Severity.HIGH, "RSA-Schlüssel zu kurz ($bits Bit)", "Unter 2048 Bit gilt als unsicher.", "Neuen Schlüssel mit mindestens 2048 (besser 3072) Bit oder ECDSA P-256 erzeugen.")
            }
            if (leaf.signatureAlgorithm.contains("SHA1", ignoreCase = true) || leaf.signatureAlgorithm.contains("MD5", ignoreCase = true)) {
                add(Severity.MEDIUM, "Schwacher Signaturalgorithmus", leaf.signatureAlgorithm, "Zertifikat mit SHA-256 oder besser neu ausstellen.")
            }
        }

        // --- Ausgehandelte Cipher ---
        chain.negotiatedCipherSuite?.let { suite ->
            weakCipherReason(suite)?.let { (sev, why) ->
                add(sev, "Schwache Cipher-Suite ausgehandelt", "$suite – $why", "Nur AEAD-Suites (AES-GCM, ChaCha20-Poly1305) mit ECDHE anbieten.")
            }
        }

        // --- Protokollversionen ---
        val protocols = inspector.inspectProtocolSupport(target.ip, port, sni)
        TLog.i(TAG, "TLS-Protokolle ${target.ip}:$port → " + protocols.joinToString { "${it.protocol}=${if (it.supported) "ja" else "nein"}" })
        val supported = protocols.filter { it.supported }.map { it.protocol }.toSet()
        val untestable = protocols.filter { !it.supported && it.detail == "vom Gerät nicht unterstützt" }.map { it.protocol }
        if ("TLSv1" in supported || "TLSv1.1" in supported) {
            add(Severity.MEDIUM, "Veraltete TLS-Versionen aktiv", "Server akzeptiert ${supported.filter { it == "TLSv1" || it == "TLSv1.1" }.joinToString()}.",
                "TLS 1.0 und 1.1 abschalten (RFC 8996), nur TLS 1.2 und 1.3 anbieten.")
        }
        if ("TLSv1.2" !in supported && "TLSv1.3" !in supported) {
            add(Severity.HIGH, "Weder TLS 1.2 noch 1.3", "Angeboten: ${supported.ifEmpty { setOf("nichts Prüfbares") }.joinToString()}.", "TLS 1.2 und 1.3 aktivieren.")
        } else if ("TLSv1.3" !in supported) {
            add(Severity.LOW, "Kein TLS 1.3", "Nur ${supported.joinToString()}.", "TLS 1.3 aktivieren (OpenSSL ≥ 1.1.1).")
        } else {
            add(Severity.OK, "Moderne TLS-Versionen", supported.joinToString())
        }
        if (untestable.isNotEmpty()) {
            add(Severity.INFO, "Nicht prüfbar vom Gerät", "${untestable.joinToString()} bietet der Android-TLS-Stack selbst nicht mehr an.")
        }
        return findings
    }

    companion object {
        private const val TAG = "AuditTls"

        /** Bewertung einer IANA-/JSSE-Cipher-Suite; null = unauffällig. */
        fun weakCipherReason(suite: String): Pair<Severity, String>? {
            val s = suite.uppercase()
            return when {
                "NULL" in s || "EXPORT" in s || "ANON" in s -> Severity.HIGH to "keine bzw. Export-Verschlüsselung"
                "RC4" in s -> Severity.HIGH to "RC4 ist gebrochen"
                "3DES" in s || "DES_CBC" in s -> Severity.MEDIUM to "3DES/DES (Sweet32)"
                "_CBC_" in s -> Severity.LOW to "CBC-Modus statt AEAD"
                s.startsWith("TLS_RSA_") -> Severity.LOW to "RSA-Schlüsseltausch ohne Forward Secrecy"
                else -> null
            }
        }
    }
}
