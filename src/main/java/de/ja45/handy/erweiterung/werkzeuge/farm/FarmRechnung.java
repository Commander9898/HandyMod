package de.ja45.handy.erweiterung.werkzeuge.farm;

/**
 * Rechnungen für Farmen (ohne Minecraft, testbar). Grundlage ist der Random Tick: Pro Tick werden in jedem
 * 16×16×16-Abschnitt {@code randomTickSpeed} zufällige Blöcke getickt – ein Block also im Schnitt alle
 * 4096 / randomTickSpeed Ticks.
 */
public final class FarmRechnung {
    /** Pflanze, Random Ticks pro neuem Item (Erwartungswert), kurze Bedingung. */
    public enum Pflanze {
        ZUCKERROHR("Zuckerrohr", 16, "pro Rohr, wird bis 3 hoch, sofort geerntet"),
        KAKTUS("Kaktus", 16, "pro Kaktus, sofort geerntet"),
        BAMBUS("Bambus", 3, "pro Halm, braucht Licht ≥ 9 und Platz"),
        SEETANG("Seetang", 1 / 0.14, "pro Pflanze, unter Wasser");

        public final String name;
        public final double ticksProItem;
        public final String hinweis;

        Pflanze(String name, double ticksProItem, String hinweis) {
            this.name = name;
            this.ticksProItem = ticksProItem;
            this.hinweis = hinweis;
        }
    }

    private FarmRechnung() {
    }

    /** Sekunden zwischen zwei Random Ticks desselben Blocks (bei 20 TPS). */
    public static double sekundenProRandomTick(int randomTickSpeed) {
        return randomTickSpeed <= 0 ? Double.POSITIVE_INFINITY : 4096.0 / randomTickSpeed / 20.0;
    }

    /** Items pro Stunde für {@code anzahl} Pflanzen. */
    public static double proStunde(Pflanze p, int anzahl, int randomTickSpeed) {
        double sek = p.ticksProItem * sekundenProRandomTick(randomTickSpeed);
        return Double.isInfinite(sek) ? 0 : anzahl * 3600.0 / sek;
    }

    /** Eigene Farm: Items pro Durchlauf und Dauer eines Durchlaufs in Sekunden. */
    public static double proStunde(double itemsProDurchlauf, double sekundenProDurchlauf) {
        return sekundenProDurchlauf <= 0 ? 0 : itemsProDurchlauf * 3600.0 / sekundenProDurchlauf;
    }

    /** Gemessen: Zunahme in einer Zeitspanne. */
    public static double gemessenProStunde(int zunahme, long millis) {
        return millis <= 0 ? 0 : zunahme * 3_600_000.0 / millis;
    }

    public static String zahl(double v) {
        if (v >= 100) {
            return String.valueOf(Math.round(v));
        }
        return String.format(java.util.Locale.GERMAN, "%.1f", v);
    }
}
