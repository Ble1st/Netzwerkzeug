package de.ble1st.netzwerkzeug.tools.net

import java.math.BigInteger

data class SubnetInfo(
    val networkAddress: String,
    val broadcastAddress: String,
    val subnetMask: String,
    val wildcardMask: String,
    val firstUsableHost: String?,
    val lastUsableHost: String?,
    val usableHostCount: Long,
)

class SubnetCalculator {

    /** IPv4 only — CIDR prefix (0-32) against a dotted-quad address. Returns null on any
     * malformed input rather than throwing, so the UI can just show "invalid" live as the
     * user types. */
    fun calculate(ip: String, prefixLength: Int): SubnetInfo? {
        if (prefixLength !in 0..32) return null
        val ipLong = ipv4ToLong(ip) ?: return null

        val maskLong = if (prefixLength == 0) 0L else (0xFFFFFFFFL shl (32 - prefixLength)) and 0xFFFFFFFFL
        val wildcardLong = maskLong.inv() and 0xFFFFFFFFL
        val networkLong = ipLong and maskLong
        val broadcastLong = networkLong or wildcardLong

        val hostBits = 32 - prefixLength
        val usableHosts = if (hostBits <= 1) 0L else (1L shl hostBits) - 2
        val firstUsable = if (usableHosts > 0) longToIpv4(networkLong + 1) else null
        val lastUsable = if (usableHosts > 0) longToIpv4(broadcastLong - 1) else null

        return SubnetInfo(
            networkAddress = longToIpv4(networkLong),
            broadcastAddress = longToIpv4(broadcastLong),
            subnetMask = longToIpv4(maskLong),
            wildcardMask = longToIpv4(wildcardLong),
            firstUsableHost = firstUsable,
            lastUsableHost = lastUsable,
            usableHostCount = usableHosts,
        )
    }

    /** IPv6 has no broadcast address (and no "network"/"broadcast" addresses excluded from use
     * the way IPv4 does) — every address in the range, including the first, is a valid host
     * address, so unlike [calculate] there's no usable-vs-total distinction here. */
    fun calculateIpv6(address: String, prefixLength: Int): Ipv6SubnetInfo? {
        if (prefixLength !in 0..128) return null
        val addressValue = ipv6ToBigInteger(address) ?: return null

        val fullMask = BigInteger.ONE.shiftLeft(128).subtract(BigInteger.ONE)
        val networkMask = if (prefixLength == 0) BigInteger.ZERO else fullMask.shiftLeft(128 - prefixLength).and(fullMask)
        val networkValue = addressValue.and(networkMask)
        val hostMask = fullMask.shiftRight(prefixLength)
        val lastValue = networkValue.or(hostMask)

        return Ipv6SubnetInfo(
            networkAddress = bigIntegerToIpv6(networkValue),
            firstAddress = bigIntegerToIpv6(networkValue),
            lastAddress = bigIntegerToIpv6(lastValue),
            totalAddresses = BigInteger.ONE.shiftLeft(128 - prefixLength),
        )
    }
}

data class Ipv6SubnetInfo(
    val networkAddress: String,
    val firstAddress: String,
    val lastAddress: String,
    val totalAddresses: BigInteger,
)
