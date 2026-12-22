package de.ja45.handy.erweiterung.werkzeuge.karte;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Karte der Umgebung mit eigener Position, Wegpunkten und Ziel – plus Liste aller Wegpunkte. */
public final class KarteSeite implements Seite {
    private static final int[] ZOOM = {1, 2, 4, 8};
    private static final Kartenbild BILD = new Kartenbild();
    private static int zoomIndex = 1;

    private final Rollbereich scroll = new Rollbereich();
    private boolean listeAnzeigen;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "Karte");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        LocalPlayer p = Minecraft.getInstance().player;

        // Umschalter Karte | Wegpunkte
        int segB = b / 2;
        z.rund(x, y, b, 16, 8f, Farben.FLAECHE);
        float t = Bausteine.animiert("karte:tab", listeAnzeigen ? 1f : 0f, 16f);
        z.rund(x + 2 + t * (segB - 2), y + 2, segB - 2, 12, 6f, Farben.FLAECHE_HELL);
        z.textMitte("Karte", x + segB / 2, y + 4, listeAnzeigen ? Farben.TEXT_GRAU : Farben.TEXT);
        z.textMitte("Wegpunkte (" + Karte.wegpunkte().size() + ")", x + segB + segB / 2, y + 4, listeAnzeigen ? Farben.TEXT : Farben.TEXT_GRAU);
        z.klickbar(x, y, segB, 16, () -> listeAnzeigen = false);
        z.klickbar(x + segB, y, segB, 16, () -> listeAnzeigen = true);
        y += 22;

        if (p == null) {
            z.textMitte("Nur in einer Welt verfügbar", z.x + z.b / 2, y + 20, Farben.TEXT_GRAU);
            return;
        }
        if (listeAnzeigen) {
            liste(z, p, x, y, b);
        } else {
            karte(z, p, x, y, b);
        }
    }

    // ------------------------------------------------------------------ Karte

    private void karte(Zeichner z, LocalPlayer p, int x, int y, int b) {
        BILD.setSchritt(ZOOM[zoomIndex]);
        BILD.aktualisieren();
        int n = Kartenbild.GROESSE;
        float zelle = b / (float) n;
        int groesse = Math.round(zelle * n);
        z.rund(x - 2, y - 2, groesse + 4, groesse + 4, 8f, Farben.FLAECHE);
        z.schere(x, y, x + groesse, y + groesse);
        z.rechteck(x, y, groesse, groesse, 0xFF101114);
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                int f = BILD.farbe(r, c);
                if (f != 0) {
                    z.rund(x + c * zelle, y + r * zelle, zelle + 0.35f, zelle + 0.35f, 0f, f);
                }
            }
        }
        // Spielerposition liegt nicht genau auf dem Raster: Versatz zur Kartenmitte
        double s = BILD.schritt();
        float mx = x + groesse / 2f + (float) ((p.getX() - BILD.mitteX() - 0.5) / s * zelle);
        float my = y + groesse / 2f + (float) ((p.getZ() - BILD.mitteZ() - 0.5) / s * zelle);

        // Wegpunkte
        String dim = Karte.dimension();
        Optional<Wegpunkt> ziel = Karte.ziel();
        for (Wegpunkt w : Karte.wegpunkte()) {
            int[] pos = Navigation.inDimension(w, dim);
            if (pos == null) {
                continue;
            }
            float wx = x + groesse / 2f + (float) ((pos[0] - BILD.mitteX()) / s * zelle);
            float wy = y + groesse / 2f + (float) ((pos[1] - BILD.mitteZ()) / s * zelle);
            boolean draussen = wx < x + 3 || wy < y + 3 || wx > x + groesse - 3 || wy > y + groesse - 3;
            wx = Math.max(x + 3, Math.min(x + groesse - 3, wx));
            wy = Math.max(y + 3, Math.min(y + groesse - 3, wy));
            boolean istZiel = ziel.isPresent() && ziel.get() == w;
            float r = draussen ? 2.2f : istZiel ? 4f : 3.2f;
            z.kreis(wx, wy, r + 1, 0xFF000000);
            z.kreis(wx, wy, r, Navigation.FARBEN[Math.floorMod(w.farbe, Navigation.FARBEN.length)]);
        }
        // Spieler-Pfeil (Norden ist oben, Yaw 0 = Süden = unten)
        Pfeil.zeichnen(z, mx, my, 9, p.getYRot() + 180f, 0xFF000000);
        Pfeil.zeichnen(z, mx, my, 7, p.getYRot() + 180f, Farben.WEISS);
        z.schereAus();

        // Norden + Zoom
        z.rund(x + 3, y + 3, 11, 11, 5.5f, 0xB0000000);
        z.textMitte("N", x + 9, y + 5, 0xFFFF6B6B);
        int zx = x + groesse - 33;
        z.rund(zx, y + 3, 30, 13, 6.5f, 0xB0000000);
        z.textMitte("−", zx + 8, y + 5, Farben.WEISS);
        z.textMitte("+", zx + 22, y + 5, Farben.WEISS);
        z.klickbar(zx, y + 3, 15, 13, () -> zoomIndex = Math.min(ZOOM.length - 1, zoomIndex + 1));
        z.klickbar(zx + 15, y + 3, 15, 13, () -> zoomIndex = Math.max(0, zoomIndex - 1));
        z.textRechts((Kartenbild.GROESSE * BILD.schritt()) + " m", x + groesse - 3, y + groesse - 11, 0xC0FFFFFF);

        int iy = y + groesse + 8;
        // Position
        Bausteine.karte(z, x, iy, b, 42);
        z.text(String.format("X %d   Y %d   Z %d", p.getBlockX(), p.getBlockY(), p.getBlockZ()), x + 8, iy + 6, Farben.TEXT);
        z.text("Blick " + Navigation.himmelsrichtung(p.getYRot()) + " · " + Navigation.dimensionName(dim), x + 8, iy + 17, Farben.TEXT_GRAU);
        String umrechnung;
        if (Navigation.OBERWELT.equals(dim)) {
            umrechnung = "Im Nether: " + Navigation.zuNether(p.getBlockX()) + " / " + Navigation.zuNether(p.getBlockZ());
        } else if (Navigation.NETHER.equals(dim)) {
            umrechnung = "In der Oberwelt: " + Navigation.zuOberwelt(p.getBlockX()) + " / " + Navigation.zuOberwelt(p.getBlockZ());
        } else {
            umrechnung = "";
        }
        z.text(z.gekuerzt(umrechnung, b - 16), x + 8, iy + 28, 0xFFFF9F0A);
        iy += 48;

        // Ziel
        if (ziel.isPresent()) {
            Wegpunkt w = ziel.get();
            int[] pos = Navigation.inDimension(w, dim);
            Bausteine.karte(z, x, iy, b, 26);
            z.kreis(x + 10, iy + 13, 3.5f, Navigation.FARBEN[Math.floorMod(w.farbe, Navigation.FARBEN.length)]);
            z.text(z.gekuerzt("Ziel: " + w.name, b - 70), x + 18, iy + 5, Farben.TEXT);
            if (pos != null) {
                double d = Navigation.entfernung(p.getX(), p.getZ(), pos[0] + 0.5, pos[1] + 0.5);
                z.text(Navigation.entfernungText(d), x + 18, iy + 15, Farben.TEXT_GRAU);
                Pfeil.zeichnen(z, x + b - 14, iy + 13, 12, Navigation.relativ(p.getYRot(), p.getX(), p.getZ(), pos[0] + 0.5, pos[1] + 0.5), Farben.BLAU);
            } else {
                z.text("andere Dimension", x + 18, iy + 15, Farben.TEXT_GRAU);
            }
            z.klickbar(x, iy, b, 26, () -> HandyIntegration.oeffnen(new WegpunktSeite(w)));
            iy += 30;
        }
        Bausteine.karte(z, x, iy, b, 18, Farben.BLAU);
        z.textMitte("+ Position speichern", x + b / 2, iy + 5, Farben.WEISS);
        z.klickbar(x, iy, b, 18, () -> HandyIntegration.oeffnen(new NeuerWegpunktSeite()));
    }

    // ------------------------------------------------------------------ Liste

    private void liste(Zeichner z, LocalPlayer p, int x, int y0, int b) {
        int y = scroll.beginnen(z, y0);
        Bausteine.karte(z, x, y, b, 18, Farben.BLAU);
        z.textMitte("+ Position speichern", x + b / 2, y + 5, Farben.WEISS);
        scroll.klickbar(z, x, y, b, 18, () -> HandyIntegration.oeffnen(new NeuerWegpunktSeite()));
        y += 22;
        Bausteine.karte(z, x, y, b, 18);
        z.text("Pfeil im Spiel", x + 8, y + 5, Farben.TEXT);
        z.textRechts(ZielAnzeige.NAMEN[Karte.zielAnzeige()], x + b - 8, y + 5, Farben.BLAU);
        scroll.klickbar(z, x, y, b, 18, Karte::zielAnzeigeWechseln);
        y += 24;
        String dim = Karte.dimension();
        List<Wegpunkt> alle = new ArrayList<>(Karte.wegpunkte());
        if (alle.isEmpty()) {
            y = Bausteine.absatz(z, "Noch keine Wegpunkte. Speichere deine Basis, ein Dorf oder ein Portal.", x + 4, y + 4,
                    b - 8, Farben.TEXT_GRAU);
            scroll.beenden(z, y);
            return;
        }
        alle.sort((a, c) -> Double.compare(abstand(p, a, dim), abstand(p, c, dim)));
        int h = 30;
        Bausteine.karte(z, x, y, b, h * alle.size());
        Optional<Wegpunkt> ziel = Karte.ziel();
        for (int i = 0; i < alle.size(); i++) {
            Wegpunkt w = alle.get(i);
            int zy = y + i * h;
            if (i > 0) {
                Bausteine.linie(z, x + 22, zy, b - 22);
            }
            if (scroll.ueber(z, x, zy, b, h)) {
                z.rund(x, zy, b, h, 7f, Farben.FLAECHE_HELL);
            }
            z.kreis(x + 11, zy + h / 2f, 4.5f, Navigation.FARBEN[Math.floorMod(w.farbe, Navigation.FARBEN.length)]);
            boolean istZiel = ziel.isPresent() && ziel.get() == w;
            z.text(z.gekuerzt((istZiel ? "◎ " : "") + w.name, b - 56), x + 22, zy + 6, Farben.TEXT);
            int[] pos = Navigation.inDimension(w, dim);
            String unter;
            if (pos != null) {
                double d = Navigation.entfernung(p.getX(), p.getZ(), pos[0] + 0.5, pos[1] + 0.5);
                unter = Navigation.entfernungText(d) + (w.dimension.equals(dim) ? "" : " · " + Navigation.dimensionName(w.dimension));
                Pfeil.zeichnen(z, x + b - 14, zy + h / 2f, 11, Navigation.relativ(p.getYRot(), p.getX(), p.getZ(), pos[0] + 0.5, pos[1] + 0.5),
                        Farben.BLAU);
            } else {
                unter = Navigation.dimensionName(w.dimension);
            }
            z.text(z.gekuerzt(unter, b - 56), x + 22, zy + 17, Farben.TEXT_GRAU);
            scroll.klickbar(z, x, zy, b, h, () -> HandyIntegration.oeffnen(new WegpunktSeite(w)));
        }
        y += h * alle.size() + 6;
        y = Bausteine.absatz(z, "Wegpunkte gelten für: " + Karte.welt(), x + 4, y, b - 8, Farben.mitAlpha(Farben.TEXT_GRAU, 0xB0));
        scroll.beenden(z, y + 4);
    }

    private static double abstand(LocalPlayer p, Wegpunkt w, String dim) {
        int[] pos = Navigation.inDimension(w, dim);
        return pos == null ? Double.MAX_VALUE : Navigation.entfernung(p.getX(), p.getZ(), pos[0], pos[1]);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        if (listeAnzeigen) {
            return scroll.rad(delta);
        }
        zoomIndex = Math.max(0, Math.min(ZOOM.length - 1, zoomIndex - (int) Math.signum(delta)));
        return true;
    }

    /** Für Tests. */
    public void listeZeigen(boolean an) {
        listeAnzeigen = an;
    }
}
