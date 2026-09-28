package de.ble1st.netzwerkzeug.tools.net


data class VlsmAllocation(
    val label: String,
    val networkAddress: String,
    val prefixLength: Int,
    val firstUsableHost: String?,
    val lastUsableHost: String?,
    val usableHostCount: Long,
)

/** Classic greedy-largest-first VLSM allocation, built on [SubnetCalculator]'s existing IPv4
 * primitives: sort requirements by descending host count, carve each one off the next
 * block-size-aligned address within the base network, in that order — minimizes fragmentation
 * compared to allocating in the order the user typed them. */
class VlsmPlanner constructor(
    private val subnetCalculator: SubnetCalculator,
) {
    /** Returns `null` if [baseAddress]/[basePrefixLength] is malformed, any requirement is
     * non-positive, or the requirements don't fit inside the base network at all. */
    fun plan(baseAddress: String, basePrefixLength: Int, requirements: List<Pair<String, Int>>): List<VlsmAllocation>? {
        if (basePrefixLength !in 0..32 || requirements.isEmpty()) return null
        val baseNetwork = ipv4ToLong(baseAddress) ?: return null
        val baseMask = if (basePrefixLength == 0) 0L else (0xFFFFFFFFL shl (32 - basePrefixLength)) and 0xFFFFFFFFL
        val baseStart = baseNetwork and baseMask
        val baseEnd = baseStart or (baseMask.inv() and 0xFFFFFFFFL)

        var cursor = baseStart
        val results = mutableListOf<VlsmAllocation>()
        for ((label, hostsNeeded) in requirements.sortedByDescending { it.second }) {
            if (hostsNeeded <= 0) return null
            val prefix = smallestPrefixFor(hostsNeeded) ?: return null
            val blockSize = 1L shl (32 - prefix)
            val alignedStart = ((cursor + blockSize - 1) / blockSize) * blockSize
            val blockEnd = alignedStart + blockSize - 1
            if (blockEnd > baseEnd) return null

            val info = subnetCalculator.calculate(longToIpv4(alignedStart), prefix) ?: return null
            results.add(VlsmAllocation(label, info.networkAddress, prefix, info.firstUsableHost, info.lastUsableHost, info.usableHostCount))
            cursor = blockEnd + 1
        }
        // Re-sort into the caller's original requirement order — the greedy pass above only needs
        // descending-size order to minimize fragmentation, but the result should read back in the
        // order the user asked for their networks.
        val orderByLabel = requirements.map { it.first }
        return results.sortedBy { orderByLabel.indexOf(it.label) }
    }

    /** Smallest prefix length whose usable-host count (accounting for the network/broadcast
     * addresses) covers [hostsNeeded]. */
    private fun smallestPrefixFor(hostsNeeded: Int): Int? {
        for (prefix in 30 downTo 0) {
            val hostBits = 32 - prefix
            val usable = if (hostBits <= 1) 0L else (1L shl hostBits) - 2
            if (usable >= hostsNeeded) return prefix
        }
        return null
    }
}
