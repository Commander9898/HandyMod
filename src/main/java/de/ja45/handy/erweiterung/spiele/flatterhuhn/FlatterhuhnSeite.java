package de.ja45.handy.erweiterung.spiele.flatterhuhn;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.spiele.Bestwerte;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.TastenSpiel;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.Random;
import org.lwjgl.glfw.GLFW;

/**
 * Flatterhuhn: tippen, damit das Huhn flattert, und durch die Lücken zwischen den Säulen fliegen.
 * Tastatur: Leertaste oder Pfeil hoch.
 */
public final class FlatterhuhnSeite implements TastenSpiel {
    public static final String REKORD = "flatterhuhn";

    private static final int HIMMEL_OBEN = 0xFF5FB4F0;
    private static final int HIMMEL_UNTEN = 0xFFBFE6FF;
    private static final int GRAS = 0xFF5DBB3A;
    private static final int GRAS_DUNKEL = 0xFF3F8F25;
    private static final int ERDE = 0xFF8B5A2B;
    private static final int ERDE_DUNKEL = 0xFF6E4520;
    private static final int STEIN = 0xFF8A8F96;
    private static final int STEIN_HELL = 0xFFA9AEB5;
    private static final int STEIN_DUNKEL = 0xFF5E636A;
    private static final int MOOS = 0xFF5E8F3A;

    private final FlatterhuhnSpiel spiel = new FlatterhuhnSpiel(new Random());
    private long letzterFrame;
    private long vorbeiSeit;
    private long flatterUm;

    public FlatterhuhnSeite() {
        spiel.rekordSetzen(Math.max(0, Bestwerte.wert(REKORD)));
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        long jetzt = System.currentTimeMillis();
        float dt = letzterFrame == 0 ? 0 : (jetzt - letzterFrame) / 1000f;
        letzterFrame = jetzt;
        spiel.tick(dt);
        if (spiel.zustand() == FlatterhuhnSpiel.Zustand.VORBEI && vorbeiSeit == 0) {
            vorbeiSeit = jetzt;
            Bestwerte.hoeher(REKORD, spiel.punkte());
        } else if (spiel.zustand() != FlatterhuhnSpiel.Zustand.VORBEI) {
            vorbeiSeit = 0;
        }

        z.rechteck(z.x, z.y, z.b, z.h, Farben.HINTERGRUND);
        int oben = z.y + z.kopf("", HandyIntegration::zurueck) + 2;
        int hoeheVerfuegbar = z.y + z.h - oben - 6;
        float s = Math.min(z.b / FlatterhuhnSpiel.BREITE, hoeheVerfuegbar / FlatterhuhnSpiel.HOEHE);
        int w = Math.round(FlatterhuhnSpiel.BREITE * s);
        int h = Math.round(FlatterhuhnSpiel.HOEHE * s);
        int ox = z.x + (z.b - w) / 2;
        int oy = oben;

        z.schere(ox, oy, ox + w, oy + h);
        z.g.pose().pushMatrix();
        z.g.pose().translate(ox, oy);
        z.g.pose().scale(s, s);
        welt(z, jetzt);
        z.g.pose().popMatrix();
        z.schereAus();
        // Unter der Spielwelt geht die Erde bis zum Rand des Handys weiter
        int rest = z.y + z.h - (oy + h);
        if (rest > 0) {
            z.rechteck(ox, oy + h, w, rest, ERDE);
            for (int py = oy + h + 4; py < z.y + z.h - 2; py += 9) {
                for (int px = ox + ((py / 9) % 2) * 7; px < ox + w - 3; px += 14) {
                    z.rechteck(px, py, 3, 3, ERDE_DUNKEL);
                }
            }
        }

        // Punkte und Hinweise (ungeskaliert, damit der Text scharf bleibt)
        int cx = ox + w / 2;
        if (spiel.zustand() != FlatterhuhnSpiel.Zustand.BEREIT) {
            mitte(z, String.valueOf(spiel.punkte()), cx + 1, oy + 13, 2.4f, 0x60000000);
            mitte(z, String.valueOf(spiel.punkte()), cx, oy + 12, 2.4f, Farben.WEISS);
        }
        if (spiel.zustand() == FlatterhuhnSpiel.Zustand.BEREIT) {
            mitte(z, "Flatterhuhn", cx + 1, oy + 31, 1.8f, 0x60000000);
            mitte(z, "Flatterhuhn", cx, oy + 30, 1.8f, Farben.WEISS);
            float puls = 0.6f + 0.4f * (float) Math.abs(Math.sin(jetzt / 400.0));
            mitte(z, "Tippen zum Starten", cx, oy + h / 2 + 34, 1f, Farben.mitAlpha(Farben.WEISS, (int) (255 * puls)));
            if (spiel.rekord() > 0) {
                mitte(z, "Rekord " + spiel.rekord(), cx, oy + h / 2 + 48, 1f, 0xFFFFE27A);
            }
        } else if (spiel.zustand() == FlatterhuhnSpiel.Zustand.VORBEI) {
            vorbei(z, cx, oy + h / 2 - 50, jetzt);
        }

        z.klickbar(ox, oy, w, h, this::tippen);
    }

