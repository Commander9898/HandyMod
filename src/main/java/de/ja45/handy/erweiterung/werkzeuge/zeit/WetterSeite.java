package de.ja45.handy.erweiterung.werkzeuge.zeit;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.time.LocalTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * Spielzeit, Wetter, Mondphase und Schlaf-/Monster-Hinweise. Alle Werte stammen aus den Daten,
 * die der Server dem Client ohnehin schickt (Tageszeit, Regen, Gewitter).
 */
public final class WetterSeite implements Seite {
    private final Rollbereich scroll = new Rollbereich();

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Wetter & Zeit");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            z.textMitte("Nur in einer Welt verfügbar", z.x + z.b / 2, y0 + 20, Farben.TEXT_GRAU);
            return;
        }
        int y = scroll.beginnen(z, y0);
        String dim = level.dimension().identifier().toString();
        boolean oberwelt = !level.dimensionType().hasFixedTime();
        SpielZeit zeit = new SpielZeit(level.getDayTime());
        boolean regen = level.isRaining();
        boolean gewitter = level.isThundering();

        // Himmel
        int hh = 96;
        int himmelOben;
        int himmelUnten;
        if (!oberwelt) {
            himmelOben = Navigation.NETHER.equals(dim) ? 0xFF3A0D0D : 0xFF15121F;
            himmelUnten = Navigation.NETHER.equals(dim) ? 0xFF7A2A12 : 0xFF2C2540;
        } else if (zeit.nacht()) {
            himmelOben = 0xFF050817;
            himmelUnten = 0xFF1B2448;
        } else {
            int t = zeit.tick();
            boolean daemmerung = t > 11_500 || t < 1_000;
            himmelOben = daemmerung ? 0xFF2A3D7A : 0xFF2F7BE0;
            himmelUnten = daemmerung ? 0xFFF08A4B : 0xFF8CC8FF;
        }
        if (regen && oberwelt) {
            himmelOben = Bausteine.mischen(himmelOben, 0xFF3A3F47, 0.6f);
            himmelUnten = Bausteine.mischen(himmelUnten, 0xFF5D646E, 0.6f);
        }
        z.schere(x, y, x + b, y + hh);
        for (int i = 0; i < hh; i += 2) {
            z.rechteck(x, y + i, b, 2, Bausteine.mischen(himmelOben, himmelUnten, i / (float) hh));
        }
        if (oberwelt) {
            // Sonne bzw. Mond auf einem Bogen; Tick 0 = Aufgang links, 12 000 = Untergang rechts
            boolean nachtBogen = zeit.tick() >= 12_000;
            float t = ((zeit.tick() % 12_000) / 12_000f);
            float bx = x + 10 + t * (b - 20);
            float by = y + hh - 12 - (float) Math.sin(t * Math.PI) * (hh - 34);
            if (nachtBogen) {
                for (int i = 0; i < 18; i++) {
                    int sx = x + (int) ((i * 73L + 11) % Math.max(1, b));
                    int sy = y + (int) ((i * 37L + 5) % (hh - 20));
                    z.rechteck(sx, sy, 1, 1, 0xC0FFFFFF);
                }
                mond(z, bx, by, 8, zeit.mondphase());
            } else {
                z.kreis(bx, by, 12, 0x40FFE27A);
                z.kreis(bx, by, 8, 0xFFFFD84D);
            }
            if (regen) {
                long ms = System.currentTimeMillis();
                for (int i = 0; i < 40; i++) {
                    int rx = x + (int) ((i * 53L + ms / 8) % b);
                    int ry = y + (int) ((i * 29L + ms / 4) % hh);
                    z.rechteck(rx, ry, 1, 4, 0x90A9C8FF);
                }
                if (gewitter && (ms / 120) % 23 == 0) {
                    z.rechteck(x, y, b, hh, 0x50FFFFFF);
                }
            }
        }
        z.schereAus();
        // Uhrzeit groß
        if (oberwelt) {
            Bausteine.textSkaliert(z, zeit.uhrzeit(), x + 8, y + 8, 2.2f, Farben.WEISS);
            z.text("Tag " + zeit.tag() + " · " + zeit.tageszeitName(), x + 9, y + 30, 0xE0FFFFFF);
        } else {
            Bausteine.textSkaliert(z, "--:--", x + 8, y + 8, 2.2f, Farben.WEISS);
            z.text(Navigation.dimensionName(dim) + ": keine Tageszeit", x + 9, y + 30, 0xE0FFFFFF);
        }
        y += hh + 8;

        // Wetter
        String wetter = !oberwelt ? "—" : gewitter ? "Gewitter" : regen ? "Regen / Schnee" : "Klar";
        int wetterFarbe = gewitter ? 0xFFBF5AF2 : regen ? 0xFF64D2FF : 0xFFFFD60A;
        y = zeile(z, x, y, b, "Wetter", wetter, oberwelt ? wetterFarbe : Farben.TEXT_GRAU);
        if (oberwelt) {
            String wechsel = (zeit.nacht() ? "Tag in " : "Nacht in ") + SpielZeit.dauer(zeit.ticksBisWechsel());
            y = zeile(z, x, y, b, zeit.nacht() ? "Sonnenaufgang|Aufgang" : "Sonnenuntergang|Untergang", wechsel.substring(wechsel.indexOf(" in ") + 4), Farben.TEXT);
            boolean bett = zeit.schlafenMoeglich(gewitter);
            y = zeile(z, x, y, b, "Schlafen", bett ? "möglich" : "noch nicht", bett ? Farben.GRUEN : Farben.TEXT_GRAU);
            boolean monster = zeit.monsterImFreien(regen);
            y = zeile(z, x, y, b, "Monster im Freien|Monster", monster ? "ja – Vorsicht" : "kaum", monster ? Farben.ROT : Farben.GRUEN);
            y = zeile(z, x, y, b, "Mondphase", zeit.mondphaseName(), Farben.TEXT);
        } else {
            y = Bausteine.absatz(z, Navigation.NETHER.equals(dim) ? "Im Nether gibt es weder Tag noch Wetter. Betten explodieren hier!"
                    : "Im End gibt es weder Tag noch Wetter. Betten explodieren hier!", x + 4, y, b - 8, Farben.TEXT_GRAU);
            y += 4;
        }
        LocalTime echt = LocalTime.now();
        y = zeile(z, x, y, b, "Echte Uhrzeit|Echtzeit", String.format("%d:%02d", echt.getHour(), echt.getMinute()), Farben.TEXT_GRAU);
        y = Bausteine.absatz(z, "Ein Minecraft-Tag dauert 20 Minuten. Die Wetterdauer schickt der Server nicht mit – "
                + "deshalb gibt es keine Vorhersage.", x + 4, y + 4, b - 8, Farben.mitAlpha(Farben.TEXT_GRAU, 0xB0));
        scroll.beenden(z, y + 6);
    }

    private static int zeile(Zeichner z, int x, int y, int b, String links, String rechts, int farbe) {
        Bausteine.karte(z, x, y, b, 18);
        Bausteine.linksRechts(z, links, x + 8, rechts, x + b - 8, y + 5, Farben.TEXT, farbe);
        return y + 21;
    }

    /** Mond mit Phase: Schatten-Kreis wird je nach Phase verschoben. */
    private static void mond(Zeichner z, float cx, float cy, float r, int phase) {
        z.kreis(cx, cy, r + 3, 0x30FFFFFF);
        z.kreis(cx, cy, r, 0xFFE8E8F0);
        if (phase == 0) {
            return;
        }
        // 0 Voll, 4 Neu; 1–3 abnehmend (Schatten von rechts), 5–7 zunehmend (Schatten von links)
        float anteil = phase <= 4 ? phase / 4f : (8 - phase) / 4f;
        float versatz = (1 - anteil) * 2 * r;
        float richtung = phase <= 4 ? 1 : -1;
        z.kreis(cx + richtung * versatz, cy, r + 0.5f, 0xFF0B1128);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return scroll.rad(delta);
    }
}
