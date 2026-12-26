package de.ja45.handy.erweiterung.browser;

import de.ja45.handy.mod.ui.Zeichner;

/**
 * Hält einen Tab auf der Größe seiner Fläche: Jeder Bildpunkt der Seite soll genau einer auf dem Monitor sein, dann ist sie so
 * scharf wie in einem normalen Browser. Ändert sich die Größe gerade laufend (Mausrad), zeichnet Chromium erst danach neu.
 */
public final class TabGroesse {
    private static final long RUHE_MS = 150;
    /** Mehr Bildpunkte in der Breite bringen bei Videos nichts und kosten nur Leistung. */
    private static final int MAX_PIXEL = 1920;

    private int breite;
    private int hoehe;
    private float skala;
    private long seit;

    /** Bildpunkte pro Seiten-Pixel, wenn die Seite {@code css} Pixel breit ist und auf dem Handy {@code b} Einheiten. */
    public static float skala(Zeichner z, int b, int css) {
        return TabFlaeche.skala((float) (Math.min(b * z.nativ(), MAX_PIXEL) / css));
    }

    public void setzen(Browser.Tab tab, int css, int cssH, float s) {
        long jetzt = System.currentTimeMillis();
        if (css != breite || cssH != hoehe || s != skala) {
            boolean ruhig = jetzt - seit > 500;
            breite = css;
            hoehe = cssH;
            skala = s;
            seit = jetzt;
            if (!ruhig) {
                return;
            }
        } else if (jetzt - seit < RUHE_MS) {
            return;
        }
        Browser.tabGroesse(tab, css, cssH, s);
    }
}
