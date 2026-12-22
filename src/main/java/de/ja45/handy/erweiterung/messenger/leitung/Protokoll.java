package de.ja45.handy.erweiterung.messenger.leitung;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Was in einem Anruf passiert ist – zum Kopieren, wenn etwas ruckelt oder die Direktverbindung nicht klappt. Enthält weder
 * Namen noch IP-Adressen.
 */
public final class Protokoll {
    private static final int MAX = 260;

    private final long beginn = Strecke.jetzt();
    private final List<String> zeilen = new ArrayList<>();
    private int weggelassen;

    private String zeit() {
        long s = (Strecke.jetzt() - beginn) / 1000;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    synchronized void zeile(String text) {
        if (zeilen.size() >= MAX) {
            zeilen.remove(60); // der Anfang bleibt: dort entscheidet sich, ob die Direktverbindung klappt
            weggelassen++;
        }
        zeilen.add(zeit() + "  " + text);
    }

    /** Alle wie viele ms ein Messwert aufgeschrieben wird: am Anfang dicht, später seltener. */
    long abstand() {
        long t = Strecke.jetzt() - beginn;
        return t < 30_000 ? 3000 : t < 300_000 ? 10_000 : 30_000;
    }

    public synchronized String text() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < zeilen.size(); i++) {
            if (i == 60 && weggelassen > 0) {
                b.append("… ").append(weggelassen).append(" Zeilen weggelassen …\n");
            }
            b.append(zeilen.get(i)).append('\n');
        }
        return b.toString();
    }
}
