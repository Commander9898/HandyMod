package de.ja45.handy.erweiterung.api;

import java.util.List;

/** Ein Modul: an/aus, Einstellungen in Gruppen, dazu auf Wunsch eine Taste und ein Favoriten-Schalter. */
public interface AddonModul {
    /** Eindeutig innerhalb der App. */
    String id();

    String name();

    String beschreibung();

    /** Weitere Wörter, unter denen die Suche das Modul findet. */
    default String suchworte() {
        return "";
    }

    boolean an();

    void umschalten();

    /** Was das Modul gerade macht (z. B. „Läuft · 12 von 64“), oder leer. */
    default String status() {
        return "";
    }

    List<AddonGruppe> gruppen();

    /** Alle Einstellungen auf Standard. */
    void zuruecksetzen();

    /** true, wenn das Modul eine Taste zum An- und Ausschalten hat. */
    default boolean hatTaste() {
        return false;
    }

    /** Anzeige der Taste, leer = keine. */
    default String taste() {
        return "";
    }

    default void tasteSetzen(AddonTaste taste) {
    }

    /** true, wenn man das Modul als Favorit markieren kann. Favoriten stehen auf der Startseite der App. */
    default boolean hatFavorit() {
        return false;
    }

    default boolean favorit() {
        return false;
    }

    default void favoritSetzen(boolean an) {
    }
}
