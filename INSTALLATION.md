# Installation

## Für Spieler (fertige JAR)

1. **Minecraft 1.21.11** mit **Fabric Loader ≥ 0.20.1** und **Fabric API**.
2. Das neueste Release herunterladen: https://github.com/Commander9898/HandyMod/releases/latest. Die Datei `handymod-<version>.jar`
   in den `mods`-Ordner legen und jede ältere `handymod-*.jar` löschen. Eine `handymod-erweiterung-*.jar` darf nicht zusätzlich
   drin liegen, sie steckt schon in der HandyMod.
3. Minecraft starten. `H` öffnet das Handy, mit gedrückter linker `Alt`-Taste bedienst du es mit der Maus. Weitere Apps gibt es
   im AppStore.

Updates kommen danach von selbst. Apps, Chats, Freunde und Spielstände bleiben erhalten.

### Gespeicherte Daten

Alles liegt in `.minecraft/config/handymod-erweiterung/` (Apps, Messenger, Spielstände, Wegpunkte, Einstellungen), Fotos in
`.minecraft/config/handymod/fotos/`. Ist eine Datei kaputt, wird sie als `*.kaputt` gesichert und durch Standardwerte ersetzt.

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
