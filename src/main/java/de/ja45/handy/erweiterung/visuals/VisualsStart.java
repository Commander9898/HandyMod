package de.ja45.handy.erweiterung.visuals;

import de.ja45.handy.erweiterung.visuals.hud.VisualsHud;
import de.ja45.handy.erweiterung.visuals.welt.Effekte3D;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** Meldet die Visuals beim Spiel an: Tick, 3D-Effekte, HUD und Ersatz für Fadenkreuz/Hotbar/Scoreboard/Bossleisten. */
public final class VisualsStart {
    private VisualsStart() {
    }

    public static void starten(Path ordner) {
        Visuals.initialisieren(ordner);
        WorldRenderEvents.AFTER_ENTITIES.register(Effekte3D::zeichnen);
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register(Effekte3D::blockrahmen);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("handymod_erweiterung", "visuals_hud"), VisualsHud::zeichnen);
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, alt -> (g, dt) -> {
            if (!sicher(() -> VisualsHud.fadenkreuz(g))) {
                alt.render(g, dt);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, alt -> (g, dt) -> {
            if (!sicher(() -> VisualsHud.hotbar(g))) {
                alt.render(g, dt);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS, alt -> (g, dt) -> {
            Modul m = Visuals.modul("traenke");
            if (!(m.an() && m.schalter("vanilla"))) {
                alt.render(g, dt);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, alt -> (g, dt) -> versetzt(g, dt, alt, "scoreboard"));
        HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, alt -> (g, dt) -> versetzt(g, dt, alt, "bossleiste"));
    }

    private static boolean sicher(java.util.function.BooleanSupplier s) {
        try {
            return s.getAsBoolean();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Scoreboard/Bossleisten: verschoben (Versatz vom Standardplatz) und skaliert um ihren Ankerpunkt. */
    private static void versetzt(GuiGraphics g, DeltaTracker dt, HudElement alt, String id) {
        Modul m = Visuals.modul(id);
        if (!m.an()) {
            alt.render(g, dt);
            return;
        }
        if (id.equals("scoreboard") && m.schalter("aus")) {
            return;
        }
        Visuals.HudPos p = Visuals.hud(id);
        int w = g.guiWidth();
        int h = g.guiHeight();
        float ax = id.equals("scoreboard") ? w : w / 2f;
        float ay = id.equals("scoreboard") ? h / 2f : 0;
        float s = (float) p.skala;
        g.pose().pushMatrix();
        g.pose().translate((float) (p.x * w), (float) (p.y * h));
        g.pose().translate(ax, ay);
        g.pose().scale(s, s);
        g.pose().translate(-ax, -ay);
        alt.render(g, dt);
        g.pose().popMatrix();
    }

    /** Pro Spieltick. */
    public static void tick() {
        try {
            Kampf.tick();
            Effekte3D.tick();
            Visuals.tick();
        } catch (RuntimeException e) {
            // Visuals dürfen nie das Spiel stören
        }
    }
}
