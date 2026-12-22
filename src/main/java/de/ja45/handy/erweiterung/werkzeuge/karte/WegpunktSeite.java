package de.ja45.handy.erweiterung.werkzeuge.karte;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Ein Wegpunkt: Richtung, Entfernung, Koordinaten, Umrechnung, Ziel setzen, Löschen. */
public final class WegpunktSeite implements Seite {
    private final Wegpunkt w;
    private long loeschenBis;
    private long kopiertBis;

    public WegpunktSeite(Wegpunkt w) {
        this.w = w;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, w.name);
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        LocalPlayer p = Minecraft.getInstance().player;
        String dim = Karte.dimension();
        int farbe = Navigation.FARBEN[Math.floorMod(w.farbe, Navigation.FARBEN.length)];
        int[] pos = Navigation.inDimension(w, dim);

        // Großer Kompass
        int r = 40;
        float cx = z.x + z.b / 2f;
        float cy = y + r + 4;
        z.kreis(cx, cy, r, Farben.FLAECHE);
        z.kreis(cx, cy, r - 3, 0xFF141416);
        if (p != null && pos != null) {
            double d = Navigation.entfernung(p.getX(), p.getZ(), pos[0] + 0.5, pos[1] + 0.5);
            float rel = Navigation.relativ(p.getYRot(), p.getX(), p.getZ(), pos[0] + 0.5, pos[1] + 0.5);
            Pfeil.zeichnen(z, cx, cy - 4, 30, rel, farbe);
            z.textMitte(Navigation.entfernungText(d), (int) cx, (int) (cy + r + 8), Farben.TEXT);
            String hinweis = Math.abs(rel) < 12 ? "geradeaus" : rel > 0 ? "rechts" : "links";
            if (Math.abs(rel) > 150) {
                hinweis = "hinter dir";
            }
            z.textMitte(hinweis, (int) cx, (int) (cy + r + 19), Farben.TEXT_GRAU);
        } else {
            z.textMitte("?", (int) cx, (int) cy - 4, Farben.TEXT_GRAU);
            z.textMitte("in " + Navigation.dimensionName(w.dimension), (int) cx, (int) (cy + r + 8), Farben.TEXT_GRAU);
        }
        y += 2 * r + 38;

        // Koordinaten
        Bausteine.karte(z, x, y, b, 44);
        z.text("Koordinaten", x + 8, y + 5, Farben.TEXT_GRAU);
        z.text(w.x + " / " + w.y + " / " + w.z, x + 8, y + 16, Farben.TEXT);
        String um = "";
        if (Navigation.OBERWELT.equals(w.dimension)) {
            um = "Nether: " + Navigation.zuNether(w.x) + " / " + Navigation.zuNether(w.z);
        } else if (Navigation.NETHER.equals(w.dimension)) {
            um = "Oberwelt: " + Navigation.zuOberwelt(w.x) + " / " + Navigation.zuOberwelt(w.z);
        }
        z.text(z.gekuerzt(Navigation.dimensionName(w.dimension) + (um.isEmpty() ? "" : " · " + um), b - 16), x + 8, y + 28, 0xFFFF9F0A);
        y += 50;

        // Aktionen
        boolean istZiel = Karte.ziel().map(zz -> zz == w).orElse(false);
        Bausteine.karte(z, x, y, b, 18, istZiel ? Farben.FLAECHE_HELL : Farben.BLAU);
        z.textMitte(istZiel ? "Ziel entfernen" : "Als Ziel setzen", x + b / 2, y + 5, istZiel ? Farben.BLAU : Farben.WEISS);
        z.klickbar(x, y, b, 18, () -> Karte.zielSetzen(istZiel ? null : w));
        y += 22;
        Bausteine.karte(z, x, y, b, 18);
        z.textMitte(System.currentTimeMillis() < kopiertBis ? "Kopiert ✓" : "Koordinaten kopieren", x + b / 2, y + 5, Farben.BLAU);
        z.klickbar(x, y, b, 18, () -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(w.x + " " + w.y + " " + w.z);
            kopiertBis = System.currentTimeMillis() + 1500;
        });
        y += 22;
        Bausteine.karte(z, x, y, b, 18);
        z.textMitte("An Freund senden", x + b / 2, y + 5, Farben.BLAU);
        z.klickbar(x, y, b, 18, () -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.OrtSendenSeite(w)));
        y += 22;
        boolean best = System.currentTimeMillis() < loeschenBis;
        Bausteine.karte(z, x, y, b, 18);
        z.textMitte(best ? "Nochmal tippen" : "Löschen", x + b / 2, y + 5, Farben.ROT);
        z.klickbar(x, y, b, 18, () -> {
            if (System.currentTimeMillis() < loeschenBis) {
                Karte.entfernen(w);
                HandyIntegration.zurueck();
            } else {
                loeschenBis = System.currentTimeMillis() + 3000;
            }
        });
    }
}
