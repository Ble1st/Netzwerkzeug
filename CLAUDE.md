# CLAUDE.md

Anleitung für Claude Code in diesem Repository.

## Projekt

Netzwerkzeug ist eine FOSS-Werkzeugkiste für Fachinformatiker Systemintegration: Netzwerk-Diagnose, Geräte-Scan im LAN (Vernet-Vorbild), ein schmaler Server-Sicherheits-Check (nur Ports & TLS), IT-Rechner, Vault und Zertifikate sowie ein Dokumentenscanner (Kamera und eSCL-Drucker). Das Projekt ist ein eigenständiges Gradle-Projekt der App-Suite. Umsetzungsplan und Stand stehen in [PLAN.md](PLAN.md), die Gerätetests in [TESTKARTEN.md](TESTKARTEN.md). Der Code stammt aus `../referenzen alte projekte/Connectias` (`:fisi`, `:scanner`), ohne DVD und USB.

## Arbeitsregeln

- **Nur Open Source.** Keine Play Services, kein ML Kit, kein Firebase. Nach Abhängigkeits-Änderungen prüfen, dass `unzip -l app-debug.apk | grep -i gms` leer bleibt.
- **Ein Modul, kein Hilt.** Abhängigkeiten kommen aus `AppGraph`. ViewModels werden in `ui/AppViewModel.kt` eingetragen, Screens holen sie mit `appViewModel()`.
- **Eine verschlüsselte DB** (`data/AppDatabase.kt`, SQLCipher + `DatabaseKeyStore`). Neue Entities kommen dort hinzu, jede Schemaänderung braucht eine Migration (aktuell Version 2, `MIGRATION_1_2`).
- **Sicherheits-Check bleibt lesend:** Ports & Dienste, TLS, HTTP-Header, SSH-Kennung und DNS, immer hinter dem Erlaubnis-Dialog. Keine Exploits, kein Brute-Force, kein DoS.
- **Kein FLAG_SECURE.** Das ist bewusst so gewollt.
- **Logging ist ausführlich** und läuft über `TLog`. Geheimnisse (Passwörter, Passphrasen, private Schlüssel) nie loggen, dafür gibt es `Redact.secret`. Hosts und IPs dürfen ins Log.
- **Der Nutzer testet am Gerät.** Jede Änderung endet mit einer Testkarte (Aktion → Erwartung → Log-Zeilen).
- Oberflächentexte stehen in `res/values/strings*.xml` (deutsch, Standard) und `res/values-en/strings*.xml` (englisch). Jeder neue Schlüssel kommt in beide Dateien. Neue Kommentare schreibe ich deutsch, übernommener Connectias-Code hat englische Kommentare.

## Build & Test

- `./gradlew :app:assembleDebug`, dann `:app:installDebug`
- `./gradlew :app:testDebugUnitTest` für die JVM-Tests in `app/src/test`
- `./gradlew :app:lintDebug`. Akzeptiert sind nur die AGP/Gradle-Versionshinweise, die im Gleichschritt mit der Suite bleiben. Bewusste Ausnahmen stehen in `app/lint.xml` bzw. als `@SuppressLint` mit Begründung.
- Release braucht `NETZWERKZEUG_KEYSTORE_PATH/_PASSWORD` und `NETZWERKZEUG_KEY_ALIAS/_PASSWORD` (oder `app/keystore.properties`). Zum Prüfen von R8 ohne Signatur: `./gradlew :app:assembleRelease -x checkReleaseSigning`
