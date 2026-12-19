# Test status / Teststand

## Automated

GitHub Actions runs the BrightScript compiler, playlist parser tests and the public ZIP build. Parser checks cover UTF-8 BOM/CRLF, comments, paths, missing files, video/image entries, EXTINF duration and outgoing fade settings. Tests execute in an off-device interpreter; they do not validate Roku's rendering or decoder behavior.

Artwork 1.0.6 was checked locally for all six target dimensions, manifest references, ZIP inclusion and package size. The public ZIP excludes private frame images. No additional API image generation is needed to build the project.

## Candidate 1.0.18 (2026-12-19)

On a Roku Express 4K (3940EU2, Roku OS 16.0.4) the installer reported success, the active app query returned Free Videowall 1.0.18, and the debug console reported retries without a playable USB playlist. No USB media was decoded during this check. The signed package passed the device inspector checks for title, version and signing identity. The public app dashboard marked Static Analysis complete. The owner separately confirmed that all applicable checklist tests passed on a USB-capable Roku, including playback, remote control and screensaver behavior. The exact test model and individual results were not provided.

## Device acceptance / Prüfung am TV

Use a real USB drive and record the Roku model and OS. The following are manual checks, not completed automated tests:

| Check / Prüfung | Expected / Erwartung |
| --- | --- |
| Launch / Start | Title card, then automatic USB playback; no menu |
| Deep link / Direktaufruf | Send `contentId=usb-playlist` at launch, during playback, when paused and while waiting. Check for one active loop, resume and prompt rescan respectively. Unknown IDs must never open arbitrary URLs or paths. |
| Single video / Einzelvideo | At least three loops, 1.5 s still-frame blend, no black flash |
| Mixed playlist / Gemischte Liste | Video → image → video; image duration and relative subfolder paths respected |
| Back / Zurück | Leaves app and returns to Roku Home |
| Play / Wiedergabe | Pauses/resumes video without app menus |
| Seek / Springen | Forward/rewind/replay work; check start/end bounds and paused playback |
| Options / Optionen | Roku owns its system options; app does not consume the key |
| Missing stick / Ohne Stick | USB playlist instructions are shown; playback starts after inserting a usable stick |
| Roku without USB media support / Roku ohne USB-Medien | Starts and explains that a Roku with USB media support is required |
| Stick removal / Stick entfernen | No crash or tight retry loop; replacement stick can recover |
| Broken media / Defekte Datei | Skip failing media; wait between repeated failures |
| Unattended / Dauerbetrieb | Run beyond the screensaver timeout with pictures, video, paused playback and no USB drive; record when Roku activates the screensaver |
| Sleep/restart / Neustart | Record actual behavior; no claim of guaranteed power-on autostart |

The development preview's USB-video playback and still-frame blend path have been observed in device logs. The user reported that the blend worked but appeared to go through black; version 1.0.4 added an opaque incoming start image to address that. These observations refer to early development builds. See the 1.0.18 entry above for the submission checks. Network key injection was rejected by the test Roku with HTTP 403.

## Store

Before submission, run the current Roku Static Analysis and applicable App Behavior Analysis tests, and resolve the policy points in [publishing](publishing.md). Passing CI does not mean Roku certification.

## Deutsch

Die automatischen Prüfungen testen Code und Playlist-Verarbeitung, nicht das Bild am TV. Für eine Veröffentlichung müssen die obigen Geräteprüfungen tatsächlich durchgeführt werden. Ergebnisse mit Modell, Betriebssystem und Version festhalten. Insbesondere Blenden, Fernbedienung, USB-Wechsel und Dauerbetrieb bleiben eigene Prüfungen. Eine grüne GitHub-Prüfung ist keine Roku-Zertifizierung.
