package de.ja45.handy.erweiterung.hand;

import de.ja45.handy.erweiterung.ui.RundeEcken;
import de.ja45.handy.mod.ui.Gehaeuse;
import de.ja45.handy.mod.ui.Zeichner;

/**
 * Runde Ecken des Handy-Bildschirms. Die Seiten malen ihn eckig aus und damit an den Ecken auch über den farbigen Rahmen. Die
 * HandyMod deckte die Ecken danach einfach schwarz ab: Bei einem weißen oder goldenen Handy fehlte dort ein Stück Rahmen.
 * Hier kommt der Rahmen zurück, und nur der Streifen dazwischen wird schwarz.
 */
public final class Schirmecken {
    private static final int RAND = 0xFF0B0B0C;

    private Schirmecken() {
    }

    /**
     * @param b Breite des ganzen Handys, {@code s} sein Bildschirm (gleiche Einheiten, das Handy beginnt bei 0, 0)
     */
    public static void zeichnen(Zeichner z, int farbe, int b, int h, Gehaeuse.Bereich s) {
        double n = z.nativ();
        float radius = b * 0.15f;
        float kante = Math.max(1.5f, b * 0.018f);
        int[] schein = flaeche(-0.5f, -0.5f, b + 1, h + 1, radius + 0.5f, n);
        int[] rahmen = flaeche(0, 0, b, h, radius, n);
        int[] innen = flaeche(kante, kante, b - 2 * kante, h - 2 * kante, radius - kante, n);
        int[] schirm = flaeche(s.x(), s.y(), s.b(), s.h(), s.radius(), n);
        int ende = schirm[0] + schirm[2];
        z.g.pose().pushMatrix();
        z.g.pose().scale((float) (1 / n), (float) (1 / n));
        for (int i = 0; i < schirm[4]; i++) {
            for (int y : new int[] {schirm[1] + i, schirm[1] + schirm[3] - 1 - i}) {
                int l = Math.max(schirm[0], schirm[0] + einzug(schirm, y));
                int r = ende - einzug(schirm, y);
                // von innen nach außen: schwarzer Streifen, farbiger Rahmen, heller Rand
                for (int[] f : new int[][] {innen, rahmen, schein}) {
                    int c = f == innen ? RAND : f == rahmen ? farbe : Zeichner.heller(farbe);
                    int e = einzug(f, y);
                    int nl = Math.max(schirm[0], f[0] + e);
                    int nr = Math.min(ende, f[0] + f[2] - e);
                    if (nl < l) {
                        z.g.fill(nl, y, l, y + 1, c);
                        l = nl;
                    }
                    if (nr > r) {
                        z.g.fill(r, y, nr, y + 1, c);
                        r = nr;
                    }
                }
            }
        }
        z.g.pose().popMatrix();
    }

    /** Kamera-Aussparung wie in der HandyMod, aber ohne über den Rahmen zu gehen. */
    public static void kamera(Zeichner z, String modell, Gehaeuse.Bereich s) {
        switch (modell) {
            case "klassisch" -> {
                // hat keine
            }
            case "notch" -> z.rund(s.x() + s.b() * 0.3f, s.y() - 2, s.b() * 0.4f, 15, 6, RAND);
            default -> z.rund(s.x() + s.b() * 0.35f, s.y() + 3.5f, s.b() * 0.3f, 9, 4.5f, 0xFF000000);
        }
    }

    /** {x, y, b, h, r} in Bildpunkten, gerundet wie {@code Zeichner.rund}. */
    private static int[] flaeche(float x, float y, float b, float h, float r, double n) {
        int pb = (int) Math.round(b * n);
        int ph = (int) Math.round(h * n);
        return new int[] {(int) Math.round(x * n), (int) Math.round(y * n), pb, ph, RundeEcken.radius(r, b, h, n, pb, ph)};
    }

    /** Wie weit eine runde Fläche in Zeile {@code y} eingerückt ist. */
    static int einzug(int[] f, int y) {
        int zeile = Math.min(y - f[1], f[1] + f[3] - 1 - y);
        return zeile < 0 ? f[2] : zeile >= f[4] ? 0 : RundeEcken.einzug(f[4], zeile);
    }
}
