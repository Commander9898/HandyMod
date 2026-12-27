package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

class TastaturTest {
    private static String kurz(int taste, int mods, String name) {
        List<JsonObject> l = Tastatur.druck(taste, mods, name);
        if (l.isEmpty()) {
            return "nichts";
        }
        JsonObject o = l.get(0);
        assertEquals("keyUp", l.get(1).get("type").getAsString());
        return o.get("type").getAsString() + " " + o.get("windowsVirtualKeyCode") + " " + o.get("code").getAsString() + " " + o.get("key").getAsString() + " " + o.get("modifiers");
    }

    @Test
    void tastenZumSchreibenUndLoeschen() {
        assertEquals("rawKeyDown 8 Backspace Backspace 0", kurz(GLFW.GLFW_KEY_BACKSPACE, 0, null));
        assertEquals("rawKeyDown 46 Delete Delete 0", kurz(GLFW.GLFW_KEY_DELETE, 0, null));
        assertEquals("rawKeyDown 37 ArrowLeft ArrowLeft 8", kurz(GLFW.GLFW_KEY_LEFT, GLFW.GLFW_MOD_SHIFT, null));
        assertEquals("rawKeyDown 65 KeyA a 2", kurz(GLFW.GLFW_KEY_A, GLFW.GLFW_MOD_CONTROL, "a"));
        assertEquals("rawKeyDown 65 KeyA A 8", kurz(GLFW.GLFW_KEY_A, GLFW.GLFW_MOD_SHIFT, "a"));
        assertEquals("rawKeyDown 53 Digit5 5 0", kurz(GLFW.GLFW_KEY_5, 0, "5"));
        assertEquals("rawKeyDown 116 F5 F5 0", kurz(GLFW.GLFW_KEY_F5, 0, null));
    }

    @Test
    void nurEnterSchreibtSelbst() {
        for (int taste : new int[] {GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER}) {
            assertEquals("\r", Tastatur.druck(taste, GLFW.GLFW_MOD_SHIFT, null).get(0).get("text").getAsString());
            assertFalse(Tastatur.druck(taste, GLFW.GLFW_MOD_CONTROL, null).get(0).has("text"));
        }
        assertFalse(Tastatur.druck(GLFW.GLFW_KEY_X, 0, "x").get(0).has("text"), "Buchstaben kommen als Zeichen, sonst stünden sie doppelt da");
    }

    @Test
    void aufDeutschenTastaturenZaehltDieBeschriftung() {
        // GLFW nennt den Platz auf einer US-Tastatur: Die deutsche Taste Z heißt dort Y
        assertEquals("rawKeyDown 90 KeyY z 2", kurz(GLFW.GLFW_KEY_Y, GLFW.GLFW_MOD_CONTROL, "z"));
        assertEquals("rawKeyDown 219 BracketLeft ü 0", kurz(GLFW.GLFW_KEY_LEFT_BRACKET, 0, "ü"));
    }

    @Test
    void altGrIstKeinKuerzel() {
        int altGr = GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT;
        assertEquals("nichts", kurz(GLFW.GLFW_KEY_Q, altGr, "q"));
        assertEquals("rawKeyDown 8 Backspace Backspace 0", kurz(GLFW.GLFW_KEY_BACKSPACE, altGr, null));
    }

    @Test
    void emojisAusZweiHaelften() {
        assertEquals("", Tastatur.zusammensetzen("\uD83D"));
        assertEquals("\uD83D\uDE00", Tastatur.zusammensetzen("\uDE00"));
        assertEquals("a\uD83D\uDE00b", Tastatur.zusammensetzen("a\uD83D\uDE00b"));
        assertEquals("", Tastatur.zusammensetzen("\uD83D"));
        assertEquals("x", Tastatur.zusammensetzen("x"), "eine halbe allein fällt weg");
    }

    @Test
    void befehleSindReinesAscii() {
        JsonObject o = new JsonObject();
        o.addProperty("text", "Ä€\uD83D\uDE00\"");
        String s = SeitenLeitung.text(o);
        assertTrue(s.chars().allMatch(c -> c < 128), s);
        assertEquals(o, com.google.gson.JsonParser.parseString(s));
    }

    @Test
    void jedeTasteHatEinenNamen() {
        for (int t = GLFW.GLFW_KEY_SPACE; t <= GLFW.GLFW_KEY_MENU; t++) {
            Tastatur.Taste k = Tastatur.von(t, null, false);
            if (k != null) {
                assertTrue(k.nummer() > 0 && !k.code().isEmpty() && !k.key().isEmpty(), "Taste " + t);
            }
        }
        for (int t : new int[] {GLFW.GLFW_KEY_TAB, GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_HOME, GLFW.GLFW_KEY_END, GLFW.GLFW_KEY_PAGE_UP, GLFW.GLFW_KEY_PAGE_DOWN}) {
            assertNotNull(Tastatur.von(t, null, false));
        }
    }
}
