package de.ja45.handy.erweiterung.werkzeuge.karte;

import de.ja45.handy.mod.ui.Zeichner;

/** Zeichnet einen gedrehten Pfeil (0° = nach oben, positiv = im Uhrzeigersinn). */
public final class Pfeil {
    private Pfeil() {
    }

    public static void zeichnen(Zeichner z, float cx, float cy, float groesse, float grad, int farbe) {
        z.g.pose().pushMatrix();
        z.g.pose().translate(cx, cy);
        z.g.pose().rotate((float) Math.toRadians(grad));
        float h = groesse;
        float stufen = Math.max(4, Math.round(h * 0.6f));
        // Spitze: Dreieck aus Streifen
        for (int i = 0; i < stufen; i++) {
            float t = i / stufen;
            float breite = h * 0.9f * t + 1;
            z.rund(-breite / 2, -h / 2 + i * (h * 0.6f / stufen), breite, h * 0.6f / stufen + 0.6f, 0f, farbe);
        }
        // Schaft
        z.rund(-h * 0.15f, -h / 2 + h * 0.55f, h * 0.3f, h * 0.45f, h * 0.08f, farbe);
        z.g.pose().popMatrix();
    }
}
