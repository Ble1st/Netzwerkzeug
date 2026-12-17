package de.ble1st.netzwerkzeug.tools.net

import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Whois (RFC 3912): a trivially simple protocol — connect to port 43, send the query followed by
 * CRLF, read text until the connection closes. There is no single global whois server though:
 * this follows the standard client chain — query IANA's own whois for the TLD's referral, then
 * that registry's server, following one more "Registrar WHOIS Server:"-style referral if present
 * (needed for thin registries like .com/.net, where the registry only points to the registrar).
 */
class WhoisClient {

    private val referralRegex = Regex("""(?im)^\s*(?:whois server|refer|referralserver)\s*:\s*(?:whois://)?(\S+)""")

    suspend fun lookup(domain: String, maxHops: Int = 3): String = withContext(Dispatchers.IO) {
        val blocks = mutableListOf<String>()
        val visited = mutableSetOf<String>()
        var server = "whois.iana.org"
        var hops = 0
        while (hops < maxHops && server !in visited) {
            visited += server
            val response = queryServer(server, domain) ?: break
            blocks += "--- $server ---\n$response"
            val next = referralRegex.find(response)?.groupValues?.get(1)?.trim()?.trimEnd('.')
            if (next.isNullOrBlank()) break
            server = next
            hops++
        }
        blocks.joinToString("\n\n")
    }

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    private fun queryServer(server: String, query: String): String? = try {
        Socket().use { socket -> // nosemgrep
            socket.connect(InetSocketAddress(server, 43), 5_000) // nosemgrep
            socket.soTimeout = 5_000
            socket.getOutputStream().apply {
                write("$query\r\n".toByteArray(Charsets.US_ASCII))
                flush()
            }
            socket.getInputStream().bufferedReader(Charsets.UTF_8).readText()
        }
    } catch (e: Exception) {
        null
    }
}
