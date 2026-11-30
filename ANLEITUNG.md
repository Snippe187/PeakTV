# PeakTV – Bedienung

Stand: 30.11.2026 · PeakTV V.17 · PeakTV Cast (Box) V.6 · PeakTV Cast (PC) V.5 · PeakTV Remote (Handy) V.2

## Die wichtigsten Griffe
| Was | So geht's |
|---|---|
| Kontrollzentrum | von oben herunterziehen (Maustaste halten) oder **Windows-Taste** |
| Untere Leiste (Zurück, Home, Ton …) | **F10** oder Maus an den unteren Rand |
| Ton stumm / leiser / lauter | **F7 / F8 / F9** |
| Standby | Kontrollzentrum oder untere Leiste. Aufwecken nur mit **Power** |
| Einstellungen | Kontrollzentrum → Einstellungen |

## Startbildschirm
- **Lange auf eine App drücken:** verschieben, zu Favoriten, in einen Ordner, in „Versteckte Apps“.
- **Lange auf einen Ordner:** verschieben, umbenennen, auflösen.
- **Versteckte Apps** (letzte Kachel): lange drücken holt eine App auf den Start.
- Neue Apps erscheinen von selbst. Was 30 Tage nicht benutzt wird, wandert zu „Versteckte Apps“
  (nicht: die ersten fünf Apps, Favoriten, Apps in Ordnern).

## PC auf den Fernseher
1. `pc\PeakTVCast-V.5.exe` starten (die höchste Nummer ist die neueste).
2. **Spiegeln** oder **Erweitern** wählen, **Verbinden**. Beim ersten Mal den Code von der Box eingeben.
3. Ton: in Windows **Miracast** (VB-CABLE) als Ausgabe wählen.
4. Zum Erweitern den virtuellen Bildschirm in Windows auf 1920 × 1080 stellen.

### Befehle (z. B. für Droid Deck)
`PeakTVCast-V.5.exe` mit einem dieser Zusätze. Läuft das Programm schon, übernimmt es den Befehl.

| Zusatz | Wirkung |
|---|---|
| `--toggle` | verbinden, beim nächsten Mal trennen |
| `--erweitern` | als zweiter Monitor verbinden |
| `--spiegeln` | Bildschirm spiegeln |
| `--trennen` | Verbindung beenden |

### Droid Deck
Im Profil **PeakTV** liegen **TV Spiegeln**, **TV Erweitern** und **TV Trennen**.
- Ein älteres, noch offenes PeakTV-Cast-Fenster (bis V.4) vorher schließen.
- Nach einer neuen PC-Version `scripts\droiddeck-knoepfe.ps1` erneut ausführen (startet Droid Deck neu).

## Handy
1. `PeakTV-Remote-V.2.apk` (liegt im PeakTV-Ordner) aufs Handy kopieren und installieren.
2. Am Fernseher **PeakTV Cast** öffnen, mit der Handy-Kamera den **QR-Code** scannen, „Koppeln“.
   Damit sind Senden **und** Fernbedienung gekoppelt.
3. In einer App **Teilen → PeakTV (Fernseher)**: Links öffnen sich am TV (YouTube in SmartTube),
   Fotos und Videos werden im Ordner `PeakTVCast` auf der Box gespeichert und angezeigt.
- Handy und Box müssen im selben Heimnetz sein, die Box muss wach sein.
- Übertragen wird unverschlüsselt im Heimnetz. Nur in einem Netz nutzen, dem du vertraust.

## Updates
**Einstellungen → Nach PeakTV-Update suchen.** Angeboten werden neue Versionen von PeakTV und PeakTV Cast.
Eintrag antippen, dann **Installieren** und **Fertig**. Die Updates kommen von
https://github.com/Snippe187/PeakTV/releases.

## Wichtig
- **WLAN der Box aus lassen.** Mit WLAN schaltet die Box das LAN-Kabel ab.
- Samsung DeX/Miracast braucht WLAN und geht deshalb nicht gleichzeitig mit dem LAN.

## Wenn etwas klemmt
| Problem | Lösung |
|---|---|
| Box im Netz nicht erreichbar | Ist sie wach? Ist das WLAN der Box aus? |
| Alte Android-Leiste zurückholen | `adb shell wm overscan reset` |
| Alte Startseite zurückholen | `adb shell pm enable com.xiaozhenhe.minix` |
| Monitor-Treiber entfernen | `scripts\vdd-install.ps1 -Remove` als Administrator (ungetestet) |
| Alte Bootanimation | Datei aus `backup\bootanim-original\` nach `/system/media/` zurückkopieren |

## Für Entwickler
- Bauen: `.\gradlew.bat :launcher:assembleDebug :cast:assembleDebug :remote:assembleDebug`
  (vor der Installation auf der Box `clean`, damit nur eine `classes.dex` entsteht).
- PC-Programm: `pc\build.cmd`.
- Der Root-Dienst (Tasten, Fernbedienung) läuft aus `/system/priv-app/PeakTV.apk`. Nach Änderungen an
  `InputDaemon.kt` oder `KeyboardWatcher.kt` diese Datei ersetzen (vorher sichern) und neu starten.
- **Neue Version veröffentlichen:** Versionsnummer in `build.gradle.kts` erhöhen, `clean` bauen und eine
  GitHub-Veröffentlichung mit `PeakTV-V.<n>.apk` und/oder `PeakTV-Cast-V.<n>.apk` anlegen (Namen genau so).
  Die neueste Veröffentlichung muss jede App enthalten, die ein Update anbieten soll.
- **Signaturschlüssel:** Updates nimmt die Box nur an, wenn sie mit demselben Schlüssel gebaut sind
  (`%USERPROFILE%\.android\debug.keystore`, Kopie in `backup\`). Nie veröffentlichen, zusätzlich sichern.
- Zertifikate für Updates: `launcher/src/main/res/raw/`. Ändert GitHub seinen Aussteller, dort ergänzen.
- Prüfskripte: `scripts\test\`. Sicherungen: `backup\`.
- Die Skripte `scripts\start-daemon.ps1` und `scripts\02-install-system.ps1` sind veraltet.

## Noch offen
- Handy-App auf einem echten Handy testen.
