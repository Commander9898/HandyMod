package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.mod.ui.BedienScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Wo die Maus steht, solange sie frei ist: beim Bedienen des Handys, im Inventar und im Chat. */
public final class Maus {
    private Maus() {
    }

    /** {x, y} in GUI-Einheiten mit Nachkommastellen, oder null, wenn die Maus gerade dem Spiel gehört. */
    public static double[] ort() {
        Minecraft mc = Minecraft.getInstance();
        if (!frei(mc.screen)) {
            return null;
        }
        return new double[] {mc.mouseHandler.getScaledXPos(mc.getWindow()), mc.mouseHandler.getScaledYPos(mc.getWindow())};
    }

    public static boolean frei(Screen s) {
        return s instanceof BedienScreen || s instanceof AbstractContainerScreen<?> || s instanceof ChatScreen;
    }
}
