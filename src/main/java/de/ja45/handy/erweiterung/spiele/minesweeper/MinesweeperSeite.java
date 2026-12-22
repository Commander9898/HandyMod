package de.ja45.handy.erweiterung.spiele.minesweeper;

import de.ja45.handy.erweiterung.spiele.Bestwerte;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.TastenSpiel;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.Locale;
import java.util.Random;
import org.lwjgl.glfw.GLFW;

/**
 * Minesweeper. Feld antippen deckt auf, im Fahnen-Modus wird markiert. Tippen auf eine Zahl, um die
 * herum alle Fahnen stehen, deckt die restlichen Nachbarn auf. Taste F wechselt den Modus.
 */
public final class MinesweeperSeite implements TastenSpiel {
    private static final int[] ZAHL_FARBE = {0, 0xFF5AA9FF, 0xFF4CD964, 0xFFFF5A5A, 0xFFC17BFF, 0xFFFF9F43, 0xFF2ED1C4,
            0xFFEDEDED, 0xFFA0A0A0};
    private static final int ZU = 0xFF3A3F4B;
    private static final int ZU_HELL = 0xFF4C5262;
    private static final int ZU_DUNKEL = 0xFF2A2E37;
    private static final int OFFEN = 0xFF1E2027;

    private final MinesweeperSpiel spiel = new MinesweeperSpiel(new Random());
    private boolean fahnenModus;
    private long vorbeiSeit;
    private boolean neuerRekord;

    private static String schluessel(MinesweeperSpiel.Stufe s) {
        return "minesweeper." + s.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        long jetzt = System.currentTimeMillis();
        int y = Bausteine.seite(z, "Minesweeper");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;

        // Stufe
        MinesweeperSpiel.Stufe[] stufen = MinesweeperSpiel.Stufe.values();
        int segB = b / stufen.length;
        z.rund(x, y, b, 16, 8f, Farben.FLAECHE);
        for (int i = 0; i < stufen.length; i++) {
            MinesweeperSpiel.Stufe st = stufen[i];
            boolean an = st == spiel.stufe();
            if (an) {
                z.rund(x + i * segB + 2, y + 2, segB - 4, 12, 6f, Farben.FLAECHE_HELL);
            }
            z.textMitte(st.name, x + i * segB + segB / 2, y + 4, an ? Farben.TEXT : Farben.TEXT_GRAU);
            z.klickbar(x + i * segB, y, segB, 16, () -> neu(st));
        }
        y += 22;

        // Leiste: Minen übrig, Modus, Zeit
        z.text("✸ " + spiel.restMinen(), x + 2, y + 4, 0xFFFF5A5A);
        long sek = spiel.sekunden(jetzt);
        z.textRechts(String.format("%03d", sek), x + b - 2, y + 4, Farben.TEXT);
        int mb = 86;
        int mx = x + (b - mb) / 2;
        z.rund(mx, y, mb, 16, 8f, Farben.FLAECHE);
        float t = Bausteine.animiert("mines:modus", fahnenModus ? 1f : 0f, 16f);
        z.rund(mx + 2 + t * (mb / 2f - 2), y + 2, mb / 2f - 2, 12, 6f, fahnenModus ? 0xFFB03A3A : Farben.FLAECHE_HELL);
        z.textMitte("Graben", mx + mb / 4, y + 4, fahnenModus ? Farben.TEXT_GRAU : Farben.TEXT);
        z.textMitte("Fahne", mx + 3 * mb / 4, y + 4, fahnenModus ? Farben.WEISS : Farben.TEXT_GRAU);
        z.klickbar(mx, y, mb, 16, () -> fahnenModus = !fahnenModus);
        y += 22;

        // Feld
        MinesweeperSpiel.Stufe st = spiel.stufe();
        int verfuegbar = z.y + z.h - y - 22;
        int zelle = Math.max(8, Math.min(b / st.spalten, verfuegbar / st.zeilen));
        int fb = zelle * st.spalten;
        int fx = z.x + (z.b - fb) / 2;
        boolean vorbei = spiel.vorbei();
        for (int r = 0; r < st.zeilen; r++) {
            for (int c = 0; c < st.spalten; c++) {
                int cx = fx + c * zelle;
                int cy = y + r * zelle;
                zelle(z, r, c, cx, cy, zelle);
                if (!vorbei) {
                    final int rr = r;
                    final int cc = c;
                    z.klickbar(cx, cy, zelle, zelle, () -> tippen(rr, cc));
                }
            }
        }
        int unten = y + zelle * st.zeilen + 6;
        int best = Bestwerte.wert(schluessel(st));
        z.textMitte(best < 0 ? "Bestzeit –" : "Bestzeit " + best + " s", z.x + z.b / 2, unten, 0xFFFFC83D);

        if (vorbei) {
            if (vorbeiSeit == 0) {
                vorbeiSeit = jetzt;
                neuerRekord = spiel.zustand() == MinesweeperSpiel.Zustand.GEWONNEN
                        && Bestwerte.niedriger(schluessel(st), (int) spiel.sekunden(jetzt));
            }
            ergebnis(z, z.x + z.b / 2, y + zelle * st.zeilen / 2 - 46, jetzt);
        }
    }

