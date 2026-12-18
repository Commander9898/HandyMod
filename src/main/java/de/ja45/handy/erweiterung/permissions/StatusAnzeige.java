package de.ja45.handy.erweiterung.permissions;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 * Sprint-Sperre pro Tick (Doppeltipp-Sprint). Es wird nichts im HUD angezeigt;
 * die eigenen Einschränkungen sieht man in der Family-Link-App und mit /fam status.
 */
public final class StatusAnzeige {
    private StatusAnzeige() {
    }

    public static void registrieren() {
        ClientTickEvents.END_CLIENT_TICK.register(StatusAnzeige::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.player != null && mc.player.isSprinting() && !Durchsetzung.erlaubt(Berechtigung.RENNEN)) {
            mc.player.setSprinting(false);
        }
    }
}