    private void tippen() {
        if (spiel.zustand() == FlatterhuhnSpiel.Zustand.VORBEI && System.currentTimeMillis() - vorbeiSeit < 600) {
            return; // nicht aus Versehen sofort neu starten
        }
        spiel.tippen();
        flatterUm = System.currentTimeMillis();
    }

    // ------------------------------------------------------------------ Welt (in Spieleinheiten)

    private void welt(Zeichner z, long jetzt) {
        int B = (int) FlatterhuhnSpiel.BREITE;
        int boden = (int) FlatterhuhnSpiel.BODEN;
        // Himmel in Streifen
        for (int i = 0; i < 8; i++) {
            z.rechteck(0, i * boden / 8, B, boden / 8 + 1, Bausteine.mischen(HIMMEL_OBEN, HIMMEL_UNTEN, i / 7f));
        }
        // Wolken (langsamer als der Boden)
        float wolkenVersatz = (spiel.zeit() * 12f) % (B + 60);
        wolke(z, 40 - wolkenVersatz + (B + 60), 46, 1f);
        wolke(z, 130 - wolkenVersatz, 28, 0.8f);
        wolke(z, 210 - wolkenVersatz, 80, 1.1f);

        // Säulen
        for (FlatterhuhnSpiel.Saeule sa : spiel.saeulen()) {
            float oben = sa.mitte - FlatterhuhnSpiel.LUECKE / 2;
            float unten = sa.mitte + FlatterhuhnSpiel.LUECKE / 2;
            saeule(z, sa.x, 0, oben, true);
            saeule(z, sa.x, unten, FlatterhuhnSpiel.BODEN - unten, false);
        }

        // Boden: Gras und Erde, scrollt
        z.rechteck(0, boden, B, (int) FlatterhuhnSpiel.HOEHE - boden, ERDE);
        z.rechteck(0, boden, B, 6, GRAS);
        int off = Math.round(spiel.boden());
        for (int x = -24; x < B + 24; x += 12) {
            int px = x - off % 12;
            z.rechteck(px, boden + 6, 6, 2, GRAS_DUNKEL);
            z.rechteck(px + 3, boden + 12, 3, 3, ERDE_DUNKEL);
            z.rechteck(px + 8, boden + 18, 2, 2, ERDE_DUNKEL);
        }

        huhn(z, jetzt);
    }

    private static void wolke(Zeichner z, float x, float y, float g) {
        int f = 0xE6FFFFFF;
        z.rund(x, y, 30 * g, 10 * g, 5 * g, f);
        z.rund(x + 7 * g, y - 6 * g, 16 * g, 12 * g, 6 * g, f);
    }

    /** Säule aus bemoostem Bruchstein mit breiterem Kopfstück an der Lücke. */
    private static void saeule(Zeichner z, float x, float y, float h, boolean oben) {
        float b = FlatterhuhnSpiel.SAEULE_B;
        if (h <= 0) {
            return;
        }
        z.rund(x + 2, y, b - 4, h, 0f, STEIN);
        z.rund(x + 2, y, 3, h, 0f, STEIN_HELL);
        z.rund(x + b - 5, y, 3, h, 0f, STEIN_DUNKEL);
        for (float yy = y + 4; yy < y + h - 2; yy += 9) {
            z.rund(x + 6, yy, 6, 2, 1f, STEIN_DUNKEL);
            z.rund(x + 14, yy + 4, 6, 2, 1f, STEIN_DUNKEL);
        }
        float kopfY = oben ? y + h - 10 : y;
        z.rund(x, kopfY, b, 10, 2f, STEIN_DUNKEL);
        z.rund(x + 1, kopfY + 1, b - 2, 8, 2f, STEIN_HELL);
        z.rund(x + 1, oben ? kopfY + 6 : kopfY + 1, b - 2, 3, 1f, MOOS);
    }

