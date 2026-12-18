# Netzwerkzeug – Umsetzungsplan

Stand: 2026-12-18. Ziel: eine FOSS-Werkzeugkiste für Fachinformatiker Systemintegration. Sie umfasst Netzwerk-Diagnose, Geräte-Scan im LAN (Vorbild: Vernet), einen Sicherheits-Check für eigene Server, IT-Rechner und -Referenz, Zugangsdaten- und Zertifikatswerkzeuge sowie einen Dokumentenscanner (Kamera und Drucker/MFP über eSCL).

Grundlage ist der Code aus `../referenzen alte projekte/Connectias` (`:fisi`, `:scanner`, `:core:logging`). Er wird auf die Konventionen der Suite umgebaut. **DVD und USB entfallen vollständig**, auch der USB-Geräte-Inspektor aus `:fisi`.

## Leitplanken

- **Nur Open Source.** Keine Google Play Services, kein ML Kit, kein Firebase, kein Tracking. Die Kamera-Aufnahme läuft über CameraX und OpenCV (Apache-2.0), OCR über Tesseract4Android (Apache-2.0), Zertifikate über BouncyCastle (MIT) und QR-Codes über zxing (Apache-2.0).
- **Sicherheits-Check nur mit Erlaubnis.**
  - Vor jedem Scan eines Servers muss bestätigt werden, dass man Eigentümer ist oder eine schriftliche Erlaubnis hat. Ohne diese Bestätigung startet kein Scan.
  - Die Bestätigung wird mit Ziel und Zeit im Log vermerkt und steht im Bericht.
  - Die Checks sind rein **prüfend** (offene Ports, passive Banner, TLS-Konfiguration). Keine Exploits, kein Brute-Force, keine Umgehung von Schutzmaßnahmen, kein DoS. Die Zahl paralleler Verbindungen ist begrenzt.
- **Kein FLAG_SECURE.** Das ist bewusst so gewollt: Screenshots und Recents-Vorschau bleiben erlaubt. `SECURE_WINDOW` gibt es deshalb nicht.
- **Kein eigener nativer Code.** Alles ist in Kotlin geschrieben. Native Bibliotheken kommen nur von Dritten (OpenCV, Tesseract, SQLCipher).
- **Ausführliches Logging** nach dem Muster von Telefon. Geheimnisse (Passwörter, Vault-Inhalte, Passphrasen, private Schlüssel) gelangen **nie** ins Log. Hosts und IPs werden geloggt, denn sie sind der Kern der Diagnose.
- **Du testest am Gerät.** Jede Phase endet mit Build, Unit-Tests und einer Testkarte.
- **Die Konventionen der Suite gelten:**
  - Kotlin 2.4.20, AGP 9.4.0, compile/targetSdk 37, minSdk 35
  - ein einziges `:app`-Modul, kein Hilt, Abhängigkeiten per Hand (`AppGraph`)
  - Room mit SQLCipher und `DatabaseKeyStore`
  - Release-Signing ohne Rückfall auf den Debug-Key
  - Material 3 Expressive, material3 festgepinnt auf 1.5.0-alpha29

## Eckdaten

| | |
|---|---|
| Paket / applicationId | `de.ble1st.netzwerkzeug` |
| minSdk / target / compile | 35 / 37 / 37 |
| ABI | arm64-v8a (OpenCV, Tesseract) |
| Größe | Release (R8) ≈ 60 MB, davon ≈ 33 MB OpenCV |
| Referenz (nur lesen) | Connectias (eigener Code), Vernet (Apache-2.0, Funktionsumfang), PortAuthority (GPL-3.0) |

## Phasen

| # | Inhalt | Status |
|---|---|---|
| 0 | Gerüst: Gradle, Logging (Session-Datei, Crash-Handler, Export), Theme, Navigation, Startseite, Log-Ansicht, verschlüsselte DB | gebaut, Gerätetest offen |
| 1 | Netzwerk-Diagnose aus Connectias: Ping, Ping-Monitor, Traceroute, Port-Scan, MTU, DNS, DNS/TLS-Suite, HTTP/TLS-Check, Whois, NTP, Wake-on-LAN, LAN-Durchsatz, Schnittstellen, Netzwerk-Konfiguration, WLAN-Info mit Spektrum | gebaut, Gerätetest offen |
| 2 | Geräte-Scan à la Vernet: Hosts im Subnetz (ICMP, TCP, mDNS), Gateway-Markierung, Geräte-Detail mit Port-Scan, Verlauf (neu/verschwunden), öffentliche IP und Provider (nur auf Knopfdruck) | gebaut, Gerätetest offen |
| 3 | Rechner & Referenz: Subnetz IPv4/IPv6, VLSM, Subnetting-Trainer, Befehlsreferenz, WLAN-QR | gebaut, Gerätetest offen |
| 4 | Zugangsdaten & Zertifikate: Passwort-Generator, Vault (Keystore-AES-GCM je Eintrag, zusätzlich in der SQLCipher-DB), Backup mit Passphrase, Zertifikat-Generator mit eigener Root-CA und PKCS#12 | gebaut, Gerätetest offen |
| 5 | Server-Sicherheits-Check: Ports & TLS, mit Erlaubnis-Dialog und Bericht | gebaut, Gerätetest offen |
| 6 | Dokumentenscanner: Kamera (CameraX, OpenCV-Kanten, Ecken, Perspektive, Filter), eSCL-Druckerscan, OCR im Hintergrund (WorkManager), durchsuchbares PDF, Drucken, Teilen, Verlauf | gebaut, Gerätetest offen |
| 7 | Feinschliff: PDF-Berichte für alle Werkzeuge (Umbruch, Kopf-/Fußzeile), NSD-Auflösung auf API 34, Plurals, KTX, Deprecations, Lint bis auf AGP/Gradle-Hinweise sauber, fastlane de/en | gebaut, Gerätetest offen |

