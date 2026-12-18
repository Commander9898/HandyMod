# Integration in zukünftige HandyMod-Versionen

Seit **HandyMod 0.3.0** ist die Erweiterung in die HandyMod eingebaut. Die HandyMod bietet dafür `StartSeite.zusatzApps` an, ein Mixin ist nicht mehr nötig. Dieses Projekt enthält den Quellcode der Erweiterung und baut daraus eine neue HandyMod-JAR.

## So wird gebaut

```
libs/handymod-0.3.0.jar ──► libs/basis/handymod-0.3.0-basis.jar   (ohne de/ja45/handy/erweiterung, automatisch)
                                   │  kompilieren + testen gegen die Basis
src/main/java/de/ja45/handy/erweiterung ──► build/libs/handymod-erweiterung-1.2.0.jar
                                   │  ./gradlew handyModJar
                                   ▼
          build/libs/handymod-0.3.3.jar  =  HandyMod 0.3.0  −  alte Erweiterung  +  neue Erweiterung
```

## Neue HandyMod-Version (z. B. 0.4.0)

1. `handymod-0.4.0.jar` plus `kern-0.4.0.jar` und `protokoll-0.4.0.jar` nach `libs/`.
2. `gradle.properties`: `handymod_jar=libs/handymod-0.4.0.jar`, `handymod_neue_version=0.4.1`.
3. `./gradlew build`. Kompilierfehler zeigen sofort, ob sich das UI-API geändert hat. Fast alles, was die HandyMod direkt berührt, steckt in `integration/HandyIntegration.java`.
4. `xvfb-run ./gradlew runClientGameTest` (oder unter Windows `gradlew runClientGameTest`): 49 Prüfungen im echten Spiel.

**Wichtig:** Änderst du die Erweiterung direkt im HandyMod-Projekt, übernimm die Änderungen auch hierher, sonst überschreibt `handyModJar` sie. Am einfachsten ist es, den Ordner `src/main/java/de/ja45/handy/erweiterung/` in beiden Projekten gleich zu halten.

## Die Erweiterung direkt ins HandyMod-Projekt kopieren

Wenn du lieber nur ein Projekt pflegst:

1. `src/main/java/de/ja45/handy/erweiterung/` in das HandyMod-Projekt kopieren (ersetzt die alte Version).
2. `assets/handymod/textures/gui/app_blockblast.png` dazulegen.
3. Fertig. `fabric.mod.json` der HandyMod hat Einstiegspunkt und Mixin-Konfiguration schon.

## Eine neue App für den AppStore schreiben

```java
// 1) Beschreibung
final class NotizenApp implements HandyApp {
    public String id() { return "notizen"; }
    public String name() { return "Notizen"; }
    public String kurzbeschreibung() { return "Kurze Notizen speichern"; }
    public String beschreibung() { return "Schreibe Notizen direkt auf dem Handy."; }
    public String symbol() { return "app_notizen"; }   // assets/handymod/textures/gui/app_notizen.png
    public String version() { return "1.0"; }
    public String groesse() { return "0,3 MB"; }
    public void oeffnen() { ErweiterungsApps.oeffnen(id()); }
}

// 2) Seite
public final class NotizenSeite implements Seite {
    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "Notizen");   // Hintergrund, Zurück-Knopf, großer Titel
        Bausteine.karte(z, z.x + 6, y, z.b - 12, 40);
        z.text("Hallo!", z.x + 14, y + 8, Farben.TEXT);
    }
}

// 3) Registrieren: in ErweiterungsApps.registrieren(), wie bei Block Blast.
//    Für Spiele reicht eine Zeile: app(spiel("id", "Name", "kurz", "lang", "1 MB", 1500), MeineSeite::new);
app(new NotizenApp(), NotizenSeite::new);
```

Mehr ist nicht nötig. Die App erscheint im AppStore, lässt sich installieren und deinstallieren, und der Zustand wird in `apps.json` gespeichert.

## Architektur auf einen Blick

```
   HandyMod: StartSeite.zusatzApps ◄── integration/HandyIntegration ──► Seite / Zeichner / Eingabe
                                                │
                         integration/ErweiterungsApps (AppStore, Family Link, Spiele)
                          │                    │                         │
            appstore/ (Registry,     familylink/ (Dienst = Logik,   spiele/blockblast/ (Spiel = Logik,
            Installationen, ui)      FamilyLink = Spiel-Anbindung)   BlockBlastSeite = Oberfläche)
                                       │
           networking/ · permissions/ (+ mixin) · commands/ · storage/ · ui/
```

Ohne Minecraft und deshalb per JUnit getestet: `networking` (bis auf `MinecraftTransport` und `ChatEmpfang`), `familylink/FamilyLinkDienst`, `permissions/Berechtigung` und `Sperrmaske`, `storage`, `appstore` (ohne `ui`), die Logik-Klassen in `spiele/` (Block Blast, Flatterhuhn, Memory, Minesweeper).
