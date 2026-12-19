package de.ja45.handy.erweiterung.spass;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.Random;
import net.minecraft.sounds.SoundEvents;

/** Würfeln (1–3 Würfel) und Münze werfen, mit kleiner Animation. */
public final class WuerfelSeite implements Seite {
    private static final Random ZUFALL = new Random();
    private static final long DAUER = 700;
    private static boolean muenze;
    private static int anzahl = 2;
    private static int[] werte = {6, 6, 6};
    private static boolean kopf = true;
    private static long start;
    private static int wuerfe;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "Würfel & Münze");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int hb = b / 2;
        z.rund(x, y, b, 16, 8f, Farben.FLAECHE);
        z.rund(x + 2 + (muenze ? hb : 0), y + 2, hb - 4, 12, 6f, Farben.FLAECHE_HELL);
        z.textMitte("Würfel", x + hb / 2, y + 4, muenze ? Farben.TEXT_GRAU : Farben.TEXT);
        z.textMitte("Münze", x + hb + hb / 2, y + 4, muenze ? Farben.TEXT : Farben.TEXT_GRAU);
        z.klickbar(x, y, hb, 16, () -> muenze = false);
        z.klickbar(x + hb, y, hb, 16, () -> muenze = true);
        y += 24;
        long t = System.currentTimeMillis() - start;
        boolean rollt = t < DAUER;
        int flaecheH = z.h - (y - z.y) - 60;
        int mitteY = y + flaecheH / 2;
        if (!muenze) {
            int g = Math.min(54, (b - 20) / 3);
            int gesamt = anzahl * g + (anzahl - 1) * 10;
            for (int i = 0; i < anzahl; i++) {
                int wert = rollt ? 1 + ZUFALL.nextInt(6) : werte[i];
                float wackeln = rollt ? (float) Math.sin(t / 40.0 + i) * 6 : 0;
                int wx = z.x + (z.b - gesamt) / 2 + i * (g + 10);
                wuerfel(z, wx, Math.round(mitteY - g / 2f + wackeln), g, wert);
            }
            if (!rollt && wuerfe > 0 && anzahl > 1) {
                int summe = 0;
                for (int i = 0; i < anzahl; i++) {
                    summe += werte[i];
                }
                z.textMitte("Summe: " + summe, z.x + z.b / 2, mitteY + g / 2 + 12, Farben.TEXT_GRAU);
            }
            int px = x;
            for (int n = 1; n <= 3; n++) {
                final int a = n;
                String txt = n + "×";
                px += Bausteine.pille(z, px, y, txt, anzahl == n ? Farben.BLAU : Farben.FLAECHE, anzahl == n ? Farben.WEISS : Farben.TEXT, () -> anzahl = a) + 4;
            }
        } else {
            float phase = rollt ? (float) Math.abs(Math.cos(t / 60.0)) : 1f;
            boolean zeigeKopf = rollt ? ((t / 60) % 2 == 0) : kopf;
            int r = 38;
            float springen = rollt ? (float) Math.sin(Math.PI * t / DAUER) * 30 : 0;
            int cy = Math.round(mitteY - springen);
            z.rund(z.x + z.b / 2f - r * phase, cy - r, 2 * r * phase, 2 * r, r * phase, 0xFFB8860B);
            z.rund(z.x + z.b / 2f - (r - 4) * phase, cy - r + 4, 2 * (r - 4) * phase, 2 * (r - 4), (r - 4) * phase, 0xFFFFD54F);
            if (phase > 0.5f) {
                Bausteine.textSkaliert(z, zeigeKopf ? "K" : "Z", z.x + z.b / 2 - 9, cy - 12, 3f, 0xFFB8860B);
            }
            if (!rollt && wuerfe > 0) {
                z.textMitte(kopf ? "Kopf!" : "Zahl!", z.x + z.b / 2, cy + r + 10, Farben.TEXT);
            }
        }
        int ky = z.y + z.h - 40;
        Bausteine.karte(z, x, ky, b, 22, Farben.BLAU);
        z.textMitte(muenze ? "Werfen" : "Würfeln", x + b / 2, ky + 7, Farben.WEISS);
        z.klickbar(x, ky, b, 22, WuerfelSeite::werfen);
    }

    static void werfen() {
        if (System.currentTimeMillis() - start < DAUER) {
            return;
        }
        start = System.currentTimeMillis();
        wuerfe++;
        for (int i = 0; i < 3; i++) {
            werte[i] = 1 + ZUFALL.nextInt(6);
        }
        kopf = ZUFALL.nextBoolean();
        Spass.ton(muenze ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.NOTE_BLOCK_HAT, muenze ? 1.4f : 0.8f);
    }

    private static void wuerfel(Zeichner z, int x, int y, int g, int wert) {
        z.rund(x + 1, y + 2, g, g, g * 0.18f, 0x50000000);
        z.rund(x, y, g, g, g * 0.18f, 0xFFF5F5F7);
        float p = g * 0.09f;
        float[][] pos = {{0.5f, 0.5f}, {0.25f, 0.25f}, {0.75f, 0.75f}, {0.75f, 0.25f}, {0.25f, 0.75f}, {0.25f, 0.5f}, {0.75f, 0.5f}};
        int[][] muster = {{0}, {1, 2}, {0, 1, 2}, {1, 2, 3, 4}, {0, 1, 2, 3, 4}, {1, 2, 3, 4, 5, 6}};
        for (int i : muster[wert - 1]) {
            z.kreis(x + pos[i][0] * g, y + pos[i][1] * g, p, wert == 1 ? 0xFFE53935 : 0xFF1C1C1E);
        }
    }

    /** Für Tests. */
    public static int[] testWerfen(boolean m) {
        muenze = m;
        start = 0;
        werfen();
        start = 0;
        return werte;
    }
}