## Phase 5 – Server-Sicherheits-Check

Zielgruppe ist vor allem das eigene LAN, wo `testssl.sh` und ähnliche Werkzeuge nicht griffbereit sind. Alle Prüfbereiche sind rein lesend und einzeln wählbar:

1. **Erlaubnis-Dialog:** Pflicht-Häkchen und Angabe der Grundlage (Eigentümer oder schriftliche Erlaubnis). Ziel, Grundlage und Zeit stehen im Log und im Bericht.
2. **Ports & Dienste:** TCP-Connect auf ein Port-Profil (maximal 32 Verbindungen gleichzeitig) und passives Lesen des Banners, den der Dienst von selbst sendet. Die Einordnung hängt davon ab, ob das Ziel im LAN oder im Internet liegt.
3. **TLS:** Zertifikat (Ablauf, Kette, Hostname, Schlüssellänge, Signatur), ausgehandelte Cipher-Suite, unterstützte Protokollversionen.
4. **HTTP-Header:** ein Request je Web-Port. Bewertet werden HTTPS-Zwang, HSTS, CSP/X-Frame-Options, nosniff, Cookie-Flags und eine preisgegebene Server-Version.
5. **SSH:** nur die Identifikationszeile, die der Server von selbst sendet (Protokollversion, Offenlegung der Softwareversion). Keine Anmeldung, keine Schlüssel, keine Passwörter.
6. **DNS:** MX, SPF, DMARC und CAA der Domain samt Bewertung der typischen Fehler.
7. **Bericht:** Punktwert und Note, Befunde mit Empfehlung, Export als PDF, Verlauf in der DB.

Weiterhin **nicht** enthalten: Exploits, Brute-Force, Passwort-Raten, Denial-of-Service, Umgehung von Schutzmaßnahmen.

## Phase 8 – Ausbau (2026-12-18)

| Inhalt | Status |
|---|---|
| Bandbreitentest wieder aktiv (Standard-URL ist eine gewöhnliche Datei, keine Speedtest-Domain) | gebaut, Gerätetest offen |
| PDF-Bericht in allen Werkzeugen, auch Wake-on-LAN, Zertifikat-Generator, Vault, Trainer, Befehlsreferenz, WLAN-QR | gebaut, Gerätetest offen |
| Einstellungen: Sprache (Deutsch/Englisch/System), Design (System/Hell/Dunkel), Version, Datenschutz, Lizenzen | gebaut, Gerätetest offen |
| Englische Oberfläche (`values-en`, alle Schlüssel) samt `localeConfig` | gebaut, Gerätetest offen |
| Sicherheits-Check um HTTP-Header, SSH und DNS erweitert | gebaut, Gerätetest offen |
| Zertifikate: PKCS#10-Antrag, Import von PEM/PKCS#12, OCSP-/CRL-Prüfung | gebaut, Gerätetest offen |
| Vault: URL, Kategorie, Notizen, Ablaufdatum; DB-Migration auf Version 2 | gebaut, Gerätetest offen |
| IPv6: Ziele in allen Werkzeugen, IPv6-Adressen des eigenen Geräts im Geräte-Scan | gebaut, Gerätetest offen |

**IPv6-Grenze:** Ein /64 wird nicht durchsucht (2^64 Adressen), und Apps dürfen keine ICMPv6-Echos an die All-Nodes-Gruppe senden. Der Geräte-Scan bleibt deshalb bei IPv4; IPv6-Ziele werden gezielt geprüft.

**Offen:** Gerätetests aller Phasen (siehe [TESTKARTEN.md](TESTKARTEN.md)). Weiter denkbar: Passwort-Historie im Vault, weitere OCR-Sprachen, Verlauf für alle Werkzeugläufe.

## Testkarten

Die Testkarten stehen am Ende jeder Phase in `TESTKARTEN.md`.
