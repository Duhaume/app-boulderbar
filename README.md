# Kletterkarte

Inoffizielle Android-App für boulderbar-Kletterer · Unofficial Android app for boulderbar climbers.
**Nicht mit boulderbar verbunden / not affiliated with boulderbar.**

- **Auslastung** der Hallen (Hannovergasse, Hauptbahnhof, Seestadt, Wienerberg, St. Pölten, Linz, Salzburg)
- **Eintrittspreis jetzt** – Normal / Happy Hour (Mo–Fr bis 15:00, ohne österreichische Feiertage)
- **Abo-Rechner** – 1/3/6/12 Monate, Boulderticket oder eigener Preis: Besuche, erkletterter Wert, Rendite, Restbetrag bis zur Amortisation, Kosten pro Besuch
- **Automatisches Zählen** per Geofencing beim Betreten einer Halle (Standort bleibt auf dem Handy)
- **Erinnerung** am Ablauftag des Abos
- Deutsch / English

## Installation

APK von der [Releases-Seite](../../releases) laden, öffnen und „Aus dieser Quelle installieren“ erlauben.

## Preise

Offizielle Preisliste von boulderbar.net (gültig ab 1.8.2026) in `core/Data.kt`. Jeder Preis kann in der App überschrieben werden.

## Build

- Push auf `main` → Tests + APK als Artifact
- Tag `v1.0.0` → GitHub-Release mit APK

### Signatur (einmalig)

Ohne Signatur-Secrets wird mit einem Debug-Schlüssel signiert, der bei jedem Build wechselt → Updates lassen sich dann nicht über eine installierte Version installieren. Einmal einen Schlüssel erzeugen:

```bash
keytool -genkeypair -v -keystore release.jks -alias kletterkarte -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks   # Ausgabe -> Secret KEYSTORE_BASE64
```

Repository-Secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`kletterkarte`), `KEY_PASSWORD`.
`release.jks` sicher aufbewahren und **nie committen**.

Lokal: Android Studio öffnen oder `./gradlew assembleDebug`.
