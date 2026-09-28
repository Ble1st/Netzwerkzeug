package de.ble1st.netzwerkzeug.tools.net

import java.net.InetAddress
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface DnsLookupResult {
    data class Forward(val addresses: List<String>) : DnsLookupResult
    data class Reverse(val hostname: String) : DnsLookupResult
    data class Error(val message: String) : DnsLookupResult
}

class DnsLookup {

    private val ipv4Regex = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

    suspend fun lookup(input: String): DnsLookupResult = withContext(Dispatchers.IO) {
        val target = input.trim()
        try {
            if (isLikelyIpAddress(target)) {
                DnsLookupResult.Reverse(InetAddress.getByName(target).canonicalHostName)
            } else {
                val addresses = InetAddress.getAllByName(target).mapNotNull { it.hostAddress }
                DnsLookupResult.Forward(addresses)
            }
        } catch (e: UnknownHostException) {
            DnsLookupResult.Error(e.message ?: "Nicht auflösbar")
        }
    }

    // IPv6 addresses always contain a colon; a hostname never does, so this can't misfire on a
    // hex-looking hostname the way a plain "hex chars only" check could.
    private fun isLikelyIpAddress(text: String): Boolean =
        ipv4Regex.matches(text) || (text.contains(':') && text.all { it in "0123456789abcdefABCDEF:" })
}
