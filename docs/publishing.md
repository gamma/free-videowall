# Roku Store publishing status

## English

The GitHub source and sideload ZIP are a development preview. They are not an approved Roku Store release. A ZIP on GitHub is not a Store installation.

## Version 1.0.18 submitted on 2026-12-19

The initial Germany-only schedule was replaced by a submission to all 22 individually listed Roku stores. Germany remains the domestic region. English is the default store language and German is also available. The category is Personal Media, the app type is App, and the rating is all ages. The player runs offline without a login or monetization. Both listings use the [store descriptions](store-listing.md) and the 540×405 poster. No playback screenshots were supplied.

The selected countries are Argentina, Australia, Austria, Brazil, Canada, Chile, Colombia, Costa Rica, Ecuador, El Salvador, France, Germany, Guatemala, Honduras, Ireland, Mexico, Nicaragua, Panama, Peru, Poland, the United Kingdom and the United States. The owner confirmed distribution rights and local requirements for these markets. The separate “Rest of World” option remains off.

The signed package was inspected on the signing device and uploaded with minimum Roku OS 15.1.0. The Dashboard marked Static Analysis complete and enabled scheduling. After selecting App, it displayed no separate deep-link or behavior-analysis step. The owner confirmed the applicable tests and authorized submission. Roku confirmed the scheduled release for **2027-01-06 at 10:00 PST (19:00 CET)**. Status at submission was **Publishing**, pending review. Editing the channel before publication automatically cancels the schedule. Wait for actual availability before sharing a Store link.

The app signals launch completion, observes memory pressure, leaves the screensaver to Roku and shows a localized USB status when playback cannot start. A launch or input event with `contentId=usb-playlist` targets the player. It can resume paused playback or trigger a new scan while waiting. The app does not open arbitrary paths or URLs from these events.

For future updates, repeat the [device checks](testing.md) with a USB-capable Roku. The Express 4K verified startup and the retry path only. Preserve the signing credentials and signed package privately for updates. Never place secrets or signed packages in the public ZIP.

Official sources, checked 2026-12-19:

- [App publishing](https://developer.roku.com/dev/docs/channel-publishing-guide)
- [Certification criteria, especially 4.4–4.8](https://developer.roku.com/dev/docs/certification)
- [Static Analysis](https://developer.roku.com/dev/docs/static-analysis-tool) and [App Behavior Analysis](https://developer.roku.com/dev/docs/channel-behavior-analysis-tool)
- [Autoplay policy](https://developer.roku.com/dev/docs/autoplay)
- [Packaging apps](https://developer.roku.com/dev/docs/packaging-channels)

## Deutsch

Quellcode und Installations-ZIP auf GitHub sind eine Entwicklungsversion, noch keine freigegebene Store-App. Ein GitHub-ZIP ersetzt keine Store-Installation.

Die erneute Einreichung umfasst alle 22 einzeln auswählbaren Länder. „Rest of World“ bleibt ausgenommen. Deutschland ist das Herkunftsland. Der Store zeigt englische und deutsche Beschreibungen mit demselben Poster. Englisch ist die Standardsprache. Für Version 1.0.18 sind das signierte Paket und Roku OS 15.1.0 als Mindestversion hinterlegt. Das Dashboard markiert die statische Analyse als abgeschlossen und bietet die Terminplanung an.

Auf dem Express 4K wurden Start und erneute USB-Suche beobachtet. Der Inhaber hat die anwendbaren Tests auf einem Roku mit USB-Medienzugriff bestätigt. Die Einreichung vom 19. Dezember 2026 ist bei Roku in Prüfung. Der Termin ist für den **6. Januar 2027 um 19 Uhr MEZ** vorgesehen. Änderungen am Channel vor der Veröffentlichung stornieren den Termin automatisch.

Release preparation is automated; see [automation](automation.md). / Die Release-Vorbereitung ist automatisiert; siehe [Automatisierung](automation.md#deutsch).
