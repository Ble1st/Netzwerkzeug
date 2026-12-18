package de.ble1st.netzwerkzeug.audit.checks

import de.ble1st.netzwerkzeug.audit.AuditCheck
import de.ble1st.netzwerkzeug.audit.AuditTarget
import de.ble1st.netzwerkzeug.audit.Finding
import de.ble1st.netzwerkzeug.audit.Severity
import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.annotation.SuppressLint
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
        val findings = mutableListOf<Finding>()
        fun add(sev: Severity, title: String, detail: String, rec: String? = null) {
            findings += Finding(AuditCheck.HTTP, sev, "[$port] $title", detail, rec)
        }
        val scheme = if (port in TLS_PORTS) "https" else "http"
        val url = URL("$scheme://${target.displayHost}:$port/")
        TLog.i(TAG, "HTTP ${target.ip}:$port → $url")
        val connection = try {
            (url.openConnection() as HttpURLConnection).apply { // nosemgrep
                requestMethod = "HEAD"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Netzwerkzeug-Sicherheits-Check")
                if (this is HttpsURLConnection) {
                    // Bewusst ohne Zertifikatsprüfung: die Bewertung der Kette macht
                    // [TlsAuditCheck], hier geht es nur um Header und Antwortverhalten.
                    sslSocketFactory = permissiveSocketFactory
                    // Bewusst: Header-Prüfung; der Hostname wird von TlsAuditCheck bewertet.
                    hostnameVerifier = { _, _ -> true } // NOSONAR
                }
            }
        } catch (e: Exception) {
            TLog.w(TAG, "HTTP $url nicht erreichbar: ${e.message}")
            add(Severity.INFO, "Kein HTTP-Zugriff", "Verbindung zu $url fehlgeschlagen: ${e.javaClass.simpleName}")
            return@withContext findings
        }

        try {
            val status = connection.responseCode
            TLog.i(TAG, "HTTP $url → $status")
            when {
                status in 300..399 -> {
                    val location = connection.getHeaderField("Location").orEmpty()
                    if (location.startsWith("https://", ignoreCase = true)) {
                        add(Severity.OK, "Weiterleitung auf HTTPS", "Der Server verweist auf $location.")
                    } else if (location.isNotBlank()) {
                        add(
                            Severity.MEDIUM, "Weiterleitung ohne HTTPS",
                            "Der Server leitet auf $location um.",
                            "Dauerhaft auf HTTPS umleiten (301) und HSTS setzen.",
                        )
                    }
                }
                status in 400..499 -> add(Severity.INFO, "Antwort $status", "Der Server antwortet mit $status.")
                status in 500..599 -> add(Severity.LOW, "Serverfehler $status", "Der Server antwortet mit $status.")
                scheme == "http" -> add(
                    if (target.isPrivate) Severity.LOW else Severity.MEDIUM, "Weboberfläche über HTTP erreichbar",
                    "Port $port antwortet unverschlüsselt (Status $status).",
                    "Nur HTTPS anbieten und HTTP auf HTTPS umleiten.",
                )
                else -> add(Severity.OK, "HTTPS erreichbar", "Status $status über $scheme.")
            }

            val headers = connection.headerFields
            if (scheme == "https") {
                val hsts = connection.getHeaderField("Strict-Transport-Security")
                if (hsts.isNullOrBlank()) {
                    add(
                        Severity.MEDIUM, "Kein HSTS-Header",
                        "Ohne Strict-Transport-Security kann der Browser auf HTTP zurückfallen.",
                        "Strict-Transport-Security: max-age=31536000; includeSubDomains setzen.",
                    )
                } else {
                    add(Severity.OK, "HSTS gesetzt", hsts)
                }
            }

            val csp = connection.getHeaderField("Content-Security-Policy")
            val xfo = connection.getHeaderField("X-Frame-Options")
            if (csp.isNullOrBlank() && xfo.isNullOrBlank()) {
                add(
                    Severity.LOW, "Kein Framing-Schutz",
                    "Weder Content-Security-Policy noch X-Frame-Options sind gesetzt.",
                    "CSP mit frame-ancestors oder X-Frame-Options: DENY setzen.",
                )
            }
            if (connection.getHeaderField("X-Content-Type-Options").isNullOrBlank()) {
                add(
                    Severity.LOW, "Kein X-Content-Type-Options",
                    "Der Browser darf den Inhaltstyp selbst raten.",
                    "X-Content-Type-Options: nosniff setzen.",
                )
            }
            if (connection.getHeaderField("Referrer-Policy").isNullOrBlank()) {
                add(Severity.INFO, "Keine Referrer-Policy", "Referrer-Verhalten bleibt dem Browser überlassen.")
            }

            val server = connection.getHeaderField("Server")
            if (!server.isNullOrBlank()) {
                if (Regex("""\d+\.\d+""").containsMatchIn(server)) {
                    add(
                        Severity.LOW, "Server-Version preisgegeben",
                        "Der Server nennt sich „$server“.",
                        "Versionsangabe im Server-Header entfernen (server_tokens off).",
                    )
                } else {
                    add(Severity.INFO, "Server-Header", server)
                }
            }

            val cookies = headers["Set-Cookie"].orEmpty()
            val insecure = cookies.filter {
                !it.contains("secure", ignoreCase = true) || !it.contains("httponly", ignoreCase = true)
            }
            if (insecure.isNotEmpty()) {
                add(
                    Severity.MEDIUM, "Cookie ohne Secure/HttpOnly",
                    "${insecure.size} von ${cookies.size} Cookies sind nicht vollständig markiert.",
                    "Cookies mit den Attributen Secure und HttpOnly ausliefern.",
                )
            }
        } catch (e: Exception) {
            TLog.w(TAG, "HTTP $url Auswertung fehlgeschlagen: ${e.message}")
            add(Severity.INFO, "Antwort nicht auswertbar", e.javaClass.simpleName)
        } finally {
            connection.disconnect()
        }
        findings
    }

    /**
     * Bewusst ohne Zertifikatsprüfung: hier werden nur Status, Header und Cookies gelesen. Die
     * Bewertung der Kette, des Hostnamens und der Protokollversion macht [TlsAuditCheck] auf
     * demselben Port – mit vollständiger Prüfung. Ein ungültiges Zertifikat darf den HTTP-Befund
     * nicht verhindern, sonst bliebe die Weboberfläche ungeprüft.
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
        const val CONNECT_TIMEOUT_MS = 4_000
        const val READ_TIMEOUT_MS = 5_000
        val TLS_PORTS = setOf(443, 8443)
    }
}
