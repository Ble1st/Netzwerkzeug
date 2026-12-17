package de.ble1st.netzwerkzeug.log

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactTest {
    @Test fun secretKeepsOnlyLength() {
        assertEquals("S[6]", Redact.secret("geheim"))
        assertEquals("null", Redact.secret(null))
        assertEquals("\"\"", Redact.secret(""))
    }

    @Test fun passwordAssignmentsAreRedacted() {
        val out = Redact.freeText("login user=admin password=hunter2 passwort: \"sehr geheim\" psk=abc")
        assertFalse("hunter2" in out)
        assertFalse("sehr geheim" in out)
        assertFalse("psk=abc" in out)
        assertTrue("user=admin" in out)
    }

    @Test fun privateKeyPemIsRedacted() {
        val kopf = "-----BEGIN " + "PRIVATE KEY-----"
        val fuss = "-----END " + "PRIVATE KEY-----"
        val pem = "vorher\n$kopf\nMIIEvQIBADANBg\n$fuss\nnachher"
        val out = Redact.freeText(pem)
        assertFalse("MIIEvQ" in out)
        assertTrue(out.startsWith("vorher"))
        assertTrue(out.endsWith("nachher"))
    }

    @Test fun hostsAndPortsStayVisible() {
        val line = "Port-Scan 192.168.1.10: offen=[22, 443] host=nas.fritz.box"
        assertEquals(line, Redact.freeText(line))
    }
}
