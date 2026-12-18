package de.ja45.handy.erweiterung.spiele;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Rekorde der kleinen Spiele (spiele.json): Flatterhuhn-Punkte, Memory-Züge und -Zeiten,
 * Minesweeper-Zeiten. Schlüssel z. B. "flatterhuhn", "memory.leicht.zuege", "minesweeper.mittel".
 */
public final class Bestwerte {
    public static final class Daten {
        public int version = 1;
        public Map<String, Integer> werte = new LinkedHashMap<>();
    }

    private static JsonDatei<Daten> datei;
    private static Daten daten = new Daten();

    private Bestwerte() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("spiele.json"), Daten.class, Daten::new);
        daten = datei.laden();
        if (daten.werte == null) {
            daten.werte = new LinkedHashMap<>();
        }
    }

    /** Gespeicherter Wert oder -1. */
    public static int wert(String schluessel) {
        return daten.werte.getOrDefault(schluessel, -1);
    }

    /** Speichert, wenn größer (z. B. Punkte). Liefert true bei neuem Rekord. */
    public static boolean hoeher(String schluessel, int wert) {
        int alt = wert(schluessel);
        if (wert <= alt) {
            return false;
        }
        daten.werte.put(schluessel, wert);
        speichern();
        return true;
    }

    /** Speichert, wenn kleiner (z. B. Zeit, Züge). Liefert true bei neuem Rekord. */
    public static boolean niedriger(String schluessel, int wert) {
        int alt = wert(schluessel);
        if (alt >= 0 && wert >= alt) {
            return false;
        }
        daten.werte.put(schluessel, wert);
        speichern();
        return true;
    }

    private static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }
}
