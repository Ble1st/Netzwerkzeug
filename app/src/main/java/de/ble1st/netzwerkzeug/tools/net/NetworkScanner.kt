package de.ble1st.netzwerkzeug.tools.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import androidx.core.content.getSystemService
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withContext

data class LocalSubnet(val ownIp: String, val prefixLength: Int, val info: SubnetInfo)

/**
 * IPv6-Adresse des eigenen Geräts. Ein /64 lässt sich nicht durchpingen (2^64 Adressen), und
 * Android-Apps dürfen keine ICMPv6-Echos an die All-Nodes-Gruppe senden — deshalb zeigt die App
 * die Präfixe an und prüft gezielt eingegebene Adressen, statt ein Subnetz zu durchsuchen.
 */
data class LocalIpv6(val address: String, val prefixLength: Int, val linkLocal: Boolean)

/** How a host was found — [TCP] covers the common case of an ICMP-firewalled host (Windows'
 * default firewall blocks ping but not incoming TCP to open ports); [MDNS] means the address was
 * never directly reachability-probed at all, only ever seen announcing an mDNS service (kept
 * distinct from a plain hostname lookup since it says something different about the host). */
enum class DiscoveryMethod { ICMP, TCP, MDNS }

data class ScannedHost(
    val ipAddress: String,
    val hostname: String?,
    val latencyMs: Double?,
    val reachableVia: DiscoveryMethod,
)

class NetworkScanner constructor(
    private val context: Context,
    private val pingTool: PingTool,
    private val subnetCalculator: SubnetCalculator,
    private val mdnsHostResolver: MdnsHostResolver,
) {
    private val connectivityManager = context.getSystemService<ConnectivityManager>()!!

    /** The device's own IPv4 address + prefix on the currently active network, read straight
     * from LinkProperties — no guessing at a netmask, this is the value Android itself uses. */
    fun currentSubnet(): LocalSubnet? {
        val network = connectivityManager.activeNetwork ?: return null
        val linkProperties = connectivityManager.getLinkProperties(network) ?: return null
        val linkAddress = linkProperties.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return null
        val ownIp = linkAddress.address.hostAddress ?: return null
        val info = subnetCalculator.calculate(ownIp, linkAddress.prefixLength) ?: return null
        return LocalSubnet(ownIp, linkAddress.prefixLength, info)
    }

    /** Alle IPv6-Adressen (global, ULA, link-local) des aktiven Netzwerks samt Präfixlänge. */
    fun localIpv6Addresses(): List<LocalIpv6> {
        val network = connectivityManager.activeNetwork ?: return emptyList()
        val linkProperties = connectivityManager.getLinkProperties(network) ?: return emptyList()
        return linkProperties.linkAddresses
            .filter { it.address is Inet6Address }
            .mapNotNull { linkAddress -> linkAddress.toLocalIpv6() }
    }

    private fun LinkAddress.toLocalIpv6(): LocalIpv6? {
        val address = address as? Inet6Address ?: return null
        val host = address.hostAddress ?: return null
        return LocalIpv6(host, prefixLength, address.isLinkLocalAddress)
    }

    /** Pings every usable address in [subnet] with bounded parallelism, emitting each host that
     * actually replies together with its round-trip time and reverse-DNS hostname (if any).
     * Bails out on subnets larger than [MAX_HOSTS] (e.g. a /8) rather than silently pinging tens
     * of thousands of addresses.
     *
     * MAC addresses were dropped from this result: `/proc/net/arp` looked world-readable when
     * checked via `adb shell` (shell UID), but a regular app's own UID gets "Permission denied"
     * on the same file (confirmed via `run-as`) — SELinux blocks the untrusted_app domain from
     * it. There is no ARP-table API without root, so per-host MAC lookup just isn't possible
     * here; the earlier "verify via adb shell" check was misleading because shell has broader
     * file access than the app process it was meant to stand in for. */
    fun scan(subnet: LocalSubnet, maxConcurrency: Int = 24): Flow<ScannedHost> = channelFlow {
        val first = subnet.info.firstUsableHost?.let { ipv4ToLong(it) } ?: return@channelFlow
        val last = subnet.info.lastUsableHost?.let { ipv4ToLong(it) } ?: return@channelFlow
        if (last < first || last - first + 1 > MAX_HOSTS) return@channelFlow

        // Collected once, up front, into a plain immutable Map — the per-host coroutines below
        // only ever read it afterward, so no synchronization is needed despite running with
        // maxConcurrency across several threads.
        val mdnsHosts = mdnsHostResolver.discover().toList().associate { it.ipAddress to it.name }

        val dispatcher = Dispatchers.IO.limitedParallelism(maxConcurrency)
        (first..last).map { ipLong ->
            async(dispatcher) {
                val ip = longToIpv4(ipLong)
                val result = pingTool.checkHost(ip)
                if (result.reachable) {
                    send(ScannedHost(ip, resolveHostname(ip) ?: mdnsHosts[ip], result.latencyMs, DiscoveryMethod.ICMP))
                    return@async
                }
                // Ping-unreachable is not the same as unreachable — a firewalled-but-alive host
                // (Windows' default firewall being the common case) still answers a TCP connect.
                if (tcpProbe(ip)) {
                    send(ScannedHost(ip, mdnsHosts[ip], latencyMs = null, DiscoveryMethod.TCP))
                }
            }
        }.awaitAll()
    }.flowOn(Dispatchers.IO)

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun tcpProbe(ip: String): Boolean = withContext(Dispatchers.IO) {
        TCP_PROBE_PORTS.any { port ->
            try {
                Socket().use { socket -> // nosemgrep
                    socket.connect(InetSocketAddress(ip, port), TCP_PROBE_TIMEOUT_MS) // nosemgrep
                    true
                }
            } catch (e: Exception) {
                false
            }
        }
    }

    private fun resolveHostname(ip: String): String? = try {
        val canonical = InetAddress.getByName(ip).canonicalHostName
        canonical.takeIf { it != ip }
    } catch (e: Exception) {
        null
    }

    companion object {
        internal const val MAX_HOSTS = 1024
        private val TCP_PROBE_PORTS = listOf(445, 80, 443)
        private const val TCP_PROBE_TIMEOUT_MS = 300
    }
}
