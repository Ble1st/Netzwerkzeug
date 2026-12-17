package de.ble1st.netzwerkzeug.tools.net

import android.annotation.SuppressLint
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class TlsCertificateInfo(
    val subject: String,
    val issuer: String,
    val subjectAlternativeNames: List<String>,
    val validFrom: String,
    val validUntil: String,
    val isExpired: Boolean,
    val expiresInDays: Long,
    val publicKeyAlgorithm: String,
    val publicKeyBits: Int?,
    val signatureAlgorithm: String,
)

data class TlsChainResult(
    val chain: List<TlsCertificateInfo>,
    /** Protocol version actually negotiated for this connection, e.g. "TLSv1.3". */
    val negotiatedProtocol: String?,
    val negotiatedCipherSuite: String?,
    /** Null if the chain couldn't be fetched at all; otherwise whether the leaf certificate's
     * SAN (or, lacking one, CN) covers the hostname actually being checked. A mismatch here is a
     * distinct failure mode from an untrusted chain — browsers reject on either independently. */
    val hostnameMatches: Boolean?,
    /** Whether the chain validates against the device's system trust store. Always computed
     * against the *actual* delivered chain — this client never skips certificate validation to
     * decide this, unlike [de.ble1st.netzwerkzeug.scanner.network.EsclClient]'s deliberate
     * printer-specific trust-all decision, which does not apply here: this is a diagnostic tool
     * whose entire job is to report trust status accurately, not to make a connection succeed. */
    val trusted: Boolean?,
    val trustError: String?,
    val error: String?,
)

/** Whether a given TLS protocol version could complete a handshake at all — the classic "which
 * legacy/modern versions does this server still speak" question, e.g. to explain a client that
 * only supports up to TLS 1.2 failing against a server that dropped it. */
data class TlsProtocolSupportResult(val protocol: String, val supported: Boolean, val detail: String?)

/**
 * A direct TLS handshake (not a full HTTP request) purely to inspect the server's certificate
 * chain, negotiated parameters, and trust/hostname status — faster than [HttpChecker]'s GET-based
 * approach and returns every certificate in the chain, not just the leaf.
 *
 * The chain is always fetched over a trust-all connection first — a self-signed or expired
 * certificate must still be *shown*, since refusing to display it is exactly the failure that
 * makes a "why won't my TLS site connect" investigation impossible. Trust is then evaluated
 * *separately*, against the already-fetched chain, using the device's real system trust store —
 * so "shows the chain" and "says whether it's trusted" are two independent, both-always-answered
 * questions instead of one all-or-nothing gate.
 */
class TlsInspector {

