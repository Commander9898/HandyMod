package de.ja45.handy.erweiterung.api;

/**
 * Eine Taste oder Maustaste.
 *
 * @param maus true = Maustaste
 * @param code GLFW-Tastencode oder Nummer der Maustaste (0 = links), -1 = keine Taste
 * @param zusatz GLFW-Zusatztasten (1 Umschalt, 2 Strg, 4 Alt, 8 Windows/Befehl)
 */
public record AddonTaste(boolean maus, int code, int zusatz) {
    public static final AddonTaste KEINE = new AddonTaste(false, -1, 0);

    public boolean keine() {
        return code < 0;
    }
}
