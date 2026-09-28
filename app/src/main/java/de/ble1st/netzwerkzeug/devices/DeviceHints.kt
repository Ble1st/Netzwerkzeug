package de.ble1st.netzwerkzeug.devices

/**
 * Grobe Geräte-Einordnung aus offenen Ports – wie bei Vernet nur ein Hinweis, keine Erkennung.
 * MAC/Hersteller (OUI) gibt es auf Android ohne Root nicht (`/proc/net/arp` ist per SELinux gesperrt,
 * siehe NetworkScanner).
 */
object DeviceHints {
    /** Ports für die Geräte-Detailansicht: Dienste, die für die Einordnung im LAN aussagekräftig sind. */
    val DETAIL_PORTS = listOf(
        21, 22, 23, 53, 80, 139, 443, 445, 515, 548, 554, 631, 1883, 3389, 5000, 5001, 8008, 8009, 8080, 8443, 9100, 62078,
    )

    private val NAMES = mapOf(
        21 to "FTP", 22 to "SSH", 23 to "Telnet", 53 to "DNS", 80 to "HTTP", 139 to "NetBIOS", 443 to "HTTPS",
        445 to "SMB", 515 to "LPD (Drucker)", 548 to "AFP", 554 to "RTSP (Kamera)", 631 to "IPP (Drucker)",
        1883 to "MQTT", 3389 to "RDP", 5000 to "Synology DSM/UPnP", 5001 to "Synology DSM (HTTPS)",
        8008 to "Google Cast", 8009 to "Google Cast", 8080 to "HTTP-alt", 8443 to "HTTPS-alt",
        9100 to "RAW-Druck (JetDirect)", 62078 to "Apple-Gerät (lockdownd)",
    )

    fun serviceName(port: Int): String = NAMES[port] ?: "?"

    fun guess(openPorts: Set<Int>, isGateway: Boolean, hostname: String?): String {
        val h = hostname?.lowercase().orEmpty()
        return when {
            isGateway -> "Router / Gateway"
            9100 in openPorts || 631 in openPorts || 515 in openPorts -> "Drucker / Multifunktionsgerät"
            5000 in openPorts && 5001 in openPorts -> "NAS (Synology?)"
            8008 in openPorts || 8009 in openPorts -> "Streaming-Gerät (Chromecast/Smart-TV)"
            62078 in openPorts -> "iPhone/iPad"
            554 in openPorts -> "IP-Kamera / NVR"
            3389 in openPorts || (445 in openPorts && 139 in openPorts && 22 !in openPorts) -> "Windows-PC/-Server"
            445 in openPorts && 22 in openPorts -> "NAS / Linux-Server mit Samba"
            548 in openPorts -> "Mac / Time-Machine-Ziel"
            22 in openPorts -> "Linux/Unix-Gerät"
            1883 in openPorts -> "IoT/Smart-Home-Zentrale"
            "android" in h || "galaxy" in h || "pixel" in h -> "Android-Gerät"
            "iphone" in h || "ipad" in h -> "iPhone/iPad"
            openPorts.isEmpty() -> "Unbekannt (keine offenen Ports – z. B. Smartphone)"
            else -> "Unbekannt"
        }
    }
}
