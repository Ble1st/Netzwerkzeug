package de.ble1st.netzwerkzeug.tools.net

/** Shared by [SubnetCalculator] and [NetworkScanner] — both need to walk/compute over an IPv4
 * address range. */
internal fun ipv4ToLong(ip: String): Long? {
    val parts = ip.trim().split(".")
    if (parts.size != 4) return null
    var result = 0L
    for (part in parts) {
        val octet = part.toIntOrNull() ?: return null
        if (octet !in 0..255) return null
        result = (result shl 8) or octet.toLong()
    }
    return result
}

internal fun longToIpv4(value: Long): String {
    val v = value and 0xFFFFFFFFL
    return "${(v shr 24) and 0xFF}.${(v shr 16) and 0xFF}.${(v shr 8) and 0xFF}.${v and 0xFF}"
}
