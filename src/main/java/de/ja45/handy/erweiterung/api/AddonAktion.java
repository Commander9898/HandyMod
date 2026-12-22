package de.ja45.handy.erweiterung.api;

/** Ein Knopf auf der Startseite einer Addon-App. */
public interface AddonAktion {
    /** Beschriftung, wird bei jedem Bild abgefragt (z. B. „Fortsetzen (3)“). */
    String name();

    /** true = vor dem Ausführen einmal nachfragen. */
    default boolean nachfragen() {
        return false;
    }

    /** true = hervorgehoben zeichnen (z. B. solange etwas pausiert ist). */
    default boolean hervorgehoben() {
        return false;
    }

    /** Liefert eine kurze Meldung für den Spieler, oder null. */
    String ausfuehren();
}
