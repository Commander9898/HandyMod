package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.musik.Musik;
import de.ja45.handy.erweiterung.musik.MusikSeite;
import de.ja45.handy.erweiterung.musik.Symbole;
import de.ja45.handy.erweiterung.werkzeuge.karte.Karte;
import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import de.ja45.handy.erweiterung.werkzeuge.karte.Wegpunkt;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.ItemZeichnen;
import de.ja45.handy.erweiterung.werkzeuge.uhr.Timer;
import de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr;
import de.ja45.handy.erweiterung.werkzeuge.uhr.UhrSeite;
import de.ja45.handy.erweiterung.werkzeuge.uhr.Wecker;
import de.ja45.handy.erweiterung.werkzeuge.zeit.SpielZeit;
import de.ja45.handy.erweiterung.werkzeuge.zeit.WetterSeite;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Zwei kleine Widgets oben auf dem Startbildschirm: Spielzeit & Wetter sowie Musik / Ziel / Uhr. */
final class Widgets {
    private Widgets() {
    }

    /** Zeichnet die Widget-Zeile; {@code klick}: Tippflächen nur, wenn ganz sichtbar. */
    static void zeichnen(Zeichner z, int x, int y, int b, int h, boolean klick, boolean wackeln) {
        int luecke = 10;
        int w = (b - luecke) / 2;
        zeitWetter(z, x, y, w, h, klick && !wackeln);
        zweites(z, x + w + luecke, y, w, h, klick && !wackeln);
    }

    private static boolean installiert(String id) {
        var inst = ErweiterungsApps.installationen();
        return inst != null && inst.installiert(id);
    }

