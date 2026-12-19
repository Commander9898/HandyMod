# Liste aller neuen und geänderten Klassen

Alle Klassen liegen im Paket `de.ja45.handy.erweiterung` und gehören zur Erweiterung. Außerhalb davon ändert `handymod-0.3.1.jar` an der HandyMod 0.3.0 **nichts**. Neu sind nur die Spiel-Icons.

**Neu in 0.3.3:** `spiele/flatterhuhn/*`, `spiele/memory/*`, `spiele/minesweeper/*`, `spiele/Bestwerte`, `appstore/EinfacheApp` (+ 3 Tests), Icons `app_flatterhuhn.png`, `app_memory.png`, `app_minesweeper.png`.

**Neu in 0.3.1:** `spiele/blockblast/*` (5 Klassen + Test).

**Geändert in 0.3.1:** `HandyErweiterung` (Block Blast starten), `integration/ErweiterungsApps` (Block Blast registriert), `integration/HandyIntegration` und `ui/Rollbereich` (an 0.3.0 angeglichen), `permissions/Durchsetzung` und `StatusAnzeige` (keine Meldungen im Spielbild), `commands/FamBefehl` (/fam zeigt nur den Code).

**Entfernt:** `integration/mixin/StartSeiteMixin` (ersetzt durch `StartSeite.zusatzApps`).

