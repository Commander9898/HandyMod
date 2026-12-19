package de.ja45.handy.erweiterung.ui;

/**
 * Wo der letzte Klick auf das Handy war, in den Koordinaten der Seiten (wie {@code Zeichner.x/y}).
 * Tippflächen bekommen keine Koordinaten mit; Seiten, die die genaue Stelle brauchen (Browser), lesen sie hier.
 */
public final class KlickOrt {
    private static float x = -1;
    private static float y = -1;

    private KlickOrt() {
    }

    public static void setzen(float nx, float ny) {
        x = nx;
        y = ny;
    }

    public static float x() {
        return x;
    }

    public static float y() {
        return y;
    }
}
