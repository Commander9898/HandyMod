package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.erweiterung.werkzeuge.rechner.Rechner;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Treffer finden und sortieren (ohne Minecraft): Name beginnt so > Wort beginnt so > kommt vor > steht in der Beschreibung. */
public final class SuchLogik {
    /** Kein Treffer. */
    static final int NICHTS = -1;

    private SuchLogik() {
    }

    /** Klein geschrieben, Umlaute und ß wie einfache Buchstaben („Wuerfel“ und „wurfel“ finden beide „Würfel“). */
    public static String einfach(String s) {
        return s == null ? "" : s.strip().toLowerCase(Locale.ROOT).replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss");
    }

    /** 0 = bester Treffer, größer = schlechter, {@link #NICHTS} = keiner. */
    public static int rang(String gesucht, String name, String... weitere) {
        String s = einfach(gesucht);
        if (s.isEmpty()) {
            return NICHTS;
        }
        // „ue“ statt „ü“ getippt
        String ohneE = s.replace("ae", "a").replace("oe", "o").replace("ue", "u");
        int r = einzeln(s, einfach(name));
        if (r == NICHTS && !ohneE.equals(s)) {
            r = einzeln(ohneE, einfach(name));
        }
        if (r != NICHTS) {
            return r;
        }
        for (String w : weitere) {
            String e = einfach(w);
            if (e.contains(s) || e.contains(ohneE)) {
                return 4;
            }
        }
        return NICHTS;
    }

    private static int einzeln(String s, String name) {
        if (name.equals(s)) {
            return 0;
        }
        if (name.startsWith(s)) {
            return 1;
        }
        for (int i = name.indexOf(s); i > 0; i = name.indexOf(s, i + 1)) {
            if (!Character.isLetterOrDigit(name.charAt(i - 1))) {
                return 2;
            }
        }
        return name.contains(s) ? 3 : NICHTS;
    }

    /** Die besten {@code hoechstens} Treffer; bei gleichem Rang bleibt die Reihenfolge. */
    public static <T> List<T> finden(String gesucht, List<T> alle, Function<T, String> name, Function<T, String> weiteres, int hoechstens) {
        List<List<T>> stufen = new ArrayList<>();
        for (int i = 0; i <= 4; i++) {
            stufen.add(new ArrayList<>());
        }
        for (T t : alle) {
            int r = rang(gesucht, name.apply(t), weiteres.apply(t));
            if (r != NICHTS) {
                stufen.get(r).add(t);
            }
        }
        List<T> aus = new ArrayList<>();
        for (List<T> l : stufen) {
            for (T t : l) {
                if (aus.size() < hoechstens) {
                    aus.add(t);
                }
            }
        }
        return aus;
    }

    /** Ergebnis, wenn der Text eine Rechnung ist („3*64+5“, „10/4“), sonst null. */
    public static BigDecimal rechnung(String text) {
        String t = text.replace(" ", "").replace('*', '×').replace('x', '×').replace('/', '÷').replace(':', '÷').replace('-', '−').replace('.', ',');
        if (!t.matches("[0-9,()×÷+−%]{3,60}") || !t.matches(".*[0-9)%][×÷+−%(].*") || !t.matches(".*[0-9)%]$")) {
            return null;
        }
        try {
            return Rechner.berechnen(t);
        } catch (RuntimeException e) {
            return null; // z. B. durch 0 oder zwei Kommas
        }
    }
}
