# Fortschritt
Alles bisher NICHT kompiliert/getestet (kein SDK/Netz in der Entwicklungsumgebung). Erst in Android Studio bauen.

## Phase 1 [~] Grundgerüst, Theme, Navigation, Startseite, Einstellungen (DataStore)
## Phase 3 [~] Bibliothek: Modell, Schwierigkeit, Suche, Sortierung, Filter
- [x] Favoriten und eigene Lieder dauerhaft (JSON-Datei `Library.kt`, statt Room – bewusst, weniger Build-Risiko; später austauschbar)
- [x] Eigene Lieder: bearbeiten, duplizieren, löschen, erscheinen in der Bibliothek, öffnen im Notenmodus
- [x] "Zuletzt gespielt"; Seed-Lieder jetzt 9 (Ode 8 Takte, Entchen und Twinkle jetzt komplett; Jingle Bells, Hänschen, Für Elise bleiben Ausschnitte) (neu: Hänschen klein, Twinkle Twinkle, Bruder Jakob, Mary Had a Little Lamb, Au clair de la lune); Bibliothek-Suche hat Online-Links (Browser) für Noten/MIDI/Liedtext
- [ ] mehr Lieder nur per Import
## Phase 4 [~] Notenblatt (Modus A) – siehe SheetView; erledigt (ungetestet): Pausen, Tonart-Vorzeichen, ♯/♭/♮ taktweise, Liedtext unter dem Violinsystem (Seed-Lieder + Editor-Feld + MusicXML Lesen/Schreiben); erledigt (ungetestet): Taktart-Zeichen, Tonart-Auswahl im Editor; offen: Schlüssel-Glyphen
## Phase 5 [~] Song-Editor (`ui/editor/EditorScreen.kt`)
- [x] Titel, Komponist, Tempo, Taktart; Noten per Tastatur (Cursor je Hand), Notenwerte ganz–16tel, Punktierung, Akkord-Modus, Pausen (nur Zeitvorschub), letzte Note löschen, Undo/Redo, Anhören, Speichern, Oktavwechsel
- [x] (ungetestet) Noten im Notenblatt antippen: löschen, Halbton/Oktave, Länge ändern; Takt einfügen/löschen/kopieren/einsetzen, Einzeltakt anhören, Lautstärke, Taktprüfung (Noten über Taktgrenze), Tonart-Auswahl
- [x] (ungetestet) Noten zeitlich verschieben (±¼ Schlag), Balken (Achtel/16tel), Haltebögen bei Noten über Taktgrenzen (geteilt)
- [x] (ungetestet) Wiederholungszeichen (ein Abschnitt, im Editor setzbar; wird gezeichnet, gespeichert und beim Anhören doppelt gespielt; noch nicht im MusicXML-Export/Lernmodus)
- [ ] Bindebögen zwischen verschiedenen Tönen (Legato), Schlüssel-Glyphen (aktuell Buchstaben G/F)
## Phase 6 [~] Tastatur + Ton (siehe vorher)
## Phase 11/4b [~] Datei-Austausch
- [x] MIDI-Export und -Import (`io/MidiIO.kt`, Format 1; Unit-Test `MidiIOTest` – noch nicht ausgeführt)
- [x] MusicXML-Export und -Import (`io/MusicXmlIO.kt`, unkomprimiert) inkl. Akkorde, Backup/Forward, Bindebögen, Tempo, Taktart
- [x] Import-Bildschirm (Dateiauswahl, speichert in eigene Bibliothek), Export-Buttons im Notenblatt
- [x] PDF-Export (`io/PdfExport.kt`, A4, mehrere Seiten, gleiches Notenblatt inkl. Liedtext), komprimierte .mxl-Import, Tonart beim MusicXML-Import (alles ungetestet)
- [ ] PDF-Anzeige/-Import (Noten aus PDF erkennen), Round-Trip-Tests für MusicXML
## Phase 7 [~] Mikrofon (`audio/MicEngine.kt`, `ui/mic/MicTestScreen.kt`)
- [x] RECORD_AUDIO nur zur Laufzeit, AudioRecord (UNPROCESSED, Fallback MIC), nur Ringpuffer im Speicher, Pegelanzeige, Kalibrierung (Grundrauschen), Empfindlichkeit, Rauschschwelle (Gate)
## Phase 8 [~] Tonerkennung (`audio/PitchDetector.kt`)
- [x] FFT + Spitzensuche + Oberton-Unterdrückung, Rohausgabe der Kandidaten im Testbildschirm; Unit-Tests `SpectrumAnalyzerTest` (Sinus-Synthese, noch nicht ausgeführt)
- [x] (ungetestet) Onset über Lautstärkesprung (erlaubt Tonwiederholung ohne Pause)
- [ ] Dauer-Erkennung, Abgleich mit erwarteten Noten, Tuning an echtem Keyboard (braucht Messungen vom Nutzer), Chroma/Template-Matching für Oktaven und Akkorde
## Phase 9 [~] Lernmodus (`learn/LearnSession.kt`, `ui/learn/LearnScreen.kt`)
- [x] Eigener Bildschirm (Modus B), Mikrofon nur nach "Üben starten"; Warte-Modus: Schritt (inkl. Akkorde, beide Hände) gilt erst nach stabiler Erkennung als richtig → blaue Markierung direkt an der Note; unsichere Erkennung markiert nie
- [x] Falsche Töne (erst nach 3 starken Frames), Nachklang- und Oberton-Filter, Wiederholung gleicher Töne braucht neuen Anschlag, Positionsbalken, Auto-Scroll (abschaltbar), Hand-Auswahl, Überspringen, Neu, Tastenhilfe, Tastatur-Ansicht synchron
- [x] Unit-Tests `LearnSessionTest` (nicht ausgeführt)
- [x] (ungetestet) Takt-Navigation + Takt wiederholen, Tempo-Prüfung zu früh/spät/pünktlich (nur mit Metronom), übersprungene Töne gezählt, schwere Takte rot hinterlegt (aus Statistik)
- [x] (ungetestet) Tempo-Modus im Lernmodus (`learn/PlayAlongSession.kt`): läuft im Metronom-Tempo mit 4 Schlägen Vorzähler, wertet Treffer / verpasst / Zusatztöne aus (±½ Schlag), verpasste Noten rot
## Phase 10 [~]
- [x] Fortschritt/Statistik (`data/Stats.kt`, `ui/stats`): Übungszeit, Durchgänge, beste Runde, schwierige Takte; "Weitermachen" + Sortierung "Zuletzt gespielt"
- [x] Metronom mit Tempo im Lernmodus (`audio/Metronome.kt`)
- [x] (ungetestet) Aufnahmen (`ui/recordings`, `audio/WavRecorder.kt`: WAV, nur auf Knopfdruck, lokal, abspielen/löschen); Genres entdecken (`ui/library/GenresScreen.kt`)
## Offen: Phasen 2, 12–13, PDF, Notenblatt-Lücken (Mikrofon, Erkennung, Lernmodus, Statistiken, Export, Tests, APK)

