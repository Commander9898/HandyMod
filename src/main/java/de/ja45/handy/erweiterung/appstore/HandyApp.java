package de.ja45.handy.erweiterung.appstore;

/**
 * Eine App, die über den AppStore angeboten wird. Neue Apps implementieren dieses Interface
 * und werden in {@link de.ja45.handy.erweiterung.integration.ErweiterungsApps} registriert.
 */
public interface HandyApp {
    /** Eindeutige, stabile ID (Kleinbuchstaben), wird in apps.json gespeichert. */
    String id();

    /** Name unter dem Icon. */
    String name();

    /** Ein Satz für die Liste im AppStore. */
    String kurzbeschreibung();

    /** Längere Beschreibung für die Detailseite. */
    String beschreibung();

    /**
     * Icon-Name. Die Textur liegt unter assets/handymod/textures/gui/&lt;symbol&gt;.png (64×64),
     * genau wie die eingebauten Apps der HandyMod.
     */
    String symbol();

    String version();

    /** Angezeigte Downloadgröße, z. B. "1,2 MB". */
    String groesse();

    /** Kategorie, z. B. "Familie" oder "Werkzeuge". */
    default String kategorie() {
        return "Apps";
    }

    /** Darf die App deinstalliert werden? (Der AppStore selbst nicht.) */
    default boolean entfernbar() {
        return true;
    }

    /** Ist die App ab Werk installiert? */
    default boolean vorinstalliert() {
        return false;
    }

    /**
     * Neue App, die beim ersten Start nach dem Update einmal von selbst installiert wird (damit man sie sofort findet).
     * Danach ganz normal: Wer sie entfernt, bekommt sie nicht wieder aufgedrängt.
     */
    default boolean einmalInstallieren() {
        return false;
    }

    /** Simulierte Downloaddauer in ms (nur Optik – die App steckt bereits in der Mod). */
    default long downloadDauerMs() {
        return 1600;
    }

    /** Öffnet die App auf dem Handy. */
    void oeffnen();

    /** Wird nach erfolgreicher Installation aufgerufen. */
    default void beiInstallation() {
    }

    /** Wird vor der Deinstallation aufgerufen. */
    default void beiDeinstallation() {
    }

    /** Wird beim Start aufgerufen, wenn die App installiert ist. */
    default void beimStartInstalliert() {
    }
}
