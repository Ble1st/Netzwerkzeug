package de.ble1st.netzwerkzeug.scanner.cv

/** User-selectable processing mode applied to a (typically already rectified) page image. */
enum class FilterMode {
    /** No conversion — keep the original colors. */
    PHOTO,

    /** High-contrast black/white, tuned for printed/handwritten text. */
    DOCUMENT_BW,

    /** Plain grayscale, no thresholding. */
    GRAYSCALE,

    /** Glare/uneven-lighting reduction for whiteboard photos. */
    WHITEBOARD,
}