    private static void zeitWetter(Zeichner z, int x, int y, int w, int h, boolean klick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            leer(z, x, y, w, h);
            return;
        }
        SpielZeit zeit = new SpielZeit(mc.level.getDayTime());
        boolean nacht = zeit.nacht();
        int oben = nacht ? 0xFF0B1636 : 0xFF2F7BE0;
        int unten = nacht ? 0xFF24305E : 0xFF7CC0FF;
        if (mc.level.isRaining()) {
            oben = Bausteine.mischen(oben, 0xFF3A3F47, 0.6f);
            unten = Bausteine.mischen(unten, 0xFF5D646E, 0.6f);
        }
        for (int i = 0; i < h; i += 3) {
            z.rund(x, y + i, w, Math.min(3, h - i) + 0.5f, 0f, Bausteine.mischen(oben, unten, i / (float) h));
        }
        // Ecken abrunden: dunkle Kappen wären auf dem Hintergrund sichtbar – stattdessen dünner Rahmen
        z.text(z.gekuerzt(z.font.width("Minecraft") <= w - 26 ? "Minecraft" : "Welt", w - 26), x + 6, y + 5, 0xD0FFFFFF);
        Bausteine.textSkaliert(z, zeit.uhrzeit(), x + 6, y + 15, 1.7f, Farben.WEISS);
        // Sonne / Mond / Regen
        float sx = x + w - 12;
        float sy = y + 10;
        if (mc.level.isRaining()) {
            z.kreis(sx - 2, sy + 1, 4f, 0xFFE5E5EA);
            z.kreis(sx + 3, sy, 5f, 0xFFE5E5EA);
            for (int i = 0; i < 3; i++) {
                z.rund(sx - 4 + i * 4, sy + 6, 1, 3, 0.5f, 0xFF64D2FF);
            }
        } else if (nacht) {
            z.kreis(sx, sy, 5f, 0xFFE8E8F0);
            z.kreis(sx + 2.5f, sy - 1.5f, 4.2f, oben);
        } else {
            z.kreis(sx, sy, 6f, 0x50FFE27A);
            z.kreis(sx, sy, 4.5f, 0xFFFFD84D);
        }
        String wetter = mc.level.isThundering() ? "Gewitter" : mc.level.isRaining() ? "Regen" : "Klar";
        z.text(z.gekuerzt(zeit.tageszeitName() + " · " + wetter, w - 10), x + 6, y + h - 22, Farben.WEISS);
        z.text(z.gekuerzt("Tag " + zeit.tag(), w - 10), x + 6, y + h - 12, 0xC0FFFFFF);
        if (klick && installiert("wetter")) {
            z.klickbar(x, y, w, h, () -> HandyIntegration.oeffnen(new WetterSeite()));
        }
    }

    private static void zweites(Zeichner z, int x, int y, int w, int h, boolean klick) {
        Musik.Lied lied = Musik.aktuell();
        if (lied != null) {
            z.rund(x, y, w, h, 12f, 0xF02C1A24);
            z.rund(x + 6, y + 6, 22, 22, 4f, 0xFF1C1C1E);
            ItemZeichnen.item(z, lied.platte(), x + 9, y + 9, 16);
            z.text(z.gekuerzt(lied.titel(), w - 12), x + 6, y + h - 24, Farben.WEISS);
            z.text(z.gekuerzt(lied.kuenstler(), w - 12), x + 6, y + h - 13, 0xB0FFFFFF);
            float px = x + w - 14;
            if (Musik.spielt()) {
                Symbole.pause(z, px, y + 17, 9, 0xFFFA2D48);
            } else {
                Symbole.abspielen(z, px, y + 17, 9, 0xFFFA2D48);
            }
            if (klick) {
                z.klickbar(x + w - 26, y, 26, 32, Musik::abspielenPause);
                z.klickbar(x, y, w - 26, h, MusikSeite::oeffnen);
            }
            return;
        }
        var sp = de.ja45.handy.erweiterung.spotify.Spotify.stand();
        if (sp != null && sp.hatLied()) {
            z.rund(x, y, w, h, 12f, 0xF0182A1F);
            de.ja45.handy.erweiterung.spotify.SpotifyKarte.cover(z, x + 6, y + 6, 22);
            if (z.font.width("Spotify") <= w - 38) { // neben dem Cover nur, wenn es ganz passt
                z.text("Spotify", x + 32, y + 8, de.ja45.handy.erweiterung.spotify.SpotifyKarte.GRUEN);
            }
            z.text(z.gekuerzt(sp.titel(), w - 12), x + 6, y + h - 24, Farben.WEISS);
            z.text(z.gekuerzt(sp.kuenstler(), w - 30), x + 6, y + h - 13, 0xB0FFFFFF);
            float px = x + w - 12;
            if (sp.spielt()) {
                Symbole.pause(z, px, y + h - 10, 8, Farben.WEISS);
            } else {
                Symbole.abspielen(z, px, y + h - 10, 8, Farben.WEISS);
            }
            if (klick) {
                z.klickbar(x + w - 22, y + h - 22, 22, 22, de.ja45.handy.erweiterung.spotify.Spotify::abspielenPause);
                z.klickbar(x, y, w, h - 22, () -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spotify.SpotifySeite()));
            }
            return;
        }
        LocalPlayer p = Minecraft.getInstance().player;
        Optional<Wegpunkt> zielPunkt = p != null && installiert("karte") ? Karte.ziel() : Optional.empty();
        if (zielPunkt.isPresent()) {
            Wegpunkt wp = zielPunkt.get();
            int[] pos = Navigation.inDimension(wp, Karte.dimension());
            z.rund(x, y, w, h, 12f, 0xF0143A24);
            z.text("Ziel", x + 6, y + 5, 0xC0FFFFFF);
            z.text(z.gekuerzt(wp.name, w - 12), x + 6, y + 15, Farben.WEISS);
            if (pos != null) {
                double d = Navigation.entfernung(p.getX(), p.getZ(), pos[0] + 0.5, pos[1] + 0.5);
                Bausteine.textSkaliert(z, Navigation.entfernungText(d), x + 6, y + h - 18, 1.3f, Farben.WEISS);
                float rel = Navigation.relativ(p.getYRot(), p.getX(), p.getZ(), pos[0] + 0.5, pos[1] + 0.5);
                pfeil(z, x + w - 14, y + h - 14, rel);
            } else {
                z.text(z.gekuerzt(Navigation.dimensionName(wp.dimension), w - 12), x + 6, y + h - 14, 0xC0FFFFFF);
            }
            if (klick) {
                z.klickbar(x, y, w, h, () -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.karte.KarteSeite()));
            }
            return;
        }
        // Uhr: laufender Timer oder nächster Wecker
        z.rund(x, y, w, h, 12f, 0xF01C1C1E);
        z.text("Uhr", x + 6, y + 5, 0xFFFF9F0A);
        long jetzt = System.currentTimeMillis();
        if (Uhr.TIMER.laeuft() || Uhr.TIMER.pausiert()) {
            Bausteine.textSkaliert(z, Timer.format(Uhr.TIMER.rest(jetzt)), x + 6, y + 16, 1.7f, Farben.WEISS);
            z.text(z.gekuerzt(Uhr.TIMER.laeuft() ? "Timer läuft" : "Pausiert", w - 12), x + 6, y + h - 13, 0xB0FFFFFF);
        } else {
            Wecker naechster = Uhr.wecker().stream().filter(wk -> wk.an).findFirst().orElse(null);
            if (naechster != null) {
                Bausteine.textSkaliert(z, naechster.uhrzeit(), x + 6, y + 16, 1.7f, Farben.WEISS);
                z.text(z.gekuerzt(naechster.spielzeit ? "Wecker (Spielzeit)" : "Wecker", w - 12), x + 6, y + h - 13, 0xB0FFFFFF);
            } else {
                java.time.LocalTime t = java.time.LocalTime.now();
                Bausteine.textSkaliert(z, String.format("%d:%02d", t.getHour(), t.getMinute()), x + 6, y + 16, 1.7f, Farben.WEISS);
                z.text(z.gekuerzt("Echtzeit", w - 12), x + 6, y + h - 13, 0xB0FFFFFF);
            }
        }
        if (klick && installiert("uhr")) {
            z.klickbar(x, y, w, h, () -> HandyIntegration.oeffnen(new UhrSeite()));
        }
    }

    private static void leer(Zeichner z, int x, int y, int w, int h) {
        z.rund(x, y, w, h, 12f, 0xA01C1C1E);
    }

    private static void pfeil(Zeichner z, float cx, float cy, float grad) {
        z.g.pose().pushMatrix();
        z.g.pose().translate(cx, cy);
        z.g.pose().rotate((float) Math.toRadians(grad));
        Symbole.dreieck(z, 0, -2, 9, true, 0xFF30D158);
        z.g.pose().popMatrix();
    }
}
