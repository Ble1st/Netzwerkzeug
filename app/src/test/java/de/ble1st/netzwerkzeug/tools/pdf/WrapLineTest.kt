package de.ble1st.netzwerkzeug.tools.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WrapLineTest {
    // Monospace-Modell: jedes Zeichen 1 Einheit breit.
    private fun wrap(line: String, width: Int) = ReportPdfExporter.wrapLine(line, width.toFloat()) { it.length.toFloat() }

    @Test fun shortLineUnchanged() {
        assertEquals(listOf("kurz"), wrap("kurz", 10))
    }

    @Test fun wrapsAtSpacesWithHangingIndent() {
        assertEquals(listOf("  Empfehlung: Dienst", "    abschalten"), wrap("  Empfehlung: Dienst abschalten", 20))
    }

    @Test fun hardSplitsLongWords() {
        val out = wrap("x " + "a".repeat(25), 10)
        assertTrue(out.all { it.length <= 10 })
        assertEquals("a".repeat(25), out.joinToString("") { it.trim() }.removePrefix("x"))
    }

    @Test fun neverExceedsWidth() {
        val line = "[Mittel] TLS: Veraltete TLS-Versionen aktiv – Server akzeptiert TLSv1, TLSv1.1 und sollte das nicht tun"
        for (w in listOf(15, 30, 60)) assertTrue(wrap(line, w).all { it.length <= w })
    }
}