| Datei | Zeilen | Aufgabe |
|---|---:|---|
| `src/gametest/java/de/ja45/handy/erweiterung/test/ErweiterungClientTest.java` | 553 | In-Game-Test mit echtem Minecraft-Client |
| `src/main/java/de/ja45/handy/erweiterung/HandyErweiterung.java` | 77 | Einstiegspunkt (ClientModInitializer), Taste „AppStore öffnen“ |
| `src/main/java/de/ja45/handy/erweiterung/appstore/AppInstallationen.java` | 135 | Installationsstand, Download-Fortschritt, Installieren und Deinstallieren |
| `src/main/java/de/ja45/handy/erweiterung/appstore/AppRegistry.java` | 35 | Zentrale Liste aller Apps |
| `src/main/java/de/ja45/handy/erweiterung/appstore/AppStatus.java` | 18 | NICHT_INSTALLIERT / WIRD_GELADEN / INSTALLIERT |
| `src/main/java/de/ja45/handy/erweiterung/appstore/EinfacheApp.java` | 15 | Kurzform für Apps ohne eigenes Verhalten (z. B. Spiele) |
| `src/main/java/de/ja45/handy/erweiterung/appstore/HandyApp.java` | 65 | Schnittstelle für AppStore-Apps |
| `src/main/java/de/ja45/handy/erweiterung/appstore/ui/AppDetailSeite.java` | 130 | App-Details, Beschreibung, Deinstallieren |
| `src/main/java/de/ja45/handy/erweiterung/appstore/ui/AppStoreSeite.java` | 193 | AppStore: Übersicht, Laden, Öffnen |
| `src/main/java/de/ja45/handy/erweiterung/commands/FamBefehl.java` | 283 | Client-Befehl /fam mit Unterbefehlen |
| `src/main/java/de/ja45/handy/erweiterung/familylink/Einladung.java` | 69 | Einladungscode (Ablauf, einmalig) |
| `src/main/java/de/ja45/handy/erweiterung/familylink/Einladungen.java` | 86 | Erzeugen, Prüfen und Normalisieren von Codes |
| `src/main/java/de/ja45/handy/erweiterung/familylink/FamilyLink.java` | 133 | Anbindung des Dienstes ans Spiel (Ticks, Speichern, Hinweise, UUIDs) |
| `src/main/java/de/ja45/handy/erweiterung/familylink/FamilyLinkDienst.java` | 767 | Gesamte Family-Link-Logik ohne Minecraft (Beitritt, Sync, Pause, Trennen, Empfang) |
| `src/main/java/de/ja45/handy/erweiterung/familylink/Hinweis.java` | 24 | Meldung an den Spieler |
| `src/main/java/de/ja45/handy/erweiterung/familylink/Rolle.java` | 38 | VERWALTER / MITGLIED |
| `src/main/java/de/ja45/handy/erweiterung/familylink/Verbindung.java` | 73 | Gespeicherte Verbindung zu einer Person |
| `src/main/java/de/ja45/handy/erweiterung/familylink/ui/BeitretenSeite.java` | 252 | Code eingeben (Zustimmung) |
| `src/main/java/de/ja45/handy/erweiterung/familylink/ui/BerechtigungenSeite.java` | 176 | 6 Ein/Aus-Schalter, Mitglied-Ansicht mit Pause |
| `src/main/java/de/ja45/handy/erweiterung/familylink/ui/FamilyLinkEinstellungenSeite.java` | 90 | Flüsterbefehl, Abgleich, Erklärung |
| `src/main/java/de/ja45/handy/erweiterung/familylink/ui/FamilyLinkSeite.java` | 270 | Hauptseite: Code, eigene Sperren, Personen |
| `src/main/java/de/ja45/handy/erweiterung/familylink/ui/PersonSeite.java` | 192 | Verwaltungsmenü einer Person |
| `src/main/java/de/ja45/handy/erweiterung/integration/ErweiterungsApps.java` | 307 | Zentrale Registrierung der Apps (AppStore, Family Link) |
| `src/main/java/de/ja45/handy/erweiterung/integration/HandyIntegration.java` | 85 | Einzige Stelle mit HandyMod-Interna (StartSeite.zusatzApps, Seiten öffnen) |
| `src/main/java/de/ja45/handy/erweiterung/networking/ChatEmpfang.java` | 53 | Fängt Family-Link-Nachrichten im Chat ab |
| `src/main/java/de/ja45/handy/erweiterung/networking/Krypto.java` | 90 | HMAC, Schlüssel, Ableitung aus Code |
| `src/main/java/de/ja45/handy/erweiterung/networking/MinecraftTransport.java` | 56 | Versand per /msg, Online-Status aus Tab-Liste |
| `src/main/java/de/ja45/handy/erweiterung/networking/Nachricht.java` | 19 | Geparste Protokollnachricht |
| `src/main/java/de/ja45/handy/erweiterung/networking/Postausgang.java` | 108 | Warteschlange mit Rate-Limit und Offline-Zustellung |
| `src/main/java/de/ja45/handy/erweiterung/networking/Protokoll.java` | 106 | Nachrichtenformat FL1, Bauen, Finden, Prüfen |
| `src/main/java/de/ja45/handy/erweiterung/networking/Transport.java` | 16 | Schnittstelle des Übertragungswegs |
| `src/main/java/de/ja45/handy/erweiterung/permissions/Berechtigung.java` | 70 | Die 6 Berechtigungen (feste Bits) |
| `src/main/java/de/ja45/handy/erweiterung/permissions/Durchsetzung.java` | 110 | Prüft Sperren, ordnet Klicks Berechtigungen zu |
| `src/main/java/de/ja45/handy/erweiterung/permissions/Sperrmaske.java` | 62 | Bit-Hilfen für Sperrmasken |
| `src/main/java/de/ja45/handy/erweiterung/permissions/StatusAnzeige.java` | 23 | Sprint-Sperre pro Tick (keine Anzeige) |
| `src/main/java/de/ja45/handy/erweiterung/mixin/KeyboardInputMixin.java` | 23 | Sprinttaste sperren |
| `src/main/java/de/ja45/handy/erweiterung/mixin/MultiPlayerGameModeMixin.java` | 77 | Abbauen, Bauen, Essen, Kämpfen, Interagieren sperren |
| `src/main/java/de/ja45/handy/erweiterung/spiele/Bestwerte.java` | 64 | Rekorde der Spiele (spiele.json) |
| `src/main/java/de/ja45/handy/erweiterung/spiele/blockblast/BlockBlast.java` | 45 | Hält und speichert das laufende Spiel (blockblast.json) |
| `src/main/java/de/ja45/handy/erweiterung/spiele/blockblast/BlockBlastDaten.java` | 16 | Gespeicherter Spielstand und Rekord |
| `src/main/java/de/ja45/handy/erweiterung/spiele/blockblast/BlockBlastSeite.java` | 460 | Spielbildschirm: Brett, Vorschau, Teile, Animationen, Spielende |
| `src/main/java/de/ja45/handy/erweiterung/spiele/blockblast/BlockBlastSpiel.java` | 339 | Spiellogik: setzen, leeren, Punkte, Combo, Spielende |
| `src/main/java/de/ja45/handy/erweiterung/spiele/blockblast/Form.java` | 144 | Alle Spielfiguren in allen Drehungen |
| `src/main/java/de/ja45/handy/erweiterung/spiele/flatterhuhn/FlatterhuhnSeite.java` | 241 | Flatterhuhn-Grafik und Bedienung |
| `src/main/java/de/ja45/handy/erweiterung/spiele/flatterhuhn/FlatterhuhnSpiel.java` | 214 | Flatterhuhn-Logik: Physik, Säulen, Kollision, Punkte |
| `src/main/java/de/ja45/handy/erweiterung/spiele/memory/MemorySeite.java` | 166 | Memory mit Minecraft-Gegenständen, Umdreh-Animation |
| `src/main/java/de/ja45/handy/erweiterung/spiele/memory/MemorySpiel.java` | 178 | Memory-Logik: Karten, Paare, Züge, Zeit |
| `src/main/java/de/ja45/handy/erweiterung/spiele/minesweeper/MinesweeperSeite.java` | 207 | Minesweeper-Feld, Modus Graben/Fahne |
| `src/main/java/de/ja45/handy/erweiterung/spiele/minesweeper/MinesweeperSpiel.java` | 282 | Minesweeper-Logik: Minen, Zahlen, Fahnen, Akkord |
| `src/main/java/de/ja45/handy/erweiterung/storage/AppDaten.java` | 18 | apps.json |
| `src/main/java/de/ja45/handy/erweiterung/storage/FamilyLinkDaten.java` | 31 | familylink.json |
| `src/main/java/de/ja45/handy/erweiterung/storage/JsonDatei.java` | 77 | Atomares Speichern und Laden mit Fallback |
| `src/main/java/de/ja45/handy/erweiterung/ui/Bausteine.java` | 258 | Gemeinsame UI-Bausteine (Schalter, Karten, Gesichter, Titel) |
| `src/main/java/de/ja45/handy/erweiterung/ui/Rollbereich.java` | 78 | Scrollbereich mit Clipping |
| `src/test/java/de/ja45/handy/erweiterung/AppStoreTest.java` | 107 | Test: Registrierung, Download, Speicherung |
| `src/test/java/de/ja45/handy/erweiterung/FamilyLinkDienstTest.java` | 321 | Test: Verbindung, Sync, Pause, Neustart, Fälschung |
| `src/test/java/de/ja45/handy/erweiterung/ProtokollTest.java` | 89 | Test: Format, Signatur, Codes |
| `src/test/java/de/ja45/handy/erweiterung/SimNetz.java` | 148 | Test: simulierter Server mit mehreren Clients |
| `src/test/java/de/ja45/handy/erweiterung/spiele/blockblast/BlockBlastSpielTest.java` | 180 | Test: Regeln, Punkte, Spielende, Zufallsspiele, Speichern |
| `src/test/java/de/ja45/handy/erweiterung/spiele/flatterhuhn/FlatterhuhnSpielTest.java` | 75 | Test Flatterhuhn |
| `src/test/java/de/ja45/handy/erweiterung/spiele/memory/MemorySpielTest.java` | 103 | Test Memory |
| `src/test/java/de/ja45/handy/erweiterung/spiele/minesweeper/MinesweeperSpielTest.java` | 80 | Test Minesweeper |

