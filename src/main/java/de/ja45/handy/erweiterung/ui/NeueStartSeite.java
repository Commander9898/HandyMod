package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Hintergruende;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.mod.ui.seiten.StartSeite;
import java.util.List;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Startbildschirm mit beliebig vielen Apps: Das App-Raster lässt sich mit dem Mausrad scrollen, rechts zeigt
 * ein schmaler Balken, wo man gerade ist. Aussehen wie vorher (3 Spalten, Hintergrundbild, Ungelesen-Zähler).
 */
public final class NeueStartSeite {
    private static final int RAND = 14;
    private static final int LUECKE = 14;
    private static float scroll;
    private static float ziel;
    private static int inhaltHoehe;
    private static int sichtHoehe;

    private NeueStartSeite() {
    }

    public static void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Hintergruende.zeichnen(z, HandyMod.einstellungen().hintergrundStart, z.x, z.y, z.b, z.h);
        int spalten = 3;
        int zelle = (z.b - 2 * RAND - (spalten - 1) * LUECKE) / spalten;
        int zeileH = zelle + 14;
        int oben = z.y + 28;
        int unten = z.y + z.h - 14;
        List<StartSeite.App> apps = StartSeite.apps();
        int zeilen = (apps.size() + spalten - 1) / spalten;
        inhaltHoehe = zeilen * zeileH;
        sichtHoehe = unten - oben;
        float max = Math.max(0, inhaltHoehe - sichtHoehe);
        ziel = Math.max(0, Math.min(max, ziel));
        scroll += (ziel - scroll) * 0.35f;
        if (Math.abs(ziel - scroll) < 0.3f) {
            scroll = ziel;
        }
        int versatz = Math.round(scroll);

        z.schere(z.x, oben - 6, z.x + z.b, unten);
        for (int i = 0; i < apps.size(); i++) {
            StartSeite.App app = apps.get(i);
            int ax = z.x + RAND + (i % spalten) * (zelle + LUECKE);
            int ay = oben + (i / spalten) * zeileH - versatz;
            if (ay + zeileH < oben - 6 || ay > unten) {
                continue;
            }
            z.g.blit(RenderPipelines.GUI_TEXTURED, HandyMod.id("textures/gui/" + app.symbol() + ".png"), ax, ay, 0, 0, zelle, zelle, 64, 64, 64, 64);
            boolean sichtbar = ay >= oben - 6 && ay + zelle <= unten;
            if (sichtbar && z.ueber(ax, ay, zelle, zelle)) {
                z.rund(ax, ay, zelle, zelle, zelle * 0.22f, 0x30FFFFFF);
            }
            float skala = Math.max(0.68f, Math.min(0.8f, (zelle + LUECKE - 2) / (float) Math.max(1, z.font.width(app.name()))));
            z.textKleinMitte(z.gekuerzt(app.name(), Math.round((zelle + LUECKE) / skala)), ax + zelle / 2, ay + zelle + 3, skala, Farben.WEISS);
            if ("app_nachrichten".equals(app.symbol())) {
                int n = HandyMod.zustand().ungelesenGesamt();
                if (n > 0) {
                    String t = n > 99 ? "99+" : String.valueOf(n);
                    float r = Math.max(5, z.font.width(t) / 2f + 2);
                    z.kreis(ax + zelle - 2, ay + 2, r, 0xFFFF453A);
                    z.textMitte(t, ax + zelle - 2, ay - 2, Farben.WEISS);
                }
            }
            // nur antippbar, wenn das Symbol ganz im sichtbaren Bereich liegt
            int ky0 = Math.max(ay, oben - 6);
            int ky1 = Math.min(ay + zelle, unten);
            if (ky1 - ky0 > zelle / 2) {
                z.klickbar(ax, ky0, zelle, ky1 - ky0, () -> anzeige.oeffne(app.seite().get()));
            }
        }
        z.schereAus();

        // Bildlaufleiste, nur wenn nötig
        if (max > 0) {
            float anteil = sichtHoehe / (float) inhaltHoehe;
            float balkenH = Math.max(14, sichtHoehe * anteil);
            float by = oben + (sichtHoehe - balkenH) * (scroll / max);
            z.rund(z.x + z.b - 4, by, 2.5f, balkenH, 1.2f, 0x90FFFFFF);
            // Pfeile zum Tippen (ohne Mausrad)
            if (ziel < max) {
                winkel(z, z.x + z.b / 2f, unten - 5, true);
                z.klickbar(z.x + z.b / 2 - 14, unten - 10, 28, 12, () -> blaettern(1));
            }
            if (ziel > 0) {
                winkel(z, z.x + z.b / 2f, oben - 7, false);
                z.klickbar(z.x + z.b / 2 - 14, oben - 12, 28, 10, () -> blaettern(-1));
            }
        }
    }

    /** Kleiner Winkel (Pfeil) nach unten oder oben. */
    private static void winkel(Zeichner z, float cx, float cy, boolean runter) {
        for (int i = -4; i <= 4; i++) {
            float dy = (4 - Math.abs(i)) * 0.6f;
            z.kreis(cx + i * 1.1f, cy + (runter ? dy : -dy), 0.9f, 0xC0FFFFFF);
        }
    }

    /** Eine Bildschirmseite weiter (1) oder zurück (-1). */
    public static void blaettern(int richtung) {
        ziel += richtung * Math.max(20, sichtHoehe - 30);
    }

    public static boolean rad(double delta) {
        if (inhaltHoehe <= sichtHoehe) {
            return false;
        }
        ziel -= (float) delta * 26;
        return true;
    }

    /** Beim Zurück zum Startbildschirm wieder oben anfangen. */
    public static void nachOben() {
        ziel = 0;
        scroll = 0;
    }

    public static float scrollStand() {
        return scroll;
    }
}
