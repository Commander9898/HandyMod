package de.ja45.handy.erweiterung.visuals;

import java.util.List;

/** Eine Einstellung eines Moduls: Schalter, Regler, Auswahl oder Farbe. */
public final class Einstellung {
    public enum Art { SCHALTER, REGLER, AUSWAHL, FARBE }

    public final String id;
    public final String name;
    public final Art art;
    public final double min;
    public final double max;
    public final double schritt;
    public final Object standard;
    public final List<String> optionen;
    public final String einheit;

    private Einstellung(String id, String name, Art art, double min, double max, double schritt, Object standard, List<String> optionen,
            String einheit) {
        this.id = id;
        this.name = name;
        this.art = art;
        this.min = min;
        this.max = max;
        this.schritt = schritt;
        this.standard = standard;
        this.optionen = optionen;
        this.einheit = einheit;
    }

    public static Einstellung schalter(String id, String name, boolean standard) {
        return new Einstellung(id, name, Art.SCHALTER, 0, 1, 1, standard, List.of(), "");
    }

    public static Einstellung regler(String id, String name, double min, double max, double schritt, double standard, String einheit) {
        return new Einstellung(id, name, Art.REGLER, min, max, schritt, standard, List.of(), einheit);
    }

    public static Einstellung auswahl(String id, String name, int standard, String... optionen) {
        return new Einstellung(id, name, Art.AUSWAHL, 0, optionen.length - 1, 1, standard, List.of(optionen), "");
    }

    public static Einstellung farbe(String id, String name, int standard) {
        return new Einstellung(id, name, Art.FARBE, 0, 0, 0, standard, List.of(), "");
    }

    /** Einen gespeicherten Wert gültig machen (falscher Typ, außerhalb der Grenzen → Standard/geklemmt). */
    public Object pruefen(Object v) {
        switch (art) {
            case SCHALTER -> {
                return v instanceof Boolean b ? b : standard;
            }
            case REGLER -> {
                if (!(v instanceof Number n)) {
                    return standard;
                }
                double d = Math.max(min, Math.min(max, n.doubleValue()));
                if (schritt > 0) {
                    d = min + Math.round((d - min) / schritt) * schritt;
                    d = Math.max(min, Math.min(max, d));
                    d = Math.round(d * 1e6) / 1e6;
                }
                return d;
            }
            case AUSWAHL -> {
                if (!(v instanceof Number n)) {
                    return standard;
                }
                int i = n.intValue();
                return i < 0 || i >= optionen.size() ? standard : i;
            }
            default -> {
                return v instanceof Number n ? (int) n.longValue() : standard;
            }
        }
    }
}
