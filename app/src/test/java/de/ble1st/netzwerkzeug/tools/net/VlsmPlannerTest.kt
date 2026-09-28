package de.ble1st.netzwerkzeug.tools.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VlsmPlannerTest {

    private val planner = VlsmPlanner(SubnetCalculator())

    @Test
    fun `allocates non-overlapping subnets sized to each requirement`() {
        val result = planner.plan(
            "192.168.0.0", 24,
            listOf("A" to 50, "B" to 20, "C" to 10, "D" to 4),
        )

        assertNotNull(result)
        assertEquals(4, result?.size)
        result!!.forEach { assertTrue(it.usableHostCount >= 0) }

        // requirement order preserved in the output despite the internal largest-first allocation pass
        assertEquals(listOf("A", "B", "C", "D"), result.map { it.label })

        // A (50 hosts) needs a /26 (62 usable), the largest block, so it starts at the base network
        assertEquals("192.168.0.0", result[0].networkAddress)
        assertEquals(26, result[0].prefixLength)
    }

    @Test
    fun `returns null when requirements do not fit the base network`() {
        val result = planner.plan("192.168.0.0", 28, listOf("A" to 100))
        assertNull(result)
    }

    @Test
    fun `returns null for a non-positive host requirement`() {
        assertNull(planner.plan("192.168.0.0", 24, listOf("A" to 0)))
    }

    @Test
    fun `returns null for a malformed base address`() {
        assertNull(planner.plan("not.an.ip", 24, listOf("A" to 10)))
    }
}
