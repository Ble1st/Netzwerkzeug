package de.ble1st.netzwerkzeug.tools.net

import de.ble1st.netzwerkzeug.tools.data.NetworkHostDao
import de.ble1st.netzwerkzeug.tools.data.NetworkHostEntity

data class ScanDiff(val newIps: List<String>, val vanishedIps: List<String>)

/** Persists every host ever seen per subnet ([NetworkHostEntity]: one row per (subnet, ip), not a
 * growing per-scan snapshot log) and derives "new since last scan"/"vanished since last scan" from
 * it — this is what makes [NetworkScanner] a network inventory rather than a one-shot sweep. */
class NetworkScanHistoryRepository constructor(
    private val dao: NetworkHostDao,
) {
    /** Must be called with the *complete* result of one finished scan, not incrementally per
     * host — "vanished" is only meaningful once the whole subnet has been swept. */
    suspend fun recordScan(subnetCidr: String, foundHosts: List<ScannedHost>): ScanDiff {
        val previouslySeen = dao.getForSubnet(subnetCidr)
        val previousIps = previouslySeen.map { it.ipAddress }.toSet()
        val foundIps = foundHosts.map { it.ipAddress }.toSet()

        val now = System.currentTimeMillis()
        val entities = foundHosts.map { host ->
            val existing = previouslySeen.firstOrNull { it.ipAddress == host.ipAddress }
            NetworkHostEntity(
                subnetCidr = subnetCidr,
                ipAddress = host.ipAddress,
                hostname = host.hostname,
                firstSeenAtMillis = existing?.firstSeenAtMillis ?: now,
                lastSeenAtMillis = now,
                reachableVia = host.reachableVia.name,
            )
        }
        dao.upsertAll(entities)

        return ScanDiff(
            newIps = foundHosts.map { it.ipAddress }.filter { it !in previousIps },
            vanishedIps = (previousIps - foundIps).toList(),
        )
    }
}
