# Free Videowall for Android · Preview 0.1.1

A standalone, offline sideload build for Android projectors and TVs. This is separate
from the Roku release. The app uses the system media decoder and requests read
access to shared storage. It has no network permission. It targets API 28 to support
legacy removable-storage access on projector firmware. The minimum API is 24.
Newer devices may display a compatibility warning or require the folder picker.

## GitHub Actions

Open a successful [Check and build run](https://github.com/gamma/free-videowall/actions/workflows/check.yml)
on `main` and download the **free-videowall-android-ci** artifact. Extract the
archive, verify the SHA-256 checksum and open the APK on the projector. Allow
media access, insert a USB drive with a root-level `playlist.m3u` and select
its folder with OK if needed. No ADB connection is required for playback.

**Free Videowall CI** uses a separate package ID with a `.ci` suffix and a
temporary key per build. To switch between CI builds, uninstall only the old
CI app first. This resets its folder selection. Keep the locally signed app
for in-place updates. The CI package is separate from the store release process.

## Installation und Wiedergabe

Für die GitHub-Vorschau das Artefakt **free-videowall-android-ci** entpacken und
`free-videowall-android-ci.apk` installieren. Jeder Lauf erzeugt einen eigenen
Testschlüssel. Vor dem Wechsel zu einem anderen Lauf nur **Free Videowall CI**
deinstallieren. Die lokal signierte App **Free Videowall** kann installiert bleiben.
Die folgenden Schritte gelten auch für die lokal gebaute APK.


1. `dist/free-videowall-android.apk` über einen USB-Stick im Dateimanager öffnen
   oder auf einem bereits autorisierten Gerät mit
   `adb -s <Gerät> install -r dist/free-videowall-android.apk` installieren.
   Eine vorübergehende Installationsfreigabe für Browser oder Dateimanager
   anschließend wieder ausschalten.
2. [playlist.m3u](../../docs/playlist.md) und die Medien auf einen USB-Stick kopieren.
   Relative Pfade verwenden. Die App sucht zunächst im zuletzt gewählten Ordner,
   dann im Hauptverzeichnis der Wechseldatenträger und zuletzt in
   `Download/FreeVideowall` im internen gemeinsamen Speicher.
3. Free Videowall öffnen und Lesezugriff erlauben. Die App sucht im Wartezustand
   alle fünf Sekunden erneut. Mit OK lässt sich ein Ordner wählen, wenn die Firmware
   den Android-Ordnerdialog enthält. Falls der Stick selbst nicht auswählbar ist,
   die Playlist mit ihren Medien in einen gemeinsamen Unterordner verschieben
   und diesen auswählen.

Während der Wiedergabe pausiert OK oder setzt fort. Links und rechts wechseln
den Eintrag, Menü öffnet die Ordnerauswahl und Zurück beendet die Wiedergabe.
Die App hält die Anzeige während der Nutzung wach.

Bei mehreren Einträgen liest der Player die Liste nach jedem Durchlauf erneut.
Ein einzelnes Video ohne Zeitbegrenzung wiederholt der Decoder direkt. Für
Änderungen an dieser Liste die App erneut öffnen.

Die App hält das letzte dargestellte Bild auch beim Schließen des Decoders
und beim erneuten Einlesen der Playlist. Sobald das erste Bild des nächsten
Eintrags in der zweiten Textur liegt, beginnt die Blende vom Standbild zur
laufenden Wiedergabe. Die ausgehende Dauer gilt auch am Listenende und beträgt
standardmäßig 1,5 Sekunden. Mit `#EXT-X-FADE:0` wird direkt umgeschaltet.
Schwarze Bilder in den Mediendateien selbst bleiben erhalten. Es gibt keine
Tonüberblendung. Die Ausgabe verwendet OpenGL ES 2.0 mit externen Videotexturen
und zwei Bildpuffern mit jeweils maximal 1920 × 1080 Pixeln.

## Device verification

On 2026-12-21 the tester confirmed playback and the transition fix on a Magcubic
HY450 MAX with Android 14 using the locally signed 0.1.1 APK. Version 0.1.0 had
shown a black interval when starting the next video. For regression testing,
use two videos followed by a still picture with a 1.5-second outgoing fade
on each entry. Check video to video, video to photo and photo to video at loop
wrap. The old image must stay visible until the incoming frame is available.
The Java tests cover timing and buffer selection. Visual playback still requires
a device check.

## Build and verification

With JDK 17 on PATH and Android SDK Platform 35 and Build Tools 35.0.0 in
`ANDROID_HOME`, run `bash platforms/android/build.sh` from the repository root.
It compiles the Java sources, runs the Java playlist and dissolve tests, packages the
APK and uses a local Android debug key for sideloading. Keep the key local for
updates. This is a development build and is not intended for Play Store submission.
Pass `--ci` to build the separate preview in `dist/free-videowall-android-ci.apk`.
The optional `APK_SIGNER` environment variable names a local signing and verification
command accepting an input APK and output APK. The app uses no third-party runtime
dependencies.

On device, test the empty-drive state, folder picker, image interval, full and
time-limited video, corrupt input, remote keys, wraparound, and reopening the app
after removing and reconnecting the USB drive.
