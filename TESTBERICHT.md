# Testbericht

Drei Testebenen, alle grün (Stand 0.23.0):

- **303 JUnit-Tests** der Mod (`./gradlew test`, einer davon übersprungen), darunter nachgestelltes gutes und schlechtes Internet für Anrufe.
- **63 Tests des Messenger-Servers** (`./gradlew -p relay test`).
- **626 Prüfungen im echten Minecraft-Client** (`./gradlew runClientGameTest`, mit Relay und Browser) in einer Testwelt, mit Screenshots. Ergebnis in
  `kompiliert/ingame-testergebnis.txt`.

Dazu kommen **59 Prüfungen mit einem Test-Addon** (`HANDY_NUR_ADDONS=1`, eigener Durchlauf).

## Koordinaten der Spieler (0.23.0)

In die Testwelt kommen weitere echte Server-Spieler. Was der Client über sie erfährt, entscheidet damit derselbe Minecraft-Code wie auf
jedem anderen Server.

| Prüfung | Wo | Ergebnis |
|---|---|---|
| In Sicht: Koordinaten, Entfernung und Himmelsrichtung stimmen | In-Game `serverinfo_orte_01` | ✅ |
| Nicht zu sehen, aber in Sichtweite geladen: auf den Block genau | In-Game | ✅ |
| 300 Blöcke weg: höchstens einen halben Chunk daneben; 900 Blöcke: nur Richtung; Nether: unbekannt | In-Game | ✅ |
| Spieler kommt näher, geht wieder weg, verlässt den Server: Anzeige zieht nach | In-Game | ✅ |
| Pfeil dreht sich mit dem Blick (nach Westen geschaut zeigt er zum Spieler im Westen nach oben) | In-Game `serverinfo_orte_02` | ✅ |
| Freund teilt den Standort im Messenger: steht genau in der Liste | In-Game | ✅ |
| Siebenstellige Koordinaten, alle fünf Modelle, kleinste und größte Anzeige, volle Liste mit Suchfeld: nichts überlappt | In-Game `serverinfo_orte_03`–`04`, `_modell_*`, `_groesse_*` | ✅ |
| Fremde Server mit eigenen Anti-Cheat- oder Versteck-Plugins | – | nicht geprüft; schickt ein Server nichts, steht „Position unbekannt“ da |

## Tippen und Antippen (0.22.1)

Beide gemeldeten Fehler waren unter Linux nicht aufgefallen oder nie geprüft. Der Browser-Prüfstand kann jetzt auch Tasten, Finger und
eingebettete fremde Seiten und läuft damit auf einem echten Windows-Rechner.

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Rücktaste, Entf, Pfeile, Pos1, Ende, Enter, Strg+A/C/V/Z, Strg+Rücktaste | Prüfstand Linux und Windows, In-Game | ✅ |
| Umlaute, €, @ über AltGr, Emojis schreiben und mit einem Druck löschen, auch in Mitteilungen | Prüfstand Linux und Windows, In-Game | ✅ |
| Kästchen in einer eingebetteten fremden Seite anklicken, Puzzle schieben, Textfeld darin | Prüfstand Linux und Windows, In-Game `discord_03b` | ✅ |
| Antippen, Rollen mit Schwung, Halten, Abbrechen; dasselbe bei ausgelastetem Prozessor | Prüfstand Linux und Windows, `-Plast=4` | ✅ |
| PC-Ansicht nimmt nach dem Ziehen an einem Link noch Klicks an | Prüfstand Linux und Windows | ✅ |
| Browser: Schieberegler ziehen, daneben rollt die Seite, Kästchen anklicken | In-Game `browser_05b` | ✅ |
| Echte Discord-Oberfläche mit erfundenen Daten: schreiben, löschen, senden, bearbeiten, antworten, eigene Nachricht löschen, Emoji-Auswahl mit Suche, Regler, Zurück in den Einstellungen, PC-Ansicht | einmalig, in Chromium | ✅ |
| Discords Fenster „Bestätige bitte, dass du kein Roboter bist“ | einmalig, in Chromium | sitzt richtig und wird erkannt; nicht angeklickt, das ist Sache eines Menschen |

| Fehler | Ursache |
|---|---|
| Unter Windows ließ sich nichts löschen, in keiner Web-App | JCEF liest die Taste dort aus dem Scancode, MCEF füllt ihn nicht. Die Seite sah „Taste 0“ |
| „Ich bin kein Roboter“ reagierte nicht | Einzeln über die Leitung geschickte Berührungen macht Chromium in eingebetteten Seiten anderer Anbieter nicht zum Klick |
| PC-Ansicht nahm nach dem Ziehen an einem Link oder Bild keinen Klick mehr an | MCEF sagt Chromium zu, das Ziehen zu übernehmen, und meldet nie das Ende |
| Nach langem Druck in einem Textfeld ging der nächste Tipp verloren | Chromium wartete auf sein eigenes, unsichtbares Rechtsklick-Menü |
| Emojis kamen als Fragezeichen an | JCEF gibt Text in Javas eigener Abart von UTF-8 weiter |
| Große Fenster in Discord lagen vier Pixel daneben, Suchfeld der Emoji-Auswahl war zusammengequetscht | Eigene Anpassung der Menüs; zu wenig Platz neben „Emoji hinzufügen“ |
| Mikrofonempfindlichkeit ließ sich nicht ziehen | Dieser Regler kennt nur eine Maus |
| „Zurück“ schloss Discords Einstellungen ganz | Escape kennt keine Ebenen, jetzt gilt Discords eigener Zurück-Knopf |

## Discord (0.22.0)

Drei Wege, weil es zum Testen kein Konto gibt: eine selbst gebaute Chat-Seite mit echter WebRTC-Übertragung (läuft in jedem Durchlauf
mit), die echte Anmeldeseite im Spiel (`HANDY_DISCORD_ECHT=1`) und die echte Oberfläche nach dem Anmelden mit erfundenen Daten statt
Discords Server (einmalig, im Spiel und in Chrome).

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Liegt im AppStore, lädt herunter, erscheint auf dem Startbildschirm | In-Game `discord_00`–`01` | ✅ |
| Schmale Ansicht mit 390 Pixeln, Schrift scharf, hochkant und quer | In-Game `discord_02`, `10` | ✅ |
| Enter schickt ab, Umschalt+Enter neue Zeile, Vorschläge für Namen bleiben bedienbar | In-Game, echte Oberfläche | ✅ |
| Gedrückt halten öffnet das Menü, auch im Vollbild; Menüs liegen immer ganz im Bild | In-Game `discord_04`, echte Oberfläche | ✅ |
| Rechtsklick: Menü zu, Kanalliste, Startbildschirm; auch mit dem Cursor im Textfeld | In-Game `discord_05`, echte Oberfläche | ✅ |
| Handy fragt vor Mikrofon, Kamera und Bildschirm; „Nein“ gilt und wird beim Mikrofon gemerkt | In-Game `discord_06`, `18` | ✅ |
| Stream über WebRTC: hochkant, Vollbild quer, Drehknopf, „Hochkant“ und „Quer“ fest gewählt | In-Game `discord_07`–`10` | ✅ |
| Menü auf allen fünf Modellen und quer, ohne Überlappung | In-Game `discord_11`–`12` | ✅ |
| Handy weg: Verbindung bleibt, Stream klein weiter, Mikrofon stumm und wieder an, Mitteilung kommt und öffnet die Nachricht | In-Game `discord_13`–`17` | ✅ |
| Übertragen: nur das Minecraft-Fenster kommt an | In-Game | ✅ (Linux) |
| Bild aus der Galerie senden, Download in den Downloads-Ordner | In-Game `discord_19`–`20` | ✅ |
| Andere Webseiten, auch eingebettete, bekommen weder Mikrofon noch Bildschirm | In-Game | ✅ |
| Echtes Discord: Anmeldeseite, Eintippen, QR-Code in der PC-Ansicht | In-Game `discord_echt_*` | ✅ |
| Anmelden und Nutzen mit echtem Konto, echter Sprachkanal, Stream eines anderen | – | nicht geprüft, dafür braucht es ein Konto |
| Datei vom PC über das Fenster des Betriebssystems | – | nicht geprüft |
| Windows | siehe 0.22.1 | Tasten und Klicks ✅, der Rest nicht ausführbar |

