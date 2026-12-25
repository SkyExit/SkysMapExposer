# Sky’s Map Exposer 1.13.1-beta.1

**Lokaler Headless-Test · 25. Dezember 2026 · `origin/integrations` · `0f4071fe`**

Der neueste als „Preview“ gekennzeichnete Commit im Fork ist `0f4071fe`. Der Branch `beta/1.13.0-preview` steht noch auf `cc821155` (1.13.0-beta.4). Für den Vergleich mit Beta 4 habe ich die gleiche lokale Welt und die gleichen Markerdaten verwendet. [Bericht zu Beta 4](../1.13.0-beta.4/Report-1.13.0-beta.4.md)

**Die neue Integration erkennt den Testdienst und veröffentlicht Wegpunkte.** Ich würde zuerst die falsche Zuordnung farbiger POIs zum Bannerfilter korrigieren und den Hauptschalter für die Integration vereinheitlichen. Die breitere Kartenleiste verdeckt jetzt noch mehr Bedienelemente. Die Suche und die Einstellungen laufen flüssig. Der größte Leistungseinbruch bleibt die Übersicht mit 2.000 Markern in Xaero’s.

## Was in der neuen Preview auffällt

### 1. Farbige POIs landen im Bannerfilter

Der Testdienst lieferte einen orangefarbenen Ortspunkt (POI) namens „Brunnen“. Über „Posten“ habe ich den Wegpunkt „Preview-Test“ als schwarzen POI veröffentlicht. Die Mod meldete Erfolg. Die lokale API erhielt die Koordinaten (6, −60, 8). Anschließend zeigte die Liste den neuen POI neben dem ursprünglichen Wegpunkt.

Der Filter **Banners** zeigte anschließend genau diese beiden POIs an, obwohl der Testdienst keine Banner lieferte. **Other** zeigte nur die 80 gewöhnlichen Marker. `kindOf` erkennt ein Banner anhand einer vorhandenen Farbe. `dyeOf` liefert jetzt auch für farbige POI-Icons eine Farbe. Ich würde die Kategorie am tatsächlichen Icon-Typ festmachen und die Farbe ausschließlich für die Farbauswahl verwenden. Ein Test mit einem Banner und einem gleichfarbigen POI würde diesen Fall abdecken.

