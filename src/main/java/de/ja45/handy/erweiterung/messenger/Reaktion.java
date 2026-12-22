package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.mod.ui.Zeichner;

/** Die sechs Reaktionen auf Nachrichten, als kleine Pixelbilder (9×9) – die Minecraft-Schrift kann keine bunten Emojis. */
public enum Reaktion {
    HERZ("herz", "Herz", new int[] {0xFFE0263C, 0xFFFF6B7A, 0xFF8E0F20},
            ".aa...aa.",
            "abba.aaaa",
            "abaaaaaaa",
            "aaaaaaaaa",
            "aaaaaaaaa",
            ".aaaaaaa.",
            "..aaaaa..",
            "...aaa...",
            "....a...."),
    LACHEN("lachen", "Lachen", new int[] {0xFFFFD23F, 0xFF5A3A00, 0xFF4FA8FF},
            "..aaaaa..",
            ".aaaaaaa.",
            "aabbabbaa",
            "abaabaaba",
            "caaaaaaac",
            "cabbbbbac",
            "aabbbbbaa",
            ".aabbbaa.",
            "..aaaaa.."),
    DAUMEN("daumen", "Daumen hoch", new int[] {0xFFFFC83D, 0xFFE09A1A, 0xFF2F7BE0},
            "....aa...",
            "....ab...",
            "...aab...",
            "...aaaaa.",
            "ccaaaaaab",
            "ccaaaaaa.",
            "ccaaaaaab",
            "ccaaaaaa.",
            "cc.aaaab."),
    WOW("wow", "Wow", new int[] {0xFFFFD23F, 0xFF5A3A00, 0xFFFFFFFF},
            "..aaaaa..",
            ".aaaaaaa.",
            "aabaaabaa",
            "aabaaabaa",
            "aaaaaaaaa",
            "aaaabaaaa",
            "aaabbbaaa",
            ".aabbbaa.",
            "..aaaaa.."),
    TRAURIG("traurig", "Traurig", new int[] {0xFFFFD23F, 0xFF5A3A00, 0xFF4FA8FF},
            "..aaaaa..",
            ".aaaaaaa.",
            "aabaaabaa",
            "aabaaabaa",
            "aacaaaaaa",
            "aacabbbaa",
            "aacbaaaba",
            ".aaaaaaa.",
            "..aaaaa.."),
    FEUER("feuer", "Feuer", new int[] {0xFFE8361B, 0xFFFF8A1F, 0xFFFFD23F},
            "....a....",
            "...aa....",
            "...aba..a",
            ".a.abba.a",
            ".aabbbaaa",
            "aabbcbbba",
            "abbcccbba",
            "abbcccbba",
            ".abbccba.");

    public static final int G = 9;
    public final String id;
    public final String name;
    private final int[] farben;
    private final String[] bild;

    Reaktion(String id, String name, int[] farben, String... bild) {
        this.id = id;
        this.name = name;
        this.farben = farben;
        this.bild = bild;
    }

    public static Reaktion von(String id) {
        for (Reaktion r : values()) {
            if (r.id.equals(id)) {
                return r;
            }
        }
        return null;
    }

    static String name(String id) {
        Reaktion r = von(id);
        return r == null ? "?" : r.name;
    }

    /** Zeichnet das Bild; {@code pixel}: Größe eines Bildpunkts. */
    void zeichnen(Zeichner z, float x, float y, float pixel) {
        for (int r = 0; r < bild.length; r++) {
            String zeile = bild[r];
            int s = 0;
            while (s < zeile.length()) {
                char c = zeile.charAt(s);
                int bis = s + 1;
                while (bis < zeile.length() && zeile.charAt(bis) == c) {
                    bis++; // gleiche Farbe nebeneinander in einem Stück
                }
                if (c != '.') {
                    z.rund(x + s * pixel, y + r * pixel, (bis - s) * pixel, pixel, 0f, farben[c - 'a']);
                }
                s = bis;
            }
        }
    }
}
