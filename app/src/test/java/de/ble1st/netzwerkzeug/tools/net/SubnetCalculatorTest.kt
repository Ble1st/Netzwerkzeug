package de.ble1st.netzwerkzeug.tools.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubnetCalculatorTest {

    private val calculator = SubnetCalculator()

    @Test
    fun `computes a typical class C subnet`() {
        val info = calculator.calculate("192.168.1.130", 24)

        assertEquals("192.168.1.0", info?.networkAddress)
        assertEquals("192.168.1.255", info?.broadcastAddress)
        assertEquals("255.255.255.0", info?.subnetMask)
        assertEquals("0.0.0.255", info?.wildcardMask)
        assertEquals("192.168.1.1", info?.firstUsableHost)
        assertEquals("192.168.1.254", info?.lastUsableHost)
        assertEquals(254L, info?.usableHostCount)
    }

    @Test
    fun `a slash-31 point-to-point link has no usable hosts`() {
        val info = calculator.calculate("10.0.0.0", 31)

        assertEquals(0L, info?.usableHostCount)
        assertNull(info?.firstUsableHost)
        assertNull(info?.lastUsableHost)
    }

    @Test
    fun `a slash-32 host route has no usable hosts`() {
        val info = calculator.calculate("10.0.0.5", 32)

        assertEquals(0L, info?.usableHostCount)
        assertEquals("10.0.0.5", info?.networkAddress)
        assertEquals("10.0.0.5", info?.broadcastAddress)
    }

    @Test
    fun `a slash-0 network covers the entire address space`() {
        val info = calculator.calculate("8.8.8.8", 0)

        assertEquals("0.0.0.0", info?.networkAddress)
        assertEquals("255.255.255.255", info?.broadcastAddress)
    }

    @Test
    fun `rejects a prefix length outside 0 to 32`() {
        assertNull(calculator.calculate("10.0.0.1", 33))
        assertNull(calculator.calculate("10.0.0.1", -1))
    }

    @Test
    fun `rejects a malformed address`() {
        assertNull(calculator.calculate("10.0.0", 24))
        assertNull(calculator.calculate("10.0.0.256", 24))
        assertNull(calculator.calculate("not.an.ip.address", 24))
    }
}