[Veröffentlichungsdialog](evidence/publish.png) · [Wegpunkt und POI nach dem Speichern](evidence/posted.png) · [Bannerfilter mit zwei POIs](evidence/filter-banners.png) · [Other](evidence/filter-other.png) · [MarkerFilter.kt](https://github.com/SkyExit/SkysMapExposer/blob/0f4071fe840744caf332b751401eb2c41c1b1bc5/src/main/kotlin/com/skystormer/skysmapexposer/pins/MarkerFilter.kt#L177)

### 2. Die Filter bleiben nach dem Ausschalten der Integration aktiv

Mit aktivierter Integration zeigte **U-Bahnen** wie erwartet U1 und die beiden Stationen „Mitte“ und „Nord“. **Gebiete** zeigte genau das L-förmige Testgebiet. Nach dem Ausschalten und Speichern von „Integration aktiv“ blieben beide Filter sichtbar. Die U-Bahn-Linie war noch auf der Karte, fehlte aber in der Trefferliste. Der Filter zeigte zwei Stationen statt der vorherigen drei Treffer.

Die Trefferliste berücksichtigt die Einstellung bei den Linien und Flächen. Die Filterleiste orientiert sich dagegen an der Erkennung des Plugins und den vorhandenen Markern. Ich würde beim Abschalten die Spezialfilter ausblenden und aktive Filter dieser Art zurücksetzen. Die normalen BlueMap-Umrisse können sichtbar bleiben, wenn die Beschreibung des Schalters das erklärt.

[U-Bahn-Filter aktiv](evidence/filter-trains.png) · [Gebietsfilter](evidence/filter-areas.png) · [Integration ausgeschaltet](evidence/integration-off.png) · [U-Bahn-Filter danach](evidence/disabled-trains.png) · [FindPanel.kt](https://github.com/SkyExit/SkysMapExposer/blob/0f4071fe840744caf332b751401eb2c41c1b1bc5/src/main/kotlin/com/skystormer/skysmapexposer/gui/FindPanel.kt#L66)

### 3. Die breitere Kartenleiste verschärft das alte Platzproblem

Die neue Leiste wächst mit den beiden zusätzlichen Filtern in Xaero’s von 250 auf 340 GUI-Einheiten. Bei 1280 × 800 und Skalierung 2 verdeckt sie die Koordinaten und einen Teil der Fortschrittsanzeige. Bei 960 × 720 und Skalierung 3 überlappt bereits die schmalere Variante die Koordinaten und die Biome-Liste. Bei dieser Auflösung stehen insgesamt 320 GUI-Einheiten zur Verfügung. Schon die für Xaero’s gemessene Breite von 340 Einheiten würde darüber hinausgehen.

In JourneyMap liegt die Leiste über der oberen Werkzeugleiste. Mit aktiver Integration misst die offene Suche bei 960 × 720 ganze 318 von 320 GUI-Einheiten. Die Filter und die Trefferliste liegen dann auch über den seitlichen Zoomknöpfen und den Werkzeugen am unteren Rand.

Ich würde die Leiste an den freien Flächen der jeweiligen Kartenmod ausrichten. Bei wenig Platz würde ich die Filter auf zwei Zeilen verteilen und die Suche anfangs einklappen.

[Xaero’s ohne Plugin](evidence/xaero-map.png) · [Xaero’s mit Plugin](evidence/plugin-map.png) · [Xaero’s bei 960 × 720](evidence/xaero-small.png) · [JourneyMap mit Plugin](evidence/jm-plugin.png) · [JourneyMap bei 960 × 720 mit Plugin](evidence/jm-plugin-small.png)

### 4. Die Einstellungen sind übersichtlicher, lange Werte bleiben abgeschnitten

Die neue Seite zeigt übersichtlich, welche Integrationen auf dem Server verfügbar sind. Ohne Plugin stand nur Xaero’s unter „Erkannt“. Mit der simulierten API wurde BlueMap Web Markers v1.3.0 automatisch erkannt und aufgeklappt. Der Wechsel der Server-Terrain-Einstellungen in diesen Tab ist in der Fernsicht erklärt. Dort beginnen die verbleibenden Gruppen allerdings mit „2.“ und „3.“. Die Nummerierung kann entfallen.

Die abgeschnittenen Auswahlwerte erschweren die Bedienung stärker. „Alle BlueMap-Spieler“ und „Standard (flach, schnell)“ sind schon bei 1280 × 800 angeschnitten. Bei 960 × 720 fehlen sogar Teile des Speichern-Buttons. Ich würde die Auswahlwerte auf schmalen Zeilen unter den Namen setzen und die Schaltfläche dort „Speichern“ nennen. Die neuen Filter „U-Bahnen“ und „Gebiete“ stehen mitten in einer ansonsten englischen Kartenleiste. Die häufigen Aktionen der Markerliste und die Undo-Abfrage würde ich ebenfalls übersetzen.

[Ohne Plugin](evidence/integrations-absent.png) · [Mit Plugin](evidence/integrations-detected.png) · [Spieler](evidence/settings-players.png) · [Downloads bei 1280 × 800](evidence/settings-downloads.png) · [Downloads bei kleiner GUI](evidence/settings-small.png) · [Fernsicht](evidence/settings-far.png)

## Performance im Vergleich

AutoTest meldet etwa einmal pro Sekunde die FPS. Die Spalte „Messpunkte“ zählt diese Abfragen. Für P95 habe ich die Zeit zwischen aufeinanderfolgenden Aufrufen von `Minecraft.runTick` gemessen. 95 % der Abstände lagen höchstens bei dem angegebenen Wert. „Mod-Tick max.“ zeigt die längste gemessene Arbeit der Mod in einem einzelnen Client-Tick. Die kurzen Messfenster beginnen nach dem jeweiligen Ansichtswechsel. Die Marker-Messungen liefen ohne das simulierte Plugin. [Messfenster mit Zeitstempeln und Rohwerten](evidence/performance.csv)

| Xaero’s bei 1280 × 800 | Messpunkte | FPS Median | FPS min–max | P95 Abstand | Mod-Tick max. |
| --- | ---: | ---: | ---: | ---: | ---: |
| Spiel, 80 Marker | 7 | 119 | 117–120 | 8,65 ms | 0,96 ms |
| Weltkarte, 80 Marker, 3× | 8 | 119 | 118–120 | 8,61 ms | 6,38 ms |
| Einstellungen, mehrere Tabs | 7 | 119 | 119–120 | 8,61 ms | 2,82 ms |
| Weltkarte, 80 Marker, 0,16× | 5 | 119 | 117–119 | 8,68 ms | 0,71 ms |
| Weltkarte, 2.000 Marker, 0,16× | 9 | 64 | 60–68 | 22,46 ms | 0,78 ms |
| Markerliste, 2.000 Einträge und Suche | 11 | 119 | 118–120 | 8,57 ms | 0,66 ms |
| 0,16×, Marker an | 8 | 66,5 | 57–72 | 22,17 ms | 1,24 ms |
| 0,16×, Marker aus | 9 | 120 | 118–120 | 8,56 ms | 0,67 ms |
| 0,16×, Marker wieder an | 9 | 65 | 60–70 | 22,38 ms | 0,69 ms |
| 3×, Marker an | 7 | 120 | 119–120 | 8,46 ms | 0,3 ms |
| Zurück auf 0,16× | 9 | 97 | 91–105 | 13,85 ms | 3,67 ms |
| Standard-Download, 4 Regionen | 6 | 119 | 116–120 | 8,71 ms | 13,23 ms |

Bei 2.000 Markern und 0,16× Zoom sank die Bildrate beim ersten Test auf 64 FPS. Beim Ein-Aus-Ein-Vergleich waren es 66,5 → 120 → 65 FPS. In Beta 4 waren es 71 → 120 → 66 FPS. Die Streuung zwischen den Durchläufen ist zu groß, um daraus eine neue Verschlechterung abzuleiten. Der wiederholte Einbruch mit eingeblendeten Markern ist dagegen klar. Bei 3× Zoom und in der Liste lief der Client am Limit. Beim ersten Öffnen der Übersicht mit 2.000 Markern fiel die FPS-Anzeige kurz auf 49. Nach dem Wechsel von 3× zurück auf 0,16× lief dieselbe Ansicht mit 97 FPS im Median.

Die Mod brauchte in den beiden langsamen Durchläufen höchstens 1,24 ms pro Client-Tick. Ich würde deshalb zuerst das Zeichnen der Marker auf der Weltkarte untersuchen. Auf engem Raum könnten Marker als Gruppe mit Anzahl erscheinen und beim Hineinzoomen wieder einzeln sichtbar werden. Das würde zugleich die vielen übereinanderliegenden Symbole auflösen.

[Mit Markern](evidence/xaero-enabled.png) · [Gleiche Ansicht ohne Marker](evidence/xaero-disabled.png) · [Wieder eingeblendet](evidence/xaero-enabled-again.png) · [Trefferliste](evidence/search-2000.png) · [FPS-Rohdaten](evidence/xaero-fps.csv)

| JourneyMap bei 1280 × 800, 2.000 Marker | Messpunkte | FPS Median | FPS min–max | P95 Abstand | Mod-Tick max. |
| --- | ---: | ---: | ---: | ---: | ---: |
| Spiel | 6 | 119 | 118–120 | 8,92 ms | 3,07 ms |
| Weltkarte, Zoomstufe 512 | 10 | 119 | 117–119 | 8,98 ms | 6,27 ms |
| Weltkarte, Zoomstufe 16, erste Kachelanfragen | 10 | 105 | 95–109 | 16,64 ms | 16 ms |
| Einstellungen, mehrere Tabs | 9 | 119 | 118–119 | 8,91 ms | 4,1 ms |
| Zoomstufe 16, Marker an | 5 | 113 | 109–118 | 12,21 ms | 10,71 ms |
| Zoomstufe 16, Marker aus | 6 | 118 | 116–119 | 9,01 ms | 22,07 ms |
| Zoomstufe 16, Marker wieder an | 6 | 112,5 | 111–114 | 11,91 ms | 9,23 ms |
| Standard-Download, 4 Regionen | 8 | 118 | 116–119 | 9,04 ms | 9,88 ms |

In JourneyMap war der Einfluss der Marker kleiner. Beim Umschalten auf derselben Karte stieg der Median von 113 auf 118 FPS und sank wieder auf 112,5 FPS. In Beta 4 waren es 107,5 → 117,5 → 104 FPS. Die kurzen Messreihen reichen für einen belastbaren Geschwindigkeitsvergleich zwischen den Versionen kaum aus. Die größten Schwankungen traten beim ersten Herauszoomen auf, als der Client viele Kacheln anforderte. Ich würde bei JourneyMap die Überlappungen der Oberfläche zuerst beheben.

[Übersicht](evidence/jm-stress.png) · [Ohne Marker](evidence/jm-hidden.png) · [Nahansicht](evidence/jm-near.png) · [FPS-Rohdaten](evidence/journeymap-fps.csv)

## Suche, Download und Wiederherstellung

- **Suche** – Die Markerliste zeigte für „Shops“ die erwarteten 20 von 80 und 500 von 2.000 Treffern. „Clear filter“ setzte die Suche zurück. Für diese beiden Messungen habe ich das Feld über `boxset` gesetzt. Im fokussierten Suchfeld der Karte funktionierte auch der AutoTest-Schritt `type Shops`, der bei Beta 4 Probleme gemacht hatte. [20 Treffer](evidence/search-80.png) · [500 Treffer](evidence/search-2000.png) · [Eingabe im Kartenfenster](evidence/typed.png)
- **Xaero’s** – Der Standard-Download von −512 bis 511 auf beiden Achsen schrieb 4.096 Chunks in vier Regionen. Von diesen waren 3.939 neu und 157 bereits kartiert. Der Lauf dauerte 7,9 Sekunden. Die zweite Bestätigung von „Undo“ stellte alle vier Regionen wieder her. Unmittelbar danach stimmten die ZIP-Dateien byteweise mit den Sicherungen überein. Die Mod bot „Redo“ an und legte dafür vier weitere Sicherungen an. [Download](evidence/xaero-download.png) · [Undo](evidence/xaero-undo.png)
- **JourneyMap** – Für dasselbe Gebiet meldete die Mod nach 8,6 Sekunden 3.979 neue und 117 aktualisierte Chunks. Die Karte zeigte danach das importierte Gebiet. [Erfolgsmeldung](evidence/jm-download.png) · [Karte nach dem Import](evidence/jm-near.png)

Die Downloadzeiten sind Einzelmessungen mit vorbereiteten lokalen Daten. Bei Beta 4 waren es 6,9 Sekunden in Xaero’s und 10,2 Sekunden in JourneyMap. Beide Clients liefen während der Downloads nahe am FPS-Limit.

## Testaufbau

- **Build** – Separater Export von `0f4071fe840744caf332b751401eb2c41c1b1bc5`. Der Befehl `gradlew.bat --offline :26.2:build :26.3:build :26.4:build --stacktrace --console=plain` lief für alle drei Versionen einschließlich ktlint erfolgreich durch. Je Version bestanden 842 Tests, sechs wurden übersprungen und keiner schlug fehl. Die sechs übersprungenen Tests betreffen drei Live-Server-Prüfungen, zwei Werkzeuge für Biomdaten und einen Cache-Benchmark. [Getesteter Commit](https://github.com/SkyExit/SkysMapExposer/commit/0f4071fe840744caf332b751401eb2c41c1b1bc5)
- **Laufzeit** – Minecraft 26.3 mit Fabric Loader 0.19.5, Fabric API 0.162.0 und Cloth Config 26.3.158. Lokaler Vanilla-Server mit flacher Welt auf `127.0.0.1:25591`. Getrennte Profile für Xaero’s World Map 1.47.0 und Minimap 26.6.0 auf Deutsch sowie JourneyMap 6.0.10 auf Englisch. Beide Clients liefen mit dem separaten `-Pautotest`-Build. Der Testlauncher verbarg das SDL-Fenster und meldete dem Spiel permanenten Fokus. Die Screenshots stammen direkt aus Minecraft. OpenGL auf Radeon RX 7800 XT, Ryzen 7 7800X3D, 2,5 GB Java-Heap, Sichtweite 6, Simulationsdistanz 5, VSync aus, FPS-Limit 120. [Launcher](HiddenClient.java) · [Xaero’s Testschritte](xaero/cases/) · [JourneyMap-Testschritte](journeymap/cases/)
- **Kartendaten** – Der lokale HTTP-Dienst lieferte künstliche BlueMap-Kacheln mit 500 Blöcken Seitenlänge in drei Detailstufen, einen Spieler und 80 oder 2.000 einfache Marker. Die Integrationstests ergänzten POIs, ein Gebiet, eine U-Bahn-Linie und zwei Stationen. Der Dienst simulierte BlueMap Web Markers v1.3.0 mit Erkennung, Anmeldung, Veröffentlichung und erneutem Abruf. Ein echtes Server-Plugin und dessen Rechteverwaltung bleiben ungeprüft. [Testdienst](map.py)
- **Grenzen** – Die Laufzeitmessungen gelten für Minecraft 26.3 und die lokale Testkarte. Die Tests decken weder externe Netzwerklatenz noch 3D-Kacheln, SSE, Voxy, Bobby oder Distant Horizons ab. Der Testdienst lieferte außerhalb der Karte erwartungsgemäß 404. Bei der Biomschätzung in Xaero’s endeten drei HTTP-Anfragen ohne Antwortheader. Die beiden Downloads und das Undo liefen vollständig durch. Nach einem frühen Client-Abbruch und einer Unterbrechung des Testservers habe ich die betroffenen Läufe neu gestartet.
