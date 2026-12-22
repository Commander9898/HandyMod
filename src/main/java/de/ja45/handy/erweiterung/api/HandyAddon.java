package de.ja45.handy.erweiterung.api;

/**
 * Einstiegspunkt für Addons: Damit bringt eine andere Mod eigene Apps aufs Handy.
 *
 * <p>Die andere Mod trägt in ihrer {@code fabric.mod.json} ein:
 * <pre>
 * "entrypoints": { "handymod-addon": ["mein.paket.MeinHandyAddon"] }
 * </pre>
 * Fabric lädt die Klasse nur, wenn die HandyMod danach fragt. Ohne HandyMod wird sie also nie geladen, und die andere
 * Mod läuft ganz normal weiter.
 *
 * <p>Alle Typen in diesem Paket sind reines Java (keine Minecraft-Klassen), damit Addons unabhängig von Mappings
 * kompiliert werden können. Die HandyMod zeichnet die Seiten selbst und ruft alles im Client-Thread auf.
 */
public interface HandyAddon {
    /** Wird einmal beim Start aufgerufen. Hier die Apps des Addons eintragen. */
    void registrieren(AddonRegistrierung registrierung);
}