Dabei gefunden und behoben (alles nur in der Entwicklung):

| Fehler | Ursache |
|---|---|
| Keine Sprachkanäle und Streams | Discord schaltet sie in Handy-Browsern ab und hielt die PC-Ansicht für ein altes Safari |
| Enter machte nur eine neue Zeile | So ist es in Discords Handy-Ansicht gedacht |
| Keine Mitteilungen | Discord lässt sie im Browser aus, bis man sie einschaltet |
| Rechtsklick tat nach dem Schreiben nichts | Das Handy ignoriert ihn, solange der Cursor in einem Feld steht |
| Hinweisblasen von Discord hielten „Zurück“ auf | Sie lassen sich nicht mit Escape schließen |
| Nachrichtenmenü ragte rechts hinaus | Discord rechnet nicht mit so schmalen Fenstern |
| Mikrofon-Anzeige lag auf dem kleinen Fenster, Pille stieß an die Kamera-Insel | Feste Plätze ohne Rücksicht aufeinander |

## TikTok: Bild, Ton und Start (0.21.1)

Neu ist der Browser-Prüfstand (`./gradlew browserPruefstand`): das echte Chromium der Mod ohne Minecraft, gegenüber eine nachgebaute
TikTok-Seite. Die Testvideos wechseln jede Sekunde die Farbe. So lässt sich am gezeichneten Bild ablesen, welche Sekunde gerade zu sehen
ist, und mit dem Ton vergleichen. Er läuft auch auf einem echten Windows-Rechner (`.github/workflows/windows.yml`), dort einmal normal und
einmal mit `-Plast=4`: Dann rechnen nebenher so viele Fäden, wie der PC Kerne hat.

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Bild kommt mit dem Ton und läuft mit: beim Öffnen, Wischen, Zurückwischen, nach dem Wegstecken | Prüfstand Linux und Windows, In-Game `tiktok_neu_01`–`04` | ✅ |
| Dasselbe, wenn alle Kerne ausgelastet sind | Prüfstand Windows, `-Plast=4` | ✅ |
| Video ohne Bild: Die App setzt neu an und lässt es neu umwandeln | Prüfstand Linux und Windows | ✅ |
| Umgewandelte Videos anderer Fassungen werden verworfen; neuer Anlauf, während Chromium die alte Datei noch liest | JUnit `VideoUmwandlerTest`, auch unter Windows | ✅ |
| TikToks neue und alte Seite: Video füllt den Schirm, Knöpfe im Bild, Kommentare als Blatt, Entdecken, Suche | In-Game `tiktok_01`–`05`, `tiktok_neu_*` | ✅ |
| Chromium startet beim Spielen von selbst, auch direkt nach dem Update, aber nie, wenn man es nicht benutzt | In-Game | ✅ |
| TikTok lädt, sobald das Handy in der Hand ist: stumm und angehalten. Beim Antippen läuft es | In-Game `tiktok_neu_07` | ✅ |
| Echtes TikTok ohne Konto: Videos und Fotobeiträge mit Bild und Ton, Seite passt aufs Handy, Anmeldefenster | In-Game `HANDY_TIKTOK_ECHT=1`, von Hand im Prüfstand | ✅ |
| Echtes TikTok mit Konto (wischen, Herz, Kommentare) | – | nicht geprüft, dafür braucht es ein Konto |
| Vollbild 1920×1080 mit 60 Bildern pro Sekunde, gezeichnet vom Prozessor (2 Kerne, 2,8 GHz) | von Hand im Prüfstand | ✅ 60 Bilder/s |
| PC mit echter Grafikkarte | – | nicht ausführbar |

Gefunden und behoben:

| Fehler | Ursache |
|---|---|
| Lastete Minecraft den PC aus, lud TikTok unter Windows ewig: 37 bis 43 Sekunden bis zum ersten Bild, jetzt 0,4 bis 1,2 | Die Fäden für Videos hatten weniger Vorrang als das Spiel. Windows gibt ihnen dann nichts ab, solange andere rechnen wollen. Linux beachtet die Angabe nicht, darum fiel es im Test nie auf |
| Auf einem ausgelasteten PC kam die Umwandlung kaum voran | Mehrere Fäden des VP8-Kodierers warten aufeinander. Einer allein schafft ein Vielfaches |
| Nur der Ton lief, auch noch mit 0.21.0 | Die fehlerhaften Videos aus 0.20 lagen im Zwischenspeicher und wurden weiter abgespielt |
| Bei jedem Antippen und Laden stockte das Bild, im Log stand `StackOverflowError` | JCEF setzt den Fokus, Chromium meldet das, JCEF setzt ihn wieder, und das hunderte Male |
| Knöpfe abgeschnitten, Seitenleiste sichtbar | TikTok liefert seit Dezember 2026 eine umgebaute Seite aus |
| Jedes Video wurde doppelt geladen | TikTok versuchte es erst in Häppchen, scheiterte am fehlenden H.264 und nahm dann die ganze Datei |
| „Lädt einige hundert MB“ bei jedem Spielstart | Der Text erschien auch, wenn Chromium nur startete |

Vorsorglich geändert, hier nicht nachzustellen: Seiten zeichnet jetzt der Prozessor. Vorher musste Chromium auf die Grafikkarte warten,
die Minecraft auslastet.

## YouTube und Twitch (0.21.0)

Bedient wird im Test an nachgebauten Seiten mit echten Videos (`src/gametest/resources/webapp-nachbau`), Eingaben gehen durch das echte
Spiel und das echte Chromium. Twitch wurde zusätzlich ohne Konto im Spiel angesehen (`HANDY_WEBAPPS_ECHT=twitch/<kanal>`), YouTube im
Prüfstand, bis Google den Rechner des Tests für einen Roboter hielt.

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Beide Apps liegen nach dem Update von selbst auf dem Handy | In-Game `videos_00` | ✅ |
| Handy-Ansicht: 360 Pixel breit, Touchscreen, dunkel; Schrift Bildpunkt für Bildpunkt scharf | In-Game `videos_01` | ✅ |
| Tippen, Rollen mit Finger und Mausrad, Text, Einfügen mit Strg+V, Auswahlliste, Leertaste | In-Game `videos_01`–`03` | ✅ |
| Vollbild dreht das Handy; Ziehen bis in die Ecken, ohne etwas anzutippen; Mausrad ändert die Größe, immer ganz im Bild | In-Game `videos_04`–`09` | ✅ |
| Alle fünf Handy-Modelle liegen richtig und sind scharf | In-Game `videos_05_modell_*` | ✅ |
| Auf der Zeitleiste spult Ziehen, das Handy bleibt liegen | In-Game | ✅ |
| Videos im Hochformat bleiben hochkant | In-Game `videos_11` | ✅ |
| Kleines Fenster: läuft weiter, verschieben, Größe, Pause, zurück ins Handy, schließen; auch im Inventar | In-Game `videos_12`–`17` | ✅ |
| Minecraft wird leiser und danach wieder lauter; Lautstärkeregler der App | In-Game, JUnit `WebAppTest` | ✅ |
| Livestream aus H.264/AAC spielt nach gut 2 s und läuft ohne Aussetzer, auch im Browser | In-Game `videos_21`–`24`, `browser_10` | ✅ |
| Zerlegen des Streams, neue Auflösung, Spulen, Abbrüche; mit ffmpeg 6.1 und mit dem Paket, das die Mod lädt (7.1.1) | JUnit `MedienStromTest`, `Mp4StueckeTest`, `WebmZeitTest` | ✅ |
| Gängige Player für Webseiten (hls.js, Shaka, dash.js, video.js, mpegts.js): Start, Spulen, andere Qualität, Ende | Prüfstand, lokale Streams | ✅ |
| Browser: tagesschau24 live, ARD Mediathek mit Spulen | Prüfstand | ✅ |
| Echtes Twitch: Livestream mit Ton und Chat, Vollbild quer, kleines Fenster, Aufzeichnung mit Spulen, Anmeldeseite | In-Game `videos_echt_*`, Prüfstand | ✅ |
| Echtes YouTube: Startseite, Suche, Video, Vollbild, Google-Anmeldeseite bis zur Eingabe der Adresse | Prüfstand | ✅ |
| Echtes YouTube: Livestream | – | nicht geprüft (Sperre für den Testrechner) |
| Anmelden und Nutzen mit echtem Konto | – | nicht geprüft, dafür braucht es ein Konto |
| Windows | – | nicht ausführbar |

