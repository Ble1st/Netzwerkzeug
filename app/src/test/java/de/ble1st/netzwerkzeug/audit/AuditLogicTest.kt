package de.ble1st.netzwerkzeug.audit

import de.ble1st.netzwerkzeug.audit.checks.PortServiceCheck
import de.ble1st.netzwerkzeug.audit.checks.TlsAuditCheck
import de.ble1st.netzwerkzeug.audit.ui.AuditViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class AuditLogicTest {
    @Test fun parseTargetStripsSchemePathAndPort() {
        assertEquals("nas.local" to false, AuditTarget.parse("https://nas.local:5001/webman"))
        assertEquals("192.168.1.10" to true, AuditTarget.parse(" 192.168.1.10 "))
        assertEquals("fe80::1" to true, AuditTarget.parse("[fe80::1]:443"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseRejectsEmpty() {
        AuditTarget.parse("   ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseRejectsShellCharacters() {
        AuditTarget.parse("host;rm -rf")
    }

    @Test fun privateRanges() {
        fun p(ip: String) = AuditTarget.isPrivateAddress(InetAddress.getByName(ip))
        assertTrue(p("10.0.0.1")); assertTrue(p("172.16.5.5")); assertTrue(p("192.168.178.1"))
        assertTrue(p("100.64.1.1")); assertTrue(p("127.0.0.1")); assertTrue(p("fd00::1"))
        assertFalse(p("8.8.8.8")); assertFalse(p("100.128.0.1")); assertFalse(p("2001:4860::8888"))
    }

    @Test fun severityDependsOnExposure() {
        assertEquals(Severity.INFO, AuditPorts.assess(445, isPrivate = true)?.severity)
        assertEquals(Severity.HIGH, AuditPorts.assess(445, isPrivate = false)?.severity)
        assertEquals(Severity.HIGH, AuditPorts.assess(23, isPrivate = true)?.severity)
        assertEquals(Severity.HIGH, AuditPorts.assess(2375, isPrivate = true)?.severity)
        assertNull(AuditPorts.assess(443, isPrivate = false))
    }

    @Test fun portListParser() {
        assertEquals(listOf(22, 80, 8000, 8001, 8002), AuditViewModel.parsePortList("80, 22 8000-8002"))
        assertNull(AuditViewModel.parsePortList(""))
        assertNull(AuditViewModel.parsePortList("0"))
        assertNull(AuditViewModel.parsePortList("70000"))
        assertNull(AuditViewModel.parsePortList("10-5"))
        assertNull(AuditViewModel.parsePortList("1-65535"))
        assertNull(AuditViewModel.parsePortList("abc"))
    }

    @Test fun weakCiphers() {
        assertEquals(Severity.HIGH, TlsAuditCheck.weakCipherReason("TLS_RSA_WITH_RC4_128_SHA")?.first)
        assertEquals(Severity.MEDIUM, TlsAuditCheck.weakCipherReason("TLS_RSA_WITH_3DES_EDE_CBC_SHA")?.first)
        assertEquals(Severity.LOW, TlsAuditCheck.weakCipherReason("TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA")?.first)
        assertEquals(Severity.LOW, TlsAuditCheck.weakCipherReason("TLS_RSA_WITH_AES_128_GCM_SHA256")?.first)
        assertNull(TlsAuditCheck.weakCipherReason("TLS_AES_128_GCM_SHA256"))
        assertNull(TlsAuditCheck.weakCipherReason("TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256"))
    }

    @Test fun bannerSanitizing() {
        assertEquals("SSH-2.0-OpenSSH_9.6", PortServiceCheck.sanitizeBanner("SSH-2.0-OpenSSH_9.6\r\n".toByteArray()))
        assertEquals("220 ftp | 220 ready", PortServiceCheck.sanitizeBanner("220 ftp\r\n220 ready\r\n".toByteArray()))
        assertEquals("a·b", PortServiceCheck.sanitizeBanner(byteArrayOf('a'.code.toByte(), 0x1B, 'b'.code.toByte())))
        assertNull(PortServiceCheck.sanitizeBanner("\r\n".toByteArray()))
    }

    @Test fun scoreAndGrade() {
        fun report(vararg sev: Severity) = AuditReport(
            target = "x", resolvedAddress = null, isPrivateTarget = true, checks = emptyList(),
            authorization = Authorization("x", "Eigentümer", 0), startedAtMillis = 0, durationMs = 0,
            openPorts = emptyList(), findings = sev.map { Finding(AuditCheck.PORTS, it, "t", "d") },
        )
        assertEquals(100, report(Severity.OK, Severity.INFO).score)
        assertEquals("A", report().grade)
        assertEquals(87, report(Severity.MEDIUM, Severity.LOW).score)
        assertEquals("B", report(Severity.MEDIUM, Severity.LOW).grade)
        assertEquals(0, report(Severity.HIGH, Severity.HIGH, Severity.HIGH, Severity.HIGH, Severity.HIGH).score)
        assertEquals("F", report(Severity.HIGH, Severity.HIGH, Severity.HIGH).grade)
    }
}
