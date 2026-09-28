package de.ble1st.netzwerkzeug.tools.pdf

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream

private const val PAGE_WIDTH = 595 // A4 @ 72dpi
private const val PAGE_HEIGHT = 842
private const val MARGIN = 40f
private const val LINE_HEIGHT = 18f

/**
 * Simple text-report PDF export for FiSi tool results (network scan / port scan / domain check) —
 * a title plus a flat list of text lines, paginated at a fixed A4 size. Deliberately standalone
 * from `:scanner`'s `PdfExporter`/`TesseractEngine` (bitmap-page-based, a completely different
 * shape of document) rather than a cross-module dependency between two otherwise-independent
 * feature modules.
 */
class ReportPdfExporter {

    fun export(title: String, lines: List<String>, outputFile: File) {
        val document = PdfDocument()
        val titlePaint = Paint().apply { textSize = 16f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { textSize = 11f }

        var pageNumber = 0
        fun startPage(): PdfDocument.Page {
            pageNumber++
            return document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        }

        var page = startPage()
        var canvas: Canvas = page.canvas
        var y = MARGIN
        canvas.drawText(title, MARGIN, y, titlePaint)
        y += LINE_HEIGHT * 1.5f

        for (line in lines) {
            if (y > PAGE_HEIGHT - MARGIN) {
                document.finishPage(page)
                page = startPage()
                canvas = page.canvas
                y = MARGIN
            }
            canvas.drawText(line, MARGIN, y, bodyPaint)
            y += LINE_HEIGHT
        }
        document.finishPage(page)

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { document.writeTo(it) }
        document.close()
    }
}