    private void zelle(Zeichner z, int r, int c, int x, int y, int g) {
        boolean offen = spiel.offen(r, c);
        boolean vorbei = spiel.vorbei();
        boolean zeigeMine = spiel.mine(r, c) && (offen || (vorbei && spiel.zustand() == MinesweeperSpiel.Zustand.VERLOREN));
        if (!offen && !zeigeMine) {
            z.rechteck(x, y, g, g, ZU_DUNKEL);
            z.rechteck(x, y, g - 1, g - 1, ZU_HELL);
            z.rechteck(x + 1, y + 1, g - 2, g - 2, ZU);
            if (spiel.fahne(r, c)) {
                fahne(z, x, y, g, vorbei && !spiel.mine(r, c));
            }
            return;
        }
        boolean ausloeser = spiel.ausloeser() == r * spiel.stufe().spalten + c;
        z.rechteck(x, y, g, g, ausloeser ? 0xFFB03A3A : OFFEN);
        z.rechteck(x, y, g, 1, 0xFF15171C);
        z.rechteck(x, y, 1, g, 0xFF15171C);
        if (zeigeMine) {
            mine(z, x, y, g);
            return;
        }
        int n = spiel.zahl(r, c);
        if (n > 0) {
            float skala = Math.max(0.8f, Math.min(1.4f, g / 12f));
            int w = Math.round(z.font.width(String.valueOf(n)) * skala);
            Bausteine.textSkaliert(z, String.valueOf(n), x + (g - w) / 2 + 1, y + Math.round((g - 8 * skala) / 2) + 1,
                    skala, ZAHL_FARBE[n]);
        }
    }

    private static void fahne(Zeichner z, int x, int y, int g, boolean falsch) {
        float m = g / 16f;
        z.rund(x + 7 * m, y + 3 * m, 1.5f * m, 10 * m, 0f, 0xFFDADADA);
        z.rund(x + 3 * m, y + 3 * m, 5 * m, 5 * m, 1f, 0xFFFF453A);
        z.rund(x + 4.5f * m, y + 12 * m, 6 * m, 1.5f * m, 0.5f, 0xFFDADADA);
        if (falsch) {
            z.rund(x + 2 * m, y + 7 * m, 12 * m, 2 * m, 1f, 0xFFFFD60A);
        }
    }

    private static void mine(Zeichner z, int x, int y, int g) {
        float cx = x + g / 2f;
        float cy = y + g / 2f;
        float r = g * 0.26f;
        z.rund(cx - r * 1.6f, cy - 0.6f, r * 3.2f, 1.2f, 0f, 0xFF101010);
        z.rund(cx - 0.6f, cy - r * 1.6f, 1.2f, r * 3.2f, 0f, 0xFF101010);
        z.kreis(cx, cy, r, 0xFF101010);
        z.kreis(cx - r * 0.35f, cy - r * 0.35f, r * 0.3f, 0xFFBFBFBF);
    }

    private void tippen(int r, int c) {
        long jetzt = System.currentTimeMillis();
        if (fahnenModus && !spiel.offen(r, c)) {
            spiel.fahneUmschalten(r, c);
        } else {
            spiel.aufdecken(r, c, jetzt);
        }
    }

    private void ergebnis(Zeichner z, int cx, int y, long jetzt) {
        float t = Bausteine.einblenden(vorbeiSeit, 400);
        int a = (int) (255 * t);
        boolean gewonnen = spiel.zustand() == MinesweeperSpiel.Zustand.GEWONNEN;
        z.rund(cx - 65, y, 130, 92, 12f, Farben.mitAlpha(0xFF1C1C1E, (int) (0xF0 * t)));
        String titel = gewonnen ? (neuerRekord ? "Neue Bestzeit!" : "Gewonnen!") : "Boom!";
        mitte(z, titel, cx, y + 10, 1.4f, Farben.mitAlpha(gewonnen ? 0xFFFFC83D : 0xFFFF5A5A, a));
        mitte(z, gewonnen ? spiel.sekunden(jetzt) + " Sekunden" : "Auf eine Mine getreten", cx, y + 32, 1f,
                Farben.mitAlpha(Farben.WEISS, a));
        if (t > 0.6f) {
            z.knopf(cx - 45, y + 58, 90, 18, "Nochmal", Farben.BLAU, () -> neu(spiel.stufe()));
        }
    }

    private void neu(MinesweeperSpiel.Stufe s) {
        spiel.neuStarten(s);
        vorbeiSeit = 0;
        neuerRekord = false;
        fahnenModus = false;
    }

    private static void mitte(Zeichner z, String text, int cx, int y, float skala, int farbe) {
        int w = Math.round(z.font.width(text) * skala);
        Bausteine.textSkaliert(z, text, cx - w / 2, y, skala, farbe);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (taste == GLFW.GLFW_KEY_F) {
            fahnenModus = !fahnenModus;
            return true;
        }
        return false;
    }

    /** Für Tests. */
    public MinesweeperSpiel spiel() {
        return spiel;
    }

    /** Für Tests. */
    public void testTippen(int r, int c, boolean fahne) {
        fahnenModus = fahne;
        tippen(r, c);
    }
}
