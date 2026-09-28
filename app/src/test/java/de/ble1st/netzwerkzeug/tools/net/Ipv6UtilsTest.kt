package de.ble1st.netzwerkzeug.tools.net

import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Ipv6UtilsTest {

    @Test
    fun `parses a fully expanded address`() {
        val value = ipv6ToBigInteger("2001:0db8:0000:0000:0000:0000:0000:0001")
        assertEquals(BigInteger("20010db8000000000000000000000001", 16), value)
    }

    @Test
    fun `parses zero-run compression`() {
        val value = ipv6ToBigInteger("2001:db8::1")
        assertEquals(BigInteger("20010db8000000000000000000000001", 16), value)
    }

    @Test
    fun `parses the unspecified address`() {
        assertEquals(BigInteger.ZERO, ipv6ToBigInteger("::"))
    }

    @Test
    fun `parses the loopback address`() {
        assertEquals(BigInteger.ONE, ipv6ToBigInteger("::1"))
    }

    @Test
    fun `parses an IPv4-mapped address`() {
        val value = ipv6ToBigInteger("::ffff:192.168.1.1")
        assertEquals(BigInteger("00000000000000000000ffffc0a80101", 16), value)
    }

    @Test
    fun `rejects more than one zero-run compression`() {
        assertNull(ipv6ToBigInteger("2001::db8::1"))
    }

    @Test
    fun `rejects too many groups`() {
        assertNull(ipv6ToBigInteger("1:2:3:4:5:6:7:8:9"))
    }

    @Test
    fun `rejects a group with invalid hex`() {
        assertNull(ipv6ToBigInteger("2001:zzzz::1"))
    }

    @Test
    fun `round-trips through canonical compressed form`() {
        val value = ipv6ToBigInteger("2001:0db8:0000:0000:0000:0000:0000:0001")!!
        assertEquals("2001:db8::1", bigIntegerToIpv6(value))
    }

    @Test
    fun `compresses the unspecified address to double-colon`() {
        assertEquals("::", bigIntegerToIpv6(BigInteger.ZERO))
    }
}
