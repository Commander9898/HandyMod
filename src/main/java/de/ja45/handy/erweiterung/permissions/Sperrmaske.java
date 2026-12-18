package de.ja45.handy.erweiterung.permissions;

import java.util.ArrayList;
import java.util.List;

/**
 * Hilfsfunktionen für Sperrmasken. Ein gesetztes Bit bedeutet: diese Aktion ist GESPERRT.
 * Maske 0 heißt also "alles erlaubt" – das ist der sichere Standard.
 */
public final class Sperrmaske {
    public static final int KEINE = 0;

    private Sperrmaske() {
    }

    public static boolean gesperrt(int maske, Berechtigung b) {
        return (maske & b.maske()) != 0;
    }

    public static boolean erlaubt(int maske, Berechtigung b) {
        return !gesperrt(maske, b);
    }

    public static int setzen(int maske, Berechtigung b, boolean erlaubt) {
        return erlaubt ? (maske & ~b.maske()) : (maske | b.maske());
    }

    /** Entfernt unbekannte Bits (z. B. aus einer neueren Protokollversion). */
    public static int bereinigen(int maske) {
        return maske & Berechtigung.alleBits();
    }

    public static int anzahlGesperrt(int maske) {
        return Integer.bitCount(bereinigen(maske));
    }

    public static List<Berechtigung> gesperrteListe(int maske) {
        List<Berechtigung> l = new ArrayList<>();
        for (Berechtigung b : Berechtigung.values()) {
            if (gesperrt(maske, b)) {
                l.add(b);
            }
        }
        return l;
    }

    /** Lesbarer Text wie "Bauen, Rennen" oder "nichts". */
    public static String beschreiben(int maske) {
        List<Berechtigung> l = gesperrteListe(maske);
        if (l.isEmpty()) {
            return "nichts";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(l.get(i).anzeigeName());
        }
        return sb.toString();
    }
}
