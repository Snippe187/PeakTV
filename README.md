# PeakTV

Schlanke Startoberfläche für eine ältere Android-TV-Box (Minix Neo X8 Plus, Android 4.4), dazu:

- `launcher/` PeakTV, die Startseite mit Profilen, Ordnern, Kontrollzentrum und Updates
- `cast/` PeakTV Cast, der Empfänger auf der Box (PC-Bild und -Ton, Links, Fotos, Videos)
- `remote/` PeakTV Remote, die Handy-App
- `pc/` das Windows-Programm zum Spiegeln und Erweitern (benötigt ffmpeg, nicht enthalten)

Ein privates Bastelprojekt, auf genau diese Box zugeschnitten; Teile setzen Root-Zugriff voraus.
**Installieren mit KI-Hilfe:** [KI-INSTALLATIONSHILFE.md](KI-INSTALLATIONSHILFE.md)

Bedienung: [ANLEITUNG.md](ANLEITUNG.md). Fertige Pakete für die Box stehen unter *Releases*.

Bauen: `gradlew assembleDebug` (JDK 17, Android SDK 34).
