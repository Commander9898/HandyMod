# Analyse der beiden JAR-Dateien

Für die Analyse habe ich Struktur, Signaturen und Konstanten mit `javap` aus dem JDK ausgelesen. Einen Decompiler habe ich nicht eingesetzt. Wo nötig, habe ich einzelne Methoden im Bytecode angesehen (z. B. `Zeichner.kopf`).

## handymod-0.2.0.jar

| Punkt | Ergebnis |
|---|---|
| Mod-ID / Version | `handymod` 0.2.0, Autor ja45, `environment: client` |
| Minecraft / Fabric | `~1.21.11`, Loader ≥ 0.20.1, Loom 1.19.7, intermediary-Mappings, Java ≥ 21 |
| Abhängigkeiten | `fabric-api`, optional `modmenu`. Eingebettet: `kern-0.2.0.jar` (`de.ja45.handy.kern`), `protokoll-0.2.0.jar` (`de.ja45.handy.protokoll`) |
| Einstieg | `de.ja45.handy.mod.HandyMod` (ClientModInitializer), `ModMenuEinbindung` |
| Paketstruktur | `mod` (Init, Einstellungen, Tasten, Kamera, Töne, Eingaben), `mod.ui` (Anzeige, Zeichner, Seite, Farben, Gehäuse, Banner, …), `mod.ui.seiten` (Start, Chat, Kontakte, Einstellungen, Kamera, Fotos, …) |
| Handy-GUI | Wird als **HUD** gezeichnet (`HandyAnzeige.zeichnenHud`), nicht als `Screen`. Seiten liegen auf einem Stapel (`oeffne`, `zurueck`, `home`). Eingaben laufen über eigene GLFW-Callbacks (`Eingaben`). |
| App-System | `StartSeite.APPS` ist eine feste `List.of(...)` mit 4 Einträgen vom Typ `StartSeite$App(name, symbol, Supplier<Seite>)`: Nachrichten, Kamera, Fotos, Einstellungen. Es gibt keine Registrierung von außen. |
| Seiten-API | `interface Seite { zeichnen(Zeichner, HandyAnzeige); rad; taste; zeichen; textAktiv; fokusLoesen; … }` |
| Zeichnen | `Zeichner` mit `rund`, `kreis`, `text`, `textMitte`, `textGross`, `knopf`, `schalter` (20×11), `kopf` (gibt Höhe zurück), `avatar` (Mittelpunkt und Radius), `klickbar` |
| Farben | iOS-Dunkelmodus: Fläche `#1C1C1E`, Blau `#0A84FF`, Grün `#30D158`, Rot `#FF453A` |
| Icons | `assets/handymod/textures/gui/app_*.png`, 64×64, abgerundete Kacheln mit Verlauf |
| Netzwerk | **Eigener Handy-Server per TCP** (`HandyKlient`, Adresse aus `handymod-standard.properties`, z. B. `192.168.70.10:25590`) mit eigenem Protokoll (`Paket`, `Rahmen`, `Codec`, Fingerabdruck). Läuft also nicht über den Minecraft-Server. |
| Befehle | keine Minecraft-Befehle, nur Tasten (`key.handymod.*`) |

**Folgerung:** Family Link kann das Netzwerk der HandyMod nicht nutzen. Dein Wunsch war ausdrücklich: keine eigene Serverinfrastruktur. Deshalb läuft die Kommunikation wie bei der Referenz-Mod über private Nachrichten des Minecraft-Servers.

## slavemod-1.0.0.jar (nur technische Referenz)

| Punkt | Ergebnis |
|---|---|
| Mod-ID | `slavemod` 1.0.0, `environment: client`, nur Client |
| Kommunikation | `FriendProtocol`: Textzeile `SM1 <name> <zeit36> <daten> <hmac22>`, HMAC-SHA256 mit gemeinsamem Schlüssel, Versand per Flüsterbefehl (`msg`, einstellbar), Postausgang mit Sendeintervall, Altersprüfung, `lastIncomingTs` gegen Wiederholung |
| Empfang | `ClientReceiveMessageEvents.ALLOW_CHAT` und `ALLOW_GAME`. Erkennt das Muster irgendwo im Text und versteckt die Nachricht. |
| Durchsetzung | Mixins auf `MultiPlayerGameMode` (Abbauen, Benutzen) und `KeyboardInput.tick` (Gehen, Springen, Sprinten) |
| Speicherung | `config/slavemod/friends.json` |

**Übernommen** habe ich nur das Prinzip: signierte Zeilen per `/msg`, Abfangen per Chat-Event, Mixins für die eigene Durchsetzung. Format, Schlüsselaustausch (Einladungscode statt Kopplung per Name), Nachrichtentypen und alle Klassen sind neu geschrieben.

**Bewusst anders als in der Referenz:**

- Beitritt nur mit einem Code, den die beitretende Person selbst eingibt (= Zustimmung).
- Das Mitglied sieht immer, was gesperrt ist und von wem, und kann **jederzeit pausieren oder trennen**. Der Verwalter sieht die Pause.
- Kein Steuern von Bewegung (Gehen/Springen), keine Inventarsperre. Nur die sechs gewünschten Berechtigungen.
- Keine Anzeige im Spielbild. Die eigenen Sperren stehen in der App und unter `/fam status`.

## Ist `/msg` als Transportweg brauchbar?

Ja, mit diesen Eigenschaften:

- Der Server leitet `/msg` an genau einen Spieler weiter. Andere Spieler sehen nichts.
- Vanilla liefert sie als signierte Spielernachricht. Der Absender ist dann vom Server bestätigt, und Family Link prüft ihn zusätzlich.
- Plugins (Essentials u. a.) liefern Systemtext wie `[Anna -> mir] …`. Das Muster wird darin gefunden.
- Der Absender bekommt ein Echo seiner eigenen Nachricht. Es wird ebenfalls versteckt.
- Funktioniert nur, wenn beide online sind. Das deckt der Postausgang ab.
- Der Server-Betreiber kann mitlesen. Deshalb wird der Einladungscode nie übertragen, nur eine daraus abgeleitete Signatur.