**72 Java-Dateien, 9.328 Zeilen.**

## Ressourcen

- `src/main/resources/fabric.mod.json`
- `src/main/resources/handymod_erweiterung.mixins.json`
- `src/main/resources/assets/handymod_erweiterung/lang/de_de.json`
- `src/main/resources/assets/handymod_erweiterung/lang/en_us.json`
- `src/main/resources/assets/handymod/textures/gui/app_appstore.png`
- `src/main/resources/assets/handymod/textures/gui/app_blockblast.png`
- `src/main/resources/assets/handymod/textures/gui/app_familylink.png`
- `src/main/resources/assets/handymod/textures/gui/app_flatterhuhn.png`
- `src/main/resources/assets/handymod/textures/gui/app_memory.png`
- `src/main/resources/assets/handymod/textures/gui/app_minesweeper.png`

## werkzeuge (neu in 0.3.3)

| Klasse | Zeilen | Aufgabe |
|---|---|---|
| `werkzeuge/karte/Karte.java` | 100 | Wegpunkte speichern und die aktuelle Welt bzw. den Server bestimmen. |
| `werkzeuge/karte/KarteSeite.java` | 218 | Karte der Umgebung mit eigener Position, Wegpunkten und Ziel – plus Liste aller Wegpunkte. |
| `werkzeuge/karte/Kartenbild.java` | 121 | Kleine Karte der Umgebung aus den geladenen Chunks: pro Kartenpunkt die Kartenfarbe des obersten Blocks |
| `werkzeuge/karte/Navigation.java` | 108 | Rechenhilfen für Karte und Wegpunkte (ohne Minecraft). |
| `werkzeuge/karte/NeuerWegpunktSeite.java` | 115 | Aktuelle Position als Wegpunkt speichern: Name und Farbe wählen. |
| `werkzeuge/karte/Pfeil.java` | 26 | Zeichnet einen gedrehten Pfeil (0° = nach oben, positiv = im Uhrzeigersinn). |
| `werkzeuge/karte/Wegpunkt.java` | 27 | Ein gespeicherter Ort. Öffentliche Felder für Gson. |
| `werkzeuge/karte/WegpunktDaten.java` | 31 | Alle Wegpunkte (wegpunkte.json), getrennt nach Welt bzw. Server. |
| `werkzeuge/karte/WegpunktSeite.java` | 92 | Ein Wegpunkt: Richtung, Entfernung, Koordinaten, Umrechnung, Ziel setzen, Löschen. |
| `werkzeuge/rechner/Rechner.java` | 347 | Taschenrechner mit Punkt-vor-Strich, Klammern, Prozent und Vorzeichen (ohne Minecraft). |
| `werkzeuge/rechner/RechnerSeite.java` | 188 | Taschenrechner im Handy-Stil, mit Minecraft-Umrechnung in Stacks und Shulkerkisten. |
| `werkzeuge/rezepte/Bedarf.java` | 53 | Rechnet aus, wie oft ein Rezept hergestellt werden muss und wie viele Zutaten man dafür braucht |
| `werkzeuge/rezepte/ItemZeichnen.java` | 31 | Items in beliebiger Größe zeichnen; bei mehreren erlaubten Items wird durchgewechselt. |
| `werkzeuge/rezepte/RezeptEintrag.java` | 31 | Ein aufbereitetes Rezept zum Anzeigen. |
| `werkzeuge/rezepte/RezeptSeite.java` | 152 | Ein Rezept im Gitter plus Mengenrechner („Wie viel brauche ich für 64 Stück?“). |
| `werkzeuge/rezepte/Rezepte.java` | 140 | Liest die Rezepte aus dem Rezeptbuch des Spielers. Der Server schickt dem Client nur |
| `werkzeuge/rezepte/RezepteSeite.java` | 107 | Suche in den freigeschalteten Rezepten. |
| `werkzeuge/zeit/SpielZeit.java` | 120 | Rechnet die Minecraft-Tageszeit um (ohne Minecraft). |
| `werkzeuge/zeit/WetterSeite.java` | 151 | Spielzeit, Wetter, Mondphase und Schlaf-/Monster-Hinweise. Alle Werte stammen aus den Daten, |
| `ui/StartseiteDaten.java` | 18 | Reihenfolge der Apps und Widget-Schalter (startseite.json). |
| `ui/Widgets.java` | 161 | Widgets oben auf dem Startbildschirm: Spielzeit/Wetter und Musik, Kartenziel oder Uhr. |
| `werkzeuge/uhr/Stoppuhr.java` | 56 | Stoppuhr mit Runden (ohne Minecraft). |
| `werkzeuge/uhr/Timer.java` | 79 | Countdown-Timer mit Pause; meldet das Ende genau einmal. |
| `werkzeuge/uhr/Uhr.java` | 106 | Verwaltet Wecker, Timer und Stoppuhr; prüft jeden Tick und lässt es klingeln. |
| `werkzeuge/uhr/UhrDaten.java` | 18 | Gespeicherte Wecker (uhr.json). |
| `werkzeuge/uhr/UhrSeite.java` | 203 | Uhr-App mit den Reitern Wecker, Stoppuhr und Timer. |
| `werkzeuge/uhr/Wecker.java` | 41 | Ein Wecker zur Spielzeit oder echten Zeit; Umrechnung in Minecraft-Ticks. |
| `werkzeuge/uhr/WeckerSeite.java` | 123 | Wecker anlegen, ändern oder löschen. |

