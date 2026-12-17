package de.ble1st.netzwerkzeug.tools.net

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class DnsRecordType(val code: Int) {
    A(1), NS(2), CNAME(5), SOA(6), MX(15), TXT(16), AAAA(28), CAA(257)
}

data class DnsRecord(val name: String, val type: Int, val ttl: Long, val text: String)

/**
 * Response status of a completed query — deliberately distinct from an empty [DnsRecord] list.
 * "Nothing found" (NXDOMAIN, a domain that genuinely doesn't exist) and "something is broken"
 * (SERVFAIL, TIMEOUT, a resolver refusing the query) look identical if you only ever see an empty
 * list, which is exactly the distinction a troubleshooting tool exists to preserve.
 */
enum class DnsStatus { NOERROR, FORMERR, SERVFAIL, NXDOMAIN, NOTIMP, REFUSED, TIMEOUT, ERROR }

/**
 * One resolver's answer to one query: the [status] (see above), the matching [records], how long
 * the round trip took, which [resolver] answered, and whether that resolver marked the answer
 * DNSSEC-[authenticated] (the AD bit, RFC 4035 §3.2.3 — only meaningful if the resolver itself
 * validates DNSSEC; a resolver that doesn't validate always reports this as false, which is itself
 * a useful thing to know, not a defect in this tool).
 */
data class DnsQueryResult(
    val status: DnsStatus,
    val records: List<DnsRecord>,
    val durationMs: Long,
    val authenticated: Boolean,
    val resolver: String,
)

/** A named, well-known public resolver — for the "does this look different from another
 * resolver's point of view" comparison, one of the more reliable ways to tell a real
 * misconfiguration (every resolver agrees) from a propagation/cache/hijack issue (they don't). */
data class NamedResolver(val label: String, val host: String)

val WELL_KNOWN_RESOLVERS = listOf(
    NamedResolver("Cloudflare", "1.1.1.1"), // NOSONAR
    NamedResolver("Google", "8.8.8.8"), // NOSONAR
    NamedResolver("Quad9", "9.9.9.9"), // NOSONAR
)

/**
 * A hand-rolled raw DNS client (RFC 1035 message format + RFC 6844 CAA rdata + RFC 4035 AD bit),
 * since Android exposes no public API for MX/TXT/NS/CAA/SOA lookups or resolver selection —
 * `java.net.InetAddress` only covers A/AAAA against whichever resolver the OS picks. Wire format
 * verified against the actual RFC text rather than reconstructed from memory.
 */
class DnsClient {

    private val resolverPort = 53
    private val timeoutMs = 4000

