package de.ja45.handy.erweiterung.messenger.leitung;

/** Welche Bildgröße und wie viele Bilder pro Sekunde passen gerade? */
public final class Stufen {
    /** Hochformat 9:16, alles Vielfache von 16. */
    public static final int[][] GROESSE = {{144, 256}, {288, 512}, {432, 768}, {576, 1024}, {720, 1280}};
    public static final int SPAREN = 0;
    public static final int AUTO = 1;
    public static final int SCHARF = 2;

    private static final int[][] AB_KBIT = {
        {0, 200, 600, 9999, 9999}, // Sparen
        {0, 200, 550, 1400, 2600}, // Automatisch: erst flüssig, dann scharf
        {0, 140, 380, 800, 1500}, // Scharf
    };

    /** Stufe 1–5 und Bilder pro Sekunde. */
    public record Wahl(int stufe, int fps) {
        public int breite() {
            return GROESSE[stufe - 1][0];
        }

        public int hoehe() {
            return GROESSE[stufe - 1][1];
        }
    }

    private Stufen() {
    }

    /** Höchste Datenrate in kbit/s, die ein Modus benutzt. */
    public static int max(int modus, boolean direkt) {
        return switch (modus) {
            case SPAREN -> direkt ? 600 : 350;
            case SCHARF -> direkt ? 8000 : 900;
            default -> direkt ? 6500 : 900;
        };
    }

    /**
     * @param kbit      erlaubte Datenrate
     * @param msJeMio   Rechenzeit fürs Kodieren je Million Pixel (0 = noch unbekannt)
     * @param quelle    Breite des Kamerabilds in Pixeln (nie künstlich vergrößern)
     * @param wunsch    höchste Stufe, die beim Empfänger noch etwas bringt
     * @param spielFps  wie flüssig Minecraft gerade läuft
     * @param bisher    bisherige Wahl oder null; hoch geht es erst mit etwas Reserve, sonst springt das Bild ständig
     */
    public static Wahl waehlen(int modus, int kbit, double msJeMio, int quelle, int wunsch, int spielFps, Wahl bisher) {
        int m = Math.max(0, Math.min(2, modus));
        int stufe = 1;
        for (int i = 2; i <= 5; i++) {
            double ab = AB_KBIT[m][i - 1] * (bisher != null && i > bisher.stufe() ? 1.15 : 0.9);
            if (kbit >= ab && GROESSE[i - 1][0] <= quelle * 1.06) {
                stufe = i;
            }
        }
        stufe = Math.max(1, Math.min(stufe, wunsch));
        boolean war60 = bisher != null && bisher.fps() > 30;
        int fps;
        if (m == SPAREN) {
            fps = kbit >= 180 ? 30 : 20;
        } else if (m == SCHARF) {
            fps = 30;
        } else {
            fps = kbit >= (war60 ? 1000 : 1300) ? 60 : kbit >= 200 ? 30 : 20;
        }
        // Minecraft selbst geht vor: läuft es zäh, gibt es weniger Kamerabilder
        if (spielFps > 0) {
            if (spielFps < (war60 ? 60 : 80)) {
                fps = Math.min(fps, 30);
            }
            if (spielFps < 28) {
                fps = Math.min(fps, Math.max(10, spielFps * 2 / 3));
            }
        }
        if (msJeMio > 0) {
            if (fps > 30 && zuLangsam(msJeMio, stufe, fps)) {
                fps = zuLangsam(msJeMio, stufe, 45) ? 30 : 45;
            }
            while (stufe > 2 && zuLangsam(msJeMio, stufe, fps)) {
                stufe--;
            }
            while (fps > 12 && zuLangsam(msJeMio, stufe, fps)) {
                fps -= 5;
            }
        }
        return new Wahl(stufe, fps);
    }

    private static boolean zuLangsam(double msJeMio, int stufe, int fps) {
        int[] g = GROESSE[stufe - 1];
        return g[0] * g[1] / 1e6 * msJeMio > 1000.0 / fps * 0.7;
    }

    /** Kleinste Stufe, die eine Fläche mit {@code hoehe} echten Bildschirmpixeln noch scharf füllt. */
    public static int fuerHoehe(int hoehe) {
        for (int i = 0; i < 5; i++) {
            if (GROESSE[i][1] >= hoehe * 0.85) {
                return i + 1;
            }
        }
        return 5;
    }

    /** Kurzer Name für die Anzeige. */
    public static String name(int hoehe) {
        return hoehe >= 1280 ? "HD" : hoehe >= 1024 ? "Sehr gut" : hoehe >= 768 ? "Gut" : hoehe >= 512 ? "Mittel" : "Niedrig";
    }
}
