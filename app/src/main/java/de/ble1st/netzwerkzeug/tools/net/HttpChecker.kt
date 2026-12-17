package de.ble1st.netzwerkzeug.tools.net

import java.net.HttpURLConnection
import java.net.URL
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HttpCheckHop(val url: String, val statusCode: Int, val location: String?)
data class TlsCertInfo(val subject: String, val issuer: String, val validFrom: String, val validUntil: String)
data class HttpCheckResult(
    val hops: List<HttpCheckHop>,
    val responseTimeMs: Long,
    val tlsInfo: TlsCertInfo?,
    val error: String?,
)

class HttpChecker {

    private val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY)

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    suspend fun check(inputUrl: String, maxRedirects: Int = 10): HttpCheckResult = withContext(Dispatchers.IO) {
        val hops = mutableListOf<HttpCheckHop>()
        var currentUrl = normalizeUrl(inputUrl)
        var tlsInfo: TlsCertInfo? = null
        val startTime = System.currentTimeMillis()
        try {
            var redirects = 0
            while (true) {
                val connection = URL(currentUrl).openConnection() as HttpURLConnection // nosemgrep
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                connection.requestMethod = "GET"
                connection.connect()

                val status = connection.responseCode
                val location = connection.getHeaderField("Location")
                hops.add(HttpCheckHop(currentUrl, status, location))

                if (tlsInfo == null && connection is HttpsURLConnection) {
                    tlsInfo = extractTlsInfo(connection)
                }
                connection.disconnect()

                if (status in 300..399 && location != null && redirects < maxRedirects) {
                    currentUrl = resolveLocation(currentUrl, location)
                    redirects++
                } else {
                    break
                }
            }
            HttpCheckResult(
                hops = hops,
                responseTimeMs = System.currentTimeMillis() - startTime,
                tlsInfo = tlsInfo,
                error = null,
            )
        } catch (e: Exception) {
            HttpCheckResult(
                hops = hops,
                responseTimeMs = System.currentTimeMillis() - startTime,
                tlsInfo = tlsInfo,
                error = e.message ?: e.javaClass.simpleName,
            )
        }
    }

    private fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
    }

    private fun resolveLocation(baseUrl: String, location: String): String =
        if (location.startsWith("http://") || location.startsWith("https://")) location else URL(URL(baseUrl), location).toString()

    private fun extractTlsInfo(connection: HttpsURLConnection): TlsCertInfo? {
        val cert = connection.serverCertificates.firstOrNull() as? X509Certificate ?: return null
        return TlsCertInfo(
            subject = cert.subjectX500Principal.name,
            issuer = cert.issuerX500Principal.name,
            validFrom = dateFormat.format(cert.notBefore),
            validUntil = dateFormat.format(cert.notAfter),
        )
    }
}
