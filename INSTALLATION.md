# Installation

## Für Spieler (fertige JAR)

1. **Minecraft 1.21.11** mit **Fabric Loader ≥ 0.20.1** und **Fabric API**
2. Im `mods`-Ordner die alte `handymod-0.3.0.jar` **löschen** und `kompiliert/handymod-0.3.3.jar` hineinlegen.
   Eine separate `handymod-erweiterung-*.jar` darf **nicht** zusätzlich drin liegen, die Erweiterung steckt schon in der HandyMod.

Danach: Handy öffnen → AppStore → gewünschte App (Block Blast, Flatterhuhn, Memory, Minesweeper, Family Link) → **Laden**.
Installierte Apps, Family-Link-Verbindungen und Spielstände bleiben beim Update erhalten.

### Server mit anderem Flüsterbefehl

Standard ist `/msg`. Wenn dein Server private Nachrichten anders nennt:

- in der App: *Family Link → Einstellungen → /tell, /w, /whisper, /m*
- oder per Befehl: `/fam befehl tell`

Beide Spieler sollten denselben Befehl eingestellt haben. Wichtig ist nur, dass der Befehl beim Empfänger ankommt.

### Gespeicherte Daten

```
.minecraft/config/handymod-erweiterung/
├── apps.json          installierte Apps
└── familylink.json    Verbindungen, Schlüssel, Berechtigungen, Flüsterbefehl
```

Ist eine Datei kaputt, wird sie als `*.kaputt` gesichert und durch Standardwerte ersetzt.

---

## Für Entwickler (selbst bauen)

Voraussetzungen:

- **JDK 25** zum *Ausführen* von Gradle, weil Fabric Loom 1.19.7 Java 25 verlangt. Kompiliert wird trotzdem für Java 21.
- Internet für den ersten Build (Minecraft, Mappings, Fabric API)

```bash
cd HandyMod-Extension
./gradlew build                 # JUnit-Tests + build/libs/handymod-0.3.3.jar (HandyMod mit Erweiterung)
./gradlew handyModJar           # nur die fertige HandyMod-JAR bauen
./gradlew test                  # nur JUnit-Tests (51 Tests)
./gradlew runClient             # Minecraft mit HandyMod + Erweiterung starten
./gradlew runClientGameTest     # In-Game-Test (unter Linux ohne Bildschirm: xvfb-run ./gradlew runClientGameTest)
```

Unter Windows `gradlew.bat` statt `./gradlew` verwenden.

### Gegen eine neue HandyMod-Version bauen

1. Neue `handymod-X.Y.Z.jar` und ihre eingebetteten `kern-X.Y.Z.jar` und `protokoll-X.Y.Z.jar` (aus `META-INF/jars/`) nach `libs/` kopieren.
2. In `gradle.properties` `handymod_jar` und `handymod_neue_version` anpassen.
3. `./gradlew build`

Beim Konfigurieren erzeugt das Build automatisch `libs/basis/handymod-X.Y.Z-basis.jar`: die HandyMod **ohne** die eingebaute Erweiterung. Dagegen wird kompiliert und getestet, damit die Klassen nicht doppelt geladen werden. `handyModJar` setzt danach HandyMod und neue Erweiterung wieder zu einer JAR zusammen.

Weiter geht es in **INTEGRATION.md**.
