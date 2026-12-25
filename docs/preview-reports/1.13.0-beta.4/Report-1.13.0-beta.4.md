# Sky’s Map Exposer 1.13.0-beta.4

**Testbericht · 25. Dezember 2026 · `beta/1.13.0-preview` · `cc821155`**

Ich würde zuerst die Kartenleiste so platzieren, dass die Werkzeuge und Koordinaten sichtbar bleiben, und die abgeschnittenen Einstellungswerte korrigieren. Im normalen Spiel und in den Menüs lag die Bildrate meist bei 119–120 FPS. Die größte Leistungseinbuße trat beim Herauszoomen mit 2.000 sichtbaren Markern auf.

## 1. Lange Werte in den Einstellungen sind abgeschnitten

Im deutschen Tab **Downloads** zeigt das Auswahlfeld bei 960 × 720 und GUI-Skalierung 3 nur einen Ausschnitt von „Standard (flach, schnell)“. Auch der Name der Einstellung und „Speichern & Beenden“ sind angeschnitten. Bei 1280 × 800 und Skalierung 2 fehlen im Tab **Spieler** Teile von „Alle BlueMap-Spieler“ und „Flüssig (exakt)“. Das macht es schwer, die aktive Einstellung vor dem Speichern zu prüfen.

Ich würde den Wert je nach Textbreite auf eine zweite Zeile setzen und auf schmalen Bildschirmen „Speichern“ verwenden. Für die Serveradresse und die BlueMap-URL wäre ein breiteres Eingabefeld sinnvoll. Selbst bei 1280 × 800 war im Test nur der Anfang beider Adressen zu sehen.

