package de.ble1st.netzwerkzeug.devices

import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class PublicIpInfo(
    val ip: String,
    val networkName: String?,
    val organisation: String?,
    val country: String?,
    val range: String?,
    val source: String,
)

/**
 * Öffentliche IP und Provider – nur auf Knopfdruck, weil dafür fremde Server angefragt werden:
 * `api64.ipify.org` (Open-Source-Dienst, liefert nur die IP) und danach RDAP über `rdap.org`
 * (offener IETF-Standard der Regional Internet Registries, RFC 9083) für Netzname/Organisation.
 * Kein kommerzieller Geo-IP-Dienst.
 */
class PublicIpLookup {

    suspend fun lookup(): PublicIpInfo = withContext(Dispatchers.IO) {
        val ip = JSONObject(get(IPIFY_URL)).getString("ip")
        TLog.i(TAG, "Öffentliche IP: $ip")
        val rdap = runCatching { JSONObject(get(RDAP_URL + ip)) }
            .onFailure { TLog.w(TAG, "RDAP-Abfrage fehlgeschlagen", it) }
            .getOrNull()
        val info = PublicIpInfo(
            ip = ip,
            networkName = rdap?.optString("name")?.ifBlank { null },
            organisation = rdap?.let { organisationOf(it) },
            country = rdap?.optString("country")?.ifBlank { null },
            range = rdap?.let {
                val start = it.optString("startAddress")
                val end = it.optString("endAddress")
                if (start.isNotBlank() && end.isNotBlank()) "$start – $end" else null
            },
            source = "ipify + RDAP",
        )
        TLog.i(TAG, "RDAP: netz=${info.networkName} org=${info.organisation} land=${info.country} bereich=${info.range}")
        info
    }

    /** Erste Entität mit Rolle registrant/administrative – vCard-Feld „fn“. */
    private fun organisationOf(rdap: JSONObject): String? {
        val entities = rdap.optJSONArray("entities") ?: return null
        for (i in 0 until entities.length()) {
            val e = entities.optJSONObject(i) ?: continue
            val roles = e.optJSONArray("roles")?.let { r -> (0 until r.length()).map { r.optString(it) } }.orEmpty()
            if ("registrant" !in roles && "administrative" !in roles) continue
            vcardFn(e.optJSONArray("vcardArray"))?.let { return it }
        }
        return null
    }

    private fun vcardFn(vcard: JSONArray?): String? {
        val props = vcard?.optJSONArray(1) ?: return null
        for (i in 0 until props.length()) {
            val p = props.optJSONArray(i) ?: continue
            if (p.optString(0) == "fn") return p.optString(3).ifBlank { null }
        }
        return null
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection // nosemgrep
        conn.connectTimeout = TIMEOUT_MS
        conn.readTimeout = TIMEOUT_MS
        conn.setRequestProperty("Accept", "application/json, application/rdap+json")
        conn.instanceFollowRedirects = true
        try {
            val code = conn.responseCode
            check(code in 200..299) { "HTTP $code von ${URL(url).host}" }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        const val TAG = "PublicIp"
        const val IPIFY_URL = "https://api64.ipify.org?format=json"
        const val RDAP_URL = "https://rdap.org/ip/"
        const val TIMEOUT_MS = 8_000
    }
}
