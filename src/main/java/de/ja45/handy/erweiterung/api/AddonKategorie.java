package de.ja45.handy.erweiterung.api;

import java.util.List;

/** Eine Kategorie von Modulen. */
public interface AddonKategorie {
    String name();

    /** Ein Buchstabe oder Zeichen für das farbige Symbol links; leer = erster Buchstabe des Namens. */
    default String zeichen() {
        return "";
    }

    /** Farbe des Symbols (ARGB), 0 = automatisch. */
    default int farbe() {
        return 0;
    }

    List<AddonModul> module();
}
