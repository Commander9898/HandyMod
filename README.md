# HandyMod

Ein Handy in Minecraft: Messenger mit Videoanrufen, Kamera, Pixelgram, Discord, YouTube, Twitch, TikTok, Browser, Spiele und
viele Werkzeuge. Eine reine Client-Mod für **Minecraft 1.21.11** mit **Fabric**. Auf dem Minecraft-Server wird nichts installiert.

**Herunterladen:** [neueste Version](https://github.com/Commander9898/HandyMod/releases/latest)

## Installieren

1. Fabric Loader ab 0.20.1 und die Fabric API installieren.
2. `handymod-<version>.jar` aus dem neuesten Release in den `mods`-Ordner legen. Eine ältere `handymod-*.jar` vorher löschen.
3. Minecraft starten. `H` öffnet das Handy, mit gedrückter linker `Alt`-Taste bedienst du es mit der Maus.

Danach aktualisiert sich die Mod selbst (siehe unten). Tasten und Verhalten lassen sich unter Optionen → Steuerung und in der
App „Einstellungen“ ändern.

## Was drin ist

| Bereich | Apps |
|---|---|
| **Messenger** | Chats und Gruppen, Antworten und Reaktionen, Snaps, Storys, Flammen, Sprachnachrichten, Standort auf der Karte, 4 gewinnt und Tic-Tac-Toe gegen Freunde |
| **Anrufe** | Sprache und Video, einzeln oder mit bis zu 8 Leuten, bis 720×1280 mit 60 Bildern pro Sekunde, möglichst direkt von PC zu PC, **Bildschirm teilen** |
| **Fotos** | Kamera mit Selfie (dein Arm hält das Handy) und Zoom bis 8×, **Pixelgram** zum Posten, Liken und Kommentieren |
| **Videos** | **YouTube**, **Twitch** und **TikTok** mit eigenem Konto. Im Vollbild legt sich das Handy quer und lässt sich frei verschieben, beim Wegstecken läuft das Video in einem kleinen Fenster weiter |
| **Discord** | Das echte Discord mit deinem Konto: Server, Nachrichten, Sprachkanäle, Kamera, Streams anschauen und selbst übertragen, hochkant oder quer. Im AppStore unter „Freunde“ laden |
| **Spiele** | Block Blast, Flatterhuhn, Memory, Minesweeper, Snake, 2048 |
| **Werkzeuge** | Karte mit Wegpunkten und Ziel-Pfeil, Rezepte, Bauliste, Farm-Rechner, Todes-App, Notizen, Server-Info, Uhr, Wetter, Rechner, Zähler, Fuchs-Zähler, Browser (Chromium), Visuals (Effekte und eigenes HUD) |
| **Unterhaltung** | Musik (alle Schallplatten), Spotify-Anzeige, Soundboard, Würfel, Orakel, Haustier, Keks-Klicker, Mob-Radar, Schrittzähler |
| **Family Link** | Freunde per Code verbinden und mit ihrer Zustimmung Abbauen, Bauen, Rennen usw. sperren |
| **Handy** | AppStore, Suche, Widgets, Mitteilungen, Kontrollzentrum, Taschenlampe, App-Übersicht |
| **Addons** | Andere Mods können eigene Apps aufs Handy bringen, mit Modulen, Schaltern und allen Einstellungen |

Alle Funktionen mit Einzelheiten: **[docs/FUNKTIONEN.md](docs/FUNKTIONEN.md)**. `vorschau.html` zeigt einen Teil der Apps im Browser.

## Neu in 0.23.0

- **Server-Info zeigt, wo die Spieler sind:** Unter „Wer ist online?“ stehen bei jedem Spieler Koordinaten, Entfernung und Richtung.
  In der Nähe genau, bis etwa 330 Blöcke auf 16 Blöcke genau, dahinter nur die Richtung. Mehr schickt ein Server nicht.
- **Freunde, die ihren Standort im Messenger teilen,** stehen auf demselben Server immer genau da, auch in anderen Dimensionen.
- **Karten-Widget:** Der Pfeil zum Ziel zeigte um 90 Grad daneben.

## Neu in 0.22.1

- **Löschen geht wieder:** Rücktaste, Entf, Pfeile, Enter und Kürzel wie Strg+A oder Strg+V kamen unter Windows in keiner Web-App an.
- **„Ich bin kein Roboter“** lässt sich anklicken, ebenso alles andere in eingebetteten fremden Seiten.
- **PC-Ansicht:** Nach dem Ziehen an einem Link oder Bild fror die Seite ein.
- **Kleineres:** Emojis kommen heil an, „Zurück“ geht in Discords Einstellungen Ebene für Ebene, im Browser lassen sich Regler ziehen.

## Neu in 0.22.0

- **Discord als App** (im AppStore unter „Freunde“): die echte Seite im Handyformat, mit deinem Konto. Anmelden mit Passwort oder
  per QR-Code.
- **Hochkant, Auto oder Quer:** wählbar im Menü der App. Im Vollbild dreht ein Knopf am linken Rand den Stream.
- **Sprachkanäle und Streams** laufen weiter, wenn du das Handy wegsteckst. Neue Nachrichten kommen als Mitteilung.
- **Selbst übertragen:** nur Minecraft oder den ganzen Bildschirm. Mikrofon, Kamera und Bildschirm gibt das Handy erst nach
  Nachfrage frei.

## Neu in 0.21.1

- **TikTok zeigt Bild und Ton von Anfang an.** Oft lief nur der Ton, und auf ausgelasteten PCs lud es ewig.
- **Kein Warten beim Öffnen:** Chromium startet schon beim Spielen, und TikTok lädt still, sobald das Handy in der Hand ist.
- **TikToks neue Webseite** passt wieder aufs Handy, mit eigener Suchleiste.

## Neu in 0.21.0

- **YouTube und Twitch als Apps:** die echten Seiten im Handyformat, mit deinem Konto. Livestreams, Aufzeichnungen, Shorts, Chat und
  Kommentare inklusive.
- **Vollbild quer:** Das Handy dreht sich auf die lange Seite und schwebt frei. Ziehen verschiebt es, das Mausrad ändert die Größe.
- **Kleines Fenster:** Steckst du das Handy weg, läuft das Video klein weiter. Minecraft wird leiser, solange ein Video Ton hat.
- **Browser:** Livestreams und Mediatheken laufen jetzt auch dort.

## Neu in 0.20.1

- **Feinschliff an der Darstellung:** Arm und Handy verdecken den Chat nicht mehr, kleine Schrift ist scharf, nichts läuft mehr über
  Widgets und Knöpfe, und der Ziel-Pfeil weicht zwei Bossleisten aus.

## Auto-Update über GitHub

Die Mod aktualisiert sich selbst über die Releases dieses Repositorys:

1. Beim Start fragt sie im Hintergrund das neueste Release ab (`api.github.com/repos/Commander9898/HandyMod/releases/latest`).
2. Ist es neuer als die laufende Version, lädt sie `handymod-<version>.jar` und `handymod-<version>.jar.sha256`, vergleicht die Prüfsumme und legt die Datei in `mods/.handymod-update/` bereit. Im Handy erscheint eine Mitteilung.
3. Beim Beenden von Minecraft wird die alte JAR durch die neue ersetzt. Ab dem nächsten Start läuft die neue Version.
   - **Windows:** Die laufende JAR ist gesperrt. Ein unsichtbares Java-Hilfsprogramm (`javaw`, kein Fenster, keine Eingabeaufforderung) wartet, bis Minecraft zu ist, und tauscht dann. Nur falls kein `javaw` gefunden wird, übernimmt ein kleines Skript.
   - **Linux (z. B. Omarchy/Arch) und macOS:** Die Dateien werden direkt beim Beenden getauscht, das System erlaubt das.
   - Klappt der Tausch einmal nicht (z. B. Absturz), wird er beim nächsten Beenden wiederholt.

Abschalten: im **AppStore** unten bei „Updates“ oder mit `/handyupdate aus`. `/handyupdate jetzt` sucht sofort, `/handyupdate` zeigt den Stand.

### Neue Version veröffentlichen

- **Normal:** In `gradle.properties` die Zeile `handymod_neue_version=` erhöhen (z. B. `0.19.1`) und auf `main` pushen. Gibt es zu dieser Version noch kein Release, baut, testet und veröffentlicht der Workflow „Release“ es automatisch mit JAR und Prüfsumme.
- **Ohne Code-Änderung:** Auf GitHub → **Actions** → **Release** → **Run workflow** → Version eintragen.
- **Mit Git-Tag:** `git tag v0.19.1 && git push origin v0.19.1`

Pushes ohne neue Version werden nur gebaut und getestet; die JAR liegt dann als Artefakt bei der Aktion.

## Messenger-Server

Messenger, Anrufe, Pixelgram und Family Link laufen über einen eigenen kleinen Server (Relay) im Ordner `relay/`. Voreingestellt ist
der HandyMod-Server; einen eigenen richtest du mit [relay/ANLEITUNG.md](relay/ANLEITUNG.md) ein. Die Anmeldung geht über das
Minecraft-Konto wie bei einem Minecraft-Server, dein Zugang geht dabei nur an Mojang.

**Gut zu wissen:** Bei direkten Anrufen kann dein Freund technisch deine IP-Adresse sehen. Abschalten: Messenger → Einstellungen →
„Direkte Verbindung“.

## Family Link: Ablauf

1. **Anna** tippt `/fam` (oder in der App „Code erstellen“). Im Chat erscheint nur der Code, z. B. `K7M2-QX9P` (anklicken = kopieren). Er ist **5 Minuten gültig und nur einmal verwendbar**.
2. Anna sagt Ben den Code.
3. **Ben** gibt Annas Namen und den Code ein: in der App unter „Code eingeben“ oder mit `/fam beitreten Anna K7M2-QX9P`.
   Die Eingabe ist Bens ausdrückliche Zustimmung. Eine zweite Bestätigung gibt es nicht.
4. Beide sind sofort verbunden. Ben erscheint bei Anna in der App, Anna bei Ben.
5. Anna stellt Bens Berechtigungen mit Schaltern ein. Ben bekommt jede Änderung angezeigt.

### Transparenz und Grenzen (bewusst so gebaut)

- Die Sperren gelten **nur auf Bens eigenem Client**, und nur weil Ben zugestimmt hat.
- Ben sieht jederzeit, **was** gesperrt ist und **von wem**: in der App, mit `/fam status`.
- Ben kann **jederzeit pausieren** (`/fam pause`, Schalter in der App) oder die **Verbindung beenden**. Anna sieht, dass pausiert wurde.
- Wird Family Link deinstalliert, gilt sofort nichts mehr.
- **Ein Client-only-System kann nichts serverseitig erzwingen.** Wer die Mod entfernt, ist frei. Für ein Event unter Freunden ist das genau richtig, als Kindersicherung gegen den Willen eines Spielers taugt es nicht und soll es auch nicht.
- Nachrichten sind mit HMAC-SHA256 signiert und gegen Wiederholung geschützt. Andere Spieler können nichts fälschen. Sie gehen über den Messenger-Server, nicht über den Minecraft-Chat.

## Befehle

| Befehl | Wirkung |
|---|---|
| `/fam` | Einladungscode erstellen |
| `/fam beitreten <Spieler> <Code>` (`/fam join …`) | mit Code beitreten |
| `/fam liste` | alle Verbindungen |
| `/fam status` | was ist bei **dir** gerade gesperrt? |
| `/fam pause [Spieler]` / `/fam weiter [Spieler]` | eigene Einschränkungen pausieren / wieder befolgen |
| `/fam trennen <Spieler>` | Verbindung beenden |
| `/handyhand [an\|aus]` | Hand am Handy ein- oder ausblenden |
| `/fam sync` | Abgleich anstoßen |
| `/fam app`, `/fam appstore` | App auf dem Handy öffnen |

Dazu gibt es eine frei belegbare Taste „AppStore öffnen“ unter Optionen → Steuerung.

## Was genau gesperrt wird

Gesperrte Aktionen passieren einfach nicht. Im Spielbild erscheint keine Meldung, weder über der Hotbar noch im HUD. Was gesperrt ist, sieht man in der App und mit `/fam status`.

| Berechtigung | Blockiert auf dem eigenen Client |
|---|---|
| Abbauen | Block abbauen starten/fortsetzen |
| Bauen | Rechtsklick mit Block, Eimer, Werkzeug zum Umformen, Feuerzeug, Knochenmehl, Rüstungsständer, Bild/Rahmen |
| Rennen | Sprinttaste und Doppeltipp-Sprint |
| Kämpfen | Angriff auf Spieler und Mobs |
| Essen | Essen und Trinken (alles mit Food- oder Consumable-Komponente) |
| Interagieren | Türen, Falltüren, Tore, Knöpfe, Hebel, Truhen und alle Blöcke mit Menü, Betten, Dorfbewohner, Rahmen und andere Entities |

## Selbst bauen

Gradle braucht **JDK 25** (wegen Fabric Loom), heraus kommt Java 21.

```bash
./gradlew build                  # Mod bauen, JUnit-Tests
./gradlew runClientGameTest      # Prüfungen im echten Minecraft-Client
./gradlew -p relay build         # Messenger-Server bauen und testen
```

Was getestet ist und was nicht, steht im [TESTBERICHT.md](TESTBERICHT.md).

| Ordner | Inhalt |
|---|---|
| `src/main/java/de/ja45/handy/erweiterung/` | die Mod: `messenger`, `kamera`, `pixelgram`, `spiele`, `werkzeuge`, `spass`, `browser`, `tiktok`, `webapp` (YouTube, Twitch und Discord), `visuals`, `familylink`, `appstore`, `addons` (Schnittstelle in `api`), `mitteilungen`, `update` … |
| `src/test`, `src/gametest` | JUnit-Tests und Tests im echten Client |
| `relay/` | Messenger-Server mit eigenen Tests |
| `libs/handymod-0.3.0.jar` | Grundlage (Handy-Oberfläche), auf die alles aufbaut |
| `docs/` | Funktionen im Detail und Entwürfe |

Zum Nachschlagen: [COMPATIBILITY.md](COMPATIBILITY.md), [INTEGRATION.md](INTEGRATION.md), [KLASSEN.md](KLASSEN.md) und
[ANALYSE.md](ANALYSE.md) stammen aus der Anfangszeit (0.3). Fremde Bibliotheken: [LIZENZEN-DRITTE.md](LIZENZEN-DRITTE.md).
