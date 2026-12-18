package de.ja45.handy.erweiterung.werkzeuge.uhr;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;

/** Wecker anlegen oder bearbeiten. */
public final class WeckerSeite implements Seite {
    private static final int ORANGE = 0xFFFF9F0A;
    private final Wecker original;
    private boolean spielzeit;
    private int stunde;
    private int minute;
    private String name;
    private long loeschenBis;

    public WeckerSeite(Wecker w) {
        original = w;
        spielzeit = w == null || w.spielzeit;
        stunde = w == null ? 18 : w.stunde;
        minute = w == null ? 0 : w.minute;
        name = w == null ? "" : w.name;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, original == null ? "Neuer Wecker" : "Wecker");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        // Art
        int hb = b / 2;
        z.rund(x, y, b, 16, 8f, Farben.FLAECHE);
        z.rund(x + 2 + (spielzeit ? 0 : hb), y + 2, hb - 4, 12, 6f, Farben.FLAECHE_HELL);
        z.textMitte("Spielzeit", x + hb / 2, y + 4, spielzeit ? Farben.TEXT : Farben.TEXT_GRAU);
        z.textMitte("Echte Zeit", x + hb + hb / 2, y + 4, spielzeit ? Farben.TEXT_GRAU : Farben.TEXT);
        z.klickbar(x, y, hb, 16, () -> spielzeit = true);
        z.klickbar(x + hb, y, hb, 16, () -> spielzeit = false);
        y += 24;
        // Uhrzeit mit Pfeilen
        String zeit = String.format("%d:%02d", stunde, minute);
        float skala = 3f;
        int tb = Math.round(z.font.width(zeit) * skala);
        int mitte = z.x + z.b / 2;
        Bausteine.textSkaliert(z, zeit, mitte - tb / 2, y + 14, skala, Farben.WEISS);
        int sx = mitte - tb / 2;
        int mx = mitte + tb / 2 - 2;
        pfeil(z, sx + 6, y + 2, true, () -> { stunde = (stunde + 1) % 24; name = ""; });
        pfeil(z, sx + 6, y + 44, false, () -> { stunde = (stunde + 23) % 24; name = ""; });
        pfeil(z, mx - 10, y + 2, true, () -> { minute = (minute + 5) % 60; name = ""; });
        pfeil(z, mx - 10, y + 44, false, () -> { minute = (minute + 55) % 60; name = ""; });
        y += 58;
        if (spielzeit) {
            y = Bausteine.abschnitt(z, "Schnell wählen", y);
            int px = x;
            int py = y;
            String[][] vor = {{"Morgen", "6", "0"}, {"Mittag", "12", "0"}, {"Abend", "18", "0"}, {"Nacht", "19", "0"}, {"Mitternacht", "0", "0"}};
            for (String[] v : vor) {
                int w = Bausteine.pillenBreite(z, v[0]);
                if (px + w > x + b) {
                    px = x;
                    py += 18;
                }
                final int h = Integer.parseInt(v[1]);
                final int m = Integer.parseInt(v[2]);
                final String n = v[0];
                boolean an = stunde == h && minute == m;
                Bausteine.pille(z, px, py, v[0], an ? ORANGE : Farben.FLAECHE, an ? Farben.WEISS : Farben.TEXT, () -> {
                    stunde = h;
                    minute = m;
                    name = n;
                });
                px += w + 4;
            }
            y = py + 20;
            y = Bausteine.absatz(z, "Minecraft-Zeit: 6:00 Sonnenaufgang, 18:00 Sonnenuntergang. Ein Tag dauert 20 echte Minuten.",
                    x + 4, y, b - 8, Farben.TEXT_GRAU) + 4;
        }
        Bausteine.karte(z, x, y, b, 18, ORANGE);
        z.textMitte("Sichern", x + b / 2, y + 5, Farben.WEISS);
        z.klickbar(x, y, b, 18, this::sichern);
        y += 22;
        if (original != null) {
            boolean best = System.currentTimeMillis() < loeschenBis;
            Bausteine.karte(z, x, y, b, 18);
            z.textMitte(best ? "Nochmal tippen" : "Wecker löschen", x + b / 2, y + 5, Farben.ROT);
            z.klickbar(x, y, b, 18, () -> {
                if (System.currentTimeMillis() < loeschenBis) {
                    Uhr.entfernen(original);
                    HandyIntegration.zurueck();
                } else {
                    loeschenBis = System.currentTimeMillis() + 3000;
                }
            });
        }
    }

    private static void pfeil(Zeichner z, int cx, int y, boolean hoch, Runnable aktion) {
        for (int i = -4; i <= 4; i++) {
            float dy = (4 - Math.abs(i)) * 0.8f;
            z.kreis(cx + i * 1.2f, y + 4 + (hoch ? -dy : dy) + (hoch ? 3 : -3), 1f, 0xFFFF9F0A);
        }
        z.klickbar(cx - 10, y - 2, 20, 14, aktion);
    }

    private void sichern() {
        if (original != null) {
            Uhr.entfernen(original);
        }
        Uhr.hinzufuegen(new Wecker(spielzeit, stunde, minute, spielzeit ? name : ""));
        HandyIntegration.zurueck();
    }

    /** Für Tests. */
    public void testSetzen(boolean spiel, int h, int m) {
        spielzeit = spiel;
        stunde = h;
        minute = m;
        sichern();
    }
}
