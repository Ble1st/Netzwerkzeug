package de.ble1st.netzwerkzeug.tools.net

import java.math.BigInteger

/** Pure-string IPv6 literal parser — deliberately not `InetAddress.getByName`, since
 * [SubnetCalculator] recomputes on every keystroke: a partially-typed, non-literal string handed
 * to `InetAddress` risks being treated as a hostname and triggering a real DNS lookup mid-typing,
 * exactly the kind of I/O a "pure math" calculator must never do. Handles the standard textual
 * forms per RFC 4291 §2.2: the full 8-group form, at most one "::" zero-run compression, and a
 * trailing embedded IPv4 tail (e.g. "::ffff:192.168.1.1"). */
internal fun ipv6ToBigInteger(address: String): BigInteger? {
    val trimmed = address.trim()
    if (trimmed.isEmpty()) return null

    val doubleColonIndex = trimmed.indexOf("::")
    if (doubleColonIndex >= 0 && trimmed.indexOf("::", doubleColonIndex + 1) >= 0) return null

    val allGroups: List<String> = if (doubleColonIndex >= 0) {
        val leftPart = trimmed.substring(0, doubleColonIndex)
        val rightPart = trimmed.substring(doubleColonIndex + 2)
        val leftGroups = expandIpv4Tail(if (leftPart.isEmpty()) emptyList() else leftPart.split(":")) ?: return null
        val rightGroups = expandIpv4Tail(if (rightPart.isEmpty()) emptyList() else rightPart.split(":")) ?: return null
        val missing = 8 - leftGroups.size - rightGroups.size
        if (missing < 0) return null
        leftGroups + List(missing) { "0" } + rightGroups
    } else {
        expandIpv4Tail(trimmed.split(":")) ?: return null
    }

    if (allGroups.size != 8) return null

    var result = BigInteger.ZERO
    for (group in allGroups) {
        if (group.isEmpty() || group.length > 4) return null
        val value = group.toIntOrNull(16) ?: return null
        if (value !in 0..0xFFFF) return null
        result = result.shiftLeft(16).or(BigInteger.valueOf(value.toLong()))
    }
    return result
}

/** A trailing embedded IPv4 tail (e.g. "::ffff:192.168.1.1") replaces the last group with the
 * IPv4 address's 32 bits, split into two 16-bit groups. Returns [groups] unchanged if the last
 * element has no dot at all. */
private fun expandIpv4Tail(groups: List<String>): List<String>? {
    val last = groups.lastOrNull() ?: return groups
    if ('.' !in last) return groups
    val octets = last.split(".")
    if (octets.size != 4) return null
    val values = octets.map { it.toIntOrNull() ?: return null }
    if (values.any { it !in 0..255 }) return null
    val hi = "%02x%02x".format(values[0], values[1])
    val lo = "%02x%02x".format(values[2], values[3])
    return groups.dropLast(1) + hi + lo
}

/** Canonical (RFC 5952) compressed textual form — the longest run of zero groups collapsed into
 * a single "::", ties broken toward the earliest run. */
internal fun bigIntegerToIpv6(value: BigInteger): String {
    val masked = value.and(BigInteger.ONE.shiftLeft(128).subtract(BigInteger.ONE))
    val hex = masked.toString(16).padStart(32, '0')
    val groups = hex.chunked(4).map { it.trimStart('0').ifEmpty { "0" } }

    var bestStart = -1
    var bestLen = 0
    var curStart = -1
    var curLen = 0
    for (i in groups.indices) {
        if (groups[i] == "0") {
            if (curStart < 0) curStart = i
            curLen++
            if (curLen > bestLen) {
                bestLen = curLen
                bestStart = curStart
            }
        } else {
            curStart = -1
            curLen = 0
        }
    }

    if (bestLen < 2) return groups.joinToString(":")
    val before = groups.subList(0, bestStart).joinToString(":")
    val after = groups.subList(bestStart + bestLen, groups.size).joinToString(":")
    return "$before::$after"
}
