# Kompatibilität

## Getestete Kombination

| Komponente | Version |
|---|---|
| Minecraft | 1.21.11 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.141.7+1.21.11 |
| Fabric Loom (Build) | 1.19.7 mit Gradle 9.8.2, JDK 25 zum Bauen |
| Java (Laufzeit) | 21+ |
| HandyMod | 0.3.0 als Grundlage → Ergebnis 0.3.3 (Erweiterung eingebaut, mit `kern` und `protokoll` 0.3.0) |
| Mappings im Quellcode | Mojang (offiziell). Die fertige JAR ist wie die HandyMod auf *intermediary* umgemappt. |

## Abhängigkeiten der Erweiterung

| Abhängigkeit | Wofür | Art |
|---|---|---|
| HandyMod 0.3.x | Handy-Oberfläche (`Seite`, `Zeichner` inkl. `schere`, `Eingabe`, `Farben`, `HandyAnzeige`, `StartSeite.zusatzApps`) | die Erweiterung ist Teil der HandyMod-JAR |
| `fabric-api` | Client-Befehle, Chat-Events, Tick-Events, Tasten | Pflicht |
| `fabric-client-gametest-api-v1` | nur In-Game-Tests | nur Entwicklung |
| JUnit 5 | Unit-Tests | nur Entwicklung |

Die Erweiterung bettet **nichts** ein und ändert **keine** Datei der HandyMod.

## Berührungspunkte mit der HandyMod

Diese Stellen müssen bei einer neuen HandyMod-Version geprüft werden:

| Stelle | Benutzt | Was passiert, wenn es sich ändert |
|---|---|---|
| `HandyIntegration.startbildschirmVerbinden` | `StartSeite.zusatzApps` (öffentlich, seit 0.3.0) | Kompilierfehler beim Bauen, also sofort sichtbar |
| `HandyIntegration.startApps` | `new StartSeite.App(name, symbol, Supplier<Seite>)` | Kompilierfehler beim Bauen |
| `Rollbereich` | `Zeichner.schere` / `schereAus` (Clipping mit Skalierung, seit 0.3.0) | Kompilierfehler beim Bauen |
| `HandyIntegration.oeffnen` | `HandyAnzeige.offen()`, `oeffne(Seite)`, `appOeffnen(Seite)`, `zurueck()`, `home()` | Kompilierfehler beim Bauen, also sofort sichtbar |
| UI-Seiten | `Seite`, `Zeichner` (`kopf`, `text`, `rund`, `kreis`, `knopf`, `klickbar`, `avatar`, …), `Eingabe`, `Farben` | Kompilierfehler beim Bauen |
| Icons | `assets/handymod/textures/gui/<symbol>.png` (64×64), wie die eingebauten Apps | Liegen in der Erweiterung selbst |

Eine Beobachtung aus der Analyse: `Zeichner.kopf()` liefert die **Höhe** der Kopfzeile, nicht die absolute y-Position. `Zeichner.avatar(uuid, name, x, y, r)` erwartet **Mittelpunkt und Radius**. Beides ist in `ui/Bausteine` gekapselt.

## Server

- Vanilla, Paper, Spigot, Purpur, Fabric-Server: funktioniert, solange private Nachrichten erlaubt sind.
- Erkannt werden alle Formate, in denen der Nachrichtentext unverändert ankommt: Vanilla `X whispers to you: …`, Essentials `[X -> mir] …` und ähnliche.
- **Funktioniert nicht**, wenn der Server private Nachrichten deaktiviert, filtert, umschreibt (z. B. Anti-Spam-Plugins, die Text ersetzen) oder wenn Spieler sich gegenseitig ignorieren.
- Chat-Reporting und signierte Nachrichten sind kein Problem: `/msg` wird normal über `sendCommand` geschickt.
- Rate-Limit: höchstens 1 Nachricht pro 1,2 s. Das liegt deutlich unter dem Vanilla-Spam-Kick.

## Andere Mods

- **slavemod**: kann gleichzeitig installiert sein. Andere Kennung (`SM1` gegenüber `FL1`), andere Befehle (`/slave`, `/msv` gegenüber `/fam`). Beide hängen sich an `MultiPlayerGameMode` und `KeyboardInput`. Die Injects mit `@Inject(HEAD)` vertragen sich, wenn beide sperren, gilt jede Sperre.
- **Mod Menu**: keine Abhängigkeit.
- Andere Mods, die `MultiPlayerGameMode.startDestroyBlock/useItemOn/useItem/attack/interact` stark umbauen, können die Durchsetzung umgehen. Das ist bei einer Client-Sperre ohnehin nicht ausgeschlossen.

## Bekannte Grenzen

1. **Keine Server-Garantie.** Alle Sperren gelten nur auf dem Client des Mitglieds. Wer die Mod entfernt, pausiert oder trennt, ist frei. So ist es gewollt: Jeder sieht und kontrolliert seine eigenen Einschränkungen.
2. **Beide müssen gleichzeitig online sein**, damit Änderungen ankommen. Ausstehende Änderungen werden zugestellt, sobald die Person online ist, aber nur solange dein Spiel läuft. Nach einem Neustart gleichen sich beide beim nächsten Treffen automatisch ab.
3. **Der Server-Betreiber kann mitlesen.** Die Nachrichten sind signiert, nicht geheim. Er kann allerdings nichts fälschen, ohne den Schlüssel zu kennen. Der Code wird nie übertragen.
4. **Einladungscodes haben 40 Bit.** Für Freundesgruppen reicht das: 5 Minuten gültig, einmal verwendbar, ungültige Versuche werden verworfen.
5. Stellt ein Spieler seine Uhr stark zurück, werden seine Nachrichten bis zu diesem Zeitpunkt als veraltet verworfen (Schutz gegen Wiederholung).
6. **Tastatureingabe** in der Code-Eingabe läuft über das Eingabesystem der HandyMod. Im automatischen In-Game-Test wurden die Felder deshalb direkt befüllt.
7. Ab HandyMod 0.3.0 zeichnet das Handy in festen 180 Einheiten Breite und skaliert. Die Layouts sind dafür ausgelegt.
8. **Block Blast, Memory und Minesweeper** kennen kein Ziehen mit der Maus, weil die HandyMod nur Klicks weitergibt. Bedient wird mit Antippen: erst das Teil, dann die Stelle.
9. Auf sehr kleinen Handy-Größen (unter ca. 80 GUI-Einheiten Breite) werden Texte gekürzt. Das betrifft die eingebauten HandyMod-Seiten genauso.