Dabei gefunden und behoben:

| Fehler | Ursache |
|---|---|
| Bei TikTok und im Browser fehlte der Anfang mancher Videos (bis zu zwei Sekunden) | Der Schalter `-fflags +nobuffer` lässt ffmpeg alles bis zum zweiten Schlüsselbild verwerfen |
| Livestreams vieler Seiten hingen nach ein paar Sekunden und luden dieselben Stücke endlos neu (nur in der Entwicklung) | Ihre Player sehen nach jedem Stück im Puffer nach. Dort fehlte, was noch umgewandelt wurde |
| Streams mit Bild und Ton in einem Stück spielten nicht (nur in der Entwicklung) | ffmpeg schreibt Opus-Ton ein paar Millisekunden später hin, und Chromium verlangt aufsteigende Zeiten |
| Beim Bedienen standen kleine schwarze Ecken über das runde Gehäuse hinaus, bei weißen und goldenen Handys fehlten Stücke vom Rahmen | Flächen sind immer eckig; das gerade Handy wird jetzt wie das schräge rund ausgeschnitten |
| Klickte man im Inventar mit einem Gegenstand an der Maus auf das Handy, fiel er auf den Boden | Das Loslassen der Maustaste ging noch an das Inventar |
| Trackpads rollten Webseiten viel zu schnell, schnelle Mausräder zu langsam | MCEF kennt nur ganze Rasten |
| Unter Linux ruckelte Minecraft stark, während Videos umgewandelt wurden | ffmpeg erbte den Vorrang von Chromium und ging dem Spiel vor |
| Doppeltipp bei TikTok kam nicht an, wenn das Spiel ruckelte | Zwei Tipps mussten in 0,3 Sekunden ankommen, auch bei drei Bildern pro Sekunde |

## Darstellungsfehler (0.20.1)

Alle Bilder des In-Game-Tests wurden einzeln durchgesehen, dazu ein Durchlauf mit geradem Handy ohne Hand (`HANDY_FLACH=1`,
nur zum Ansehen: die Hand-Prüfungen schlagen dann absichtlich fehl). Gefunden und behoben:

| Fehler | Ursache | Prüfung |
|---|---|---|
| Arm und Handy verdeckten Chat-Nachrichten | Das Handy war die letzte HUD-Ebene | In-Game `schmal_*`: Chat liegt über dem Arm |
| Heller Strich quer durch halbdurchsichtige Pillen („Neu“ bei Block Blast) | Bei krummen Pixelgrößen überlappten sich die Zeilen runder Flächen | JUnit `RundeEckenTest`, In-Game `bb_01` |
| Kleine Schrift verlor Pixelspalten („Wikiped a“, „linecraft“, „Visua.s“) | Schrift kleiner als ein Pixel pro Schrift-Pixel | JUnit `KleineSchriftTest`, In-Game Suche, Browser, Anruf |
| „Echte Uhrzeit“ lief über das Uhr-Widget, „Spotify“ neben das Cover | Text ohne Kürzung | In-Game Startbildschirm |
| „Sonnenuntergang“ lief in den Wert, ebenso lange Namen in Statistik, Haustier und Reglern | Beschriftung nicht auf den Platz neben dem Wert gekürzt | In-Game `wz_10` |
| Minus zum Entfernen der Widgets lag über „+ Seite“ und fing dessen Tipps ab | Feste Position an der Ecke | In-Game `bearbeiten_01` |
| App-Details zeigten „Installie…“ | Drei Spalten auch, wenn der Text nicht passt | In-Game `05_app_details` |
| Weiße Bildlaufleiste rechts auf langen Webseiten | Desktop-Bildlaufleisten von Chromium | In-Game `browser_02` |
| Ziel-Pfeil lag bei zwei Bossleisten auf der zweiten | Platz nur für eine Leiste | JUnit `ZielAnzeigeTest` |
| Anmeldehinweis und Leiste in TikTok, Knöpfe im Anruf: Beschriftungen zu breit | Feste Zeilen und Breiten | In-Game `tiktok_04`, `anruf17_01` |

## TikTok und schnelle Videos (0.20.0)

Zum Bedienen dient eine nachgebaute TikTok-Seite mit echten H.264-Videos (`src/gametest/resources/tiktok-nachbau`), weil TikTok
Gäste nach wenigen Sekunden sperrt. Das echte TikTok wurde ohne Konto angesehen (`HANDY_TIKTOK_ECHT=1`).

| Prüfung | Wo | Ergebnis |
|---|---|---|
| App liegt nach dem Update von selbst auf dem Handy, das Video füllt den Schirm | In-Game `tiktok_01` | ✅ |
| Wischen vor und zurück, Tippen, Doppeltipp, Pfeiltasten, Leertaste | In-Game `tiktok_02`–`03` | ✅ |
| Pause beim Verlassen der App, weiter beim Zurückkommen | In-Game | ✅ |
| Anmeldeseite: E-Mail eintippen, Puzzle ziehen, Knöpfe ohne Funktion sind ausgeblendet | In-Game `tiktok_04`–`05` | ✅ |
| Echtes TikTok: Video spielt mit Ton im Handyformat, Anmeldefenster erscheint | In-Game `tiktok_echt_*` | ✅ |
| Spulen vor und zurück, auch während der Umwandlung; Schleife; Weiterlaufen nach langer Pause | von Hand im Prüfstand | ✅ |
| Download: weiter nach vielen Abbrüchen und bei überlastetem Server, Cookies nie an fremde Server | JUnit `QuelleTest` | ✅ |
| Kopf der MP4-Datei, Videolisten, feste Größe mit leerem Block am Ende | JUnit `Mp4KopfTest`, `VideoListeTest`, `VideoUmwandlerTest` | ✅ |
| Kleines ffmpeg-Paket laden, prüfen, entpacken und starten | von Hand, Linux | ✅ |
| Dasselbe Paket unter Windows starten | – | nicht ausführbar; startet es nicht, lädt die Mod das bisherige große Paket |
| Mit echtem Konto: Feed, Liken, Kommentieren, Hochladen | – | nicht geprüft, dafür braucht es ein Konto |

Gemessen auf einem langsamen Rechner mit 2 Kernen (Nachbau): erstes Video nach 1,7 bis 4,9 s, jedes weitere beim Wischen nach 1 bis 13 ms.

Der alte Fehler im Browser hatte drei Ursachen: Die Mod gab Videos pauschal für alle Seiten frei, was TikToks Player ablehnt. Ein Video
wurde erst ganz geladen, dann umgewandelt und erst danach gezeigt. Und Teilabrufe, die Chromium zum Spulen und Weiterladen braucht,
brachen immer ab.

