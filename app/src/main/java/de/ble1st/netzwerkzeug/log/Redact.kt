package de.ble1st.netzwerkzeug.log

/**
 * Schwärzt Geheimnisse, bevor sie ins Log gelangen. Grundregel der App: Passwörter, Vault-Inhalte,
 * Passphrasen und private Schlüssel stehen **nie** in einer Log-Datei – die Logs werden geteilt
 * (ZIP-Export). Hosts, IPs und Ports dagegen sind der Kern jeder Netzwerk-Diagnose und bleiben
 * sichtbar.
 *
 * - [secret]: für gezielte Aufrufe – nur die Länge bleibt (`S[12]`), damit man sieht, dass etwas
 *   übergeben wurde.
 * - [freeText]: Sicherheitsnetz für jede Zeile ([TLog]) – PEM-Blöcke mit privaten Schlüsseln und
 *   `password=…`/`passwort: …`-artige Zuweisungen werden ersetzt. Gezielte [secret]-Aufrufe bleiben
 *   Pflicht, weil eine Heuristik nie alles erkennt.
 */
object Redact {
    fun secret(raw: CharSequence?): String = when {
        raw == null -> "null"
        raw.isEmpty() -> "\"\""
        else -> "S[${raw.length}]"
    }

    private val privateKeyPem = Regex(
        """-----BEGIN ([A-Z ]*PRIVATE KEY)-----[\s\S]*?-----END \1-----""",
    )

    private val assignment = Regex(
        """(?i)\b(pass(?:wor[dt])?|pwd|passphrase|secret|token|api[_-]?key|psk)(\s*[=:]\s*)("[^"]*"|\S+)""",
    )

    fun freeText(text: String): String {
        if (text.isEmpty()) return text
        val noKeys = privateKeyPem.replace(text) { "<${it.groupValues[1]} geschwärzt>" }
        return assignment.replace(noKeys) { m ->
            val value = m.groupValues[3].trim('"')
            "${m.groupValues[1]}${m.groupValues[2]}${secret(value)}"
        }
    }
}
