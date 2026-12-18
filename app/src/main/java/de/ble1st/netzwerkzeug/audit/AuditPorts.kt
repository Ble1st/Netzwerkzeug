package de.ble1st.netzwerkzeug.audit

/** Port-Profile und die Einordnung bekannter Dienste. */
object AuditPorts {
    val SERVER_PORTS = listOf(
        21, 22, 23, 25, 53, 80, 110, 111, 135, 139, 143, 389, 443, 445, 465, 587, 636, 873, 993, 995,
        1433, 1521, 1883, 2049, 2375, 2376, 3000, 3306, 3389, 5000, 5432, 5601, 5672, 5900, 5984, 6379,
        6443, 8000, 8080, 8081, 8443, 8888, 9000, 9090, 9200, 10250, 11211, 15672, 27017,
    )
    val WEB_PORTS = listOf(80, 443, 8080, 8443)

    /** Ports, auf denen eine SSH-Kennung erwartet wird. */
    val SSH_PORTS = setOf(22, 2222)

    /** Ports, auf denen direkt TLS gesprochen wird (kein STARTTLS). */
    val DIRECT_TLS_PORTS = setOf(443, 465, 636, 993, 995, 2376, 6443, 8443)

    val SERVICE_NAMES = mapOf(
        21 to "FTP", 22 to "SSH", 23 to "Telnet", 25 to "SMTP", 53 to "DNS", 80 to "HTTP", 110 to "POP3",
        111 to "rpcbind", 135 to "MS-RPC", 139 to "NetBIOS", 143 to "IMAP", 389 to "LDAP", 443 to "HTTPS",
        445 to "SMB", 465 to "SMTPS", 587 to "SMTP-Submission", 636 to "LDAPS", 873 to "rsync", 993 to "IMAPS",
        995 to "POP3S", 1433 to "MS-SQL", 1521 to "Oracle-DB", 1883 to "MQTT", 2049 to "NFS",
        2375 to "Docker-API (unverschlüsselt)", 2376 to "Docker-API (TLS)", 3000 to "Web-App/Grafana",
        3306 to "MySQL/MariaDB", 3389 to "RDP", 5000 to "Web-App", 5432 to "PostgreSQL", 5601 to "Kibana",
        5672 to "AMQP", 5900 to "VNC", 5984 to "CouchDB", 6379 to "Redis", 6443 to "Kubernetes-API",
        8000 to "HTTP-alt", 8080 to "HTTP-Proxy/alt", 8081 to "HTTP-alt", 8443 to "HTTPS-alt", 8888 to "HTTP-alt",
        9000 to "Web-App/PHP-FPM", 9090 to "Prometheus/Cockpit", 9200 to "Elasticsearch", 10250 to "Kubelet",
        11211 to "Memcached", 15672 to "RabbitMQ-Management", 27017 to "MongoDB",
    )

    fun serviceName(port: Int): String = SERVICE_NAMES[port] ?: "unbekannt"