## Nächster Schritt
Erst bauen/testen (inkl. NotationTest), Fehler beheben. Dann Balken/Bindebögen, Editor-Funktionen, Lernmodus-Feinschliff am echten Keyboard.
Phase 10: Übungsfortschritt/Statistik speichern, Metronom, Takt-Wiederholung, Aufnahmen.


## Akkorde + Online-Suche (ungetestet)
- [x] Notenblatt zeigt je Lied: Akkorde über den Noten, Liedtext darunter (`Song.chords`, `domain/Chords.kt`, `ui/sheet/SheetView.kt`; auch Lernmodus und PDF).
- [x] Akkorde: automatischer Vorschlag aus den Noten (Tonart-Dreiklänge + G7), im Editor als Text bearbeitbar („C | G7 | Am F“), MusicXML-Import (`<harmony>`) und -Export, Speicherung in der Bibliothek. Eingebaute und importierte Lieder bekommen Vorschläge automatisch.
- [x] Online-Suche (`data/online/OnlineSearch.kt`, `ui/online/OnlineScreen.kt`): OpenScore Lieder (GitHub, CC0, MusicXML mit Text) und Wikimedia Commons (MediaWiki-API, MIDI, Lizenz aus Metadaten). Speichern → Bibliothek, danach offline. Quelle/Lizenz steht im Lied. Neue Berechtigung: INTERNET.
- Offen/Risiko: Verzeichnisstruktur des OpenScore-Repos und `filemime:`-Suche bei Commons konnten ohne Netzwerk nicht geprüft werden; Fehler bitte melden.

## Design (ungetestet)
- [x] Startseite neu: Kopfbereich mit Farbverlauf, große „Weitermachen“-Karte, farbige Kacheln mit Symbolen (`ui/home/HomeScreen.kt`).
- [x] Farben wählbar (Einstellungen → Farben): 7 Paletten + 14 eigene Akzentfarben, hell/dunkel/System; alle Container/Hintergründe werden aus den Farben abgeleitet (`ui/theme/Theme.kt`).
- [x] Weihnachts-Design: Palette „Weihnachten“ (Rot, Tannengrün, Gold), Weihnachts-Kopfzeile, Schneefall (`ui/theme/Snow.kt`, einzeln ein-/ausschaltbar).

## Bilder zu Liedern (ungetestet)
- [x] Pro Lied beliebig viele eigene Bilder (Liedtext/Noten/Akkorde als Foto oder Screenshot), liegen privat im App-Speicher (`data/SongImages.kt`), werden unter dem Notenblatt gezeigt, einzeln löschbar.
- [x] Drei einfache Wege: (1) Lied → „🔎 Text/Noten als Bild suchen“ = Google-Bildersuche in der App (`ui/web/WebSearchScreen.kt`), Bild lange drücken → Speichern; (2) aus Chrome/Google/Galerie Bild „Teilen“ → PianoFlow → Lied wählen (`ui/share/ShareImageDialog.kt`, Intent-Filter im Manifest); (3) „🖼️ Bild aus Galerie“ (Screenshot).
- Hinweis: Nur privater Gebrauch auf dem Gerät; keine Weitergabe (Urheberrecht der Bildquellen).