## Messenger

| Datei | Zeilen | Zweck |
|---|---|---|
| `messenger/Relay.java` | 755 | Verbindung zum Relay (WebSocket), Anmeldung über Mojang, Chats, Freunde, Storys, Standort. |
| `messenger/MessengerSeite.java` | 760 | Messenger mit den drei Seiten Chat, Kamera und Karte (wischen). |
| `messenger/ChatSeite.java` | 211 | Einzelner Chat mit Snaps, „Zugestellt/Geöffnet“ und „tippt …“. |
| `messenger/SnapKamera.java` | 328 | Kamera mit Filtern, Zubehör, Stickern und Text; rechnet alles ins gespeicherte Foto ein. |
| `messenger/Filter.java` | 160 | Kamerafilter: Shader-Pipelines für den Sucher und dieselbe Rechnung auf der CPU. |
| `messenger/Bitmoji.java` | 101 | Kopf und ganze Figur aus dem Minecraft-Skin. |
| `messenger/Bilder.java` | 114 | Fotos als Texturen, Sticker als Pixelfelder. |
| `messenger/Pixelschrift.java` | 118 | Minecraft-Schrift auf Fotos schreiben. |
| `messenger/FotoSeite.java` | 188 | Foto ansehen, an Freunde senden, als Story posten, löschen. |
| `messenger/GalerieSeite.java` | 59 | Eigene Galerie des Messengers. |
| `messenger/StorySeite.java` | 115 | Storys ansehen, eigene mit Zuschauern. |
| `messenger/FreundeSeite.java` | 123 | Freunde hinzufügen, Anfragen annehmen/ablehnen, entfernen. |
| `messenger/MessengerEinstellungenSeite.java` | 102 | Server-Adresse, Standort teilen, Geistmodus. |
| `messenger/MessengerDaten.java` | 52 | messenger.json: Server, Freigaben, Chats. |
| `messenger/Freund.java` | 13 | Freund mit Skin, Online-Status und geteiltem Standort. |

Der Relay-Server liegt in `relay/` (eigenes Gradle-Projekt, `./gradlew -p relay build`).
