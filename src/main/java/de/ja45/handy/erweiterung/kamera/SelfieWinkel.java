package de.ja45.handy.erweiterung.kamera;

import de.ja45.handy.erweiterung.ui.MausTaste;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Zeichner;

/**
 * Wo das Handy beim Selfie um das Gesicht herum gehalten wird. Am Anfang etwas über den Augen auf der Seite der
 * Handy-Hand; mit gedrückter Maustaste im Sucher zieht man es woanders hin.
 */
public final class SelfieWinkel {
    static final float MAX_SEITE = 55f;
    static final float MAX_HOCH = 40f;
    static final float MAX_RUNTER = 30f;
    private static final float START_SEITE = 11f;
    private static final float START_HOEHE = -7f;

    /** Grad: positiv = zur rechten Seite des Spielers. */
    private static float seite;
    /** Grad: negativ = höher. */
    private static float hoehe = START_HOEHE;
    private static boolean gezogen;
    private static boolean schonBenutzt;
    private static boolean warUnten;
    private static boolean zug;
    private static int letztesX;
    private static int letztesY;

    private SelfieWinkel() {
    }

    /** Hält die linke Hand das Handy? */
    public static boolean links() {
        return !"rechts".equals(HandyMod.einstellungen().position);
    }

    static void zuruecksetzen() {
        gezogen = false;
        hoehe = START_HOEHE;
    }

    public static float seite() {
        return gezogen ? seite : links() ? -START_SEITE : START_SEITE;
    }

    public static float hoehe() {
        return hoehe;
    }

    public static void setzen(float neueSeite, float neueHoehe) {
        seite = Math.max(-MAX_SEITE, Math.min(MAX_SEITE, neueSeite));
        hoehe = Math.max(-MAX_HOCH, Math.min(MAX_RUNTER, neueHoehe));
        gezogen = true;
    }

    /** Neigung der Kamerarichtung; nie ganz senkrecht, sonst kippt das Bild. */
    public static float neigung(float blick) {
        return Math.max(-85f, Math.min(85f, blick + hoehe()));
    }

    /** Jedes Bild vom Sucher aufgerufen: Ziehen in dieser Fläche bewegt das Handy. */
    public static void ziehen(Zeichner z, int x, int y, int b, int h) {
        boolean unten = z.mausX >= 0 && MausTaste.links();
        boolean drin = z.mausX >= x && z.mausX < x + b && z.mausY >= y && z.mausY < y + h;
        if (unten && !warUnten) {
            zug = drin && KameraLive.selfie();
        } else if (unten && zug) {
            int dx = z.mausX - letztesX;
            int dy = z.mausY - letztesY;
            if (dx != 0 || dy != 0) {
                setzen(seite() + dx * 0.7f, hoehe() + dy * 0.6f);
                schonBenutzt = true;
            }
        }
        if (!unten) {
            zug = false;
        }
        warUnten = unten;
        letztesX = z.mausX;
        letztesY = z.mausY;
        // Kurzer Hinweis, bis man es einmal gemacht hat
        if (!schonBenutzt && z.mausX >= 0 && KameraLive.selfie()) {
            String t = "Ziehen bewegt das Handy";
            float s = Math.min(0.75f, (b - 12f) / Math.max(1, z.font.width(t)));
            float tb = z.font.width(t) * s + 8;
            z.rund(x + (b - tb) / 2f, y + h - 12, tb, 10, 5f, 0x90000000);
            z.textKleinMitte(t, x + b / 2, y + h - 10, s, 0xFFFFFFFF);
        }
    }
}