## Apps aus anderen Mods (0.19.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Suche, Filter, Auswahl, Reglergrenzen, Zahlen und Farben als Text, Favoriten, Sperre, verzögertes Speichern | JUnit `AddonTest` | ✅ |
| Test-Addon: App liegt von selbst auf dem Startbildschirm und im AppStore unter „Addons“ | In-Game `addon_01`, `addon_21`–`22` | ✅ |
| Alle Arten von Einstellungen mit echten Klicks: Schalter, Regler, Zahl eintippen, Auswahl, Farbe, Taste, Text, Liste, Unterseite, Knopf mit Nachfrage | In-Game `addon_02`–`17` | ✅ |
| Tasten belegen: Kombination, Umschalt allein, Maus-Seitentaste, Entf, Esc; die Bedien-Taste (Alt) zählt nicht mit | In-Game | ✅ |
| Gesperrte App zeigt nichts, auch nicht in der Handy-Suche | In-Game `addon_18`–`19` | ✅ |
| Fehler im Addon beim Zeichnen und beim Tippen: Meldung statt Absturz | In-Game `addon_01b`, `addon_16b` | ✅ |
| Ohne Addon gibt es weder die App noch die Kategorie | In-Game | ✅ |
| Beispiel aus `docs/ADDONS.md` lässt sich übersetzen | von Hand | ✅ |
| Gruppenanruf: Alle legen gleichzeitig auf, oder jemand tritt bei, während der Letzte auflegt | Relay-Test `RelayServerTest` | ✅ |

Der letzte Punkt war ein alter Fehler im Server, der im Spieltest auffiel: „Anruf läuft“ konnte im Gruppenchat stehen bleiben, und
wer genau in dem Moment beitrat, konnte bis zum nächsten Verbinden nicht mehr anrufen.

## Bildschirm teilen und Datenbremse (0.18.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Querformat im laufenden Gespräch und zurück; Protokoll ohne Namen und Adressen | JUnit `GespraechTest` | ✅ |
| Datenbremse: Stufe 1 bleibt unter 330 kbit/s, Stufe 2 schickt kein Bild über den Server, direkt geht es weiter | JUnit `GespraechTest` | ✅ |
| Handy beim Zuschauer zu: nur kleines Bild, beim Öffnen gleich wieder groß | JUnit `GespraechTest` | ✅ |
| Zähler: übersteht einen Neustart, beginnt im neuen Monat bei 0, überschreibt bei nicht erreichbarer Ablage nichts | Relay-Test `RelayProtokoll9Test` | ✅ |
| Kamera im Sprachanruf dazuschalten; alte Mods bekommen davon nichts mit | Relay-Test `RelayProtokoll9Test` | ✅ |
| Teilen mit Rückfrage, im Handy und groß im Spiel, mit Inventar, mit geschlossenem Handy, Stopp auf dem Sperrbildschirm | In-Game `schirm18_01`–`05b` | ✅ |
| Aus dem Sprachanruf heraus und im Gruppenanruf | In-Game `schirm18_08`–`13` | ✅ |
| Freund teilt, während das Handy zu ist: Mitteilung, dann groß neben dem schräg gehaltenen Handy und klein in der Ecke | In-Game `werbung_*` (nur mit `HANDY_NUR_WERBUNG`) | ✅ |
| Iris 1.10.8 mit Sodium 0.8.14: Selfie, Zoom, Rückkamera, Arm, F5-Ansicht, Videoanruf und Bildschirm teilen mit „Miniature“ und „MakeUp Ultra Fast“; Selfie und Zoom mit „Complementary Reimagined“ (für einen Anruf rechnet die Testumgebung dort zu langsam) | In-Game `shader_*` (nur mit `HANDY_MIT_IRIS`) | ✅ |

Mit Shadern, die Kanten über mehrere Bilder glätten, wird das Spielbild bei laufender Selfie-Kamera stellenweise minimal
unruhiger. Geisterbilder gibt es nicht.

Nicht getestet: zwei echte PCs hinter echten Routern, 60 Bilder pro Sekunde auf einer echten Grafikkarte und der Zähler im echten
Supabase-Projekt.

## Bessere Anrufe (0.17.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Codec: beide Seiten errechnen exakt dasselbe Bild; Standbild kostet fast nichts; Datenrate wird eingehalten; kaputte Daten stürzen nicht ab | JUnit `CodecTest` | ✅ |
| Verbindung: direkt, 3 % Paketverlust mit Schwankung, Leitung mit 700 kbit/s, nur Server, Ausfall und Rückkehr des direkten Wegs, drei Leute gemischt | JUnit `GespraechTest` (nachgestelltes Netz) | ✅ |
| Verschlüsselung, STUN-Antwort, Datenrate, Bildgrößen, Nachfordern, Tonpuffer | JUnit `LeitungTest` | ✅ |
| Server reicht Bild und Ton gezielt weiter, nichts ohne Anruf, alte Mods bleiben beim alten Weg | JUnit `RelayProtokoll8Test` | ✅ |
| Anruf im echten Spiel: direkt, Ausfall auf den Server, Rückkamera, Handy zu, Ton in beide Richtungen | In-Game `anruf17_*` | ✅ |

Nicht getestet: zwei echte PCs hinter echten Routern und 60 Bilder pro Sekunde auf einer echten Grafikkarte (die Testumgebung
rechnet Minecraft in Software mit rund 10 Bildern pro Sekunde).

## Dein Arm hält das Handy (0.16.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Arm zeigt genau zur Kamera, wird nur bei Bedarf gedehnt; Kopf schaut in die Linse | JUnit `SelfiePoseTest` | ✅ |
| Selfie mit linker und rechter Hand, Blick hoch und runter, Rüstung, Item in der Hand, Schleichen | In-Game `arm_01`–`08`, `arm_foto_*` | ✅ |
| Ziehen im Sucher mit der Maus bewegt das Handy | In-Game `arm_05` | ✅ |
| Messenger-Kamera mit Krone und Videoanruf mit eigenem Bild | In-Game `arm_09`, `snap_19b`, `snap_19c` | ✅ |
| F5-Ansicht: Figur hält das Handy, Bildschirm nicht gespiegelt; Handy zu = Arm normal | In-Game `arm_10`–`13` | ✅ |

Nicht getestet: mit zwei echten Minecraft-Konten. Shader: siehe 0.18.0.

## Messenger, Suche und neue Spiele (0.15.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Protokoll 7: sichere Zustellung, Quittungen für Offline-Absender, Reaktion, Löschen, Spiel, verpasster Anruf, „ersetzt“, alte Mods weiter bedient | Relay-Test `RelayProtokoll7Test` | ✅ |
| Messenger-Daten in Supabase sichern und laden; bei Ladefehler nichts überschreiben | Relay-Test `SupabaseLagerTest` | ✅ |
| Antwort mit Zitat, Reaktionen in beide Richtungen, Löschen in beide Richtungen, Standort – mit zweitem Handy am echten Relay | In-Game `neu15_20`–`23` | ✅ |
| 4 gewinnt bis zum Sieg, kein doppelter Zug; Tic-Tac-Toe mit Mitteilung „du bist dran“ | In-Game `neu15_24`–`26`, JUnit `BrettSpielTest` | ✅ |
| Verpasster Anruf im Chat, in der Anrufliste und als ungelesen | In-Game `neu15_27`–`29` | ✅ |
| Verbindung des Freundes hart gekappt: Nachricht kommt beim nächsten Verbinden an | In-Game | ✅ |
| Lupe mit der Maus, Suche mit der Tastatur (App, Notiz, Wegpunkt, Rechnung), Enter | In-Game `neu15_01`–`04`, JUnit `SuchLogikTest` | ✅ |
| AppStore mit Kategorien und Suchfeld, „Was ist neu“ nur nach einem Update | In-Game `neu15_05`–`08`, JUnit `NeuigkeitenTest` | ✅ |
| Snake und 2048 mit echten Tasten; Leertaste bei Flatterhuhn | In-Game `neu15_09`–`12`, JUnit `SnakeSpielTest`, `Spiel2048Test` | ✅ |
| Ziel-Pfeil oben und über der Hotbar, Ankunft beendet das Ziel | In-Game `neu15_13`–`16` | ✅ |
| Radar zeigt in dieselbe Richtung wie der Kompass (12 Blickrichtungen) | JUnit `MobRadarTest` | ✅ |
| Auto-Update: noch neueres ersetzt das wartende, kaputter Download schadet nicht | JUnit `AutoUpdateTest` | ✅ |

