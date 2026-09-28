package de.ble1st.netzwerkzeug.tools.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Ipv4UtilsTest {

    @Test
    fun `converts a dotted-quad address to its numeric form and back`() {
        val value = ipv4ToLong("192.168.1.130")
        assertEquals(3232235906L, value)
        assertEquals("192.168.1.130", longToIpv4(value!!))
    }

    @Test
    fun `round-trips the address space boundaries`() {
        assertEquals("0.0.0.0", longToIpv4(ipv4ToLong("0.0.0.0")!!))
        assertEquals("255.255.255.255", longToIpv4(ipv4ToLong("255.255.255.255")!!))
    }

    @Test
    fun `rejects an address with the wrong number of octets`() {
        assertNull(ipv4ToLong("10.0.0"))
        assertNull(ipv4ToLong("10.0.0.0.1"))
    }

    @Test
    fun `rejects an out-of-range octet`() {
        assertNull(ipv4ToLong("10.0.0.256"))
        assertNull(ipv4ToLong("10.0.0.-1"))
    }

    @Test
    fun `rejects non-numeric octets`() {
        assertNull(ipv4ToLong("10.0.0.abc"))
    }
}
