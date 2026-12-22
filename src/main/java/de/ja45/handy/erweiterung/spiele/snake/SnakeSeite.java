package de.ja45.handy.erweiterung.spiele.snake;

import de.ja45.handy.erweiterung.spiele.Bestwerte;
import de.ja45.handy.erweiterung.spiele.snake.SnakeSpiel.Richtung;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.TastenSpiel;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;
import java.util.Random;
import org.lwjgl.glfw.GLFW;

/** Snake: mit Pfeiltasten/WASD oder dem Steuerkreuz unten. Macht Pause, wenn man die App verlässt. */
public final class SnakeSeite implements TastenSpiel {
    private static final String REKORD = "snake";
    private static final SnakeSpiel SPIEL = new SnakeSpiel(new Random());
    private static long letztesBild;
    private static boolean gewertet;
    private static boolean neuerRekord;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        long jetzt = System.currentTimeMillis();
        if (jetzt - letztesBild > 500) {
            SPIEL.pause(); // App war nicht zu sehen
        }
        letztesBild = jetzt;
        SPIEL.tick(jetzt);
        if (SPIEL.vorbei() && !gewertet) {
            gewertet = true;
            neuerRekord = SPIEL.punkte() > 0 && Bestwerte.hoeher(REKORD, SPIEL.punkte());
        }
        int y = Bausteine.seite(z, "Snake");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        z.text("Äpfel: " + SPIEL.punkte(), x + 2, y, Farben.TEXT);
        z.textRechts("Rekord: " + Math.max(0, Bestwerte.wert(REKORD)), x + b - 2, y, Farben.TEXT_GRAU);
        y += 13;
        // Feld: so groß wie möglich, aber mit Platz fürs Steuerkreuz
        int kreuz = 60;
        float g = Math.min(b / (float) SnakeSpiel.SPALTEN, (z.y + z.h - 14 - kreuz - y) / (float) SnakeSpiel.ZEILEN);
        int fb = Math.round(g * SnakeSpiel.SPALTEN);
        int fh = Math.round(g * SnakeSpiel.ZEILEN);
        int fx = x + (b - fb) / 2;
        z.rund(fx - 2, y - 2, fb + 4, fh + 4, 5f, 0xFF2D5A1E);
        z.rund(fx, y, fb, fh, 0f, 0xFF8CCB4B);
        for (int r = 0; r < SnakeSpiel.ZEILEN; r++) {
            for (int s = (r + 1) % 2; s < SnakeSpiel.SPALTEN; s += 2) {
                z.rund(fx + s * g, y + r * g, g, g, 0f, 0xFF82C143);
            }
        }
        // Apfel
        if (SPIEL.apfel() >= 0) {
            float ax = fx + (SPIEL.apfel() % SnakeSpiel.SPALTEN + 0.5f) * g;
            float ay = y + (SPIEL.apfel() / SnakeSpiel.SPALTEN + 0.5f) * g;
            z.kreis(ax, ay, g * 0.38f, 0xFFD93030);
            z.kreis(ax - g * 0.12f, ay - g * 0.12f, g * 0.1f, 0xC0FFFFFF);
            z.rund(ax - 0.4f, ay - g * 0.55f, 1, g * 0.25f, 0f, 0xFF5B3A1A);
        }
        // Schlange: Kreise und Verbindungen dazwischen, damit sie wie ein Stück aussieht
        List<Integer> l = SPIEL.schlange();
        for (int i = l.size() - 1; i >= 0; i--) {
            float cx = fx + (l.get(i) % SnakeSpiel.SPALTEN + 0.5f) * g;
            float cy = y + (l.get(i) / SnakeSpiel.SPALTEN + 0.5f) * g;
            float r = g * (i == 0 ? 0.48f : 0.4f);
            int farbe = SPIEL.vorbei() && SPIEL.zustand() != SnakeSpiel.Zustand.GEWONNEN ? 0xFF6E7F73 : i % 2 == 0 ? 0xFF2E7DD1 : 0xFF3B8FE8;
            if (i > 0) {
                float vx = fx + (l.get(i - 1) % SnakeSpiel.SPALTEN + 0.5f) * g;
                float vy = y + (l.get(i - 1) / SnakeSpiel.SPALTEN + 0.5f) * g;
                z.rund(Math.min(cx, vx) - r, Math.min(cy, vy) - r, Math.abs(cx - vx) + 2 * r, Math.abs(cy - vy) + 2 * r, r, farbe);
            } else {
                z.kreis(cx, cy, r, farbe);
                augen(z, cx, cy, g);
            }
        }
        if (SPIEL.zustand() != SnakeSpiel.Zustand.LAEUFT) {
            hinweis(z, fx, y, fb, fh);
        }
        steuerkreuz(z, z.x + z.b / 2, y + fh + 8, z.y + z.h - 14);
    }

    private static void augen(Zeichner z, float cx, float cy, float g) {
        Richtung r = SPIEL.richtung();
        for (int i = -1; i <= 1; i += 2) {
            float ex = cx + r.dx * g * 0.14f + (r.dx == 0 ? i * g * 0.2f : 0);
            float ey = cy + r.dy * g * 0.14f + (r.dy == 0 ? i * g * 0.2f : 0);
            z.kreis(ex, ey, g * 0.14f, Farben.WEISS);
            z.kreis(ex + r.dx * 0.5f, ey + r.dy * 0.5f, g * 0.07f, 0xFF000000);
        }
    }

    private void hinweis(Zeichner z, int x, int y, int b, int h) {
        String titel = switch (SPIEL.zustand()) {
            case BEREIT -> "Los geht's!";
            case PAUSE -> "Pause";
            case GEWONNEN -> "Alles voll – gewonnen!";
            default -> neuerRekord ? "Neuer Rekord!" : "Vorbei";
        };
        String unter = SPIEL.vorbei() ? SPIEL.punkte() + (SPIEL.punkte() == 1 ? " Apfel" : " Äpfel") : "Pfeiltasten oder tippen";
        int w = Math.min(b - 8, Math.max(SPIEL.vorbei() ? 66 : 0, Math.max(z.font.width(unter), z.font.width(titel))) + 24);
        int kh = SPIEL.vorbei() ? 56 : 36;
        int kx = x + (b - w) / 2;
        int ky = SPIEL.vorbei() ? y + (h - kh) / 2 : y + h / 4 - kh / 2; // am Anfang liegt die Schlange in der Mitte
        z.rund(kx, ky, w, kh, 9f, 0xE0101418);
        z.textMitte(titel, x + b / 2, ky + 8, neuerRekord && SPIEL.vorbei() ? 0xFFFFD60A : Farben.WEISS);
        z.textMitte(z.gekuerzt(unter, w - 8), x + b / 2, ky + 20, 0xFFB0B8C4);
        if (SPIEL.vorbei()) {
            z.rund(kx + 12, ky + 34, w - 24, 16, 8f, Farben.BLAU);
            z.textMitte("Nochmal", x + b / 2, ky + 38, Farben.WEISS);
            z.klickbar(kx + 12, ky + 34, w - 24, 16, SnakeSeite::nochmal);
        }
    }

    private static void steuerkreuz(Zeichner z, int cx, int y, int unten) {
        int g = Math.max(19, Math.min(28, (unten - y - 4) / 2));
        knopf(z, cx - g / 2, y, g, "▲", Richtung.HOCH);
        knopf(z, cx - g / 2 - g - 2, y + g + 2, g, "◀", Richtung.LINKS);
        knopf(z, cx - g / 2, y + g + 2, g, "▼", Richtung.RUNTER);
        knopf(z, cx - g / 2 + g + 2, y + g + 2, g, "▶", Richtung.RECHTS);
    }

    private static void knopf(Zeichner z, int x, int y, int g, String zeichen, Richtung r) {
        z.rund(x, y, g, g, 5f, z.ueber(x, y, g, g) ? Farben.FLAECHE_HELL : Farben.FLAECHE);
        z.textMitte(zeichen, x + g / 2, y + g / 2 - 4, Farben.TEXT);
        z.klickbar(x, y, g, g, () -> SPIEL.lenken(r, System.currentTimeMillis()));
    }

    private static void nochmal() {
        SPIEL.neuStarten();
        gewertet = false;
        neuerRekord = false;
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        Richtung r = switch (taste) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> Richtung.HOCH;
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> Richtung.RUNTER;
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> Richtung.LINKS;
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> Richtung.RECHTS;
            default -> null;
        };
        if (r != null) {
            SPIEL.lenken(r, System.currentTimeMillis());
            return true;
        }
        if (taste == GLFW.GLFW_KEY_SPACE || taste == GLFW.GLFW_KEY_ENTER) {
            if (SPIEL.vorbei()) {
                nochmal();
            } else {
                SPIEL.pause();
            }
            return true;
        }
        return false;
    }

    /** Für Tests. */
    public static SnakeSpiel spiel() {
        return SPIEL;
    }
}
