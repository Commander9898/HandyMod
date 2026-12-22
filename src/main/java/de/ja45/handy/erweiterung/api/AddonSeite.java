package de.ja45.handy.erweiterung.api;

import java.util.List;

/** Eine weitere Seite einer Addon-App (z. B. „Freunde“). */
public interface AddonSeite {
    String name();

    /** Ein Buchstabe oder Zeichen für das farbige Symbol links; leer = erster Buchstabe des Namens. */
    default String zeichen() {
        return "";
    }

    /** Farbe des Symbols (ARGB), 0 = automatisch. */
    default int farbe() {
        return 0;
    }

    /** Kleiner Text rechts in der Zeile (z. B. eine Anzahl), oder leer. */
    default String wert() {
        return "";
    }

    /** Erklärung oben auf der Seite, oder leer. */
    default String beschreibung() {
        return "";
    }

    List<AddonGruppe> gruppen();
}
