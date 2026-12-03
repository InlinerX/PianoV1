# PianoFlow – Entwicklungsplan

Prinzip: Jede Phase endet mit einem baubaren, getesteten Stand. Fortschritt steht in PROGRESS.md.
Status-Kennzeichnung: [x] fertig, [~] teilweise, [ ] offen. Nichts wird als fertig markiert, was nicht getestet ist.

## Architektur
- Kotlin, Jetpack Compose, Material 3, Navigation Compose
- DataStore (Einstellungen), Room (Lieder, Fortschritt, Aufnahmen) ab Phase 3
- Domain-Modell `Score` (Parts, Measures, Events) – gemeinsame Basis für Notenblatt, Editor, Wiedergabe, Lernmodus
- Pakete: `data/`, `domain/`, `ui/<feature>/`, `audio/` (Aufnahme, Analyse, Synthese), `score/` (MusicXML, MIDI, Rendering)

## Phasen
1. [x] Projektstruktur, Theme (hell/dunkel), Navigation, Startseite, Einstellungen (Anzeige, Theme, Notengröße) mit DataStore
2. [ ] Einstellungen vervollständigen (Mikrofon, Sprache, Markierungsfarbe, Metronom …)
3. [~] Room-DB, Song-Modell, Bibliothek, Suche, Sortierung, Favoriten, Schwierigkeitsberechnung; erste gemeinfreie Lieder als MusicXML/MIDI in assets
4. [~] Notenblatt-Renderer (Compose Canvas, SMuFL-Schrift Bravura, Doppelsystem, Vorzeichen, Pausen, Akkorde, Zoom, Seiten, Liedtext); MusicXML-Parser; MIDI-Import
5. [~] Song-Editor (Platzieren, Bearbeiten, Undo/Redo, Takte, Akkorde, Speichern)
6. [~] Virtuelle Klaviertastatur + Klangerzeugung (z. B. Oboe/AAudio mit Sample- oder Synth-Engine; MIDI-Wiedergabe)
7. [~] Mikrofon: AudioRecord, Berechtigung, Kalibrierung, Onset-Erkennung
8. [~] Polyphone Tonhöhenerkennung (Spektrum/Chroma + Mehrfach-F0, Oberton-Unterdrückung); Messung auf echten Geräten
9. [~] Lernmodus: Abgleich Audio ↔ Score, blaue Markierung nur bei sicherer Erkennung, Auto-Scroll, Modus-Trennung
10. [ ] Lernfunktionen (Hand-Auswahl, Tempo, Metronom, Takt-Loop), Aufnahmen, Statistiken
11. [~] Export: MusicXML, MIDI, PDF (PdfDocument); PDF-Import/Anzeige (PdfRenderer)
12. [ ] Offline-Härtung, Fehlerbehebung, Tests (Unit + Instrumented)
13. [ ] Release-Build, signierte APK

## Ehrliche Einschätzung kritischer Punkte
- **Polyphone Erkennung per Handy-Mikrofon** ist technisch schwierig (Obertöne, Raum, Akkorde). Realistisch: gute Einzel- und Zweiklang-Erkennung, bei dichten Akkorden eingeschränkt. Deshalb "lieber nicht markieren als falsch markieren". Dafür sind Tests mit deinem Keyboard nötig (Phase 8).
- **Große Liedbibliothek**: Rechtlich nur gemeinfreie/lizenzierte Inhalte (z. B. Bach, Beethoven, Weihnachtslieder, MuseScore-/IMSLP-Material mit passender Lizenz). Aktuelle Pop-/Film-/Anime-Songs können nicht einfach mitgeliefert werden; dafür gibt es den eigenen Import.
- **PDF → Noten (OMR)**: nur als späteres, experimentelles Feature; PDF-Anzeige kommt zuerst.
- **APK-Erstellung** geht nur in einer Umgebung mit Android SDK und Internet (z. B. Android Studio). Diese Sandbox hat beides nicht, deshalb kann ich hier nichts kompilieren oder auf Geräten testen.
