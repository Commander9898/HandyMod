package de.ja45.handy.erweiterung.werkzeuge.karte;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Alle Wegpunkte (wegpunkte.json), getrennt nach Welt bzw. Server. */
public final class WegpunktDaten {
    public int version = 1;
    public Map<String, List<Wegpunkt>> welten = new LinkedHashMap<>();
    /** Pro Welt der Name des Ziel-Wegpunkts (oder fehlt). */
    public Map<String, String> ziele = new LinkedHashMap<>();
    /** Ziel im Spiel anzeigen: 0 = aus, 1 = oben, 2 = über der Hotbar. */
    public int zielAnzeige = 1;

    public WegpunktDaten pruefen() {
        if (welten == null) {
            welten = new LinkedHashMap<>();
        }
        if (ziele == null) {
            ziele = new LinkedHashMap<>();
        }
        for (List<Wegpunkt> l : welten.values()) {
            l.removeIf(w -> w == null || w.name == null || w.dimension == null);
        }
        return this;
    }

    public List<Wegpunkt> fuer(String welt) {
        return welten.computeIfAbsent(welt, k -> new ArrayList<>());
    }
}