    private val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY)
    private val connectTimeoutMs = 5_000

    /** [sniName] lets the SNI hostname differ from [host] — the standard way to test a
     * name-based-virtual-host/CDN setup by connecting to one IP while asking for a certificate
     * for a different name, e.g. to check a certificate before a DNS cutover. Defaults to [host]. */
    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    suspend fun inspect(host: String, port: Int = 443, sniName: String? = null): TlsChainResult =
        withContext(Dispatchers.IO) {
            try {
                (trustAllSslContext.socketFactory.createSocket() as SSLSocket).use { socket ->
                    configureSni(socket, sniName ?: host)
                    socket.connect(InetSocketAddress(host, port), connectTimeoutMs) // nosemgrep
                    socket.soTimeout = connectTimeoutMs
                    socket.startHandshake()
                    val session = socket.session
                    val chain = session.peerCertificates.filterIsInstance<X509Certificate>()
                    val leaf = chain.firstOrNull()
                    val (trusted, trustError) = if (chain.isEmpty()) null to null else validateTrust(chain)
                    TlsChainResult(
                        chain = chain.map { toCertInfo(it) },
                        negotiatedProtocol = session.protocol,
                        negotiatedCipherSuite = session.cipherSuite,
                        hostnameMatches = leaf?.let { matchesHostname(it, host) },
                        trusted = trusted,
                        trustError = trustError,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                TlsChainResult(
                    chain = emptyList(),
                    negotiatedProtocol = null,
                    negotiatedCipherSuite = null,
                    hostnameMatches = null,
                    trusted = null,
                    trustError = null,
                    error = e.message ?: e.javaClass.simpleName,
                )
            }
        }

    /** Attempts a handshake restricted to exactly one protocol version at a time — restricting
     * [SSLSocket.setEnabledProtocols] rather than requesting `SSLContext.getInstance(version)`
     * per version, since the enabled-protocols route behaves consistently across providers even
     * when a specific legacy version string isn't independently instantiable. A handshake failure
     * here (rather than a connection-level timeout) means the server actively rejected that
     * version, which is the expected, healthy result for e.g. TLS 1.0/1.1 on a modern server. */
    suspend fun inspectProtocolSupport(
        host: String,
        port: Int = 443,
        sniName: String? = null,
    ): List<TlsProtocolSupportResult> = coroutineScope {
        CANDIDATE_PROTOCOLS.map { protocol ->
            async(Dispatchers.IO) {
                try {
                    (trustAllSslContext.socketFactory.createSocket() as SSLSocket).use { socket -> // nosemgrep
                        val available = socket.supportedProtocols.toSet()
                        if (protocol !in available) {
                            return@async TlsProtocolSupportResult(protocol, false, "vom Gerät nicht unterstützt")
                        }
                        configureSni(socket, sniName ?: host)
                        socket.enabledProtocols = arrayOf(protocol)
                        socket.connect(InetSocketAddress(host, port), connectTimeoutMs) // nosemgrep
                        socket.soTimeout = connectTimeoutMs
                        socket.startHandshake()
                        TlsProtocolSupportResult(protocol, true, null)
                    }
                } catch (e: Exception) {
                    TlsProtocolSupportResult(protocol, false, e.message ?: e.javaClass.simpleName)
                }
            }
        }.map { it.await() }
    }

    private fun configureSni(socket: SSLSocket, sniName: String) {
        val params = socket.sslParameters ?: SSLParameters()
        params.serverNames = listOf(SNIHostName(sniName))
        socket.sslParameters = params
    }

    /** Validates the already-fetched [chain] against the device's real system trust store —
     * completely independent of the trust-all socket used to obtain it. Uses the leaf's own key
     * algorithm as the auth type; [X509TrustManager.checkServerTrusted] only uses this for a
     * coarse pre-filter, so an approximate value is fine here. */
    private fun validateTrust(chain: List<X509Certificate>): Pair<Boolean, String?> = try {
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(null as java.security.KeyStore?)
        val trustManager = factory.trustManagers.filterIsInstance<X509TrustManager>().first()
        val authType = chain.first().publicKey.algorithm
        trustManager.checkServerTrusted(chain.toTypedArray(), authType)
        true to null
    } catch (e: Exception) {
        false to (e.message ?: e.javaClass.simpleName)
    }

    /** RFC 6125 baseline check against SAN dNSName entries (falling back to the subject CN only
     * if the certificate has no SAN at all, which real, modern certificates always do — this
     * fallback exists for completeness, not because it's expected to trigger). Wildcard matching
     * covers only the single leftmost label (`*.example.com` matches `foo.example.com`, not
     * `a.b.example.com`), matching how browsers actually restrict it. */
    private fun matchesHostname(cert: X509Certificate, host: String): Boolean {
        val target = host.lowercase().trimEnd('.')
        val sanNames = readSans(cert)
        val candidates = sanNames.ifEmpty { listOfNotNull(commonNameOf(cert)) }
        return candidates.any { pattern -> hostMatchesPattern(target, pattern.lowercase()) }
    }

    private fun hostMatchesPattern(host: String, pattern: String): Boolean {
        if (pattern == host) return true
        if (!pattern.startsWith("*.")) return false
        val patternRest = pattern.substring(2)
        val hostFirstDot = host.indexOf('.')
        if (hostFirstDot < 0) return false
        return host.substring(hostFirstDot + 1) == patternRest
    }

    private fun commonNameOf(cert: X509Certificate): String? =
        Regex("CN=([^,]+)").find(cert.subjectX500Principal.name)?.groupValues?.get(1)

    private fun readSans(cert: X509Certificate): List<String> = try {
        (cert.subjectAlternativeNames ?: emptyList()).mapNotNull { entry ->
            val type = entry.getOrNull(0) as? Int
            val value = entry.getOrNull(1) as? String
            if (type == SAN_DNS_NAME_TYPE) value else null
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun toCertInfo(cert: X509Certificate): TlsCertificateInfo {
        val now = Date()
        val publicKey = cert.publicKey
        val bits = when (publicKey) {
            is RSAPublicKey -> publicKey.modulus.bitLength()
            is ECPublicKey -> publicKey.params.curve.field.fieldSize
            else -> null
        }
        return TlsCertificateInfo(
            subject = cert.subjectX500Principal.name,
            issuer = cert.issuerX500Principal.name,
            subjectAlternativeNames = readSans(cert),
            validFrom = dateFormat.format(cert.notBefore),
            validUntil = dateFormat.format(cert.notAfter),
            isExpired = cert.notAfter.before(now),
            expiresInDays = TimeUnit.MILLISECONDS.toDays(cert.notAfter.time - now.time),
            publicKeyAlgorithm = publicKey.algorithm,
            publicKeyBits = bits,
            signatureAlgorithm = cert.sigAlgName,
        )
    }

    /**
     * Trust-all context used only to *fetch* the chain (see class doc) — never used to decide
     * [TlsChainResult.trusted], which is computed separately via [validateTrust] against the real
     * system trust store. Scoped narrowly to this class's own sockets, same pattern and same
     * reasoning as `EsclClient`'s printer-connection trust-all context.
     */
    private val trustAllSslContext: SSLContext by lazy {
        // Bewusst: nur zum Abholen der Kette; Vertrauen prüft validateTrust() separat.
        @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit // NOSONAR
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit // NOSONAR
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        }
        // Bewusst: TLS als Familienname, damit auch die alten Versionen aus CANDIDATE_PROTOCOLS
        // ausgehandelt werden koennen (das ist der Zweck des Pruefers); das Vertrauen der Kette
        // bewertet validateTrust() separat.
        // nosemgrep: kotlin_crypto_rule-WeakTLSProtocolVersion
        SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustAll), SecureRandom()) } // NOSONAR
    }

    private companion object {
        const val SAN_DNS_NAME_TYPE = 2
        val CANDIDATE_PROTOCOLS = listOf("TLSv1", "TLSv1.1", "TLSv1.2", "TLSv1.3")
    }
}
