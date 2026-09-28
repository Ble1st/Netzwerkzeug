package de.ble1st.netzwerkzeug.audit

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/** Ein aufgelöstes Prüfziel. [hostName] ist null, wenn eine nackte IP eingegeben wurde. */
data class AuditTarget(
    val input: String,
    val hostName: String?,
    val address: InetAddress,
) {
    val ip: String get() = address.hostAddress ?: input

    /** Private/lokale Adresse – ein offener SMB- oder Datenbank-Port ist dort normal, im Internet nicht. */
    val isPrivate: Boolean get() = isPrivateAddress(address)

    /** Für TLS-SNI und Host-Header: der Name, falls einer eingegeben wurde, sonst die IP. */
    val displayHost: String get() = hostName ?: ip

    companion object {
        /**
         * Nimmt Host, IP oder URL (dann nur der Host-Teil). Wirft [IllegalArgumentException] mit
         * deutscher Meldung, wenn das Ziel leer ist oder nicht aufgelöst werden kann.
         */
        fun parse(raw: String): Pair<String, Boolean> {
            var s = raw.trim()
            require(s.isNotEmpty()) { "Kein Ziel angegeben" }
            s = s.substringAfter("://").substringBefore('/').substringBefore('?')
            // [IPv6]:port bzw. host:port → nur der Host
            s = when {
                s.startsWith("[") -> s.substringAfter('[').substringBefore(']')
                s.count { it == ':' } == 1 -> s.substringBefore(':')
                else -> s
            }
            require(s.isNotEmpty()) { "Kein Ziel angegeben" }
            require(s.all { it.isLetterOrDigit() || it in ".-:_" }) { "Ungültige Zeichen im Ziel: $s" }
            return s to looksLikeIp(s)
        }

        fun looksLikeIp(s: String): Boolean =
            Regex("""^\d{1,3}(\.\d{1,3}){3}$""").matches(s) || (':' in s && s.all { it.isLetterOrDigit() || it == ':' || it == '.' })

        fun isPrivateAddress(address: InetAddress): Boolean = when (address) {
            is Inet4Address -> address.isSiteLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
                // 100.64.0.0/10 (CGNAT) – nicht öffentlich erreichbar
                address.address.let { b -> (b[0].toInt() and 0xFF) == 100 && (b[1].toInt() and 0xC0) == 64 }
            is Inet6Address -> address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress ||
                // fc00::/7 (Unique Local)
                (address.address[0].toInt() and 0xFE) == 0xFC
            else -> false
        }
    }
}
