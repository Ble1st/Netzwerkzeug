package de.ble1st.netzwerkzeug.audit.checks

import android.annotation.SuppressLint
import de.ble1st.netzwerkzeug.audit.AuditCheck
import de.ble1st.netzwerkzeug.audit.AuditTarget
import de.ble1st.netzwerkzeug.audit.Finding
import de.ble1st.netzwerkzeug.audit.Severity
import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager

/**
 * Bewertet die Weboberfläche eines Ziels: ein einziger HEAD-/GET-Request je Web-Port, keine
 * Verfolgung von Links, kein Crawlen. Geprüft werden erzwungenes HTTPS, Sicherheits-Header,
 * Cookie-Flags und die Preisgabe der Server-Version.
 */
class HttpAuditCheck {

    suspend fun check(target: AuditTarget, port: Int): List<Finding> = withContext(Dispatchers.IO) {
        val scheme = if (port in TLS_PORTS) SCHEME_HTTPS else SCHEME_HTTP
        val url = URL("$scheme://${target.displayHost}:$port/")
        TLog.i(TAG, "HTTP ${target.ip}:$port → $url")
        val connection = openConnection(url, scheme)
        if (connection == null) {
            listOf(finding(port, Severity.INFO, "Kein HTTP-Zugriff", "Verbindung zu $url fehlgeschlagen."))
        } else {
            try {
                val status = connection.responseCode
                TLog.i(TAG, "HTTP $url → $status")
                statusFindings(port, target, scheme, status, connection) + headerFindings(port, scheme, connection)
            } finally {
                connection.disconnect()
            }
        }
    }

    /** Bewertet die Antwortzeile und eine etwaige Weiterleitung. */
    private fun statusFindings(
        port: Int,
        target: AuditTarget,
        scheme: String,
        status: Int,
        connection: HttpURLConnection,
    ): List<Finding> = when {
        status in 300..399 -> redirectFindings(port, connection.getHeaderField("Location").orEmpty())
        status in 400..499 -> listOf(
            finding(port, Severity.INFO, "Antwort $status", "Der Server antwortet mit $status."),
        )
        status in 500..599 -> listOf(
            finding(port, Severity.LOW, "Serverfehler $status", "Der Server antwortet mit $status."),
        )
        scheme == SCHEME_HTTP -> listOf(
            finding(
                port,
                if (target.isPrivate) Severity.LOW else Severity.MEDIUM,
                "Weboberfläche über HTTP erreichbar",
                "Port $port antwortet unverschlüsselt (Status $status).",
                "Nur HTTPS anbieten und HTTP auf HTTPS umleiten.",
            ),
        )
        else -> listOf(finding(port, Severity.OK, "HTTPS erreichbar", "Status $status über $scheme."))
    }

    private fun redirectFindings(port: Int, location: String): List<Finding> = when {
        location.startsWith("$SCHEME_HTTPS://", ignoreCase = true) -> listOf(
            finding(port, Severity.OK, "Weiterleitung auf HTTPS", "Der Server verweist auf $location."),
        )
        location.isNotBlank() -> listOf(
            finding(
                port, Severity.MEDIUM, "Weiterleitung ohne HTTPS",
                "Der Server leitet auf $location um.",
                "Dauerhaft auf HTTPS umleiten (301) und HSTS setzen.",
            ),
        )
        else -> emptyList()
    }