    private void huhn(Zeichner z, long jetzt) {
        float x = FlatterhuhnSpiel.HUHN_X;
        float y = spiel.y();
        boolean lebt = spiel.zustand() != FlatterhuhnSpiel.Zustand.VORBEI;
        // Flügel schlägt kurz nach dem Tipp, im Bereit-Zustand gleichmäßig
        float schlag;
        if (spiel.zustand() == FlatterhuhnSpiel.Zustand.BEREIT) {
            schlag = (float) Math.sin(jetzt / 90.0);
        } else {
            long seit = jetzt - flatterUm;
            schlag = lebt && seit < 240 ? (float) Math.cos(seit / 240.0 * Math.PI * 2) : -0.3f;
        }
        // leichtes Kippen über die Höhe des Körpers (Fallen = tiefer Schnabel)
        float neigung = Math.max(-2f, Math.min(3f, spiel.vy() / 120f));
        // Beine
        z.rund(x - 3, y + 6, 2, 4, 1f, 0xFFE8A317);
        z.rund(x + 1, y + 6, 2, 4, 1f, 0xFFE8A317);
        // Körper
        z.rund(x - 8, y - 7, 16, 14, 6f, 0xFFDADADA);
        z.rund(x - 8, y - 7, 16, 12, 6f, Farben.WEISS);
        // Flügel
        float fy = y - 1 - schlag * 3;
        z.rund(x - 7, fy, 8, 5, 2.5f, 0xFFC9C9C9);
        // Kamm und Kehllappen
        z.rund(x + 1, y - 10 + neigung * 0.3f, 3, 4, 1.5f, 0xFFE23B3B);
        z.rund(x + 4, y - 9 + neigung * 0.3f, 3, 3, 1.5f, 0xFFE23B3B);
        z.rund(x + 6, y + 1 + neigung, 2, 3, 1f, 0xFFE23B3B);
        // Schnabel und Auge
        z.rund(x + 7, y - 3 + neigung, 5, 3, 1f, 0xFFF2B01E);
        if (lebt) {
            z.rund(x + 3, y - 5, 2, 2, 1f, 0xFF1A1A1A);
        } else {
            z.rund(x + 2, y - 5, 3, 1, 0f, 0xFF1A1A1A);
            z.rund(x + 3, y - 6, 1, 3, 0f, 0xFF1A1A1A);
        }
    }

    private void vorbei(Zeichner z, int cx, int y, long jetzt) {
        float t = Bausteine.einblenden(vorbeiSeit, 350);
        int a = (int) (255 * t);
        int kb = 120;
        z.rund(cx - kb / 2f, y + (1 - t) * 12, kb, 96, 12f, Farben.mitAlpha(0xFF1C1C1E, (int) (0xEE * t)));
        int yy = y + Math.round((1 - t) * 12);
        boolean rekord = spiel.neuerRekord();
        mitte(z, rekord ? "Neuer Rekord!" : "Abgestürzt!", cx, yy + 10, 1.1f, Farben.mitAlpha(rekord ? 0xFFFFC83D : Farben.WEISS, a));
        mitte(z, String.valueOf(spiel.punkte()), cx, yy + 26, 2.2f, Farben.mitAlpha(Farben.WEISS, a));
        mitte(z, "Rekord " + spiel.rekord(), cx, yy + 50, 1f, Farben.mitAlpha(0xFFFFC83D, a));
        if (t > 0.6f && jetzt - vorbeiSeit > 600) {
            z.knopf(cx - 45, yy + 68, 90, 18, "Nochmal", Farben.BLAU, spiel::neuStarten);
        }
    }

    private static void mitte(Zeichner z, String text, int cx, int y, float skala, int farbe) {
        int w = Math.round(z.font.width(text) * skala);
        Bausteine.textSkaliert(z, text, cx - w / 2, y, skala, farbe);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (taste == GLFW.GLFW_KEY_SPACE || taste == GLFW.GLFW_KEY_UP || taste == GLFW.GLFW_KEY_W) {
            tippen();
            return true;
        }
        return false;
    }

    /** Für Tests. */
    public FlatterhuhnSpiel spiel() {
        return spiel;
    }
}
