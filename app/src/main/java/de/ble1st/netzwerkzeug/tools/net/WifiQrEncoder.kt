package de.ble1st.netzwerkzeug.tools.net

enum class WifiSecurityType(val qrCode: String, val label: String) {
    WPA("WPA", "WPA/WPA2"),
    WEP("WEP", "WEP"),
    NONE("nopass", "Kein Passwort"),
}

/** Builds the standard `WIFI:` QR payload (as understood by every phone's built-in camera QR
 * scanner, no app-specific format) — pure string building, no I/O. */
object WifiQrEncoder {

    fun buildPayload(ssid: String, password: String, security: WifiSecurityType): String {
        val builder = StringBuilder("WIFI:T:${security.qrCode};S:${escape(ssid)};")
        if (security != WifiSecurityType.NONE) {
            builder.append("P:${escape(password)};")
        }
        builder.append(";")
        return builder.toString()
    }

    /** Escapes the characters the WIFI QR spec treats as field separators. */
    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace(":", "\\:")
        .replace("\"", "\\\"")
}
