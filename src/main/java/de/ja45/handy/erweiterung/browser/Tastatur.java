package de.ja45.handy.erweiterung.browser;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Locale;
import org.cef.browser.CefBrowser;
import org.lwjgl.glfw.GLFW;

/**
 * Schickt Tasten so an einen Chromium-Tab, wie es dessen Entwickler-Werkzeuge tun. Der Weg über MCEF taugt nur für Buchstaben:
 * Unter Windows liest JCEF die Taste aus dem Scancode, und den füllt MCEF nicht. Rücktaste, Entf, Pfeile, Enter und alle Kürzel mit
 * Strg kamen dort als „Taste 0“ an, die Seite tat nichts.
 */
public final class Tastatur {
    private static final int ALT = 1;
    private static final int STRG = 2;
    private static final int META = 4;
    private static final int UMSCHALT = 8;

    private Tastatur() {
    }

    /**
     * Was eine Seite über eine Taste erfährt.
     *
     * @param nummer {@code keyCode}, danach richtet sich auch, was Chromium im Textfeld tut
     * @param code   Platz auf der Tastatur, z. B. {@code KeyZ}
     * @param key    Beschriftung, z. B. {@code y} an demselben Platz einer deutschen Tastatur
     */
    record Taste(int nummer, String code, String key) {
        boolean schreibt() {
            return key.codePointCount(0, key.length()) == 1;
        }
    }

    /** Mac: Dort nimmt Chromium Tasten nur vom System selbst an, und MCEF liefert sie richtig. */
    static boolean moeglich() {
        return !System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    }

    /**
     * Drückt eine Taste und lässt sie wieder los. Was sie schreibt, kommt extra mit {@link #zeichen}.
     *
     * @param taste Nummer von GLFW
     * @param name  Beschriftung auf dieser Tastatur ({@code glfwGetKeyName}), oder null
     * @return false, wenn es keine Leitung zum Tab gibt
     */
    public static boolean taste(CefBrowser browser, int taste, int mods, String name) {
        for (JsonObject o : druck(taste, mods, name)) {
            if (!SeitenLeitung.senden(browser, "Input.dispatchKeyEvent", o)) {
                return false;
            }
        }
        return true;
    }

    public static boolean zeichen(CefBrowser browser, String text) {
        for (int c : zusammensetzen(text).codePoints().toArray()) {
            String z = Character.toString(c);
            JsonObject o = new JsonObject();
            o.addProperty("text", z);
            boolean emoji = c > 0xFFFF; // hat auf keiner Tastatur eine Taste, Chromium nimmt es nur als eingefügten Text
            if (!emoji) {
                o.addProperty("type", "char");
                o.addProperty("unmodifiedText", z);
                o.addProperty("key", z);
            }
            if (!SeitenLeitung.senden(browser, emoji ? "Input.insertText" : "Input.dispatchKeyEvent", o)) {
                return false;
            }
        }
        return true;
    }

    /** Erste Hälfte eines Emojis, die auf die zweite wartet. */
    private static char haelfte;

    /** Je nach Weg kommt ein Emoji in zwei Hälften nacheinander an. Einzeln sind sie kein Zeichen. */
    static String zusammensetzen(String text) {
        String s = haelfte == 0 ? text : haelfte + text;
        haelfte = 0;
        if (!s.isEmpty() && Character.isHighSurrogate(s.charAt(s.length() - 1))) {
            haelfte = s.charAt(s.length() - 1);
            s = s.substring(0, s.length() - 1);
        }
        return s.codePoints().filter(c -> c < Character.MIN_SURROGATE || c > Character.MAX_SURROGATE)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
    }

