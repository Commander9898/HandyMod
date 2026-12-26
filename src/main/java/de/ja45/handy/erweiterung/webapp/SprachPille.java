package de.ja45.handy.erweiterung.webapp;

import com.mojang.blaze3d.platform.InputConstants;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.musik.Symbole;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

/**
 * Zeigt, dass man in Discord in einem Sprachkanal ist, auch wenn die App nicht offen ist: mit weggestecktem Handy unten rechts ein
 * kleines Mikrofon, im Handy oben links eine Pille. So bleibt das Mikrofon nie unbemerkt an. Dazu zwei Tasten für Mikrofon und Ton.
 */
public final class SprachPille {
    private static KeyMapping mikrofon;
    private static KeyMapping ton;

    private SprachPille() {
    }

    static void registrieren() {
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HandyErweiterung.id("sprachpille"),
                (g, t) -> zeichnen(g)));
        // beide ohne Vorgabe, damit nichts mit den Tasten des Spielers kollidiert
        KeyMapping.Category kategorie = HandyErweiterung.tastenKategorie();
        mikrofon = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.handymod_erweiterung.discord_mikrofon", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, kategorie));
        ton = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.handymod_erweiterung.discord_ton", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, kategorie));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (mikrofon.consumeClick()) {
                mikrofon(WebApps.DISCORD);
            }
            while (ton.consumeClick()) {
                if (verbunden()) {
                    WebApps.DISCORD.seite().taste("KeyD", "D", GLFW.GLFW_KEY_D, 2 | 8); // Discords eigenes Kürzel Strg+Umschalt+D
                }
            }
        });
    }

    private static boolean verbunden() {
        return WebApps.DISCORD.tab() != null && WebApps.DISCORD.zustand().sprache();
    }

    /** Mikrofon an oder aus, über Discords eigenes Kürzel Strg+Umschalt+M. */
    static void mikrofon(WebApp app) {
        if (app.tab() != null && app.zustand().sprache()) {
            app.seite().taste("KeyM", "M", GLFW.GLFW_KEY_M, 2 | 8);
        }
    }

    private static int farbe(WebAppTab.Zustand s) {
        return s.teilt() ? 0xFFFF3B30 : s.stumm() ? 0xFF55555F : 0xFF30A050;
    }

    /** Im Spiel, solange das Handy zu ist. */
    private static void zeichnen(GuiGraphics g) {
        HandyAnzeige handy = HandyMod.anzeige();
        if (!verbunden() || handy == null || handy.offen() || Minecraft.getInstance().options.hideGui) {
            return;
        }
        WebAppTab.Zustand s = WebApps.DISCORD.zustand();
        Zeichner z = new Zeichner(g, 0, 0, g.guiWidth(), g.guiHeight(), -1, -1);
        float x = g.guiWidth() - 9;
        float y = g.guiHeight() - 9;
        float[] k = KleinesFenster.lage();
        if (k != null && k[0] + k[2] > x - 8 && k[1] + k[3] > y - 8) { // nicht auf dem Stream: links daneben, notfalls darüber
            if (k[0] >= 18) {
                x = k[0] - 9;
            } else {
                y = k[1] - 9;
            }
        }
        z.kreis(x, y, 6.5f, Farben.mitAlpha(farbe(s), 0xD8));
        Symbole.mikrofon(z, x, y, 9, Farben.WEISS, s.stumm());
    }

    /** Im Handy, wenn gerade etwas anderes offen ist. @return true, wenn die Pille gezeichnet ist */
    public static boolean imHandy(Zeichner z, HandyAnzeige handy) {
        if (!verbunden() || WebApp.zeigt(handy, WebApps.DISCORD)) {
            return false;
        }
        WebAppTab.Zustand s = WebApps.DISCORD.zustand();
        // kleine Schrift: Rechts daneben sitzt bei manchen Modellen schon die Kamera
        int w = Math.round(z.font.width("Discord") * 0.75f) + 18;
        z.rund(z.x + 4, z.y + 2, w, 11, 5.5f, farbe(s));
        Symbole.mikrofon(z, z.x + 11, z.y + 7.5f, 8, Farben.WEISS, s.stumm());
        Bausteine.textSkaliert(z, "Discord", z.x + 17, z.y + 5, 0.75f, Farben.WEISS);
        z.klickbar(z.x + 2, z.y, w + 4, 14, () -> HandyIntegration.oeffnen(WebApps.DISCORD.neueSeite()));
        return true;
    }
}
