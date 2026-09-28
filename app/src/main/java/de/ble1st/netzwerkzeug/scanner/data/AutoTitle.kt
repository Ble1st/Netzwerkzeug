package de.ble1st.netzwerkzeug.scanner.data

/** Shared between [de.ble1st.netzwerkzeug.scanner.ui.PageListViewModel] (which generates the
 * default title) and [ScanRepository] (which only auto-renames a document from its OCR text if
 * the title still looks untouched) — both need the exact same prefix. */
internal const val AUTO_TITLE_PREFIX = "Scan vom "
