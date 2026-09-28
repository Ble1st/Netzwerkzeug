package de.ble1st.netzwerkzeug.tools.reference

/** Which OS a command applies to. [BOTH] means "same job, different binary on each OS" —
 * [CommandEntry.syntax] then spells out both variants in one string rather than duplicating
 * the whole entry. */
enum class CommandOs(val label: String) {
    WINDOWS("Windows"),
    LINUX("Linux"),
    BOTH("Windows & Linux"),
}

enum class CommandCategory(val label: String) {
    NETWORK("Netzwerk"),
    REMOTE("Fernzugriff"),
    FILESYSTEM("Dateisystem"),
    PROCESS("Prozesse & Dienste"),
    PERMISSIONS("Berechtigungen & Benutzer"),
    SYSTEM_INFO("System-Info"),
    LOGS("Protokolle"),
    FIREWALL("Firewall"),
    STORAGE("Datenträger"),
    ENV("Umgebungsvariablen"),
    PACKAGES("Paketverwaltung"),
}

data class CommandEntry(
    val command: String,
    val os: CommandOs,
    val category: CommandCategory,
    /** What the command is *for* — this is what a "wofür brauche ich X" search matches against,
     * not just the bare command name. */
    val purpose: String,
    val syntax: String,
    val example: String,
)

/**
 * A curated, static reference of common Windows/Linux commands — deliberately not a learning/quiz
 * feature, just a fast "what was that command again, and what does it do" lookup for daily
 * system-integration work. No I/O, no network: the whole point is that it works offline instantly.
 */
