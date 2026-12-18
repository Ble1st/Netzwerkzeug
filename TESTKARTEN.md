# Testkarten – Netzwerkzeug

Stand 2026-12-18: Phasen 0–7 gebaut (Build, 53 Unit-Tests, Lint nur mit den AGP/Gradle-Hinweisen, keine Compiler-Warnungen). Noch **nichts auf dem Gerät getestet**.
Logs: Startseite → Protokoll-Symbol → Teilen (ZIP). Mit „Marker setzen“ die Testschritte im Log markieren.

| # | Aktion | Erwartet | Log-Zeilen |
|---|---|---|---|
| 0.1 | App frisch installieren und starten | Startseite mit den Kategorien „Geräte & Sicherheit“, „Dokumente“, „Diagnose“ … | `===== Netzwerkzeug Sitzung`, Block `--- Netzwerk ---` mit Transport/Adressen/DNS, `Datenbank bereit in … ms` (nicht auf dem Main-Thread) |
| 0.2 | Protokoll → Debug-Menü → Kotlin-Absturz, danach neu starten | Absturz; nach dem Neustart steht das Prozessende im Log | `UNCAUGHT EXCEPTION`, danach im neuen Log `exit` mit CRASH |
| 0.3 | Screenshot auf der Startseite | Klappt (kein FLAG_SECURE) | – |
| 1.1 | Ping auf 1.1.1.1, Traceroute, DNS-Lookup, Whois, NTP, MTU | Ergebnisse wie in Connectias | `ViewModel erzeugt: …` je Werkzeug |
| 1.2 | WLAN-Info: Standort-Recht verweigern, dann erlauben | Verweigert: leere Liste, kein Absturz. Erlaubt: Netze und Spektrum | `WLAN-Scan-Ergebnisse ohne Standort-Recht nicht lesbar` bzw. `WLAN-Scan: N Netze` |
| 1.3 | LAN-Durchsatz zwischen zwei Handys | Live-Werte auf beiden Seiten | – |
| 2.1 | Netzwerk-Scanner öffnen | Scan startet **automatisch**; Router mit Router-Symbol und Label, eigenes Handy als „Dieses Gerät“ | `Subnetz: …, Gateway=…`, `Geräte-Scan START`, `Host gefunden: …`, `Geräte-Scan ENDE` |
| 2.2 | Auf den Drucker bzw. das NAS tippen | Detail mit offenen Ports, Dienstnamen und Einordnung („Drucker / Multifunktionsgerät“) | `Ports <ip>: offen=[…] → …` |
| 2.3 | „Öffentliche IP → Abfragen“ | IP, Provider/Netzname, Land, Bereich | `Öffentliche IP: …`, `RDAP: netz=… org=…` |
| 2.4 | Netzwerk-Scanner unter Android 17+ öffnen: „Lokales Netzwerk“ zuerst verweigern, dann über „Zugriff erlauben“ erteilen | Erst der System-Dialog. Bei Verweigerung erscheint der Hinweis mit Knopf, es läuft kein Scan. Nach dem Erteilen startet der Scan automatisch, Router und Geräte erscheinen | `Geräte-Scan START`, `Host gefunden: …`, `Geräte-Scan ENDE` |
| 3.1 | Subnetzrechner, VLSM, Trainer, Befehlsreferenz, WLAN-QR | wie in Connectias; QR teilen öffnet das Teilen-Menü | – |
| 4.1 | Vault: Eintrag anlegen, anzeigen, App beenden, wieder öffnen | Eintrag ist noch da, Passwort lässt sich anzeigen | **Kein** Passwort im Log (danach im Log-Export suchen!) |
| 4.2 | Vault-Backup exportieren und importieren | Import mit richtiger Passphrase klappt, mit falscher kommt eine Fehlermeldung | – |
| 4.3 | Zertifikat mit eigener Root-CA erzeugen, PKCS#12 teilen | Datei lässt sich öffnen (z. B. in `openssl pkcs12 -info`) | kein `BEGIN PRIVATE KEY` im Log |
| 5.1 | Sicherheits-Check: Ziel = eigenes NAS/Router, Profil „Server“ | Erst der Erlaubnis-Dialog; „Prüfung starten“ bleibt aus, bis das Häkchen gesetzt ist | `Erlaubnis-Dialog für …`, `Erlaubnis bestätigt: ziel=… grundlage=…` |
| 5.2 | Check laufen lassen | Fortschritt, dann Note und Befunde. SMB im LAN steht als „Info“, ein selbstsigniertes Zertifikat im LAN als „Niedrig“ | `Sicherheits-Check START`, `Port-Scan … offen=[…]`, `TLS …:443 →`, `Sicherheits-Check ENDE … score=… note=…` |
| 5.3 | PDF teilen, Bericht schließen, alten Bericht aus der Liste öffnen und löschen | PDF enthält die Erlaubnis-Zeile; der Verlauf funktioniert | `Bericht gespeichert id=…`, `Bericht gelöscht id=…` |
| 5.4 | Geräte-Detail → „Sicherheits-Check für dieses Gerät“ | Ziel ist vorbelegt, startet aber **nicht** von selbst | – |
| 6.1 | Dokumentenscanner → Neuer Scan (Kamera) | Erst die Seitenliste, dann Kamera → Ecken → Filter; es gibt keinen ML-Kit-Dialog | `DocumentEdgeDetector: …` |
| 6.2 | Fertig drücken, App schließen, später Verlauf öffnen | OCR läuft im Hintergrund weiter, das PDF ist durchsuchbar | `OCR-Job startet für Dokument …`, `OCR-Job fertig … in … ms` |
| 6.3 | Drucker-Scan am HP MFP (Flachbett, dann Einzug) | Scan klappt, der Drucker bleibt stabil (Fixes aus Connectias) | `Pre-Flight: Gerät=…`, `eSCL-Job erstellt`, `eSCL-Job freigegeben` |
| 7.1 | In jedem Werkzeug nach einem Lauf auf das PDF-Symbol tippen (z. B. Ping, Traceroute, WLAN, Subnetz, VLSM, Geräte-Detail) | Teilen-Menü; im PDF stehen Titel, „Erstellt mit Netzwerkzeug am …“, umbrochene lange Zeilen (nichts abgeschnitten) und „Seite x/y“ | `PDF „…“: N Zeilen → M umbrochen, K Seiten` |
| 7.2 | Geräte-Scan in einem Netz mit vielen mDNS-Geräten (Drucker, Chromecast, NAS) | Hostnamen erscheinen zuverlässiger als in Connectias (neue Auflösung, kein „already active“) | `mDNS: <name> (<typ>) → <ip>` |
| 7.3 | Druckerscan → Scanner suchen | HP-MFP wird gefunden und aufgelöst | `eSCL-Gerät aufgelöst: … → <ip>:<port>` |
| 7.4 | Passwort-Generator: Länge mit dem Slider ändern | Länge springt in ganzen Schritten 8–64, das Passwort passt sich an | – |
| 7.5 | Scanner: Dokument mit 1 bzw. 3 Seiten | „1 Seite“ bzw. „3 Seiten“ (Plural korrekt) | – |
| 8.1 | Startseite → Einstellungen (Zahnrad-Symbol) → „Lizenzen“ | Bildschirm zeigt unter „Lizenz“ den Apache-2.0-Text und darunter die Drittanbieter-Hinweise; Text lässt sich markieren und kopieren; Zurück kehrt zu den Einstellungen zurück | – |
| 9.1 | Einstellungen → Sprache „Englisch“, App neu öffnen | Oberfläche komplett englisch, auch Home-Kategorien und PDF-Knopf-Beschriftung; Systemsprache stellt zurück | `Nav: → settings` |
| 9.2 | Einstellungen → Design „Dunkel“ / „Hell“ | Theme wechselt sofort, App startet damit neu | – |
| 9.3 | Bandbreitentest öffnen und starten | Werkzeug ist erreichbar (nicht mehr deaktiviert), Live-Werte und Durchschnitt erscheinen | `BandwidthTesterViewModel`, PDF-Knopf aktiv |
| 9.4 | Wake-on-LAN: MAC senden, dann PDF-Symbol | PDF mit MAC und Ergebnis, kein Passwort im Bericht | `PDF „Wake-on-LAN“: …` |
| 9.5 | Vault: Eintrag bearbeiten, URL/Kategorie/Notizen/Ablauf setzen, App neu starten | Felder bleiben erhalten, Karte zeigt URL/Kategorie/„läuft in N Tagen ab“ | `Datenbank bereit in … ms` (Migration 1 → 2 ohne Fehler) |
| 9.6 | Vault: Backup exportieren und wieder importieren | Neue Felder überstehen den Umweg, Anzahl stimmt | – |
| 9.7 | Sicherheits-Check gegen eigenen Webserver, alle fünf Bereiche | Befunde zu HTTP-Headern, TLS, Ports, DNS; SSH-Bereich meldet „Kein SSH-Port offen“, wenn keiner offen ist | `AuditHttp …`, `AuditSsh …`, `AuditDns …`, `Sicherheits-Check ENDE` |
| 9.8 | Sicherheits-Check gegen Google/Heise o. Ä. **ohne** Erlaubnis-Häkchen | Start bleibt gesperrt | `Erlaubnis-Dialog für …` |
| 9.9 | Zertifikat-Generator: „Antrag erzeugen“ (CSR) | Antrag und Schlüssel lassen sich teilen; `openssl req -in antrag.csr -noout -text` zeigt CN und SANs | kein `BEGIN PRIVATE KEY` im Log |
| 9.10 | Zertifikat-Generator: PEM einfügen bzw. PKCS#12 importieren | Details (Subjekt, Aussteller, Gültigkeit, SANs, SHA-256) erscheinen | – |
| 9.11 | Zertifikat-Generator: „Status abfragen“ bei einem öffentlichen Zertifikat | OCSP- oder CRL-Antwort mit Klartext-Ergebnis | – |
| 9.12 | Netzwerk-Scanner öffnen | Neben IPv4 erscheinen die IPv6-Adressen des Geräts mit Präfix, link-local gekennzeichnet, plus Hinweis zur /64-Grenze | `IPv6 am Gerät: […]` |
| 9.13 | Port-Scan gegen `[2001:db8::1]` oder eine echte IPv6-Adresse | Scan läuft über IPv6, Ergebniszeilen wie bei IPv4 | `Port-Scan …` |
