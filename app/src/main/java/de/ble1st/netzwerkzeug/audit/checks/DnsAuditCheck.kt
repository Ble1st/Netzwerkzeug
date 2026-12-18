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
        val findings = mutableListOf<Finding>()
        fun add(sev: Severity, title: String, detail: String, rec: String? = null) {
            findings += Finding(AuditCheck.DNS, sev, title, detail, rec)
        }
        val domain = target.hostName
        if (domain.isNullOrBlank()) {
            add(
                Severity.INFO, "Keine Domain zu prüfen",
                "Das Ziel ist eine IP-Adresse; DNS-Einträge gibt es nur für Namen.",
            )
            return@withContext findings
        }
        TLog.i(TAG, "DNS-Prüfung für $domain")

        val mx = dnsClient.query(domain, DnsRecordType.MX)
        if (mx.records.isEmpty()) {
            add(
                Severity.LOW, "Kein MX-Eintrag",
                "Für $domain ist kein Mailserver eingetragen.",
                "Wenn die Domain keine Mail annimmt: SPF mit -all und DMARC p=reject setzen.",
            )
        } else {
            add(Severity.OK, "MX vorhanden", mx.records.joinToString { it.text })
        }

        val txt = dnsClient.query(domain, DnsRecordType.TXT)
        val spf = txt.records.map { it.text.removeSurrounding("\"") }.filter { it.startsWith("v=spf1") }
        when {
            spf.isEmpty() -> add(
                Severity.MEDIUM, "Kein SPF-Eintrag",
                "Ohne SPF kann jede Adresse im Namen der Domain senden.",
                "SPF-Eintrag anlegen, z. B. „v=spf1 mx -all“.",
            )
            spf.size > 1 -> add(
                Severity.MEDIUM, "Mehrere SPF-Einträge",
                "Es sind ${spf.size} SPF-Einträge gesetzt; laut RFC 7208 ist nur einer erlaubt.",
                "SPF-Einträge zu einem einzigen zusammenfassen.",
            )
            spf.first().contains("+all") || spf.first().endsWith(" all") -> add(
                Severity.HIGH, "SPF erlaubt alle Absender",
                "Der Eintrag „${spf.first()}“ erlaubt beliebige Server.",
                "Auf „-all“ (oder mindestens „~all“) umstellen.",
            )
            else -> add(Severity.OK, "SPF gesetzt", spf.first())
        }

        val dmarc = dnsClient.query("_dmarc.$domain", DnsRecordType.TXT)
        val dmarcRecord = dmarc.records
            .map { it.text.removeSurrounding("\"") }
            .firstOrNull { it.startsWith("v=DMARC1") }
        if (dmarcRecord == null) {
            add(
                Severity.MEDIUM, "Kein DMARC-Eintrag",
                "Ohne DMARC haben Empfänger keine Anweisung für gefälschte Absender.",
                "TXT-Eintrag „_dmarc.$domain“ mit „v=DMARC1; p=quarantine“ anlegen.",
            )
        } else {
            val policy = Regex("""p=(\w+)""").find(dmarcRecord)?.groupValues?.get(1)
            when (policy) {
                "none" -> add(
                    Severity.LOW, "DMARC nur im Beobachtungsmodus",
                    "Richtlinie p=none ($dmarcRecord).",
                    "Nach der Beobachtungsphase auf p=quarantine oder p=reject wechseln.",
                )
                null -> add(Severity.LOW, "DMARC ohne Richtlinie", dmarcRecord, "p= in den Eintrag aufnehmen.")
                else -> add(Severity.OK, "DMARC gesetzt", dmarcRecord)
            }
        }

        val caa = dnsClient.query(domain, DnsRecordType.CAA)
        if (caa.records.isEmpty()) {
            add(
                Severity.LOW, "Kein CAA-Eintrag",
                "Jede CA darf Zertifikate für $domain ausstellen.",
                "CAA-Eintrag auf die genutzte CA beschränken.",
            )
        } else {
            add(Severity.OK, "CAA gesetzt", caa.records.joinToString { it.text })
        }
        findings
    }

    private companion object {
        const val TAG = "AuditDns"
    }
}
