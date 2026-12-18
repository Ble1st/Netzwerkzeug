package de.ble1st.netzwerkzeug.audit.checks

import de.ble1st.netzwerkzeug.audit.AuditCheck
import de.ble1st.netzwerkzeug.audit.AuditTarget
import de.ble1st.netzwerkzeug.audit.Finding
import de.ble1st.netzwerkzeug.audit.Severity
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.tools.net.DnsClient
import de.ble1st.netzwerkzeug.tools.net.DnsRecordType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Prüft die DNS-Hygiene einer Domain: MX vorhanden, SPF sinnvoll, DMARC gesetzt, CAA gepflegt.
 * Nur lesende Abfragen an den Resolver, eine Abfrage je Eintragstyp. Bei einem reinen IP-Ziel
 * gibt es keine Domain zu prüfen — dann steht das als Info im Bericht.
 */
class DnsAuditCheck(private val dnsClient: DnsClient) {

    suspend fun check(target: AuditTarget): List<Finding> = withContext(Dispatchers.IO) {
        val domain = target.hostName
        if (domain.isNullOrBlank()) {
            listOf(
                Finding(
                    AuditCheck.DNS, Severity.INFO, "Keine Domain zu prüfen",
                    "Das Ziel ist eine IP-Adresse; DNS-Einträge gibt es nur für Namen.",
                ),
            )
        } else {
            TLog.i(TAG, "DNS-Prüfung für $domain")
            checkMx(domain) + checkSpf(domain) + checkDmarc(domain) + checkCaa(domain)
        }
    }

    private suspend fun checkMx(domain: String): List<Finding> {
        val mx = dnsClient.query(domain, DnsRecordType.MX)
        return if (mx.records.isEmpty()) {
            listOf(
                finding(
                    Severity.LOW, "Kein MX-Eintrag",
                    "Für $domain ist kein Mailserver eingetragen.",
                    "Wenn die Domain keine Mail annimmt: SPF mit -all und DMARC p=reject setzen.",
                ),
            )
        } else {
            listOf(finding(Severity.OK, "MX vorhanden", mx.records.joinToString { it.text }))
        }
    }

    private suspend fun checkSpf(domain: String): List<Finding> {
        val txt = dnsClient.query(domain, DnsRecordType.TXT)
        val spf = txt.records.map { it.text.removeSurrounding("\"") }.filter { it.startsWith("v=spf1") }
        return when {
            spf.isEmpty() -> listOf(
                finding(
                    Severity.MEDIUM, "Kein SPF-Eintrag",
                    "Ohne SPF kann jede Adresse im Namen der Domain senden.",
                    "SPF-Eintrag anlegen, z. B. „v=spf1 mx -all“.",
                ),
            )
            spf.size > 1 -> listOf(
                finding(
                    Severity.MEDIUM, "Mehrere SPF-Einträge",
                    "Es sind ${spf.size} SPF-Einträge gesetzt; laut RFC 7208 ist nur einer erlaubt.",
                    "SPF-Einträge zu einem einzigen zusammenfassen.",
                ),
            )
            spf.first().contains("+all") || spf.first().endsWith(" all") -> listOf(
                finding(
                    Severity.HIGH, "SPF erlaubt alle Absender",
                    "Der Eintrag „${spf.first()}“ erlaubt beliebige Server.",
                    "Auf „-all“ (oder mindestens „~all“) umstellen.",
                ),
            )
            else -> listOf(finding(Severity.OK, "SPF gesetzt", spf.first()))
        }
    }

    private suspend fun checkDmarc(domain: String): List<Finding> {
        val dmarc = dnsClient.query("_dmarc.$domain", DnsRecordType.TXT)
        val record = dmarc.records
            .map { it.text.removeSurrounding("\"") }
            .firstOrNull { it.startsWith("v=DMARC1") }
        if (record == null) {
            return listOf(
                finding(
                    Severity.MEDIUM, "Kein DMARC-Eintrag",
                    "Ohne DMARC haben Empfänger keine Anweisung für gefälschte Absender.",
                    "TXT-Eintrag „_dmarc.$domain“ mit „v=DMARC1; p=quarantine“ anlegen.",
                ),
            )
        }
        val policy = Regex("""p=(\w+)""").find(record)?.groupValues?.get(1)
        return when (policy) {
            "none" -> listOf(
                finding(
                    Severity.LOW, "DMARC nur im Beobachtungsmodus",
                    "Richtlinie p=none ($record).",
                    "Nach der Beobachtungsphase auf p=quarantine oder p=reject wechseln.",
                ),
            )
            null -> listOf(
                finding(Severity.LOW, "DMARC ohne Richtlinie", record, "p= in den Eintrag aufnehmen."),
            )
            else -> listOf(finding(Severity.OK, "DMARC gesetzt", record))
        }
    }

    private suspend fun checkCaa(domain: String): List<Finding> {
        val caa = dnsClient.query(domain, DnsRecordType.CAA)
        return if (caa.records.isEmpty()) {
            listOf(
                finding(
                    Severity.LOW, "Kein CAA-Eintrag",
                    "Jede CA darf Zertifikate für $domain ausstellen.",
                    "CAA-Eintrag auf die genutzte CA beschränken.",
                ),
            )
        } else {
            listOf(finding(Severity.OK, "CAA gesetzt", caa.records.joinToString { it.text }))
        }
    }

    private fun finding(severity: Severity, title: String, detail: String, recommendation: String? = null) =
        Finding(AuditCheck.DNS, severity, title, detail, recommendation)

    private companion object {
        const val TAG = "AuditDns"
    }
}