    /** Queries [resolver] (a public one by default; pass the device's own configured DNS server,
     * from [NetworkConfigInspector], to check whether a problem is resolver-specific). Never
     * throws — an unreachable resolver, a timeout, or a malformed reply all resolve to a typed
     * [DnsStatus] rather than an exception, since a lookup tool must always show *something*
     * actionable instead of crashing the screen. */
    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    suspend fun query(
        name: String,
        type: DnsRecordType,
        resolver: String = WELL_KNOWN_RESOLVERS.first().host,
    ): DnsQueryResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        try {
            val queryBytes = buildQuery(name, type.code, Random.nextInt(0, 0xFFFF))
            val response = queryUdp(queryBytes, resolver)
                ?: return@withContext DnsQueryResult(DnsStatus.TIMEOUT, emptyList(), elapsed(startTime), false, resolver)
            var parsed = parseMessage(response)
            if (parsed.truncated) {
                queryTcp(queryBytes, resolver)?.let { tcpResponse -> parsed = parseMessage(tcpResponse) }
            }
            DnsQueryResult(
                status = parsed.status,
                records = parsed.records.filter { it.type == type.code },
                durationMs = elapsed(startTime),
                authenticated = parsed.authenticated,
                resolver = resolver,
            )
        } catch (e: SocketTimeoutException) {
            DnsQueryResult(DnsStatus.TIMEOUT, emptyList(), elapsed(startTime), false, resolver)
        } catch (e: Exception) {
            DnsQueryResult(DnsStatus.ERROR, emptyList(), elapsed(startTime), false, resolver)
        }
    }

    private fun elapsed(startTime: Long): Long = System.currentTimeMillis() - startTime

    private fun queryUdp(query: ByteArray, resolver: String): ByteArray? = try {
        DatagramSocket().use { socket -> // nosemgrep
            socket.soTimeout = timeoutMs
            val address = InetAddress.getByName(resolver)
            socket.send(DatagramPacket(query, query.size, address, resolverPort))
            val buffer = ByteArray(4096)
            val responsePacket = DatagramPacket(buffer, buffer.size)
            socket.receive(responsePacket)
            buffer.copyOf(responsePacket.length)
        }
    } catch (e: SocketTimeoutException) {
        null
    } catch (e: Exception) {
        null
    }

    private fun queryTcp(query: ByteArray, resolver: String): ByteArray? = try {
        Socket().use { socket -> // nosemgrep
            socket.connect(InetSocketAddress(resolver, resolverPort), timeoutMs) // nosemgrep
            socket.soTimeout = timeoutMs
            val out = DataOutputStream(socket.getOutputStream())
            out.writeShort(query.size)
            out.write(query)
            out.flush()
            val input = DataInputStream(socket.getInputStream())
            val length = input.readUnsignedShort()
            val buffer = ByteArray(length)
            input.readFully(buffer)
            buffer
        }
    } catch (e: Exception) {
        null
    }

    private fun buildQuery(name: String, qtype: Int, id: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeShort(id)
        dos.writeShort(0x0100) // flags: RD=1, everything else 0
        dos.writeShort(1) // QDCOUNT
        dos.writeShort(0) // ANCOUNT
        dos.writeShort(0) // NSCOUNT
        dos.writeShort(0) // ARCOUNT
        name.trim().trimEnd('.').split(".").filter { it.isNotEmpty() }.forEach { label ->
            val bytes = label.toByteArray(Charsets.US_ASCII)
            dos.writeByte(bytes.size)
            dos.write(bytes)
        }
        dos.writeByte(0) // root label
        dos.writeShort(qtype)
        dos.writeShort(1) // QCLASS = IN
        return out.toByteArray()
    }

    private data class ParsedMessage(
        val truncated: Boolean,
        val status: DnsStatus,
        val authenticated: Boolean,
        val records: List<DnsRecord>,
    )

    /** Parses the full header (RFC 1035 §4.1.1: TC at byte 2 bit 1, RCODE at byte 3 bits 0-3, AD
     * at byte 3 bit 5 per RFC 4035 §3.2.3) plus the answer section. Skips the question section
     * using the same name-decompression logic as the answer section, per RFC 1035 §4.1.4. */
    private fun parseMessage(buf: ByteArray): ParsedMessage {
        val flagsByte2 = buf[2].toInt() and 0xFF
        val flagsByte3 = buf[3].toInt() and 0xFF
        val truncated = (flagsByte2 shr 1) and 0x1 == 1
        val authenticated = (flagsByte3 shr 5) and 0x1 == 1
        val status = rcodeToStatus(flagsByte3 and 0x0F)
        val qdCount = readUShort(buf, 4)
        val anCount = readUShort(buf, 6)

        var offset = 12
        repeat(qdCount) {
            val (_, afterName) = readName(buf, offset)
            offset = afterName + 4 // QTYPE(2) + QCLASS(2)
        }

        val records = mutableListOf<DnsRecord>()
        repeat(anCount) {
            val (name, afterName) = readName(buf, offset)
            offset = afterName
            val type = readUShort(buf, offset); offset += 2
            offset += 2 // CLASS, unused
            val ttl = readUInt(buf, offset); offset += 4
            val rdLength = readUShort(buf, offset); offset += 2
            val rdataStart = offset
            val text = decodeRdata(buf, type, rdataStart, rdLength)
            records.add(DnsRecord(name, type, ttl, text))
            offset = rdataStart + rdLength
        }
        return ParsedMessage(truncated, status, authenticated, records)
    }

    private fun rcodeToStatus(rcode: Int): DnsStatus = when (rcode) {
        0 -> DnsStatus.NOERROR
        1 -> DnsStatus.FORMERR
        2 -> DnsStatus.SERVFAIL
        3 -> DnsStatus.NXDOMAIN
        4 -> DnsStatus.NOTIMP
        5 -> DnsStatus.REFUSED
        else -> DnsStatus.ERROR
    }

    private fun decodeRdata(buf: ByteArray, type: Int, start: Int, length: Int): String = try {
        when (type) {
            DnsRecordType.A.code -> InetAddress.getByAddress(buf.copyOfRange(start, start + 4)).hostAddress ?: ""
            DnsRecordType.AAAA.code -> InetAddress.getByAddress(buf.copyOfRange(start, start + 16)).hostAddress ?: ""
            DnsRecordType.NS.code, DnsRecordType.CNAME.code -> readName(buf, start).first
            DnsRecordType.MX.code -> {
                val preference = readUShort(buf, start)
                val exchange = readName(buf, start + 2).first
                "$preference $exchange"
            }
            DnsRecordType.SOA.code -> readSoa(buf, start)
            DnsRecordType.TXT.code -> readTxt(buf, start, length)
            DnsRecordType.CAA.code -> readCaa(buf, start, length)
            else -> ""
        }
    } catch (e: Exception) {
        ""
    }

    /** RFC 1035 §3.3.13: MNAME, RNAME, then four 32-bit fields (SERIAL, REFRESH, RETRY, EXPIRE)
     * plus a 32-bit MINIMUM. The serial number in particular is the standard way to check whether
     * secondary nameservers have picked up a recent zone change. */
    private fun readSoa(buf: ByteArray, start: Int): String {
        val (mname, afterMname) = readName(buf, start)
        val (rname, afterRname) = readName(buf, afterMname)
        var offset = afterRname
        val serial = readUInt(buf, offset); offset += 4
        val refresh = readUInt(buf, offset); offset += 4
        val retry = readUInt(buf, offset); offset += 4
        val expire = readUInt(buf, offset); offset += 4
        val minimum = readUInt(buf, offset)
        return "$mname $rname serial=$serial refresh=${refresh}s retry=${retry}s expire=${expire}s minimum=${minimum}s"
    }

    private fun readTxt(buf: ByteArray, start: Int, length: Int): String {
        val sb = StringBuilder()
        var offset = start
        val end = start + length
        while (offset < end) {
            val len = buf[offset].toInt() and 0xFF
            offset += 1
            sb.append(String(buf, offset, len, Charsets.US_ASCII))
            offset += len
        }
        return sb.toString()
    }

    private fun readCaa(buf: ByteArray, start: Int, length: Int): String {
        val flags = buf[start].toInt() and 0xFF
        val tagLength = buf[start + 1].toInt() and 0xFF
        val tag = String(buf, start + 2, tagLength, Charsets.US_ASCII)
        val valueStart = start + 2 + tagLength
        val valueLength = length - 2 - tagLength
        val value = String(buf, valueStart, valueLength, Charsets.US_ASCII)
        return "$tag $value" + if (flags and 0x80 != 0) " (critical)" else ""
    }

    /** Decodes a possibly-compressed domain name starting at [startOffset]. Returns the name and
     * the offset immediately after it in the *original* message — for a compressed name this is
     * right after the 2-byte pointer, not wherever the pointer chain eventually terminates (RFC
     * 1035 §4.1.4: the pointer is followed only for decoding, the outer cursor must resume past
     * the pointer itself). A guard caps pointer hops to reject malformed/looping input. */
    private fun readName(buf: ByteArray, startOffset: Int): Pair<String, Int> {
        val labels = mutableListOf<String>()
        var offset = startOffset
        var jumped = false
        var returnOffset = -1
        var guard = 0
        while (true) {
            if (guard++ > 128) break
            val len = buf[offset].toInt() and 0xFF
            when {
                len == 0 -> {
                    offset += 1
                    if (!jumped) returnOffset = offset
                    break
                }
                (len and 0xC0) == 0xC0 -> {
                    val pointerOffset = ((len and 0x3F) shl 8) or (buf[offset + 1].toInt() and 0xFF)
                    if (!jumped) {
                        returnOffset = offset + 2
                        jumped = true
                    }
                    offset = pointerOffset
                }
                else -> {
                    offset += 1
                    labels.add(String(buf, offset, len, Charsets.US_ASCII))
                    offset += len
                }
            }
        }
        return labels.joinToString(".") to (if (returnOffset >= 0) returnOffset else offset)
    }

    private fun readUShort(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun readUInt(buf: ByteArray, offset: Int): Long =
        ((buf[offset].toLong() and 0xFF) shl 24) or
            ((buf[offset + 1].toLong() and 0xFF) shl 16) or
            ((buf[offset + 2].toLong() and 0xFF) shl 8) or
            (buf[offset + 3].toLong() and 0xFF)
}
