package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.BedienScreen;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import org.lwjgl.glfw.GLFW;

/**
 * Seite, die sich mit der Tastatur spielen lässt. Die HandyMod gibt Tasten sonst nur an Seiten mit Textfeld weiter –
 * alles andere bewegt den Spieler. Hier bekommt zuerst das Spiel die Taste; was es nicht braucht, geht wie immer weiter.
 */
public interface TastenSpiel extends Seite {
    /** Gerade gehaltene Tasten: Wiederholungen beim Festhalten zählen nicht als neuer Druck. */
    Set<Integer> GEHALTEN = new HashSet<>();

    static void registrieren() {
        ScreenEvents.AFTER_INIT.register((mc, screen, b, h) -> {
            if (screen instanceof BedienScreen) {
                GEHALTEN.clear();
                ScreenKeyboardEvents.allowKeyPress(screen).register((s, taste) -> !verbraucht(taste.key(), taste.modifiers()));
                ScreenKeyboardEvents.afterKeyRelease(screen).register((s, taste) -> GEHALTEN.remove(taste.key()));
            }
        });
    }

    /** Taste ans Spiel geben. Liefert true, wenn es sie gebraucht hat. */
    static boolean verbraucht(int taste, int mods) {
        HandyAnzeige handy = HandyMod.anzeige();
        if (handy == null || !handy.offen() || taste == GLFW.GLFW_KEY_ESCAPE || !(handy.aktuelle() instanceof TastenSpiel spiel)) {
            return false;
        }
        if (spiel.textAktiv()) {
            return false; // beim Schreiben gilt der normale Weg, dort zählt auch Festhalten (z. B. Löschen)
        }
        if (GEHALTEN.contains(taste)) {
            return true;
        }
        if (spiel.taste(taste, mods, handy)) {
            GEHALTEN.add(taste);
            return true;
        }
        return false;
    }
}