object CommandReferenceData {
    val entries: List<CommandEntry> = listOf(
        CommandEntry(
            command = "ipconfig",
            os = CommandOs.WINDOWS,
            category = CommandCategory.NETWORK,
            purpose = "Zeigt die IP-Konfiguration aller Netzwerkadapter (Adresse, Gateway, DNS) an.",
            syntax = "ipconfig [/all] [/release] [/renew] [/flushdns]",
            example = "ipconfig /all",
        ),
        CommandEntry(
            command = "ip addr / ifconfig",
            os = CommandOs.LINUX,
            category = CommandCategory.NETWORK,
            purpose = "Zeigt oder setzt IP-Adressen der Netzwerkschnittstellen (ip ist das moderne " +
                "Werkzeug, ifconfig das ältere net-tools-Pendant).",
            syntax = "ip addr show [dev <Iface>]  |  ifconfig [<Iface>]",
            example = "ip addr show eth0",
        ),
        CommandEntry(
            command = "ping",
            os = CommandOs.BOTH,
            category = CommandCategory.NETWORK,
            purpose = "Prüft die Erreichbarkeit eines Hosts per ICMP-Echo und zeigt die Laufzeit.",
            syntax = "Windows: ping [-t] [-n <Anzahl>] <Ziel>  |  Linux: ping [-c <Anzahl>] <Ziel>",
            example = "ping -c 4 8.8.8.8",
        ),
        CommandEntry(
            command = "tracert / traceroute",
            os = CommandOs.BOTH,
            category = CommandCategory.NETWORK,
            purpose = "Zeigt alle Zwischenstationen (Hops) auf dem Weg zu einem Ziel.",
            syntax = "Windows: tracert <Ziel>  |  Linux: traceroute <Ziel>",
            example = "traceroute example.com",
        ),
        CommandEntry(
            command = "nslookup",
            os = CommandOs.BOTH,
            category = CommandCategory.NETWORK,
            purpose = "Fragt DNS-Einträge (A, MX, NS, …) für einen Namen ab.",
            syntax = "nslookup [-type=<Typ>] <Name> [Server]",
            example = "nslookup -type=MX example.com",
        ),
        CommandEntry(
            command = "dig",
            os = CommandOs.LINUX,
            category = CommandCategory.NETWORK,
            purpose = "Detaillierte DNS-Abfrage mit vollständiger Antwort inkl. TTL und Flags.",
            syntax = "dig [<Typ>] <Name> [@Server]",
            example = "dig MX example.com @1.1.1.1",
        ),
        CommandEntry(
            command = "netstat",
            os = CommandOs.BOTH,
            category = CommandCategory.NETWORK,
            purpose = "Zeigt aktive Verbindungen und lauschende Ports.",
            syntax = "Windows: netstat -ano  |  Linux: netstat -tulpen (älter, siehe ss)",
            example = "netstat -ano",
        ),
        CommandEntry(
            command = "ss",
            os = CommandOs.LINUX,
            category = CommandCategory.NETWORK,
            purpose = "Moderneres, schnelleres Pendant zu netstat für Socket-Statistiken.",
            syntax = "ss [-t] [-u] [-l] [-p] [-n]",
            example = "ss -tulpen",
        ),
        CommandEntry(
            command = "arp / ip neigh",
            os = CommandOs.BOTH,
            category = CommandCategory.NETWORK,
            purpose = "Zeigt die lokale ARP-Tabelle (IP↔MAC-Zuordnung im gleichen Subnetz).",
            syntax = "Windows: arp -a  |  Linux: ip neigh show",
            example = "arp -a",
        ),
        CommandEntry(
            command = "route / ip route",
            os = CommandOs.BOTH,
            category = CommandCategory.NETWORK,
            purpose = "Zeigt oder ändert die Routing-Tabelle.",
            syntax = "Windows: route print  |  Linux: ip route show",
            example = "ip route show",
        ),
        CommandEntry(
            command = "curl",
            os = CommandOs.BOTH,
            category = CommandCategory.NETWORK,
            purpose = "Führt HTTP(S)-Anfragen (und weitere Protokolle) direkt von der Kommandozeile aus.",
            syntax = "curl [-I] [-X <Methode>] <URL>",
            example = "curl -I https://example.com",
        ),
        CommandEntry(
            command = "nmap",
            os = CommandOs.BOTH,
            category = CommandCategory.NETWORK,
            purpose = "Portscanner/Netzwerk-Discovery-Tool — kein Teil des Betriebssystems, aber " +
                "Branchenstandard und meist zusätzlich installiert.",
            syntax = "nmap [-sV] [-p <Ports>] <Ziel>",
            example = "nmap -sV -p 1-1000 192.168.1.0/24",
        ),
        CommandEntry(
            command = "telnet",
            os = CommandOs.BOTH,
            category = CommandCategory.NETWORK,
            purpose = "Baut eine rohe TCP-Verbindung auf — klassischer Weg, einen offenen Port " +
                "manuell zu testen (z. B. Banner-Grabbing).",
            syntax = "telnet <Host> <Port>",
            example = "telnet smtp.example.com 25",
        ),
        CommandEntry(
            command = "ssh",
            os = CommandOs.BOTH,
            category = CommandCategory.REMOTE,
            purpose = "Verschlüsselte Remote-Shell/Kommandoausführung auf einem anderen Rechner.",
            syntax = "ssh [<Benutzer>@]<Host> [-p <Port>]",
            example = "ssh admin@192.168.1.10",
        ),
        CommandEntry(
            command = "scp",
            os = CommandOs.BOTH,
            category = CommandCategory.REMOTE,
            purpose = "Kopiert Dateien verschlüsselt über SSH zwischen zwei Rechnern.",
            syntax = "scp <Quelle> <Benutzer>@<Host>:<Ziel>",
            example = "scp report.pdf admin@192.168.1.10:/tmp/",
        ),
        CommandEntry(
            command = "mstsc",
            os = CommandOs.WINDOWS,
            category = CommandCategory.REMOTE,
            purpose = "Startet den Remotedesktop-Client (RDP) zur grafischen Fernsteuerung eines " +
                "Windows-Rechners.",
            syntax = "mstsc [/v:<Host>]",
            example = "mstsc /v:192.168.1.20",
        ),
        CommandEntry(
            command = "dir",
            os = CommandOs.WINDOWS,
            category = CommandCategory.FILESYSTEM,
            purpose = "Listet den Inhalt eines Verzeichnisses auf.",
            syntax = "dir [<Pfad>] [/s] [/a]",
            example = "dir C:\\Users /s",
        ),
        CommandEntry(
            command = "ls",
            os = CommandOs.LINUX,
            category = CommandCategory.FILESYSTEM,
            purpose = "Listet den Inhalt eines Verzeichnisses auf.",
            syntax = "ls [-l] [-a] [<Pfad>]",
            example = "ls -la /var/log",
        ),
        CommandEntry(
            command = "copy / cp",
            os = CommandOs.BOTH,
            category = CommandCategory.FILESYSTEM,
            purpose = "Kopiert Dateien oder Verzeichnisse.",
            syntax = "Windows: copy <Quelle> <Ziel>  |  Linux: cp [-r] <Quelle> <Ziel>",
            example = "cp -r ./config /backup/",
        ),
        CommandEntry(
            command = "move / mv",
            os = CommandOs.BOTH,
            category = CommandCategory.FILESYSTEM,
            purpose = "Verschiebt Dateien/Verzeichnisse oder benennt sie um.",
            syntax = "Windows: move <Quelle> <Ziel>  |  Linux: mv <Quelle> <Ziel>",
            example = "mv altername.txt neuername.txt",
        ),
        CommandEntry(
            command = "del / rm",
            os = CommandOs.BOTH,
            category = CommandCategory.FILESYSTEM,
            purpose = "Löscht Dateien (rm -r auch ganze Verzeichnisse).",
            syntax = "Windows: del <Datei>  |  Linux: rm [-r] [-f] <Datei>",
            example = "rm -rf ./tmp-cache",
        ),
        CommandEntry(
            command = "type / cat",
            os = CommandOs.BOTH,
            category = CommandCategory.FILESYSTEM,
            purpose = "Gibt den Inhalt einer Textdatei aus.",
            syntax = "Windows: type <Datei>  |  Linux: cat <Datei>",
            example = "cat /etc/hosts",
        ),
        CommandEntry(
            command = "findstr / grep",
            os = CommandOs.BOTH,
            category = CommandCategory.FILESYSTEM,
            purpose = "Durchsucht Textdateien oder Ausgaben nach einem Muster.",
            syntax = "Windows: findstr \"<Muster>\" <Datei>  |  Linux: grep \"<Muster>\" <Datei>",
            example = "grep -i error /var/log/syslog",
        ),
        CommandEntry(
            command = "attrib / chmod",
            os = CommandOs.BOTH,
            category = CommandCategory.FILESYSTEM,
            purpose = "Setzt Datei-Attribute (Windows) bzw. Unix-Zugriffsrechte (Linux).",
            syntax = "Windows: attrib +r <Datei>  |  Linux: chmod <Modus> <Datei>",
            example = "chmod 600 id_rsa",
        ),
        CommandEntry(
            command = "tasklist / ps",
            os = CommandOs.BOTH,
            category = CommandCategory.PROCESS,
            purpose = "Listet laufende Prozesse auf.",
            syntax = "Windows: tasklist  |  Linux: ps aux",
            example = "ps aux | grep nginx",
        ),
        CommandEntry(
            command = "taskkill / kill",
            os = CommandOs.BOTH,
            category = CommandCategory.PROCESS,
            purpose = "Beendet einen laufenden Prozess.",
            syntax = "Windows: taskkill /PID <ID> /F  |  Linux: kill [-9] <PID>",
            example = "kill -9 4211",
        ),
        CommandEntry(
            command = "sc / systemctl",
            os = CommandOs.BOTH,
            category = CommandCategory.PROCESS,
            purpose = "Startet, stoppt oder prüft den Status eines Dienstes.",
            syntax = "Windows: sc query <Dienst>  |  Linux: systemctl status <Dienst>",
            example = "systemctl restart nginx",
        ),
        CommandEntry(
            command = "Get-Process",
            os = CommandOs.WINDOWS,
            category = CommandCategory.PROCESS,
            purpose = "PowerShell-Äquivalent zu tasklist mit deutlich mehr Detailinformation.",
            syntax = "Get-Process [-Name <Name>]",
            example = "Get-Process -Name chrome",
        ),
        CommandEntry(
            command = "top / htop",
            os = CommandOs.LINUX,
            category = CommandCategory.PROCESS,
            purpose = "Live-Übersicht über CPU-/RAM-Auslastung pro Prozess.",
            syntax = "top  |  htop (erweiterte Variante, meist nachinstalliert)",
            example = "htop",
        ),
        CommandEntry(
            command = "whoami",
            os = CommandOs.BOTH,
            category = CommandCategory.PERMISSIONS,
            purpose = "Zeigt den aktuell angemeldeten Benutzer (mit /priv unter Windows auch die Rechte).",
            syntax = "whoami [/priv]",
            example = "whoami /priv",
        ),
        CommandEntry(
            command = "icacls",
            os = CommandOs.WINDOWS,
            category = CommandCategory.PERMISSIONS,
            purpose = "Zeigt oder ändert NTFS-Zugriffsrechte einer Datei oder eines Ordners.",
            syntax = "icacls <Pfad> [/grant <Benutzer>:<Recht>]",
            example = "icacls C:\\Freigabe /grant Nutzer:F",
        ),
        CommandEntry(
            command = "chown",
            os = CommandOs.LINUX,
            category = CommandCategory.PERMISSIONS,
            purpose = "Ändert Besitzer und Gruppe einer Datei.",
            syntax = "chown <Benutzer>:<Gruppe> <Datei>",
            example = "chown www-data:www-data /var/www/html",
        ),
        CommandEntry(
            command = "net user / id, usermod",
            os = CommandOs.BOTH,
            category = CommandCategory.PERMISSIONS,
            purpose = "Zeigt oder ändert Benutzerkonten und Gruppenmitgliedschaften.",
            syntax = "Windows: net user <Name>  |  Linux: id <Name>, usermod -aG <Gruppe> <Name>",
            example = "usermod -aG sudo max",
        ),
        CommandEntry(
            command = "systeminfo",
            os = CommandOs.WINDOWS,
            category = CommandCategory.SYSTEM_INFO,
            purpose = "Zeigt eine Übersicht über Hardware, OS-Version und installierte Hotfixes.",
            syntax = "systeminfo",
            example = "systeminfo | findstr /C:\"System Type\"",
        ),
        CommandEntry(
            command = "uname",
            os = CommandOs.LINUX,
            category = CommandCategory.SYSTEM_INFO,
            purpose = "Zeigt Kernel- und Systeminformationen.",
            syntax = "uname -a",
            example = "uname -a",
        ),
        CommandEntry(
            command = "hostname",
            os = CommandOs.BOTH,
            category = CommandCategory.SYSTEM_INFO,
            purpose = "Zeigt den Rechnernamen an.",
            syntax = "hostname",
            example = "hostname",
        ),
        CommandEntry(
            command = "lscpu / free / df",
            os = CommandOs.LINUX,
            category = CommandCategory.SYSTEM_INFO,
            purpose = "Zeigt CPU-Details (lscpu), RAM-Auslastung (free -h) bzw. Festplattenbelegung (df -h).",
            syntax = "lscpu  |  free -h  |  df -h",
            example = "free -h",
        ),
        CommandEntry(
            command = "eventvwr",
            os = CommandOs.WINDOWS,
            category = CommandCategory.LOGS,
            purpose = "Öffnet die grafische Ereignisanzeige (System-, Anwendungs-, Sicherheitsprotokolle).",
            syntax = "eventvwr [/c:<Protokoll>]",
            example = "eventvwr /c:System",
        ),
        CommandEntry(
            command = "journalctl",
            os = CommandOs.LINUX,
            category = CommandCategory.LOGS,
            purpose = "Zeigt das systemd-Journal (Systemprotokoll) an, live oder rückblickend.",
            syntax = "journalctl [-u <Dienst>] [-f] [--since \"1 hour ago\"]",
            example = "journalctl -u nginx -f",
        ),
        CommandEntry(
            command = "netsh advfirewall",
            os = CommandOs.WINDOWS,
            category = CommandCategory.FIREWALL,
            purpose = "Zeigt oder ändert Windows-Firewall-Regeln über die Kommandozeile.",
            syntax = "netsh advfirewall firewall show|add rule name=<Name> ...",
            example = "netsh advfirewall firewall add rule name=\"HTTP\" dir=in action=allow protocol=TCP localport=80",
        ),
        CommandEntry(
            command = "iptables / firewalld",
            os = CommandOs.LINUX,
            category = CommandCategory.FIREWALL,
            purpose = "Zeigt oder ändert Netzfilter-Regeln (iptables direkt, firewalld als Frontend darüber).",
            syntax = "iptables -L -n  |  firewall-cmd --list-all",
            example = "firewall-cmd --add-port=80/tcp --permanent",
        ),
        CommandEntry(
            command = "diskpart",
            os = CommandOs.WINDOWS,
            category = CommandCategory.STORAGE,
            purpose = "Interaktives Werkzeug zum Partitionieren und Formatieren von Datenträgern.",
            syntax = "diskpart  (dann interaktiv: list disk, select disk <n>, ...)",
            example = "diskpart",
        ),
        CommandEntry(
            command = "chkdsk",
            os = CommandOs.WINDOWS,
            category = CommandCategory.STORAGE,
            purpose = "Prüft ein Dateisystem auf Fehler und repariert sie optional.",
            syntax = "chkdsk <Laufwerk>: [/f] [/r]",
            example = "chkdsk C: /f",
        ),
        CommandEntry(
            command = "fdisk / lsblk",
            os = CommandOs.LINUX,
            category = CommandCategory.STORAGE,
            purpose = "Zeigt Partitionstabellen (fdisk -l) bzw. eine Baumübersicht aller Blockgeräte (lsblk).",
            syntax = "fdisk -l  |  lsblk",
            example = "lsblk",
        ),
        CommandEntry(
            command = "df / du",
            os = CommandOs.LINUX,
            category = CommandCategory.STORAGE,
            purpose = "Zeigt freien Speicherplatz je Dateisystem (df) bzw. Speicherverbrauch eines " +
                "Verzeichnisses (du).",
            syntax = "df -h  |  du -sh <Pfad>",
            example = "du -sh /var/log",
        ),
        CommandEntry(
            command = "set / echo %VAR%",
            os = CommandOs.WINDOWS,
            category = CommandCategory.ENV,
            purpose = "Zeigt oder setzt Umgebungsvariablen.",
            syntax = "set [<Name>=<Wert>]  |  echo %<Name>%",
            example = "echo %PATH%",
        ),
        CommandEntry(
            command = "export / echo \$VAR",
            os = CommandOs.LINUX,
            category = CommandCategory.ENV,
            purpose = "Setzt (export) bzw. zeigt (echo \$VAR) eine Umgebungsvariable.",
            syntax = "export <Name>=<Wert>  |  echo \$<Name>",
            example = "echo \$PATH",
        ),
        CommandEntry(
            command = "winget",
            os = CommandOs.WINDOWS,
            category = CommandCategory.PACKAGES,
            purpose = "Installiert oder aktualisiert Software über die offizielle Windows-Paketverwaltung.",
            syntax = "winget install <Paket>  |  winget upgrade --all",
            example = "winget install Mozilla.Firefox",
        ),
        CommandEntry(
            command = "apt / dnf",
            os = CommandOs.LINUX,
            category = CommandCategory.PACKAGES,
            purpose = "Installiert oder aktualisiert Software über die Distributions-Paketverwaltung " +
                "(Debian/Ubuntu: apt, Fedora/RHEL: dnf).",
            syntax = "apt install <Paket>  |  apt update && apt upgrade",
            example = "apt install nginx",
        ),
    )
}

/** Pure in-memory lookup over [CommandReferenceData] — no I/O, matches
 * [de.ble1st.netzwerkzeug.tools.net.SubnetCalculator]'s "recompute on every keystroke" spirit rather
 * than needing a Start button. [osFilter] of `null` means "alle" (no OS filtering); a
 * [CommandOs.BOTH] entry always matches either a [CommandOs.WINDOWS] or [CommandOs.LINUX] filter,
 * since it documents both.
 */
class CommandReferenceRepository {

    fun search(query: String, osFilter: CommandOs?): List<CommandEntry> {
        val trimmed = query.trim()
        return CommandReferenceData.entries
            .filter { matchesOs(it, osFilter) && matchesQuery(it, trimmed) }
            .sortedBy { it.command }
    }

    private fun matchesOs(entry: CommandEntry, filter: CommandOs?): Boolean =
        filter == null || entry.os == filter || entry.os == CommandOs.BOTH

    private fun matchesQuery(entry: CommandEntry, query: String): Boolean {
        if (query.isEmpty()) return true
        return entry.command.contains(query, ignoreCase = true) ||
            entry.category.label.contains(query, ignoreCase = true) ||
            entry.purpose.contains(query, ignoreCase = true)
    }
}
