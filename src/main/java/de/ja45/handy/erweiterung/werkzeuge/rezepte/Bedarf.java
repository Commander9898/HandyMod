package de.ja45.handy.erweiterung.werkzeuge.rezepte;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rechnet aus, wie oft ein Rezept hergestellt werden muss und wie viele Zutaten man dafür braucht
 * (ohne Minecraft). Zutaten werden über einen Schlüssel (z. B. Item-ID) zusammengezählt.
 */
public final class Bedarf {
    /** Eine Zeile der Einkaufsliste. */
    public record Posten(String schluessel, long anzahl) {
    }

    private Bedarf() {
    }

    /** Wie oft muss man craften, um mindestens {@code gewuenscht} Stück zu bekommen? */
    public static long vorgaenge(long gewuenscht, int proVorgang) {
        if (gewuenscht <= 0 || proVorgang <= 0) {
            return 0;
        }
        return (gewuenscht + proVorgang - 1) / proVorgang;
    }

    /**
     * @param zutatenProVorgang Schlüssel jeder belegten Zutat (eine Zelle = ein Eintrag; doppelte erlaubt)
     */
    public static List<Posten> zutaten(List<String> zutatenProVorgang, long vorgaenge) {
        Map<String, Long> summe = new LinkedHashMap<>();
        for (String s : zutatenProVorgang) {
            if (s != null) {
                summe.merge(s, vorgaenge, Long::sum);
            }
        }
        List<Posten> l = new ArrayList<>();
        summe.forEach((k, v) -> l.add(new Posten(k, v)));
        l.sort((a, b) -> Long.compare(b.anzahl(), a.anzahl()));
        return l;
    }

    /** "3 Stacks + 12" bzw. "40" */
    public static String menge(long n) {
        if (n < 64) {
            return String.valueOf(n);
        }
        long st = n / 64;
        long r = n % 64;
        return st + (st == 1 ? " Stack" : " Stacks") + (r > 0 ? " + " + r : "");
    }
}
