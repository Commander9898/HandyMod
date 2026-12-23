package de.ja45.handy.erweiterung.werkzeuge.karte;

import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

/**
 * Kleine Anzeige im Spiel: Pfeil, Name und Entfernung zum Ziel-Wegpunkt – auch wenn das Handy zu ist. Wer ankommt,
 * bekommt eine Mitteilung, und das Ziel ist erledigt.
 */
public final class ZielAnzeige {
    public static final int AUS = 0;
    public static final int OBEN = 1;
    public static final int HOTBAR = 2;
    public static final String[] NAMEN = {"Aus", "Oben", "Über der Hotbar"};
    /** So nah (waagerecht) gilt als angekommen … */
    static final double ANGEKOMMEN = 5;
    /** … aber nur, wenn man vorher mindestens so weit weg war. */
    static final double UNTERWEGS = 15;

    private static String fuer;
    private static boolean warWeit;

    private ZielAnzeige() {
    }

    public static void registrieren() {
        HudElementRegistry.addLast(HandyMod.id("ziel_anzeige"), (g, zeit) -> {
            try {
                zeichnen(g);
            } catch (RuntimeException ignored) {
                // Anzeige darf das Spiel nie stören
            }
        });
    }

    private static Optional<Wegpunkt> ziel() {
        var inst = ErweiterungsApps.installationen();
        return inst != null && inst.installiert(Karte.APP_ID) ? Karte.ziel() : Optional.empty();
    }

    /** Jeden Client-Tick: angekommen? */
    public static void tick() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        Wegpunkt w = ziel().orElse(null);
        if (w == null) {
            fuer = null;
            warWeit = false;
            return;
        }
        String wer = w.name + "|" + w.x + "|" + w.z;
        if (!wer.equals(fuer)) {
            fuer = wer;
            warWeit = false;
        }
        if (!w.dimension.equals(Karte.dimension())) {
            warWeit = true; // andere Dimension: man ist auf jeden Fall noch unterwegs
            return;
        }
        double d = Navigation.entfernung(p.getX(), p.getZ(), w.x + 0.5, w.z + 0.5);
        if (d > UNTERWEGS) {
            warWeit = true;
        } else if (warWeit && d < ANGEKOMMEN && Math.abs(p.getY() - w.y) < 12) {
            warWeit = false;
            Karte.zielSetzen(null);
            Mitteilungen.hinzufuegen("Karte", "app_karte", "Ziel erreicht", w.name, () -> HandyIntegration.oeffnen(new KarteSeite()));
        }
    }

    static void zeichnen(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        int art = Karte.zielAnzeige();
        if (art == AUS || p == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        Wegpunkt w = ziel().orElse(null);
        if (w == null) {
            return;
        }
        Zeichner z = new Zeichner(g, 0, 0, g.guiWidth(), g.guiHeight(), -1, -1);
        int[] pos = Navigation.inDimension(w, Karte.dimension());
        String weit = pos == null ? "im " + Navigation.dimensionName(w.dimension)
                : Navigation.entfernungText(Navigation.entfernung(p.getX(), p.getZ(), pos[0] + 0.5, pos[1] + 0.5));
        String name = z.gekuerzt(w.name, 110);
        int b = 20 + z.font.width(name) + 6 + z.font.width(weit) + 7;
        int x = (g.guiWidth() - b) / 2;
        int y = art == OBEN ? obenY(g.guiHeight()) : g.guiHeight() - 92;
        z.rund(x, y, b, 15, 7.5f, 0xB0101418);
        int farbe = Navigation.FARBEN[Math.floorMod(w.farbe, Navigation.FARBEN.length)];
        if (pos != null) {
            Pfeil.zeichnen(z, x + 10, y + 7.5f, 11, Navigation.relativ(p.getYRot(), p.getX(), p.getZ(), pos[0] + 0.5, pos[1] + 0.5), farbe);
        } else {
            z.kreis(x + 10, y + 7.5f, 3.5f, farbe);
        }
        z.text(name, x + 20, y + 4, 0xFFFFFFFF);
        z.text(weit, x + 26 + z.font.width(name), y + 4, 0xFFB0B8C4);
    }

    /**
     * Oben unter den Bossleisten: Eine passt immer darüber. Bei zwei und mehr (Raid und Wither zugleich) lag der Pfeil
     * sonst auf der zweiten Leiste. Minecraft zeichnet eine Leiste alle 19 Einheiten, höchstens bis zu einem Drittel.
     */
    static int obenY(int hoehe) {
        int n = 0;
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            n = ((de.ja45.handy.erweiterung.mixin.BossleistenZugriff) mc.gui.getBossOverlay()).handyErweiterung$leisten().size();
        } catch (RuntimeException e) {
            // ohne Zugriff wie bisher
        }
        return obenY(hoehe, n);
    }

    static int obenY(int hoehe, int leisten) {
        if (leisten <= 1) {
            return 24;
        }
        int sichtbar = 0;
        for (int y = 12; sichtbar < leisten && y < hoehe / 3; y += 19) {
            sichtbar++;
        }
        return 5 + 19 * sichtbar;
    }
}