Nicht getestet: zwei echte Minecraft-Konten gleichzeitig und die Sicherung im echten Supabase-Projekt (nur mit nachgebautem Server).

Gesamt: **319 von 319** Prüfungen im Spieltest (mit geladenem MCEF), **166 JUnit-Tests** + 47 Relay-Tests grün.

## Abdeckung deiner Testliste

| Gefordert | Wo getestet | Ergebnis |
|---|---|---|
| Registrierung des AppStores | In-Game: „AppStore registriert“, „ab Werk installiert“. JUnit: `registrierungUndVorinstallation` | ✅ |
| Öffnen des AppStores | In-Game: Screenshot `02_appstore`, Kachel auf `01_startbildschirm` („Mixin aktiv“) | ✅ |
| Installation von Family Link | In-Game: „Download läuft“ → „installiert“ → „aktiv“. JUnit: `herunterladenMitFortschrittInstallierenDeinstallieren` | ✅ |
| Generierung eines Einladungscodes | In-Game: `/fam` erzeugt Code im Format `XXXX-XXXX`, 5 min gültig. JUnit: `einladungscodeHatFormatUndIstBegrenzt` | ✅ |
| Eingabe eines Einladungscodes | JUnit: `beitrittVerbindet…`, `codeWirdKleinUndOhneBindestrichAkzeptiert`, `falscherCodeFuehrtZuTimeout`, `codeIstNurEinmalVerwendbar`, `abgelaufenerCodeFunktioniertNicht`, `ungueltigeEingabenWerdenAbgelehnt`. In-Game: Screenshot `08_code_eingeben` | ✅ |
| Verbindung zwischen zwei Spielern | JUnit (simulierter Server, Paper- und Vanilla-Format): `beitrittVerbindetBeideOhneZweiteBestaetigung`, `vanillaFormatFunktioniertAuch` | ✅ (simuliert) |
| Anzeige verbundener Personen | In-Game: `09_familylink_personen` | ✅ |
| Öffnen eines Spielerprofils | In-Game: `10_person` | ✅ |
| Änderung der Berechtigungen | In-Game: „Berechtigung ändern“, `11`/`12`. JUnit: `berechtigungWirdSynchronisiertUndBestaetigt` | ✅ |
| Synchronisierung | JUnit: Bestätigung (`s`), mehrere Verwalter, Zusammenfassen, Rate-Limit | ✅ |
| Speicherung | In-Game: `apps.json`, `familylink.json` auf der Platte. JUnit: kaputte Datei wird gesichert | ✅ |
| Wiederherstellung nach Neustart | JUnit: `speicherungUndWiederherstellungNachNeustart` (beide Clients neu geladen, Sync läuft weiter). In-Game: deinstallieren/neu installieren behält Daten | ✅ |
| Verhalten bei Verbindungsabbrüchen | JUnit: `aenderungAnOfflineMitgliedWirdSpaeterZugestellt`, `verbindungsabbruchMittenImAbgleich`, Timeout beim Beitritt | ✅ |

## Block Blast

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Formen eindeutig, alle Drehungen | JUnit `formenSindEindeutigUndVollstaendig` | ✅ |
| Setzen, Rand und belegte Felder, Punkte | JUnit `setzenPruefenUndPunkte` | ✅ |
| Zeile und Spalte gleichzeitig leeren, Combo | JUnit + In-Game (`bb_03_linien_leeren`) | ✅ |
| Feld-leer-Bonus, Combo verfällt nach 3 Zügen | JUnit | ✅ |
| Neue Runde, Spielende, Rekord bleibt | JUnit + In-Game (`bb_04_spielende`) | ✅ |
| 25 komplette Zufallsspiele ohne Hänger | JUnit `zufallsSpielLaeuftBisZumEndeOhneFehler` | ✅ |
| Speichern/Laden, kaputte Daten | JUnit + In-Game (`blockblast.json`) | ✅ |
| Laden im AppStore, Kachel auf dem Startbildschirm | In-Game (`06c`) | ✅ |
| Tippen auf Teil und Feld | über dieselbe Methode wie der Klick, nicht per echtem Mausklick | ⚠️ siehe unten |

## Flatterhuhn, Memory, Minesweeper

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Flatterhuhn: wartet auf ersten Tipp, fällt ohne Tippen, Säulen-Kollision | JUnit | ✅ |
| Flatterhuhn: Autopilot schafft ≥ 10 Säulen, Rekord bleibt nach Neustart | JUnit | ✅ |
| Flatterhuhn im Spiel: Säulen gezählt, Absturz, Rekord in `spiele.json` | In-Game (`fh_01`–`fh_03`) | ✅ |
| Memory: jedes Motiv genau zweimal, falsche Paare zugedeckt, dritter Tipp, ganzes Spiel lösen | JUnit | ✅ |
| Memory im Spiel: Gegenstände sichtbar, gelöst, Bestwert gespeichert | In-Game (`me_01`, `me_02`) | ✅ |
| Minesweeper: erster Tipp sicher (50 Seeds), Zahlen, Fahnen, Akkord, Gewinn, Verlust, 30 Zufallsspiele | JUnit | ✅ |
| Minesweeper im Spiel: Fahne, Mine = verloren | In-Game (`ms_01`, `ms_02`) | ✅ |

## Zusätzlich geprüft

| Prüfung | Ergebnis |
|---|---|
| Abbauen wird im echten Spiel blockiert (`startDestroyBlock`) | ✅ |
| Bauen wird blockiert, kein Block gesetzt | ✅ |
| Nach Pause: Bauen klappt, Block steht | ✅ |
| Family-Link-Nachricht verschwindet aus dem Chat, normale Nachricht bleibt | ✅ |
| Gefälschte Nachricht (falsche Signatur) ändert nichts | ✅ (In-Game und JUnit) |
| Wiederholte, umgeleitete und vom Server falsch zugeordnete Nachrichten werden verworfen | ✅ JUnit |
| Mitglied sieht und pausiert eigene Einschränkungen, Verwalter sieht die Pause | ✅ JUnit |
| Deinstallieren hebt alle Sperren auf und meldet Pause | ✅ In-Game und JUnit |
| Keine Protokollzeilen im sichtbaren Chat | ✅ JUnit (`sichtbarerChat` leer) |
| Schmales Handy (GUI-Größe 3 bei 720p) | Screenshots `16`–`18`: lesbar, Texte gekürzt |

## Was nicht automatisch getestet werden konnte

- **Zwei echte Minecraft-Clients auf einem echten Server.** Das Test-Framework startet nur einen Client. Der Austausch zwischen zwei Spielern ist deshalb mit einem simulierten Server getestet, der dieselben Chatformate wie Vanilla und Essentials liefert. Bitte einmal mit zwei Accounts auf eurem Server ausprobieren: `/fam` → `/fam beitreten <Name> <Code>` → Schalter umlegen.
- **Tastatureingabe in die Code-Felder.** Die HandyMod liest Tasten über eigene GLFW-Callbacks, die das Test-Framework nicht auslöst. Die Felder wurden im Test direkt befüllt. Die Eingabelogik stammt aus der HandyMod (`Eingabe`).
- **Klicks per Maus auf dem Handy.** Die Klickflächen werden mit `Zeichner.klickbar` registriert, genau wie in den eingebauten Seiten. Ausgelöst wurden sie im Test aber nicht.

