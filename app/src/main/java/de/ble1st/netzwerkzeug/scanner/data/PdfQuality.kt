package de.ble1st.netzwerkzeug.scanner.data

/** Export-time size/quality presets. Not persisted — purely a parameter to [ScanRepository.saveDocument]. */
enum class PdfQuality(val jpegQuality: Int, val maxDimensionPx: Int?) {
    HIGH(jpegQuality = 95, maxDimensionPx = null),
    MEDIUM(jpegQuality = 85, maxDimensionPx = 2000),
    SMALL(jpegQuality = 65, maxDimensionPx = 1200),
}
