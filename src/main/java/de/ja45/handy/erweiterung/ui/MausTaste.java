package de.ja45.handy.erweiterung.ui;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Zustand der Maustasten, aus den Maus-Ereignissen des Spiels (funktioniert auch im Spieltest). */
public final class MausTaste {
    private static volatile boolean links;
    private static volatile int zusatz = -1;

    private MausTaste() {
    }

    public static void melden(int taste, int aktion) {
        if (taste == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            links = aktion != GLFW.GLFW_RELEASE;
        } else if (taste > GLFW.GLFW_MOUSE_BUTTON_RIGHT && aktion == GLFW.GLFW_PRESS) {
            zusatz = taste;
        }
    }

    /** Zuletzt gedrückte Mittel- oder Seitentaste (2, 3, 4 …) seit dem letzten Aufruf, sonst -1. Für die Tastenbelegung. */
    public static int zusatzNehmen() {
        int t = zusatz;
        zusatz = -1;
        return t;
    }

    /** true, solange die linke Maustaste gedrückt ist. */
    public static boolean links() {
        if (links) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        return GLFW.glfwGetMouseButton(mc.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }
}
