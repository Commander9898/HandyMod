package de.ja45.handy.erweiterung.familylink;

/** Eine Meldung für den Spieler (Chat/Actionbar/Banner). */
public record Hinweis(String text, Art art) {
    public enum Art {
        INFO, ERFOLG, WARNUNG, FEHLER
    }

    public static Hinweis info(String t) {
        return new Hinweis(t, Art.INFO);
    }

    public static Hinweis erfolg(String t) {
        return new Hinweis(t, Art.ERFOLG);
    }

    public static Hinweis warnung(String t) {
        return new Hinweis(t, Art.WARNUNG);
    }

    public static Hinweis fehler(String t) {
        return new Hinweis(t, Art.FEHLER);
    }
}