## Ausgabe des In-Game-Tests

Siehe `kompiliert/ingame-testergebnis.txt`.


## Werkzeuge (0.3.3)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Richtung/Yaw wie in Minecraft, Himmelsrichtungen, Nether ÷8 (abgerundet) | JUnit `WerkzeugeTest` | ✅ |
| Uhrzeit (0 = 6:00), Tag, Phasen, Schlaf-/Monsterfenster, Mondphasen | JUnit | ✅ |
| Rechner: Punkt vor Strich, Klammern, %, ±, Komma, Weiterrechnen, ÷0 = Fehler, Stacks/Shulker | JUnit + In-Game (27×64+100 = 1.828) | ✅ |
| Zutatenbedarf (Fackel 64 → 16× herstellen) | JUnit + In-Game | ✅ |
| Vier Apps aus dem AppStore installiert | In-Game `wz_00` | ✅ |
| Karte zeichnet echte Umgebung, Wegpunkte + Ziel gespeichert (`wegpunkte.json`) | In-Game `wz_01`–`wz_05` | ✅ |
| Rezeptbuch gelesen (nach `/recipe give`), Suche, Fackel- und Ofenrezept | In-Game `wz_06`–`wz_09` | ✅ |
| Uhrzeit und Gewitter vom Server erkannt | In-Game `wz_10`, `wz_11` | ✅ |
| Handy in der Hand, 3D mit Perspektive, flach beim Bedienen, Nachschwingen (links/rechts, an/aus) | JUnit `HandyLageTest`, In-Game `hand_01`–`hand_03` | ✅ |
| Kamera: Live-Sucher, Foto zeigt die Bildmitte (Goldblock), Zoom, Selfie zeigt den Spieler, Bildschirm bleibt Ich-Perspektive | In-Game `kamera_01`–`kamera_04` | ✅ |
| Handy im Inventar: neben dem Inventar, Rechtsklick bedient das Handy, Inventar bleibt offen; Block-Arm in 3D, haltende Hand ohne Item | In-Game `inventar_01`, `hand_01`–`hand_02` | ✅ |
| Musik (21 Lieder, spielt, Pause, keine Hintergrundmusik), Mitteilungszentrale, Kontrollzentrum, Taschenlampe (Blocklicht 0 → 12, wieder aus), Sperrbildschirm-Knöpfe | In-Game `musik_01`–`lampe_03` | ✅ |
| Startbildschirm mit 26 Apps scrollt nach unten | In-Game `start_01`, `start_02` | ✅ |

## Uhr, Widgets, Umsortieren (0.3.8)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Wecker-Zeit → Ticks, Überschreiten, Zeitsprünge | JUnit `UhrTest` | ✅ |
| Timer meldet genau einmal, Pause, Stoppuhr-Runden | JUnit `UhrTest` | ✅ |
| Uhr-App auf dem Startbildschirm | In-Game | ✅ |
| Timer läuft ab → Mitteilung | In-Game, Screenshot `uhr_01_timer` | ✅ |
| Spielzeit-Wecker klingelt bei 18:00 | In-Game (`/time set`) | ✅ |
| Widgets sichtbar und ausblendbar | In-Game, `widgets_01_start`, `widgets_02_aus` | ✅ |
| Umsortieren: Uhr nach vorne | In-Game, `umsortieren_01` | ✅ |

## Musik-Pause (0.3.9)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Pausiertes Lied bleibt nach Pausenmenü pausiert (echter Tonkanal, OpenAL-Null-Gerät) | In-Game; ohne Fix schlägt die Prüfung fehl | ✅ |

## Banner & Sperrbildschirm (0.4.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Banner erscheint und verschwindet wieder | In-Game, `banner_01_oben` | ✅ |
| Sperrbildschirm zeigt Mitteilungen | In-Game, `sperr_01_mitteilungen` | ✅ |

## Spotify (0.4.1)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Fenstertitel (Windows), playerctl-Zeile, dbus-send-Antwort auslesen | JUnit `SpotifyStandTest` | ✅ |
| Lied, Cover, Weiter, Pause über einen nachgebauten Spotify-MPRIS-Dienst mit echtem playerctl | In-Game (`HANDY_MPRIS=1`), `spotify_01_app`, `spotify_02_sperrbildschirm`, `spotify_03_pause` | ✅ |
| Windows-Fensterabfrage (JNA) | nur kompiliert – hier gibt es kein Windows | ⚠️ ungetestet |

## Messenger und Relay (0.5.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| WebSocket-Handshake, große Nachrichten in mehreren Rahmen, Statusseite | JUnit `RelayServerTest` | ✅ |
| Freundschaft nur mit Annahme, Family Link nur gegenseitig, Nachrichten nur an Freunde | JUnit `RelayServerTest` | ✅ |
| Offline-Warteschlange, „Zugestellt“, „Geöffnet“, „tippt“, Neustart behält Daten | JUnit `RelayServerTest` | ✅ |
| Standort nur an Freunde, Geistmodus, Storys mit Zuschauern | JUnit `RelayServerTest` | ✅ |
| Im Spiel: Verbinden, Anfrage annehmen, Chat in beide Richtungen, Snap empfangen und senden, Story posten/ansehen | In-Game mit echtem Relay-Prozess und Test-Freund, `snap_00` … `snap_12` | ✅ |
| Filter im Sucher (Shader) und im gespeicherten Foto (CPU) gleich | In-Game: Nether-Foto ist rot | ✅ |
| Selfie-Zubehör sitzt auf dem Kopf | Screenshots `snap_06`, `snap_07` | ✅ |
| Echte Mojang-Anmeldung | nicht automatisch prüfbar (Testkonto ist offline) | ⚠️ |

## Family Link über den Relay (0.5.1)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Family-Link-Zeilen ohne Freundschaft zustellbar, Online-Status beobachten | JUnit `RelayServerTest.familyLinkOhneFreundschaftUndPraesenz` | ✅ |
| Im Spiel: Name vom Relay, Zeile kommt beim anderen an, /fam-Code mit Relay | In-Game | ✅ |

## Version 0.6: Werkzeuge, Gruppen, Sprachnachrichten, Anrufe

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Farm-Formeln (Random Tick), Messung | JUnit `FarmRechnungTest`, In-Game (5 in 1 Min ≈ 300/h) | ✅ |
| IMA-ADPCM verlustarm (SNR > 20 dB) | JUnit `AdpcmTest` | ✅ |
| Bauliste hakt Inventar automatisch ab | In-Game `werkzeug_01` | ✅ |
| Todes-App: Speichern, Timer nur bei geladenem Bereich, Ziel | In-Game `werkzeug_04` | ✅ |
| Notizen: Buch-Import, Speichern | In-Game `werkzeug_05` | ✅ |
| Server-Info: TPS aus Zeitpaketen | In-Game `werkzeug_06` | ✅ |
| Relay: Gruppen, Sprachnachrichten, Anrufe mit Audio, besetzt, Klingel-Timeout | JUnit `RelayServerTest` (12 Tests) | ✅ |
| Gruppe anlegen, Nachrichten von zwei Test-Freunden, tippt | In-Game `snap_13` | ✅ |
| Sprachnachricht empfangen, abspielen (Test-Lautsprecher), senden | In-Game `snap_14` | ✅ |
| Anruf: klingelt, annehmen, Ton in beide Richtungen, auflegen | In-Game `snap_15`–`snap_17` (künstliches Mikrofon) | ✅ |
| Echtes Mikrofon/Lautsprecher (javax.sound) | hier kein Audiogerät | ⚠️ ungetestet |

