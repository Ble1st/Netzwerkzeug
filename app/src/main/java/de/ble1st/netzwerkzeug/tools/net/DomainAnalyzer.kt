package de.ble1st.netzwerkzeug.tools.net

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** One selectable DNS record lookup — the record-type checks map 1:1 to [DnsRecordType], SPF/DMARC
 * are derived checks layered on top of a TXT lookup. Kept as its own enum (rather than reusing
 * [DnsRecordType] directly) since SPF/DMARC have no record-type code of their own. */
enum class DnsCheckType { A, AAAA, MX, NS, TXT, CAA, SOA, SPF, DMARC }

val ALL_DNS_CHECKS: Set<DnsCheckType> = DnsCheckType.entries.toSet()

/** Default selection for a first pass: the record types most domain-health questions start with.
 * SOA and the two email-security checks are opt-in — genuinely useful but not what "is this domain
 * working" usually needs first, and SOA in particular is a second DNS round trip most users won't
 * want by default. */
val DEFAULT_DNS_CHECKS: Set<DnsCheckType> =
    setOf(DnsCheckType.A, DnsCheckType.AAAA, DnsCheckType.MX, DnsCheckType.NS, DnsCheckType.TXT, DnsCheckType.CAA)

data class DmarcPolicy(
    val raw: String,
    val policy: String?,
    val subdomainPolicy: String?,
    val percentage: Int?,
    val aggregateReportUri: String?,
)

/** SPF/DMARC results carry their own [DnsQueryResult] rather than just the parsed value — a
 * SERVFAIL on `_dmarc.<domain>` and a domain that simply never set up DMARC look identical if all
 * you keep is "policy: null". */
data class SpfCheckResult(val query: DnsQueryResult, val record: String?)
data class DmarcCheckResult(val query: DnsQueryResult, val policy: DmarcPolicy?)

data class DomainReport(
    val domain: String,
    val resolver: String,
    val records: Map<DnsCheckType, DnsQueryResult> = emptyMap(),
    val spf: SpfCheckResult? = null,
    val dmarc: DmarcCheckResult? = null,
)

/** One resolver's answer for the cross-resolver comparison — same query, different vantage point. */
data class ResolverComparisonRow(val resolver: NamedResolver, val result: DnsQueryResult)

/**
 * Bundles DNS record lookups + email-security record parsing for a domain, on top of the raw
 * [DnsClient]. Only runs the checks the caller actually asked for ([selected]) — a targeted
 * "just check MX because mail isn't arriving" run shouldn't pay for a CAA/SOA round trip it
 * doesn't need. SPF (RFC 7208 §3): a TXT record on the domain itself starting with "v=spf1".
 * DMARC (RFC 7489 §6.1/§6.3): a TXT record at "_dmarc.<domain>" starting with "v=DMARC1", a
 * semicolon-separated tag=value list — this queries the exact domain's "_dmarc" subdomain only,
 * not the full sender-alignment fallback-to-organizational-domain logic RFC 7489 §6.6.3 defines
 * for actual mail evaluation (out of scope for a static domain-health check).
 */
class DomainAnalyzer constructor(
    private val dnsClient: DnsClient,
) {
    suspend fun analyze(
        domain: String,
        selected: Set<DnsCheckType> = ALL_DNS_CHECKS,
        resolver: String = WELL_KNOWN_RESOLVERS.first().host,
    ): DomainReport = coroutineScope {
        val recordChecks = listOf(
            DnsCheckType.A to DnsRecordType.A,
            DnsCheckType.AAAA to DnsRecordType.AAAA,
            DnsCheckType.MX to DnsRecordType.MX,
            DnsCheckType.NS to DnsRecordType.NS,
            DnsCheckType.TXT to DnsRecordType.TXT,
            DnsCheckType.CAA to DnsRecordType.CAA,
            DnsCheckType.SOA to DnsRecordType.SOA,
        ).filter { (check, _) -> check in selected }
            .map { (check, type) -> check to async { dnsClient.query(domain, type, resolver) } }

        // SPF needs the domain's own TXT record even if TXT itself wasn't separately selected;
        // reuse the TXT lookup above when it's already running instead of firing a second one.
        val txtDeferredForSpf = if (DnsCheckType.SPF in selected) {
            recordChecks.firstOrNull { it.first == DnsCheckType.TXT }?.second
                ?: async { dnsClient.query(domain, DnsRecordType.TXT, resolver) }
        } else {
            null
        }
        val dmarcDeferred = if (DnsCheckType.DMARC in selected) {
            async { dnsClient.query("_dmarc.$domain", DnsRecordType.TXT, resolver) }
        } else {
            null
        }

        val records = recordChecks.associate { (check, deferred) -> check to deferred.await() }

        val spf = txtDeferredForSpf?.await()?.let { txtResult ->
            val spfRecord = txtResult.records.map { it.text }.firstOrNull { it.startsWith("v=spf1") }
            SpfCheckResult(txtResult, spfRecord)
        }
        val dmarc = dmarcDeferred?.await()?.let { dmarcResult ->
            val dmarcRaw = dmarcResult.records.map { it.text }.firstOrNull { it.startsWith("v=DMARC1") }
            DmarcCheckResult(dmarcResult, dmarcRaw?.let { parseDmarc(it) })
        }

        DomainReport(domain = domain, resolver = resolver, records = records, spf = spf, dmarc = dmarc)
    }

    /** Runs the same single query against every resolver in [resolvers], for the "does this look
     * different depending on who you ask" comparison — the most reliable way to tell a real
     * authoritative-side misconfiguration (every resolver agrees) from a resolver-local problem:
     * stale cache, propagation delay, split-horizon DNS, or a hijacked/filtering resolver
     * (they don't). */
    suspend fun compareAcrossResolvers(
        domain: String,
        type: DnsRecordType,
        resolvers: List<NamedResolver> = WELL_KNOWN_RESOLVERS,
    ): List<ResolverComparisonRow> = coroutineScope {
        resolvers.map { resolver -> resolver to async { dnsClient.query(domain, type, resolver.host) } }
            .map { (resolver, deferred) -> ResolverComparisonRow(resolver, deferred.await()) }
    }

    private fun parseDmarc(raw: String): DmarcPolicy {
        val tags = raw.split(";")
            .mapNotNull { part ->
                val trimmed = part.trim()
                val eq = trimmed.indexOf('=')
                if (eq <= 0) null else trimmed.substring(0, eq).trim() to trimmed.substring(eq + 1).trim()
            }
            .toMap()
        return DmarcPolicy(
            raw = raw,
            policy = tags["p"],
            subdomainPolicy = tags["sp"],
            percentage = tags["pct"]?.toIntOrNull(),
            aggregateReportUri = tags["rua"],
        )
    }
}
