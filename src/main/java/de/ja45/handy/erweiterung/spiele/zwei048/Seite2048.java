package de.ja45.handy.erweiterung.spiele.zwei048;

import de.ja45.handy.erweiterung.spiele.zwei048.Spiel2048.Bewegung;
import de.ja45.handy.erweiterung.spiele.zwei048.Spiel2048.Richtung;
import de.ja45.handy.erweiterung.storage.JsonDatei;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.TastenSpiel;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Path;
import java.util.Random;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** 2048: mit Pfeiltasten/WASD oder durch Ziehen mit der Maus. Der Spielstand bleibt gespeichert. */
public final class Seite2048 implements TastenSpiel {
    private static final long RUTSCHEN_MS = 110;
    private static JsonDatei<Spiel2048.Daten> datei;
    private static final Spiel2048 SPIEL = new Spiel2048(new Random());
    private static long zugZeit;
    private static boolean neuFrage;
    private boolean gedrueckt;
    private boolean zug;
    private int startX;
    private int startY;

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("zweitausend.json"), Spiel2048.Daten.class, Spiel2048.Daten::new);
        SPIEL.laden(datei.laden());
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "2048");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int kb = (b - 4) / 2;
        kasten(z, x, y, kb, "Punkte", SPIEL.punkte());
        kasten(z, x + kb + 4, y, kb, "Rekord", SPIEL.rekord());
        y += 32;
        int g = Math.min(b, z.y + z.h - 60 - y);
        int bx = x + (b - g) / 2;
        wischen(z, bx, y, g);
        z.rund(bx, y, g, g, 8f, 0xFF8F7F70);
        float l = g * 0.026f;
        float f = (g - l * (Spiel2048.N + 1)) / Spiel2048.N;
        for (int i = 0; i < Spiel2048.N * Spiel2048.N; i++) {
            z.rund(bx + l + i % 4 * (f + l), y + l + i / 4 * (f + l), f, f, 5f, 0xFFA59586);
        }
        float t = Math.min(1f, (System.currentTimeMillis() - zugZeit) / (float) RUTSCHEN_MS);
        if (t < 1f) {
            // Steine rutschen gerade
            for (Bewegung m : SPIEL.bewegungen()) {
                float sx = m.von() % 4 + (m.nach() % 4 - m.von() % 4) * t;
                float sy = m.von() / 4 + (m.nach() / 4 - m.von() / 4) * t;
                stein(z, bx + l + sx * (f + l), y + l + sy * (f + l), f, m.wert(), 1f);
            }
        } else {
            float auf = Math.min(1f, (System.currentTimeMillis() - zugZeit - RUTSCHEN_MS) / 90f);
            for (int i = 0; i < Spiel2048.N * Spiel2048.N; i++) {
                if (SPIEL.feld(i) != 0) {
                    stein(z, bx + l + i % 4 * (f + l), y + l + i / 4 * (f + l), f, SPIEL.feld(i), i == SPIEL.neuesFeld() ? 0.3f + 0.7f * auf : 1f);
                }
            }
        }
        boolean vorbei = SPIEL.vorbei() && t >= 1f;
        if (vorbei) {
            z.rund(bx, y, g, g, 8f, 0xB0201810);
            z.textKleinMitte("Kein Zug mehr", bx + g / 2, y + g / 2 - 14, 1.4f, Farben.WEISS);
            z.textMitte(SPIEL.punkte() > 0 && SPIEL.punkte() == SPIEL.rekord() ? "Neuer Rekord!" : SPIEL.punkte() + " Punkte", bx + g / 2,
                    y + g / 2 + 4, 0xFFFFD60A);
        }
        y += g + 8;
        if (SPIEL.geradeGeschafft()) {
            z.textMitte("2048 geschafft!", z.x + z.b / 2, y, 0xFFFFD60A);
        } else {
            z.textMitte("Pfeiltasten oder ziehen", z.x + z.b / 2, y, Farben.TEXT_GRAU);
        }
        y += 13;
        Bausteine.karte(z, x, y, b, 18, vorbei ? Farben.BLAU : neuFrage ? Farben.ROT : Farben.FLAECHE);
        z.textMitte(vorbei ? "Nochmal" : neuFrage ? "Wirklich neu anfangen?" : "Neues Spiel", x + b / 2, y + 5, Farben.WEISS);
        z.klickbar(x, y, b, 18, () -> {
            if (SPIEL.vorbei() || neuFrage) {
                SPIEL.neuStarten();
                neuFrage = false;
                speichern();
            } else {
                neuFrage = true;
            }
        });
    }

    private static void kasten(Zeichner z, int x, int y, int b, String titel, int wert) {
        Bausteine.karte(z, x, y, b, 26);
        z.textKleinMitte(titel, x + b / 2, y + 4, 0.75f, Farben.TEXT_GRAU);
        z.textMitte(String.valueOf(wert), x + b / 2, y + 14, Farben.TEXT);
    }

    static int farbe(int wert) {
        return switch (wert) {
            case 2 -> 0xFFEEE4DA;
            case 4 -> 0xFFEDE0C8;
            case 8 -> 0xFFF2B179;
            case 16 -> 0xFFF59563;
            case 32 -> 0xFFF67C5F;
            case 64 -> 0xFFF65E3B;
            case 128 -> 0xFFEDCF72;
            case 256 -> 0xFFEDCC61;
            case 512 -> 0xFFEDC850;
            case 1024 -> 0xFFEDC53F;
            case 2048 -> 0xFFEDC22E;
            default -> 0xFF3C3A32;
        };
    }

    private static void stein(Zeichner z, float x, float y, float g, int wert, float groesse) {
        float s = g * groesse;
        float px = x + (g - s) / 2;
        float py = y + (g - s) / 2;
        z.rund(px, py, s, s, 5f * groesse, farbe(wert));
        String t = String.valueOf(wert);
        float skala = Math.min(1.8f, (g - 6) / z.font.width(t)) * groesse;
        int w = Math.round(z.font.width(t) * skala);
        Bausteine.textSkaliert(z, t, Math.round(x + g / 2 - w / 2f), Math.round(y + g / 2 - 3.8f * skala), skala, wert <= 4 ? 0xFF776E65 : Farben.WEISS);
    }

    /** Mit gedrückter Maustaste in eine Richtung ziehen (wie Wischen). */
    private void wischen(Zeichner z, int x, int y, int g) {
        boolean unten = GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean gueltig = z.mausX >= 0 && z.mausY >= 0;
        if (unten && !gedrueckt) {
            zug = gueltig && z.ueber(x, y, g, g);
            startX = z.mausX;
            startY = z.mausY;
        }
        if (unten && zug && gueltig) {
            int dx = z.mausX - startX;
            int dy = z.mausY - startY;
            if (Math.max(Math.abs(dx), Math.abs(dy)) > 14) {
                zug = false; // ein Wisch = ein Zug
                ziehen(Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? Richtung.RECHTS : Richtung.LINKS) : dy > 0 ? Richtung.RUNTER : Richtung.HOCH);
            }
        }
        gedrueckt = unten;
    }

    static void ziehen(Richtung r) {
        neuFrage = false;
        if (SPIEL.ziehen(r)) {
            zugZeit = System.currentTimeMillis();
            speichern();
        }
    }

    private static void speichern() {
        if (datei != null) {
            datei.speichern(SPIEL.speichern());
        }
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
        if (r == null) {
            return false;
        }
        ziehen(r);
        return true;
    }

    /** Für Tests. */
    public static Spiel2048 spiel() {
        return SPIEL;
    }
}