## Spaß-Apps (0.7.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Würfel 1–6, Orakel antwortet | In-Game `spass_02`, `spass_03` | ✅ |
| Haustier: Füttern erhöht Hunger-Wert | In-Game `spass_04` | ✅ |
| Keks-Klicker: Klicks, Kauf, Oma backt | In-Game `spass_05` | ✅ |
| Mob-Radar findet Zombie (rot) und Schwein (grün) | In-Game `spass_06` | ✅ |
| Schrittzähler zählt gelaufene Blöcke | In-Game `spass_07` | ✅ |

## Gerundete Ecken im 3D-Handy (0.7.1)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Bildschirm-Gitter liegt komplett im abgerundeten Gehäuse | JUnit `HandyUmrissTest` | ✅ |
| Alle 5 Modelle (Insel, Notch, Klassisch, Groß, Mini) schräg in der Hand ohne überstehende Ecken | In-Game `modell_*` | ✅ |

## Messenger-Knöpfe mit echter Maus (0.7.2)

Neuer Test: Jede Tippfläche im Messenger (Kamera, Chats, Karte, Chat, Freunde, Einstellungen, Galerie) wird mit der simulierten Maus angeklickt; geprüft wird, ob sich danach etwas ändert.

| Befund | Ursache | Behoben |
|---|---|---|
| Kamera drehen (und andere kleine Knöpfe) trafen nicht, wenn man direkt nach dem Öffnen klickt | Das Handy dreht sich ~0,3 s lang aus der Hand flach; der Klick wurde auf die flache Lage gerechnet, sichtbar war aber das schräge Bild | Klicks werden jetzt über die 3D-Projektion auf das sichtbare Bild umgerechnet (`HandHalter.flachePosition`) ✅ |
| Sprachnachrichten/Anrufe stumm auf Soundkarten ohne 16 kHz mono | Java Sound lieferte keine passende Leitung | Rückfall auf 48/44,1/32/22 kHz mono/stereo mit eigener Umrechnung (`Umrechnen`, JUnit) ✅ |
| Restliche „ohne Wirkung“-Treffer | ausgewählter Tab, gewählter Filter, Textfelder (Fokus), Schalter – wirken, nur nicht im Fingerabdruck | – |

## Browser (0.8.0)

Echtes Chromium (MCEF Modern, eingebettet) im In-Game-Test – Chromium wurde dabei wirklich heruntergeladen und gestartet.

| Prüfung | Ergebnis |
|---|---|
| Chromium lädt und startet | ✅ |
| Lokale Testseite wird angezeigt | ✅ |
| Antippen eines Links mit der Maus öffnet ihn | ✅ |
| Eingabefeld antippen, „hallo“ tippen, Enter → Formular abgeschickt | ✅ |
| Same-Origin-Schutz aktiv (fremde Seite kann andere Seite nicht auslesen) | ✅ |
| Adressleiste antippen, Adresse tippen, Enter | ✅ |
| Adress-/Suchlogik (JUnit `BrowserAdresseTest`) | ✅ |

Gesamt: **167 von 167** Prüfungen im Spieltest (mit geladenem MCEF).

## FaceTime und Messenger-Fehler (0.9.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Sucher im Filter „Normal“ nie getönt (vorher alle 4 s türkis/blau) | JUnit `FilterFarbeTest` | ✅ |
| Leiste unten über dem Home-Balken | In-Game `snap_21` | ✅ |
| Tippen im Messenger löst erst beim Loslassen aus, Wischen startet keine Chats mehr; Wischen nur waagerecht und nur, wenn der Druck im Inhalt begann | Knopf-Test mit Maus | ✅ |
| Relay: Video-Flag, Bilder hin und zurück, nur im Videoanruf, Kamera-Status, Drossel 15/s | JUnit `RelayServerTest.videoanruf` | ✅ |
| Videoanruf klingelt, annehmen, Bild vom Freund sichtbar, eigenes Selfie geht als JPEG raus, Kamera aus/an, Auflegen | In-Game `snap_18`–`snap_20` | ✅ |

Gesamt: **175 von 175** Prüfungen im Spieltest.

## Pop-up-Mitteilungen (0.9.1)

| Prüfung | Ergebnis |
|---|---|
| Handy zu: zwei Mitteilungen erscheinen oben rechts (`popup_01`) | ✅ |
| Handy auf: Pop-ups verschwinden (Banner im Handy übernimmt) | ✅ |
| „Nicht stören“: kein Pop-up | ✅ |

Gesamt: **178 von 178** Prüfungen im Spieltest.

## Videos im Browser (0.9.2)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Chromium ohne H.264/AAC/HEVC (gemessen: `h264=nein`, `vp9=probably`) | In-Game | Ursache bestätigt |
| H.264/AAC-Video (Hochformat) wird umgewandelt und spielt (`currentTime` > 1,5 s, Breite 360) | In-Game `browser_08` | ✅ |
| Seite sieht `canPlayType('video/mp4; avc1')` = `probably` | In-Game | ✅ |
| Byte-Bereiche, Codec-Erkennung, Adressfilter (TikTok-CDN ja, Radio/WebM nein), ffmpeg-Paket je System | JUnit `VideoUmwandlerTest` | ✅ |
| Download von ffmpeg | – | hier nicht ausführbar (wird im Spiel beim ersten Video gemacht) |

## Zähler (0.9.3)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Zellen anlegen (Name „Zelle N“, Start 0), zählen, nie unter 0, umbenennen, löschen, Summe | JUnit `ZaehlerTest` | ✅ |
| 3× + mit der echten Maus → 3, Umbenennen, drei Zellen (`zaehler_01`) | In-Game | ✅ |

## FaceTime-Qualität (0.9.4)

| Prüfung | Ergebnis |
|---|---|
| Eigenes Bild 270×480 („Normal“), ca. 7 KB je Bild, scharf (gemittelt statt Punktproben) | ✅ |
| Bilder pro Sekunde im Test: 19 (Software-Grafik), keine verworfen | ✅ |
| Verkleinern dreht OpenGL-Zeilen richtig um und mittelt (JUnit `VideoVerkleinernTest`) | ✅ |

Gesamt: **186 von 186**.

## Flammen (0.13.2)

| Geprüft | Wie | Ergebnis |
|---|---|---|
| Snap hin und zurück am selben Tag zählt | echter Snap-Austausch mit Test-Freund Max | ✅ |
| 12 Tage am Stück: „Max 12🔥“ in der Chatliste | Verlauf gesetzt, Screenshot | ✅ |
| 22:30 Uhr ohne Snaps von heute: Sanduhr + Mitteilung | Uhr umgestellt | ✅ |
| Nur beide zusammen zählen, Lücke beginnt neu, verspäteter Snap, Tageswechsel um Mitternacht | JUnit `FlammenTest` | ✅ |

Gesamt: **286 von 286** Prüfungen im Spieltest (mit geladenem MCEF), **129 JUnit-Tests** und **16 Relay-Tests** grün.

## Snap bearbeiten und verschicken (0.13.1)

| Geprüft | Wie | Ergebnis |
|---|---|---|
| Kamera vor dem Foto ohne Sticker/Text/Info-Knöpfe | Tippflächen gezählt: nur „Kamera drehen“ | ✅ |
| Nach dem Auslösen öffnet sich „Bearbeiten“, Foto noch nicht in der Galerie | Auslösen, Seite und Galerie geprüft | ✅ |
| Sticker per Maus einfügen | echter Mausklick auf ☺ und Sticker | ✅ |
| Verschieben, am Griff vergrößern, Mausrad verkleinert | echtes Ziehen mit gedrückter Maus | ✅ |
| Löschen: auf den Mülleimer ziehen, × am Element | echte Maus | ✅ |
| Senden: zurück zur Chatliste, Kreisel „wird gesendet …“, dann „Gesendet ✓“ | Snap und Story kommen bei Max an | ✅ |
| Fertiges Bild mit Filter, Sticker und Text in der Galerie | Bild ausgelesen | ✅ |