[Downloads bei 320 × 240 GUI-Einheiten](evidence/settings-downloads.png) · [Spieler bei 640 × 400](evidence/settings-players.png) · [Server bei 320 × 240](evidence/settings-server.png) · [ClothEntries.kt](https://github.com/SkyStormer1/SkysMapExposer/blob/cc821155ca40c148e856535d290769776fa245ff/src/main/kotlin/com/skystormer/skysmapexposer/gui/ClothEntries.kt#L226)

## 2. Die Kartenleiste verdeckt Koordinaten und Werkzeuge

In Xaero’s World Map lag die Leiste in der Standardposition über dem X-Wert und einem Teil der Nether-Koordinaten. Bei 1280 × 800 reichte sie von GUI-X 52 bis 302. Schon dort überlappt sie die mittige Anzeige. Bei 960 × 720 und Skalierung 3 lagen die Koordinaten fast vollständig hinter den Schaltflächen. Die Fortschrittsanzeige der Kartenvorbereitung überdeckte den ersten Biomnamen. Die Leiste lässt sich verschieben, aber der Konflikt entsteht bereits beim ersten Öffnen.

Bei JourneyMap liegt die Leiste zusätzlich über den Schaltflächen für die Kartenansicht. Bei 960 × 720 verdeckt die geöffnete Suche auch Teile der linken Zoomleiste und der unteren Werkzeugleiste. Ich würde die Bedienelemente und Statuszeilen der jeweiligen Kartenmod bei der Platzierung berücksichtigen. Wenn die Breite knapp ist, könnte die Leiste eingeklappt unterhalb der Koordinaten starten. Bei dicht belegten Karten würde ein etwas deckenderer Hintergrund die Trefferliste lesbarer machen.

[Standardansicht](evidence/xaero-1280.png) · [Kleine GUI](evidence/xaero-960.png) · [JourneyMap normal](evidence/journeymap-1280.png) · [JourneyMap klein](evidence/journeymap-960.png) · [DockPanel.kt](https://github.com/SkyStormer1/SkysMapExposer/blob/cc821155ca40c148e856535d290769776fa245ff/src/main/kotlin/com/skystormer/skysmapexposer/gui/DockPanel.kt#L237)

## 3. Viele sichtbare Marker senken die Bildrate beim Herauszoomen

Bei 0,16× Zoom zeigte Xaero’s World Map 2.000 einfache Marker auf einer Fläche von 5.000 × 5.000 Blöcken. Ich habe bei gleicher Position und Zoomstufe nur den Schalter **Markers** betätigt. Beim Ausblenden stieg die Bildrate von 71 auf 120 FPS, beim Wiedereinblenden fiel sie auf 66 FPS. Bei 3× Zoom und in der Liste lag sie wieder nahe am Limit. Die Karte blieb bedienbar, aber die Symbole überdeckten sich gegenseitig und erschwerten die Orientierung.

In JourneyMap lagen die 2.000 Symbole auf Zoomstufe 16 so dicht übereinander, dass der Bereich wie ein einziger Block aussah. Ich würde den Zeichenaufwand in Xaero’s genauer messen und testen, ob sich nahe beieinanderliegende Symbole bei weitem Zoom zu einem Marker mit Anzahl zusammenfassen lassen. Beim Hineinzoomen sollten die einzelnen Marker wieder sichtbar sein. Die Suche und die Liste sollten weiterhin alle Treffer enthalten. Der Vergleich zeigt den Einfluss der Markeranzeige insgesamt. Für die genaue Ursache wäre ein Profil des Render-Threads nötig.

[2.000 Marker](evidence/xaero-markers.png) · [Gleiche Ansicht ohne Marker](evidence/xaero-no-markers.png) · [500 Suchtreffer](evidence/xaero-list.png) · [JourneyMap bei Zoomstufe 16](evidence/journeymap-zoom.png) · [XaeroPins.kt](https://github.com/SkyStormer1/SkysMapExposer/blob/cc821155ca40c148e856535d290769776fa245ff/src/main/kotlin/com/skystormer/skysmapexposer/pins/xaero/XaeroPins.kt#L184)

## 4. Die deutsche Oberfläche wechselt mitten im Ablauf ins Englische

Die Einstellungen erklären das Live-Overlay auf Deutsch. Auf der Karte stehen dann „Find markers“, „Refresh“ und „Settings“ zwischen deutschen Biomnamen. In der Trefferliste ist „Fertig“ deutsch, „Clear filter“ und „Go to“ sind englisch. Auch die Hinweise vor dem Wiederherstellen von Kartenregionen erscheinen auf Englisch. Ich würde zuerst diese häufig verwendeten Aktionen und die Bestätigung vor Dateiänderungen übersetzen. Die technischen Details zur Texturbelegung könnten auf dem Server-Tab hinter einem aufklappbaren Abschnitt stehen, damit das eigentliche Formular früher sichtbar wird.

[Markerliste](evidence/xaero-list.png) · [Download mit Undo](evidence/xaero-download.png) · [Diagnose vor dem Serverformular](evidence/settings-server.png) · [Englischer Download-Tab zum Vergleich](evidence/settings-en.png)

## Messwerte

Die Tabelle zeigt den Median und die Spannweite der einmal pro Sekunde protokollierten FPS. Die Messfenster beginnen nach dem jeweiligen Wechsel. Die letzten beiden Spalten zeigen den höchsten vom Testtreiber erfassten Wert im jeweiligen Fenster. Der Mod-Tick misst den Anteil der Mod am Client-Tick. Die Frame-Stichprobe erfasst nur den jeweils letzten Frame beim Tick und kann einzelne Ausreißer übersehen.

| Xaero’s, 1280 × 800 | Messpunkte | FPS Median | FPS min–max | Mod-Tick max. | Frame-Stichprobe max. |
| --- | ---: | ---: | ---: | ---: | ---: |
| Spiel mit Minikarte, 80 Marker | 7 | 119 | 117–120 | 0,71 ms | 2,5 ms |
| Weltkarte, 80 Marker, 3× | 9 | 119 | 119–120 | 0,71 ms | 3,0 ms |
| Weltkarte, 80 Marker, 0,16×, Suche offen | 12 | 119 | 116–120 | 2,14 ms | 5,5 ms |
| 2.000 Marker, 0,16×, erster Lauf | 9 | 70 | 67–71 | 1,15 ms | 28,8 ms |
| 2.000 Marker, 0,16×, an | 9 | 71 | 62–72 | 3,58 ms | 35,7 ms |
| Gleiche Karte, Marker aus | 9 | 120 | 119–120 | 1,20 ms | 4,7 ms |
| Gleiche Karte, Marker wieder an | 9 | 66 | 60–69 | 0,37 ms | 26,1 ms |
| 2.000 Marker, 3× | 7 | 119 | 119–120 | 0,44 ms | 2,4 ms |
| 2.000 Marker, wieder 0,16× | 7 | 86 | 85–88 | 0,52 ms | 21,9 ms |
| Markerliste, 2.000 Einträge und Suche | 15 | 120 | 119–120 | 0,49 ms | 2,7 ms |
| Standard-Download, 4 Regionen | 6 | 119 | 118–120 | 16,18 ms | 3,3 ms |

Bei gleicher Zoomstufe schwankte der Median je nach Lauf zwischen 66 und 86 FPS. Beim ersten Öffnen der Karte gab es einen einzelnen Messwert von 47,2 ms. In den folgenden Sekunden lief die Karte mit 119–120 FPS. Daraus ergibt sich für mich kein allgemeiner Optimierungsbedarf bei den Einstellungen oder der Suche.

[Messreihen für Xaero’s](evidence/xaero-fps.csv) · [AutoTest.kt](https://github.com/SkyStormer1/SkysMapExposer/blob/cc821155ca40c148e856535d290769776fa245ff/src/main/kotlin/com/skystormer/skysmapexposer/AutoTest.kt#L743)


| JourneyMap, 1280 × 800, 2.000 Marker | Messpunkte | FPS Median | FPS min–max | Mod-Tick max. | Frame-Stichprobe max. |
| --- | ---: | ---: | ---: | ---: | ---: |
| Weltkarte, Zoomstufe 512 | 10 | 119 | 118–120 | 4,57 ms | 4,5 ms |
| Weltkarte, Zoomstufe 16, erste Kachelanfragen | 12 | 99,5 | 77–111 | 20,28 ms | 15,5 ms |
| Zoomstufe 16, erneutes Öffnen | 4 | 107,5 | 101–115 | 11,19 ms | 9,9 ms |
| Gleiche Karte, Marker aus | 6 | 117,5 | 117–119 | 11,38 ms | 2,6 ms |
| Gleiche Karte, Marker wieder an | 6 | 104 | 99–107 | 13,76 ms | 19,1 ms |
| Standard-Download, 4 Regionen | 10 | 118 | 116–120 | 10,70 ms | 2,8 ms |

Beim schnellen Wechsel von Zoomstufe 512 auf 16 wurde einmal ein Frame mit 60,9 ms erfasst. Während des Ladens vieler Kacheln stieg die Tick-Zeit der Mod auf bis zu 20,28 ms. Die wiederholte Messung zeigt einen kleineren Einfluss der Marker als bei Xaero’s. Bei JourneyMap würde ich daher zusätzlich den Aufwand für die Kacheln untersuchen. Der lokale HTTP-Dienst meldete für Bereiche außerhalb der Testkarte erwartungsgemäß 404.

[Messreihen für JourneyMap](evidence/journeymap-fps.csv)

## Funktionstests

- **Suche** – Die Eingabe „Shops“ in der Markerliste ergab exakt 20 von 80 und 500 von 2.000 Treffern. „Clear filter“ stellte jeweils alle Einträge wieder her. Die Sortierung nach Entfernung war plausibel. Das Suchfeld habe ich über `boxset` befüllt, da der AutoTest-Schritt `type` unter 26.3 mit einer falschen Argumentzahl abbrach.
- **Xaero’s Download und Undo** – Der Standard-Download von −512 bis 511 auf beiden Achsen schrieb in 6,9 Sekunden vier Regionen mit 4.096 Chunks. Davon waren 3.939 neu und 157 bereits kartiert. Die Mod legte für alle vier Regionen Sicherungen an. Nach der zweiten Bestätigung über „Undo“ stimmten alle ZIP-Dateien byteweise mit den Sicherungen überein. Nach dem Verlassen stimmten auch die entpackten Regionendaten weiterhin überein. Ein Redo wurde angeboten.
- **JourneyMap** – Dasselbe Gebiet brauchte 10,2 Sekunden. Die Mod meldete 3.979 neue und 117 aktualisierte Chunks, keine übersprungene Region. Alle vier PNG-Dateien der Tageskarte änderten sich. Beide Downloads liefen bei nahezu 120 FPS. Die Downloadzeiten sind Einzelmessungen mit lokalem HTTP-Dienst und bereits vorbereiteten Karten.

[Rückgängig in Xaero’s](evidence/xaero-undo.png) · [Download in JourneyMap](evidence/journeymap-download.png)

## Testaufbau und Grenzen

- **Build** – Export des Preview-Commits `cc821155ca40c148e856535d290769776fa245ff` in ein separates Verzeichnis. Gradle 9.9.3 mit Java 25.0.3 und lokalem Cache. `gradlew.bat --offline :26.2:build :26.3:build :26.4:build --stacktrace --console=plain` war für alle drei Versionen erfolgreich, einschließlich ktlint. Je Version 836 bestandene und 6 übersprungene Tests, keine Fehler. Übersprungen wurden drei Live-Server-Tests, zwei Werkzeuge für Biomdaten und ein Cache-Benchmark. [Getesteter Commit](https://github.com/SkyExit/SkysMapExposer/commit/cc821155ca40c148e856535d290769776fa245ff)
- **Laufzeit** – Minecraft 26.3, Vanilla-Server mit flacher Welt auf 127.0.0.1, Fabric Loader 0.19.5, Fabric API 0.162.0 und Cloth Config 26.3.158. Zwei getrennte Clientprofile mit Xaero’s World Map 1.47.0 und Minimap 26.6.0 auf Deutsch sowie JourneyMap 6.0.10 auf Englisch. Die Clients verwendeten den separaten `-Pautotest`-Build. Ein Testlauncher hielt das SDL-Fenster verborgen und meldete dem Spiel Fokus. Die Bilder stammen aus Minecraft selbst. OpenGL auf einer Radeon RX 7800 XT, Ryzen 7 7800X3D, 2,5 GB Java-Heap, Sichtweite 6 Chunks, VSync aus, FPS-Limit 120.
- **Kartendaten** – Ein lokaler [HTTP-Testdienst](map.py) lieferte synthetische BlueMap-Daten mit 500er-Kacheln, drei Detailstufen, einem Spieler und 80 bzw. 2.000 einfachen Markern ohne eigene Icons. Die Testkacheln stellen eine künstliche Landschaft dar. Ihre Farben und Übergänge eignen sich daher nur zur Beurteilung der Bedienoberfläche. Die Messungen erlauben keine Aussage über reale Netzwerklatenz, 3D-Kacheln, SSE, Voxy, Bobby oder Distant Horizons. Die Laufzeittests beschränken sich auf 26.3.

[AutoTest-Schritte für Xaero’s](xaero/cases/) · [AutoTest-Schritte für JourneyMap](journeymap/cases/)
