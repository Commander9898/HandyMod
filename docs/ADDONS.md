# Eigene Apps aus anderen Mods

Ab HandyMod 0.19.0 kann jede Fabric-Mod eine eigene App aufs Handy bringen: mit Modulen zum An- und Ausschalten, allen
Einstellungen, Tasten, Profilen und weiteren Seiten. Deine Mod liefert nur die Daten, die HandyMod zeichnet die Seiten. Beide Mods
laufen weiter allein. Die App erscheint, wenn beide installiert sind.

## In drei Schritten

**1. Einstiegspunkt** in der `fabric.mod.json` deiner Mod:

```json
"entrypoints": { "handymod-addon": ["mein.paket.MeinHandyAddon"] },
"suggests": { "handymod": ">=0.19.0" }
```

**2. Klassen.** Fabric lädt sie nur, wenn die HandyMod danach fragt. Benutze sie deshalb nirgends sonst in deiner Mod.

```java
public final class MeinHandyAddon implements HandyAddon {
    @Override
    public void registrieren(AddonRegistrierung r) {
        r.app(new MeineApp());
    }
}

final class MeineApp implements AddonApp {
    private boolean anzeige = true;
    private int groesse = 5;

    private final List<AddonSeite> seiten = List.of(new AddonSeite() {
        @Override public String name() { return "Anzeige"; }
        @Override public List<AddonGruppe> gruppen() {
            return List.of(AddonBau.gruppe("Im Bild",
                AddonBau.schalter("an", "Anzeigen", "Blendet die Anzeige ein.", () -> anzeige, an -> anzeige = an),
                AddonBau.zahl("groesse", "Größe", "", () -> groesse, v -> groesse = v, 1, 10).sichtbarWenn(() -> anzeige)));
        }
    });

    @Override public String id() { return "meineapp"; }
    @Override public String name() { return "Meine App"; }
    @Override public String kurzbeschreibung() { return "Steuert meine Mod"; }
    @Override public String beschreibung() { return "Alles aus meiner Mod, direkt auf dem Handy."; }
    @Override public String symbol() { return "app_meineapp"; }
    @Override public String version() { return "1.0"; }
    @Override public List<AddonKategorie> kategorien() { return List.of(); }
    @Override public List<AddonSeite> seiten() { return seiten; }
}
```

**3. Symbol:** ein Bild mit 64×64 Pixeln unter `assets/handymod/textures/gui/app_meineapp.png` in deiner JAR.

## Kompilieren

Die Schnittstelle liegt im Paket [`de.ja45.handy.erweiterung.api`](../src/main/java/de/ja45/handy/erweiterung/api). Sie benutzt keine
Minecraft-Klassen, also ist es egal, mit welchen Mappings du baust. Nimm die `handymod-<version>.jar` als `compileOnly` oder kopiere
das Paket als Quelltext, aber **pack es nicht in deine JAR**.

## Was es gibt

| Typ | Wofür |
|---|---|
| `AddonApp` | die App: Kategorien, Knöpfe auf der Startseite, Profile, weitere Seiten, Sperre (z. B. „Bitte anmelden“), `speichern()` |
| `AddonKategorie`, `AddonModul` | Module mit Schalter, Taste, Favorit, Zustand („Läuft · 12 von 64“) und Einstellungen |
| `AddonSeite`, `AddonGruppe` | eigene Seiten aus Gruppen von Zeilen |
| `AddonEinstellung` | eine Zeile: Schalter, Zahl, Kommazahl, Auswahl, Farbe, Taste, Text, Liste, Unterseite, Knopf, Anzeige |
| `AddonBau` | fertige Zeilen, damit du `AddonEinstellung` fast nie selbst schreiben musst |

## Gut zu wissen

- Alles läuft im Client-Thread. Listen fragt das Handy bei jedem Bild ab: gib fertige Listen zurück, statt sie jedes Mal neu zu bauen.
- `speichern()` kommt etwa eineinhalb Sekunden nach der letzten Änderung und beim Beenden, nicht bei jedem Klick.
- `beschreibung()` einer Zeile erscheint, wenn die Maus kurz darauf stehen bleibt.
- Bei `AddonBau.liste` ist das dritte Feld von `AddonWahl` eine Item-ID fürs Bild. Gibt es das Item nicht, bleibt die Zeile ohne Bild.
- Wirft dein Code einen Fehler, zeigt die App das an und schreibt ihn ins Log. Das Spiel läuft weiter.
- Neue Methoden kommen in späteren Versionen immer mit einer Vorgabe dazu, damit ältere Addons weiter laufen.

Ein Beispiel mit jeder Art von Zeile: [`TestAddon`](../src/gametest/java/de/ja45/handy/erweiterung/test/TestAddon.java).
