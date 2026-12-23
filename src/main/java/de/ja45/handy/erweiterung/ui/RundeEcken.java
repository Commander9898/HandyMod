package de.ja45.handy.erweiterung.ui;

/**
 * Rechnet abgerundete Flächen in echte Pixel um.
 *
 * <p>Die HandyMod zeichnet eine runde Fläche aus einem Mittelstück und je einer Zeile pro Pixel für die Ecken oben und
 * unten. Bei krummen Pixelgrößen (Bild 1,5-fach) konnte der Radius größer als die halbe Höhe werden: Dann überlappten
 * sich die Zeilen in der Mitte, und durchsichtige Pillen bekamen einen hellen Strich (zum Beispiel „Neu“ bei Block Blast).
 */
public final class RundeEcken {
    private RundeEcken() {
    }

    /** Radius in Pixeln, höchstens die halbe Breite und Höhe (abgerundet), damit sich nichts überlappt. */
    public static int radius(float r, float b, float h, double skala, int pb, int ph) {
        int pr = (int) Math.round(Math.min(r, Math.min(b, h) / 2f) * skala);
        return Math.max(0, Math.min(pr, Math.min(pb, ph) / 2));
    }

    /** Wie weit Zeile {@code zeile} (von außen gezählt) bei Radius {@code r} eingerückt ist. */
    public static int einzug(int r, int zeile) {
        double dy = r - zeile - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0.0, (double) r * r - dy * dy)));
    }
}