    /** Bewertet HSTS, Framing-Schutz, nosniff, Referrer-Policy, Server-Header und Cookies. */
    private fun headerFindings(port: Int, scheme: String, connection: HttpURLConnection): List<Finding> = buildList {
        if (scheme == SCHEME_HTTPS) {
            val hsts = connection.getHeaderField("Strict-Transport-Security")
            if (hsts.isNullOrBlank()) {
                add(
                    finding(
                        port, Severity.MEDIUM, "Kein HSTS-Header",
                        "Ohne Strict-Transport-Security kann der Browser auf HTTP zurückfallen.",
                        "Strict-Transport-Security: max-age=31536000; includeSubDomains setzen.",
                    ),
                )
            } else {
                add(finding(port, Severity.OK, "HSTS gesetzt", hsts))
            }
        }

        val csp = connection.getHeaderField("Content-Security-Policy")
        val xfo = connection.getHeaderField("X-Frame-Options")
        if (csp.isNullOrBlank() && xfo.isNullOrBlank()) {
            add(
                finding(
                    port, Severity.LOW, "Kein Framing-Schutz",
                    "Weder Content-Security-Policy noch X-Frame-Options sind gesetzt.",
                    "CSP mit frame-ancestors oder X-Frame-Options: DENY setzen.",
                ),
            )
        }
        if (connection.getHeaderField("X-Content-Type-Options").isNullOrBlank()) {
            add(
                finding(
                    port, Severity.LOW, "Kein X-Content-Type-Options",
                    "Der Browser darf den Inhaltstyp selbst raten.",
                    "X-Content-Type-Options: nosniff setzen.",
                ),
            )
        }
        if (connection.getHeaderField("Referrer-Policy").isNullOrBlank()) {
            add(
                finding(
                    port, Severity.INFO, "Keine Referrer-Policy",
                    "Referrer-Verhalten bleibt dem Browser überlassen.",
                ),
            )
        }

        val server = connection.getHeaderField("Server")
        if (!server.isNullOrBlank()) {
            add(serverFinding(port, server))
        }
        addAll(cookieFindings(port, connection.headerFields["Set-Cookie"].orEmpty()))
    }

    private fun serverFinding(port: Int, server: String): Finding = if (Regex("""\d+\.\d+""").containsMatchIn(server)) {
        finding(
            port, Severity.LOW, "Server-Version preisgegeben",
            "Der Server nennt sich „$server“.",
            "Versionsangabe im Server-Header entfernen (server_tokens off).",
        )
    } else {
        finding(port, Severity.INFO, "Server-Header", server)
    }

    private fun cookieFindings(port: Int, cookies: List<String>): List<Finding> {
        val insecure = cookies.filter {
            !it.contains("secure", ignoreCase = true) || !it.contains("httponly", ignoreCase = true)
        }
        if (insecure.isEmpty()) return emptyList()
        return listOf(
            finding(
                port, Severity.MEDIUM, "Cookie ohne Secure/HttpOnly",
                "${insecure.size} von ${cookies.size} Cookies sind nicht vollständig markiert.",
                "Cookies mit den Attributen Secure und HttpOnly ausliefern.",
            ),
        )
    }

    private fun finding(port: Int, severity: Severity, title: String, detail: String, recommendation: String? = null) =
        Finding(AuditCheck.HTTP, severity, "[$port] $title", detail, recommendation)

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    private fun openConnection(url: URL, scheme: String): HttpURLConnection? = try {
        (url.openConnection() as HttpURLConnection).apply { // nosemgrep
            requestMethod = "HEAD"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "Netzwerkzeug-Sicherheits-Check")
            if (this is HttpsURLConnection && scheme == SCHEME_HTTPS) {
                sslSocketFactory = permissiveSocketFactory
                // Bewusst: Header-Prüfung; den Hostnamen bewertet TlsAuditCheck.
                hostnameVerifier = { _, _ -> true } // NOSONAR
            }
        }
    } catch (e: Exception) {
        TLog.w(TAG, "HTTP $url nicht erreichbar: ${e.message}")
        null
    }

    /**
     * Bewusst ohne Zertifikatsprüfung: hier werden nur Status, Header und Cookies gelesen. Die
     * Bewertung von Kette, Hostname und Protokollversion macht [TlsAuditCheck] auf demselben Port.
     * Ein ungültiges Zertifikat darf den HTTP-Befund nicht verhindern, sonst bliebe die
     * Weboberfläche ungeprüft.
     */
    private val permissiveSocketFactory: SSLSocketFactory by lazy {
        @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
        val trustAll = object : X509TrustManager {
            // Bewusst: nur lesende Header-Prüfung, Zertifikate bewertet TlsAuditCheck.
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit // NOSONAR
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit // NOSONAR
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        }
        // Bewusst: der Kontext gilt nur für diese eine Prüfverbindung (siehe KDoc oben).
        // nosemgrep: kotlin_crypto_rule-WeakTLSProtocolVersion
        SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustAll), SecureRandom()) }.socketFactory // NOSONAR
    }

    private companion object {
        const val TAG = "AuditHttp"
        const val SCHEME_HTTP = "http"
        const val SCHEME_HTTPS = "https"
        const val CONNECT_TIMEOUT_MS = 4_000
        const val READ_TIMEOUT_MS = 5_000
        val TLS_PORTS = setOf(443, 8443)
    }
}
