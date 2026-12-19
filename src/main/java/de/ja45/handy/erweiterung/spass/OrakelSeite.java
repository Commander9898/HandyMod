package de.ja45.handy.erweiterung.spass;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.Random;
import net.minecraft.sounds.SoundEvents;

/** Orakel (Magische 8-Ball): Frage stellen, Kugel schütteln, Antwort lesen. */
public final class OrakelSeite implements Seite {
    static final String[] ANTWORTEN = {"Ja, ganz sicher.", "Ohne Zweifel.", "Auf jeden Fall!", "Darauf kannst du dich verlassen.",
            "So wie ich es sehe: ja.", "Sehr wahrscheinlich.", "Sieht gut aus.", "Die Zeichen sagen ja.", "Frag später nochmal.",
            "Das verrate ich dir lieber nicht.", "Kann ich jetzt nicht sagen.", "Konzentrier dich und frag nochmal.",
            "Verlass dich nicht darauf.", "Meine Antwort ist nein.", "Meine Quellen sagen nein.", "Sieht nicht so gut aus.",
            "Sehr zweifelhaft.", "Frag lieber einen Villager.", "Nur wenn du vorher Diamanten findest.", "Der Creeper sagt: Ssss … ja."};
    private static final Random ZUFALL = new Random();
    private final Eingabe frage = new Eingabe(60, "Stell eine Ja/Nein-Frage …");
    private static String antwort;
    private static long start;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "Orakel");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        frage.zeichnen(z, x, y, b, 18);
        z.klickbar(x, y, b, 18, () -> frage.fokus(true));
        y += 24;
        long t = System.currentTimeMillis() - start;
        boolean schuettelt = t < 900;
        int r = Math.min(70, (b - 10) / 2);
        float wackel = schuettelt ? (float) Math.sin(t / 30.0) * 8 : 0;
        float cx = z.x + z.b / 2f + wackel;
        float cy = y + r + 10;
        z.kreis(cx + 2, cy + 4, r, 0x60000000);
        z.kreis(cx, cy, r, 0xFF101014);
        z.kreis(cx - r * 0.35f, cy - r * 0.4f, r * 0.25f, 0x30FFFFFF);
        float fr = r * 0.48f;
        z.kreis(cx, cy, fr, 0xFF1A237E);
        if (schuettelt || antwort == null) {
            Bausteine.textSkaliert(z, "8", Math.round(cx - 6), Math.round(cy - 10), 2.5f, Farben.WEISS);
        } else {
            // Dreieck mit Antwort
            de.ja45.handy.erweiterung.musik.Symbole.dreieck(z, cx, cy + 2, fr * 1.5f, false, 0xFF283593);
        }
        y += 2 * r + 24;
        if (!schuettelt && antwort != null) {
            Bausteine.karte(z, x, y, b, 30);
            z.textMitte(z.gekuerzt(antwort, b - 8), z.x + z.b / 2, y + 11, 0xFF64B5F6);
        } else if (schuettelt) {
            z.textMitte("…", z.x + z.b / 2, y + 11, Farben.TEXT_GRAU);
        }
        int ky = z.y + z.h - 40;
        Bausteine.karte(z, x, ky, b, 22, 0xFF3949AB);
        z.textMitte("Kugel schütteln", x + b / 2, ky + 7, Farben.WEISS);
        z.klickbar(x, ky, b, 22, OrakelSeite::schuetteln);
        z.klickbar(Math.round(cx - r), Math.round(cy - r), 2 * r, 2 * r, OrakelSeite::schuetteln);
    }

    static void schuetteln() {
        if (System.currentTimeMillis() - start < 900) {
            return;
        }
        start = System.currentTimeMillis();
        antwort = ANTWORTEN[ZUFALL.nextInt(ANTWORTEN.length)];
        Spass.ton(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f);
    }

    /** Für Tests. */
    public static String testFragen() {
        start = 0;
        schuetteln();
        start = 0;
        return antwort;
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (frage.fokus() && (taste == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || taste == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
            frage.fokus(false);
            schuetteln();
            return true;
        }
        return frage.fokus() && frage.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return frage.fokus() && frage.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return frage.fokus();
    }

    @Override
    public void fokusLoesen() {
        frage.fokus(false);
    }
}
