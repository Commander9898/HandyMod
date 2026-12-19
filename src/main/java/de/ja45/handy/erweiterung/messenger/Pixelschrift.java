package de.ja45.handy.erweiterung.messenger;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Minecraft-Schrift auf ein Pixelfeld schreiben (für Text auf gespeicherten Fotos). Nutzt font/ascii.png;
 * Umlaute werden aus dem Grundbuchstaben plus zwei Punkten gebaut.
 */
final class Pixelschrift {
    private static int[] glyphen;
    private static final int[] BREITE = new int[256];

    private Pixelschrift() {
    }

    private static synchronized void laden() {
        if (glyphen != null) {
            return;
        }
        glyphen = new int[128 * 128];
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(Identifier.withDefaultNamespace("textures/font/ascii.png"));
                NativeImage img = NativeImage.read(in)) {
            int s = img.getWidth() / 16; // Zellgröße (8 bei Standard-Ressourcen)
            for (int y = 0; y < 128; y++) {
                for (int x = 0; x < 128; x++) {
                    int a = (img.getPixel(x * s / 8, y * s / 8) >>> 24);
                    glyphen[y * 128 + x] = a > 127 ? 1 : 0;
                }
            }
        } catch (Exception e) {
            // ohne Schrift bleibt glyphen leer
        }
        for (int c = 0; c < 256; c++) {
            int gx = (c % 16) * 8;
            int gy = (c / 16) * 8;
            int rechts = -1;
            for (int x = 0; x < 8; x++) {
                for (int y = 0; y < 8; y++) {
                    if (glyphen[(gy + y) * 128 + gx + x] != 0) {
                        rechts = Math.max(rechts, x);
                    }
                }
            }
            BREITE[c] = c == ' ' ? 4 : rechts + 2;
        }
    }

    private static char basis(char c) {
        return switch (c) {
            case 'ä' -> 'a';
            case 'ö' -> 'o';
            case 'ü' -> 'u';
            case 'Ä' -> 'A';
            case 'Ö' -> 'O';
            case 'Ü' -> 'U';
            default -> c < 256 ? c : '?';
        };
    }

    /** Zeichen, die es in ascii.png nicht gibt, ersetzen. */
    static String normal(String t) {
        return t.replace("ß", "ss").replace("·", "-").replace("–", "-").replace("„", "\"").replace("“", "\"").replace("…", "...");
    }

    static int breite(String text, int skala) {
        laden();
        text = normal(text);
        int w = 0;
        for (char c : text.toCharArray()) {
            w += Math.max(1, BREITE[basis(c) & 0xFF]) * skala;
        }
        return Math.max(0, w - skala);
    }

    /** Schreibt {@code text} ab (x, y) mit Schatten. */
    static void schreiben(int[] bild, int bb, int bh, String text, int x, int y, int skala, int farbe) {
        laden();
        text = normal(text);
        zeichnen(bild, bb, bh, text, x + skala, y + skala, skala, 0xFF3F3F3F);
        zeichnen(bild, bb, bh, text, x, y, skala, farbe);
    }

    private static void zeichnen(int[] bild, int bb, int bh, String text, int x, int y, int skala, int farbe) {
        int cx = x;
        for (char ch : text.toCharArray()) {
            char b = basis(ch);
            int c = b & 0xFF;
            int gx = (c % 16) * 8;
            int gy = (c / 16) * 8;
            boolean umlaut = b != ch;
            for (int py = 0; py < 8; py++) {
                for (int px = 0; px < 8; px++) {
                    boolean an = glyphen[(gy + py) * 128 + gx + px] != 0;
                    if (umlaut && Character.isLowerCase(ch) && py == 1 && (px == 1 || px == 3)) {
                        // Punkte über a/o/u (die Kleinbuchstaben beginnen erst in Zeile 2)
                        an = true;
                    }
                    if (!an) {
                        continue;
                    }
                    for (int sy = 0; sy < skala; sy++) {
                        for (int sx = 0; sx < skala; sx++) {
                            int zx = cx + px * skala + sx;
                            int zy = y + py * skala + sy;
                            if (zx >= 0 && zy >= 0 && zx < bb && zy < bh) {
                                bild[zy * bb + zx] = farbe;
                            }
                        }
                    }
                }
            }
            cx += Math.max(1, BREITE[c]) * skala;
        }
    }
}