Gesamt: **282 von 282** Prüfungen im Spieltest (mit geladenem MCEF), **124 JUnit-Tests** und **16 Relay-Tests** grün.

## Gruppenanrufe, Bildtausch, Audio-Einstellungen (0.13.0)

| Geprüft | Wie | Ergebnis |
|---|---|---|
| Gruppenanruf klingelt, per Maus annehmen | Max startet über Test-Freund, echter Mausklick auf „Annehmen“ | ✅ |
| Stimmen mehrerer Leute gemischt | Max und Lena senden Töne, Mischer spielt sie zusammen ab | ✅ |
| Videobilder aller Teilnehmer, eigenes Mikro und Kamerabild gehen raus | Test-Freunde empfangen Audio und Video | ✅ |
| Stumm-Anzeige, Kachel antippen macht sie groß | Lena stumm, Mausklick auf Max-Kachel | ✅ |
| Lautstärke pro Spieler (0 %) | Max auf 0 % gestellt, Pegel 0,000 | ✅ |
| Verlassen, „Beitreten“ im Gruppenchat, Ende wenn alle weg | Banner per Maus, danach wieder 3 Teilnehmer | ✅ |
| FaceTime: kleines Bild antippen tauscht groß/klein, nochmal zurück | echter Mausklick | ✅ |
| Einstellungen › Audio & Mikrofon, Mikrofon-Lautstärke, Mikrofontest | Pegel 0,35 bei 100 %, 0,71 bei 200 %, Test stoppt beim Verlassen | ✅ |
| Server: Gruppenanruf (Klingeln, Beitreten, voll, Weiterleitung, Ende) | Relay-Test `gruppenanruf` | ✅ |
| Mischer und Audio-Einstellungen | JUnit `MischerTest` | ✅ |

Nicht automatisch prüfbar: Die Testumgebung hat keine echten Audiogeräte, daher ist die Auswahl von Mikrofon/Lautsprecher nur bis zur Liste getestet (sie fällt sauber auf „Standard“ zurück).

Gesamt: **267 von 267** Prüfungen im Spieltest (mit geladenem MCEF), **124 JUnit-Tests** und **16 Relay-Tests** grün.

## Kontakte, Gruppen und Nachrichten nach Server-Neustart (0.12.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Kopie zusammenführen, wann wiederhergestellt wird (neue Server-Daten, gleiche Adresse) | JUnit `MessengerKopieTest` | ✅ |
| Server: Freundschaft nur bei gegenseitiger Meldung, Gruppe behält Id, Fremde kommen nicht rein, Entfernen bleibt entfernt | Relay-Test `wiederherstellenNachNeustartOhneDaten` | ✅ |
| Gleiche Server-Daten → gleiche Instanz | Relay-Test `instanzBleibtNachNeustart` | ✅ |
| Echter Relay-Neustart mit leerem Ordner: Kontakt, 6 Nachrichten und Gruppe bleiben; Max kommt online → Freundschaft und Gruppe zurück, neue Nachricht kommt an | In-Game | ✅ |

Gesamt: **242 von 242** Prüfungen im Spieltest (mit geladenem MCEF), **120 JUnit-Tests** + 15 Relay-Tests grün.

## Zurück zum Anruf (0.11.3)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Grüne Pille (echte Maus) führt in dieselbe Anruf-Ansicht, Messenger liegt darunter | In-Game `snap_17` | ✅ |
| Handy zu und wieder auf: Sperrbildschirm zeigt den Anruf, Antippen führt zurück | In-Game `snap_17b` | ✅ |
| Mitteilungszentrale zeigt den Anruf, Antippen führt zurück und schließt sie | In-Game `snap_17c` | ✅ |

Gesamt: **236 von 236** Prüfungen im Spieltest (mit geladenem MCEF), **116 JUnit-Tests** grün.

## Server-Info: Spielerliste (0.11.2)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Du zuerst, dann alphabetisch; Suche ohne Groß-/Kleinschreibung | JUnit `SpielerListeTest` | ✅ |
| „Wer ist online?“ klappt mit der echten Maus auf und wieder zu, Liste enthält dich (`serverinfo_spielerliste_offen`) | In-Game | ✅ |

Gesamt: **232 von 232** Prüfungen im Spieltest (mit geladenem MCEF), **116 JUnit-Tests** grün.

## Fuchs-Zähler (0.11.1)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Bereich geordnet und auf die Welt begrenzt, Grenzen zählen mit, Regler-Werte, Speichern | JUnit `FuchsZaehlerTest` | ✅ |
| 3 Füchse im eigenen Chunk gezählt, Fuchs im Nachbar-Chunk nicht, rot/Schnee getrennt | In-Game | ✅ |
| Höhenbereich unten (vertauschte Grenzen) zählt 2, oben nur den Schneefuchs | In-Game `fuchs_02` | ✅ |
| Schalter „Über der Hotbar“ und „+“ bei „Von Y“ mit der echten Maus | In-Game `fuchs_03`, `fuchs_04` | ✅ |

Gesamt: **228 von 228** Prüfungen im Spieltest (mit geladenem MCEF), **114 JUnit-Tests** grün.

## Visuals (0.11.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Einstellungen geklemmt/gerundet, falsche Typen → Standard, Farben aus JSON | JUnit `VisualsTest.einstellungenWerdenGeprueft` | ✅ |
| Alle Modul-/Einstellungs-IDs eindeutig, Standardwerte gültig, Suche findet Module und Einstellungsnamen | JUnit `moduleSindEindeutigUndDurchsuchbar` | ✅ |
| Uhrzeit → Minecraft-Ticks, Farben mischen | JUnit | ✅ |
| Werte, Profile, HUD-Plätze und Freunde überleben einen Neustart; Zurücksetzen; Profil löschen | JUnit `speichernProfileUndFreunde` | ✅ |
| App, Kategorie, Modulseite, Suche, Freunde (Screenshots `vis_01`–`vis_05`) | In-Game | ✅ |
| Schalter und Auswahl mit der echten Maus | In-Game | ✅ |
| Trainings-Dummy nur im Client (Server kennt ihn nicht), Treffer machen Schaden, Combo, Schadenszahlen, Statistik, Ziel erkannt | In-Game `vis_10` | ✅ |
| Kill erkannt und gezählt, Konfetti (`vis_11`) | In-Game | ✅ |
| Sprung → Jump Circle (`vis_12`), China Hat und Trail in der dritten Person (`vis_13`, `vis_14`) | In-Game | ✅ |
| HUD-Editor: Element mit der Maus ziehen, Mausrad vergrößert (`vis_20`, `vis_21`) | In-Game | ✅ |
| Eigene Zeit (19 Uhr) und eigenes Wetter nur im Client, Server bleibt trocken (`vis_30`) | In-Game | ✅ |

Gesamt: **219 von 219** Prüfungen im Spieltest (mit geladenem MCEF), **111 JUnit-Tests** grün.

## App-Übersicht und Startbildschirm-Seiten (0.10.0)

| Prüfung | Wo | Ergebnis |
|---|---|---|
| Aufteilen: neue Apps hinten, Überlauf, Doppelte/entfernte weg, leere Seiten nur beim Bearbeiten, Verschieben über Seiten | JUnit `StartseitenAufteilungTest` | ✅ |
| „+ Seite“ mit der Maus, Wechsel zur neuen Seite, App auswählen, auf freien Platz der neuen Seite legen, leere Seite verschwindet | In-Game `seiten_01`–`03` | ✅ |
| Fenster-Knopf neben dem Home-Balken öffnet die Übersicht mit beiden Apps (`wechsel_01`) | In-Game | ✅ |
| Karte antippen öffnet **dieselbe** Seite wieder (Zustand bleibt), Blättern zum Rechner, ✕ schließt | In-Game | ✅ |