    static List<JsonObject> druck(int taste, int mods, String name) {
        boolean strg = (mods & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean alt = (mods & GLFW.GLFW_MOD_ALT) != 0;
        boolean umschalt = (mods & GLFW.GLFW_MOD_SHIFT) != 0;
        Taste t = von(taste, name, umschalt);
        if (t == null) {
            return List.of();
        }
        if (strg && alt) { // so meldet Windows AltGr. „@“ und „€“ schreibt das Zeichen danach; als Strg+Alt+Q wäre es ein Kürzel der Seite
            if (t.schreibt()) {
                return List.of();
            }
            strg = alt = false;
        }
        int m = (alt ? ALT : 0) | (strg ? STRG : 0) | ((mods & GLFW.GLFW_MOD_SUPER) != 0 ? META : 0) | (umschalt ? UMSCHALT : 0);
        JsonObject runter = ereignis("rawKeyDown", t, taste, m);
        if (t.nummer == 13 && !strg && !alt) {
            // Enter schreibt als einzige Taste, ohne dass GLFW ein Zeichen meldet. Erst damit gibt es neue Zeilen und abgeschickte Formulare
            runter.addProperty("type", "keyDown");
            runter.addProperty("text", "\r");
            runter.addProperty("unmodifiedText", "\r");
        }
        return List.of(runter, ereignis("keyUp", t, taste, m));
    }

    private static JsonObject ereignis(String art, Taste t, int taste, int mods) {
        JsonObject o = new JsonObject();
        o.addProperty("type", art);
        o.addProperty("modifiers", mods);
        o.addProperty("windowsVirtualKeyCode", t.nummer);
        o.addProperty("nativeVirtualKeyCode", t.nummer);
        o.addProperty("code", t.code);
        o.addProperty("key", t.key);
        if (taste >= GLFW.GLFW_KEY_KP_0 && taste <= GLFW.GLFW_KEY_KP_EQUAL) {
            o.addProperty("isKeypad", true);
        } else if (t.code.endsWith("Left") && !t.code.startsWith("Arrow") && !t.code.startsWith("Bracket")) {
            o.addProperty("location", 1);
        } else if (t.code.endsWith("Right") && !t.code.startsWith("Arrow") && !t.code.startsWith("Bracket")) {
            o.addProperty("location", 2);
        }
        return o;
    }

    /** @return null bei Tasten, die keine Seite braucht (Mediatasten und Ähnliches) */
    static Taste von(int taste, String name, boolean umschalt) {
        String schrift = name == null || name.isBlank() ? null : umschalt ? name.toUpperCase(Locale.ROOT) : name;
        if (taste >= GLFW.GLFW_KEY_A && taste <= GLFW.GLFW_KEY_Z) {
            char platz = (char) taste;
            // GLFW nennt den Platz auf einer US-Tastatur. Für Strg+Z zählt aber die Beschriftung: Auf deutschen liegt dort das Y
            char b = name != null && name.length() == 1 ? Character.toUpperCase(name.charAt(0)) : platz;
            return new Taste(b >= 'A' && b <= 'Z' ? b : platz, "Key" + platz,
                    schrift != null ? schrift : String.valueOf(umschalt ? platz : Character.toLowerCase(platz)));
        }
        if (taste >= GLFW.GLFW_KEY_0 && taste <= GLFW.GLFW_KEY_9) {
            char z = (char) taste;
            return new Taste(z, "Digit" + z, name == null || name.isBlank() ? String.valueOf(z) : name);
        }
        if (taste >= GLFW.GLFW_KEY_F1 && taste <= GLFW.GLFW_KEY_F24) {
            int n = taste - GLFW.GLFW_KEY_F1;
            return new Taste(112 + n, "F" + (n + 1), "F" + (n + 1));
        }
        if (taste >= GLFW.GLFW_KEY_KP_0 && taste <= GLFW.GLFW_KEY_KP_9) {
            int n = taste - GLFW.GLFW_KEY_KP_0;
            return new Taste(96 + n, "Numpad" + n, String.valueOf(n));
        }
        return switch (taste) {
            case GLFW.GLFW_KEY_BACKSPACE -> new Taste(8, "Backspace", "Backspace");
            case GLFW.GLFW_KEY_TAB -> new Taste(9, "Tab", "Tab");
            case GLFW.GLFW_KEY_ENTER -> new Taste(13, "Enter", "Enter");
            case GLFW.GLFW_KEY_KP_ENTER -> new Taste(13, "NumpadEnter", "Enter");
            case GLFW.GLFW_KEY_ESCAPE -> new Taste(27, "Escape", "Escape");
            case GLFW.GLFW_KEY_SPACE -> new Taste(32, "Space", " ");
            case GLFW.GLFW_KEY_PAGE_UP -> new Taste(33, "PageUp", "PageUp");
            case GLFW.GLFW_KEY_PAGE_DOWN -> new Taste(34, "PageDown", "PageDown");
            case GLFW.GLFW_KEY_END -> new Taste(35, "End", "End");
            case GLFW.GLFW_KEY_HOME -> new Taste(36, "Home", "Home");
            case GLFW.GLFW_KEY_LEFT -> new Taste(37, "ArrowLeft", "ArrowLeft");
            case GLFW.GLFW_KEY_UP -> new Taste(38, "ArrowUp", "ArrowUp");
            case GLFW.GLFW_KEY_RIGHT -> new Taste(39, "ArrowRight", "ArrowRight");
            case GLFW.GLFW_KEY_DOWN -> new Taste(40, "ArrowDown", "ArrowDown");
            case GLFW.GLFW_KEY_INSERT -> new Taste(45, "Insert", "Insert");
            case GLFW.GLFW_KEY_DELETE -> new Taste(46, "Delete", "Delete");
            case GLFW.GLFW_KEY_LEFT_SHIFT -> new Taste(16, "ShiftLeft", "Shift");
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> new Taste(16, "ShiftRight", "Shift");
            case GLFW.GLFW_KEY_LEFT_CONTROL -> new Taste(17, "ControlLeft", "Control");
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> new Taste(17, "ControlRight", "Control");
            case GLFW.GLFW_KEY_LEFT_ALT -> new Taste(18, "AltLeft", "Alt");
            case GLFW.GLFW_KEY_RIGHT_ALT -> new Taste(18, "AltRight", "Alt");
            case GLFW.GLFW_KEY_LEFT_SUPER -> new Taste(91, "MetaLeft", "Meta");
            case GLFW.GLFW_KEY_RIGHT_SUPER -> new Taste(92, "MetaRight", "Meta");
            case GLFW.GLFW_KEY_CAPS_LOCK -> new Taste(20, "CapsLock", "CapsLock");
            case GLFW.GLFW_KEY_MENU -> new Taste(93, "ContextMenu", "ContextMenu");
            case GLFW.GLFW_KEY_KP_MULTIPLY -> new Taste(106, "NumpadMultiply", "*");
            case GLFW.GLFW_KEY_KP_ADD -> new Taste(107, "NumpadAdd", "+");
            case GLFW.GLFW_KEY_KP_SUBTRACT -> new Taste(109, "NumpadSubtract", "-");
            case GLFW.GLFW_KEY_KP_DECIMAL -> new Taste(110, "NumpadDecimal", schrift == null ? "." : schrift);
            case GLFW.GLFW_KEY_KP_DIVIDE -> new Taste(111, "NumpadDivide", "/");
            case GLFW.GLFW_KEY_KP_EQUAL -> new Taste(187, "NumpadEqual", "=");
            case GLFW.GLFW_KEY_SEMICOLON -> new Taste(186, "Semicolon", schrift == null ? ";" : schrift);
            case GLFW.GLFW_KEY_EQUAL -> new Taste(187, "Equal", schrift == null ? "=" : schrift);
            case GLFW.GLFW_KEY_COMMA -> new Taste(188, "Comma", schrift == null ? "," : schrift);
            case GLFW.GLFW_KEY_MINUS -> new Taste(189, "Minus", schrift == null ? "-" : schrift);
            case GLFW.GLFW_KEY_PERIOD -> new Taste(190, "Period", schrift == null ? "." : schrift);
            case GLFW.GLFW_KEY_SLASH -> new Taste(191, "Slash", schrift == null ? "/" : schrift);
            case GLFW.GLFW_KEY_GRAVE_ACCENT -> new Taste(192, "Backquote", schrift == null ? "`" : schrift);
            case GLFW.GLFW_KEY_LEFT_BRACKET -> new Taste(219, "BracketLeft", schrift == null ? "[" : schrift);
            case GLFW.GLFW_KEY_BACKSLASH -> new Taste(220, "Backslash", schrift == null ? "\\" : schrift);
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> new Taste(221, "BracketRight", schrift == null ? "]" : schrift);
            case GLFW.GLFW_KEY_APOSTROPHE -> new Taste(222, "Quote", schrift == null ? "'" : schrift);
            case GLFW.GLFW_KEY_WORLD_1, GLFW.GLFW_KEY_WORLD_2 -> new Taste(226, "IntlBackslash", schrift == null ? "<" : schrift);
            default -> null;
        };
    }
}
