package de.ble1st.netzwerkzeug.tools.pdf

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import de.ble1st.netzwerkzeug.log.TLog
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val PAGE_WIDTH = 595 // A4 @ 72dpi
private const val PAGE_HEIGHT = 842
private const val MARGIN = 40f
private const val LINE_HEIGHT = 15f
private const val FOOTER_SPACE = 30f

/**
 * Text-Bericht als PDF für alle Werkzeuge: Titel, Erstellungszeit, Zeilen mit automatischem
 * Umbruch (Einrückung bleibt beim Umbruch erhalten) und Fußzeile „Seite x/y“. Monospace, damit
 * Tabellen wie Port-Listen und Ping-Ausgaben ausgerichtet bleiben.
 */
class ReportPdfExporter {

    fun export(title: String, lines: List<String>, outputFile: File) {
        val titlePaint = Paint().apply { textSize = 16f; isFakeBoldText = true; isAntiAlias = true }
        val metaPaint = Paint().apply { textSize = 9f; color = Color.DKGRAY; isAntiAlias = true }
        val bodyPaint = Paint().apply { textSize = 9.5f; typeface = Typeface.MONOSPACE; isAntiAlias = true }
        val maxWidth = PAGE_WIDTH - 2 * MARGIN
        val created = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY).format(Date())

        val wrapped = lines.flatMap { wrapLine(it, maxWidth) { s -> bodyPaint.measureText(s) } }
        val firstPageCapacity = ((PAGE_HEIGHT - FOOTER_SPACE - (MARGIN + LINE_HEIGHT * 2.5f)) / LINE_HEIGHT).toInt()
        val pageCapacity = ((PAGE_HEIGHT - FOOTER_SPACE - MARGIN) / LINE_HEIGHT).toInt()
        val pages = buildList {
            add(wrapped.take(firstPageCapacity))
            wrapped.drop(firstPageCapacity).chunked(pageCapacity).forEach { add(it) }
        }

        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, pageLines ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create())
                val canvas = page.canvas
                var y = MARGIN
                if (index == 0) {
                    canvas.drawText(title, MARGIN, y, titlePaint)
                    y += LINE_HEIGHT
                    canvas.drawText("Erstellt mit Netzwerkzeug am $created", MARGIN, y, metaPaint)
                    y += LINE_HEIGHT * 1.5f
                }
                for (line in pageLines) {
                    canvas.drawText(line, MARGIN, y, bodyPaint)
                    y += LINE_HEIGHT
                }
                val footer = "$title · Seite ${index + 1}/${pages.size}"
                canvas.drawText(footer, MARGIN, PAGE_HEIGHT - FOOTER_SPACE / 2, metaPaint)
                document.finishPage(page)
            }
            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { document.writeTo(it) }
        } finally {
            document.close()
        }
        TLog.i(TAG, "PDF „$title“: ${lines.size} Zeilen → ${wrapped.size} umbrochen, ${pages.size} Seiten, ${outputFile.length()} Bytes")
    }

    companion object {
        private const val TAG = "ReportPdf"

        /**
         * Bricht [line] an Leerzeichen so um, dass jede Zeile höchstens [maxWidth] breit ist
         * (gemessen mit [measure]). Folgezeilen übernehmen die führende Einrückung plus zwei
         * Leerzeichen; Wörter breiter als eine Zeile werden hart getrennt. Reine Logik, JVM-testbar.
         */
        fun wrapLine(line: String, maxWidth: Float, measure: (String) -> Float): List<String> {
            if (measure(line) <= maxWidth) return listOf(line)
            val indent = line.takeWhile { it == ' ' } + "  "
            val out = mutableListOf<String>()
            var current = StringBuilder(line.takeWhile { it == ' ' })
            var prefixOnly = true
            for (word in line.trimStart().split(' ')) {
                val candidate = if (prefixOnly) current.toString() + word else "$current $word"
                if (measure(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                    prefixOnly = false
                    continue
                }
                if (!prefixOnly) {
                    out += current.toString()
                    current = StringBuilder(indent)
                }
                // Wort passt auch allein nicht: hart trennen.
                var rest = word
                while (measure(current.toString() + rest) > maxWidth && rest.length > 1) {
                    var cut = rest.length - 1
                    while (cut > 1 && measure(current.toString() + rest.take(cut)) > maxWidth) cut--
                    out += current.toString() + rest.take(cut)
                    current = StringBuilder(indent)
                    rest = rest.drop(cut)
                }
                current.append(rest)
                prefixOnly = false
            }
            if (current.isNotBlank()) out += current.toString()
            return out
        }
    }
}
