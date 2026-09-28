package de.ble1st.netzwerkzeug.scanner.data

/** Stored on [ScannedDocumentEntity] as its plain `.name` string — same convention as
 * [ScannedPageEntity.filterMode] (a `FilterMode.name`), no TypeConverter needed. */
enum class OcrStatus { PENDING, RUNNING, DONE, FAILED }
