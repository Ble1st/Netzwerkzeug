# Netzwerkzeug

Freie Werkzeugkiste für Fachinformatiker Systemintegration und alle, die Netze betreuen:
Netzwerk-Diagnose, Geräte-Suche im LAN, Sicherheits-Check für eigene Server, Rechner und
Referenz, Zugangsdaten und Zertifikate sowie ein Dokumentenscanner.

Komplett Open Source (Apache-2.0): keine Google Play Services, kein Firebase, kein ML Kit,
kein Tracking, keine Werbung.

## Funktionen

**Diagnose** – Ping, Ping-Monitoring mit Latenzverlauf, Traceroute, Path-MTU, Port-Scan,
Bandbreitentest, LAN-Durchsatztest zwischen zwei Geräten.

**DNS, TLS & Sicherheit** – DNS-Lookup, DNS/TLS-Suite (A/AAAA/MX/NS/TXT/CAA/SOA, SPF, DMARC,
Resolver-Vergleich, Zertifikatskette, TLS-Versionen), HTTP/TLS-Check, Whois.

**Geräte & Sicherheit** – Netzwerk-Scanner (ICMP, TCP, mDNS, Router- und Selbst-Markierung,
Verlauf neu/verschwunden), Geräte-Detail mit Ports und Einordnung, öffentliche IP und Provider
auf Knopfdruck, Sicherheits-Check für eigene Server.

**WLAN & Netzwerk** – WLAN-Info mit Spektrum, Schnittstellen, Subnetzrechner, VLSM-Planer,
Subnetting-Trainer, Netzwerk-Konfiguration, WLAN-QR-Code.

**Zeit & Fernsteuerung** – NTP-Zeitcheck, Wake-on-LAN.

**Referenz** – Windows/Linux-Befehlsreferenz mit Suche.

**Zugangsdaten & Zertifikate** – Passwort-Generator, Passwort-Vault (URL, Kategorie, Notizen,
Ablaufdatum; Android Keystore je Eintrag, SQLCipher-Datenbank, Backup mit Passphrase),
Zertifikat-Generator (selbstsigniert oder eigene Root-CA), PKCS#10-Antrag (CSR), Import von
PEM/PKCS#12 und Zurückziehungsprüfung über OCSP/CRL.

**Dokumente** – Kamera-Scan mit Kantenerkennung, Ecken, Perspektive und Filtern, Scan über
eSCL/AirScan-Drucker, OCR an Bord (Tesseract), durchsuchbares PDF, Drucken, Teilen, Verlauf.

**Übergreifend** – PDF-Bericht in jedem Werkzeug, ausführliches Protokoll mit Marker und Export,
verschlüsselte Datenbank, Sprache (Deutsch/Englisch) und Design in den Einstellungen.

## Sicherheits-Check

Der Check prüft ausschließlich Systeme, für die eine Erlaubnis bestätigt wurde (Eigentümer oder
schriftliche Erlaubnis). Ziel, Grundlage und Zeitpunkt stehen im Protokoll und im Bericht.

Die Prüfbereiche sind rein lesend und einzeln wählbar:

| Bereich | Inhalt |
|---|---|
| Ports & Dienste | TCP-Connect auf ein Port-Profil, passives Banner-Lesen, Einordnung nach LAN/Internet |
| TLS | Protokollversionen, Zertifikat, Kette, Hostname, Cipher |
| HTTP-Header | Ein Request je Web-Port: HTTPS-Zwang, HSTS, CSP/X-Frame-Options, nosniff, Cookie-Flags, Server-Version |
| SSH | Nur die Identifikationszeile des Servers: Protokollversion und Offenlegung der Softwareversion |
| DNS | MX, SPF, DMARC und CAA der Domain |

Bewusst **nicht** enthalten: Exploits, Brute-Force, Passwort-Raten, Denial-of-Service,
Umgehung von Schutzmaßnahmen. Die Zahl paralleler Verbindungen ist begrenzt.

## IPv6

Alle Werkzeuge nehmen IPv6-Ziele an (auch in Klammern, `[2001:db8::1]`). Der Geräte-Scan zeigt
die IPv6-Adressen des eigenen Geräts mit Präfix und Kennzeichnung als link-local. Ein
IPv6-Präfix wird nicht durchsucht: ein /64 hat 2^64 Adressen, und Android-Apps dürfen keine
ICMPv6-Echos an die All-Nodes-Gruppe senden. IPv6-Geräte werden deshalb gezielt geprüft, nicht
gescannt.

## Datenschutz

Die App sendet nichts von sich aus. Es gibt keine Analyse-, Werbe- oder Absturzbericht-Dienste,
keine Play Services und kein Google-Konto. Nach außen geht nur, was ausgelöst wird:

- öffentliche IP: `ipify` und `rdap.org`
- Whois: die jeweilige Registry
- DNS/TLS/HTTP/Ports: die eingegebenen Ziele

Passwörter, Passphrasen und private Schlüssel werden nie protokolliert; Hosts und IPs schon,
denn sie sind der Kern der Diagnose.

## Build

Voraussetzungen: JDK 25, Android SDK mit Platform 37 (`compileSdk 37`, `minSdk 35`).

```bash
./gradlew :app:assembleDebug          # APK bauen
./gradlew :app:installDebug           # auf ein Gerät installieren
./gradlew :app:testDebugUnitTest      # JVM-Tests
./gradlew :app:lintDebug              # Lint
```

Release braucht `NETZWERKZEUG_KEYSTORE_PATH`, `NETZWERKZEUG_KEYSTORE_PASSWORD`,
`NETZWERKZEUG_KEY_ALIAS` und `NETZWERKZEUG_KEY_PASSWORD` (oder eine nicht eingecheckte
`app/keystore.properties`). Ohne diese Werte bricht `checkReleaseSigning` ab – es gibt keinen
Rückfall auf den Debug-Schlüssel.

## Aufbau

Ein Modul (`:app`), kein DI-Framework: Abhängigkeiten kommen aus `AppGraph`, ViewModels aus
`AppViewModelFactory`. Eine Room-Datenbank mit SQLCipher und `DatabaseKeyStore`, Version 2 mit
Migration von Version 1. Oberfläche in Jetpack Compose, Material 3 Expressive.

```
app/src/main/java/de/ble1st/netzwerkzeug/
├── audit/        Sicherheits-Check (Engine, Prüfungen, Berichte)
├── devices/      Öffentliche IP, Geräte-Hinweise
├── log/          Logging, Schwärzung, Export
├── scanner/      Dokumentenscanner (Kamera, eSCL, OCR, PDF)
├── tools/        Werkzeuge: net/ (Netzlogik), crypto/, data/, ui/, pdf/
└── ui/           Navigation, Theme, Einstellungen, Protokoll-Ansicht
```

## Dokumentation

- [PLAN.md](PLAN.md) – Umsetzungsplan und Stand
- [TESTKARTEN.md](TESTKARTEN.md) – Testkarten für das Gerät
- [CLAUDE.md](CLAUDE.md) – Arbeitsregeln im Repository
- [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) – Drittanbieter und Lizenzen

## Lizenz

Apache License 2.0, siehe [LICENSE](LICENSE).
