# APK ohne Android Studio bauen (GitHub, kostenlos)
1. Konto auf github.com anlegen, neues leeres Repository erstellen (z. B. "PianoFlow").
2. Inhalt des Ordners PianoFlow (inkl. versteckter Ordner .github) hochladen: "Add file → Upload files".
   Am Handy ist Ordner-Upload schwierig; am PC oder Tablet-Browser (Desktop-Ansicht) geht es per Drag & Drop.
3. Reiter "Actions" → "APK bauen" → "Run workflow".
4. Nach ca. 5–10 Minuten: auf den Lauf klicken → unten "Artifacts" → PianoFlow-debug-apk herunterladen (ZIP, darin die .apk).
5. APK aufs Handy kopieren, öffnen, "Installation aus unbekannten Quellen" erlauben.
Bei rotem Fehler: Lauf öffnen, Schritt "Debug-APK bauen" aufklappen, Fehlermeldung kopieren und mir schicken.

Fehler schnell finden: Im roten Schritt "Debug-APK bauen" nach Zeilen suchen, die mit `e: file:///` beginnen – genau diese Zeilen (mit Dateiname und Zeilennummer) kopieren und schicken.
Nach dem APK laufen noch die Unit-Tests (gelb statt rot, wenn welche scheitern; die APK gibt es trotzdem). Der Ordner "Testbericht" bei Artifacts enthält die Ergebnisse (index.html öffnen).
