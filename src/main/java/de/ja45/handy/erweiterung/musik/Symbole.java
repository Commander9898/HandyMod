package de.ja45.handy.erweiterung.musik;

import de.ja45.handy.mod.ui.Zeichner;

/** Abspiel-Symbole (Dreiecke, Pause, Zufall, Wiederholen) aus einfachen Formen. */
public final class Symbole {
    private Symbole() {
    }

    /** Dreieck, Spitze nach rechts (oder links), Mitte (cx, cy). */
    public static void dreieck(Zeichner z, float cx, float cy, float groesse, boolean rechts, int farbe) {
        int n = Math.max(4, Math.round(groesse));
        float hoehe = groesse;
        float breite = groesse * 0.87f;
        for (int i = 0; i < n; i++) {
            float t = i / (float) n;
            float y = cy - hoehe / 2 + t * hoehe;
            float w = breite * (1 - Math.abs(t * 2 - 1 + 1f / n));
            float x = rechts ? cx - breite / 2 : cx + breite / 2 - w;
            z.rund(x, y, Math.max(0.5f, w), hoehe / n + 0.3f, 0f, farbe);
        }
    }

    public static void abspielen(Zeichner z, float cx, float cy, float g, int farbe) {
        dreieck(z, cx + g * 0.08f, cy, g, true, farbe);
    }

    public static void pause(Zeichner z, float cx, float cy, float g, int farbe) {
        z.rund(cx - g * 0.38f, cy - g / 2, g * 0.26f, g, g * 0.06f, farbe);
        z.rund(cx + g * 0.12f, cy - g / 2, g * 0.26f, g, g * 0.06f, farbe);
    }

    public static void weiter(Zeichner z, float cx, float cy, float g, int farbe) {
        dreieck(z, cx - g * 0.3f, cy, g * 0.8f, true, farbe);
        dreieck(z, cx + g * 0.3f, cy, g * 0.8f, true, farbe);
    }

    public static void zurueck(Zeichner z, float cx, float cy, float g, int farbe) {
        dreieck(z, cx - g * 0.3f, cy, g * 0.8f, false, farbe);
        dreieck(z, cx + g * 0.3f, cy, g * 0.8f, false, farbe);
    }

    /** Zwei gekreuzte Pfeile (Zufall), vereinfacht als zwei Diagonalen aus Punkten. */
    public static void zufall(Zeichner z, float cx, float cy, float g, int farbe) {
        for (int i = 0; i <= 8; i++) {
            float t = i / 8f;
            z.kreis(cx - g / 2 + t * g, cy - g / 3 + t * g * 0.66f, 0.8f, farbe);
            z.kreis(cx - g / 2 + t * g, cy + g / 3 - t * g * 0.66f, 0.8f, farbe);
        }
        dreieck(z, cx + g / 2, cy - g / 3, g * 0.35f, true, farbe);
        dreieck(z, cx + g / 2, cy + g / 3, g * 0.35f, true, farbe);
    }

    /** Kreis aus Punkten mit Pfeil (Wiederholen). */
    public static void wiederholen(Zeichner z, float cx, float cy, float g, int farbe) {
        float r = g / 2;
        for (int i = 0; i < 20; i++) {
            if (i == 4 || i == 5) {
                continue;
            }
            double w = Math.toRadians(i * 18);
            z.kreis(cx + (float) Math.cos(w) * r, cy + (float) Math.sin(w) * r * 0.65f, 0.8f, farbe);
        }
        dreieck(z, cx + r * 0.3f, cy - r * 0.65f, g * 0.3f, true, farbe);
    }

    /** Telefonhörer (schräg), Größe g. */
    public static void telefon(Zeichner z, float cx, float cy, float g, int farbe) {
        z.g.pose().pushMatrix();
        z.g.pose().translate(cx, cy);
        z.g.pose().rotate((float) Math.toRadians(-35));
        z.rund(-g * 0.55f, -g * 0.12f, g * 1.1f, g * 0.24f, g * 0.12f, farbe);
        z.rund(-g * 0.6f, -g * 0.12f, g * 0.3f, g * 0.45f, g * 0.1f, farbe);
        z.rund(g * 0.3f, -g * 0.12f, g * 0.3f, g * 0.45f, g * 0.1f, farbe);
        z.g.pose().popMatrix();
    }

    /** Mikrofon, Größe g; {@code durchgestrichen} für „stumm“. */
    public static void mikrofon(Zeichner z, float cx, float cy, float g, int farbe, boolean durchgestrichen) {
        z.rund(cx - g * 0.22f, cy - g * 0.5f, g * 0.44f, g * 0.66f, g * 0.22f, farbe);
        z.rund(cx - g * 0.36f, cy - g * 0.05f, g * 0.08f, g * 0.25f, 0f, farbe);
        z.rund(cx + g * 0.28f, cy - g * 0.05f, g * 0.08f, g * 0.25f, 0f, farbe);
        z.rund(cx - g * 0.36f, cy + g * 0.18f, g * 0.72f, g * 0.08f, g * 0.04f, farbe);
        z.rund(cx - g * 0.04f, cy + g * 0.22f, g * 0.08f, g * 0.2f, 0f, farbe);
        z.rund(cx - g * 0.2f, cy + g * 0.4f, g * 0.4f, g * 0.08f, 0f, farbe);
        if (durchgestrichen) {
            z.g.pose().pushMatrix();
            z.g.pose().translate(cx, cy);
            z.g.pose().rotate((float) Math.toRadians(45));
            z.rund(-g * 0.6f, -g * 0.05f, g * 1.2f, g * 0.1f, g * 0.05f, farbe);
            z.g.pose().popMatrix();
        }
    }
}
