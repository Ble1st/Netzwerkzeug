# Testkarten – Netzwerkzeug

Stand 2026-09-28: Phasen 0–6 gebaut (Build, 49 Unit-Tests, Lint ohne Fehler). Noch **nichts auf dem Gerät getestet**.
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