    /**
     * Bewertung eines offenen Ports. Die Schwere hängt davon ab, ob das Ziel privat ist: SMB oder
     * eine Datenbank im LAN ist Alltag, aus dem Internet erreichbar ein ernstes Problem.
     */
    fun assess(port: Int, isPrivate: Boolean): Finding? {
        fun f(sev: Severity, title: String, detail: String, rec: String) =
            Finding(AuditCheck.PORTS, sev, title, detail, rec)
        val where = if (isPrivate) "im lokalen Netz" else "aus dem Internet"
        return when (port) {
            23 -> f(Severity.HIGH, "Telnet offen (Port 23)", "Telnet überträgt Zugangsdaten und Sitzung im Klartext.",
                "Telnet abschalten und SSH verwenden.")
            21 -> f(Severity.MEDIUM, "FTP offen (Port 21)", "Klassisches FTP überträgt Passwörter im Klartext.",
                "SFTP (über SSH) oder FTPS verwenden, FTP abschalten.")
            110, 143 -> f(Severity.LOW, "${serviceName(port)} ohne TLS-Port offen ($port)",
                "Auf diesem Port ist die Verbindung nur mit STARTTLS verschlüsselt – ohne STARTTLS-Pflicht im Klartext.",
                "STARTTLS erzwingen oder nur ${if (port == 110) "995 (POP3S)" else "993 (IMAPS)"} anbieten.")
            135, 139, 445 -> f(if (isPrivate) Severity.INFO else Severity.HIGH, "${serviceName(port)} erreichbar ($port)",
                "Windows-Datei-/RPC-Dienste sind $where erreichbar.",
                if (isPrivate) "Im LAN üblich – Zugriff auf benötigte Netze begrenzen, SMBv1 deaktivieren." else "Nie ins Internet freigeben: Firewall-Regel bzw. Portweiterleitung entfernen, Zugriff nur per VPN.")
            3389 -> f(if (isPrivate) Severity.LOW else Severity.HIGH, "RDP erreichbar (3389)", "Remotedesktop ist $where erreichbar – häufiges Ziel für Passwort-Angriffe.",
                if (isPrivate) "NLA erzwingen, Konten mit starken Passwörtern, ggf. nur für Admin-Netze freigeben." else "RDP nur über VPN oder RD-Gateway erreichbar machen.")
            5900 -> f(if (isPrivate) Severity.MEDIUM else Severity.HIGH, "VNC erreichbar (5900)", "VNC ist $where erreichbar; viele VNC-Server verschlüsseln nicht.",
                "VNC nur über SSH-Tunnel oder VPN nutzen.")
            2375 -> f(Severity.HIGH, "Docker-API ohne TLS (2375)", "Wer diesen Port erreicht, kann Container starten und damit den Host übernehmen.",
                "Port 2375 schließen; wenn nötig nur 2376 mit TLS-Client-Zertifikaten.")
            10250 -> f(if (isPrivate) Severity.MEDIUM else Severity.HIGH, "Kubelet-API erreichbar (10250)", "Die Kubelet-API ist $where erreichbar.",
                "Anonyme Authentifizierung aus, Zugriff per Netzwerk-Policy auf die Control-Plane begrenzen.")
            1433, 1521, 3306, 5432 -> f(if (isPrivate) Severity.LOW else Severity.HIGH, "Datenbank erreichbar: ${serviceName(port)} ($port)",
                "Der Datenbank-Port ist $where erreichbar.",
                if (isPrivate) "Nur an die Anwendungs-Server binden (bind-address) bzw. per Firewall begrenzen." else "Datenbanken nie direkt ins Internet stellen – Firewall, VPN oder SSH-Tunnel.")
            6379, 9200, 11211, 27017, 5984 -> f(if (isPrivate) Severity.MEDIUM else Severity.HIGH, "${serviceName(port)} erreichbar ($port)",
                "Dieser Dienst läuft in Standardinstallationen oft ohne Authentifizierung und ist $where erreichbar.",
                "Authentifizierung aktivieren, nur an localhost/interne Schnittstelle binden, Firewall.")
            111, 2049 -> f(if (isPrivate) Severity.INFO else Severity.HIGH, "${serviceName(port)} erreichbar ($port)", "NFS/rpcbind ist $where erreichbar.",
                if (isPrivate) "Exporte auf benötigte Clients beschränken." else "NFS/rpcbind nicht ins Internet freigeben.")
            873 -> f(if (isPrivate) Severity.LOW else Severity.MEDIUM, "rsync-Daemon erreichbar (873)", "Ein rsync-Daemon ist $where erreichbar; Module ohne Passwort sind frei lesbar.",
                "Module mit auth users/secrets file schützen oder rsync über SSH nutzen.")
            1883 -> f(if (isPrivate) Severity.LOW else Severity.MEDIUM, "MQTT ohne TLS (1883)", "Der MQTT-Broker ist $where unverschlüsselt erreichbar.",
                "Authentifizierung erzwingen und MQTT über TLS (8883) anbieten.")
            5601, 9090, 15672, 3000 -> f(if (isPrivate) Severity.INFO else Severity.MEDIUM, "Verwaltungsoberfläche erreichbar: ${serviceName(port)} ($port)",
                "Eine Admin-/Monitoring-Oberfläche ist $where erreichbar.",
                "Nur hinter Login und nicht öffentlich betreiben; Zugriff per VPN/Reverse-Proxy mit Auth.")
            else -> null
        }
    }
}
