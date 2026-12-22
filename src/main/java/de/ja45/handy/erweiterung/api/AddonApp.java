package de.ja45.handy.erweiterung.api;

import java.util.List;

/**
 * Eine App, die ein Addon aufs Handy bringt: Module mit Schaltern und Einstellungen, nach Kategorien sortiert, dazu
 * Knöpfe, Profile und weitere Seiten. Listen werden bei jedem Bild neu abgefragt: Sie dürfen sich ändern, sollten aber
 * nicht jedes Mal neu berechnet werden.
 */
public interface AddonApp {
    /** Eindeutige ID, nur Kleinbuchstaben, Ziffern und _. */
    String id();

    String name();

    /** Ein Satz für die Liste im AppStore. */
    String kurzbeschreibung();

    String beschreibung();

    /**
     * Name des App-Symbols. Das Bild liegt unter {@code assets/handymod/textures/gui/<symbol>.png} (64×64) und kommt
     * aus der JAR des Addons.
     */
    String symbol();

    String version();

    /** Akzentfarbe (ARGB). */
    default int farbe() {
        return 0xFF0A84FF;
    }

    /** Nicht leer = die App ist gesperrt und zeigt nur diesen Text (z. B. „Bitte zuerst anmelden“). */
    default String sperre() {
        return "";
    }

    /** Knopf unter dem Text der Sperre, oder null. */
    default AddonAktion entsperren() {
        return null;
    }

    List<AddonKategorie> kategorien();

    /** Knöpfe oben auf der Startseite, zwei pro Zeile. */
    default List<AddonAktion> aktionen() {
        return List.of();
    }

    /** Weitere Seiten unter den Kategorien. */
    default List<AddonSeite> seiten() {
        return List.of();
    }

    /** Namen der Profile; leer = keine Profilauswahl. */
    default List<String> profile() {
        return List.of();
    }

    /** Nummer des aktiven Profils oder -1. */
    default int aktivesProfil() {
        return -1;
    }

    default void profilWechseln(int nummer) {
    }

    /** Text unter der Profilauswahl, oder leer. */
    default String profilHinweis() {
        return "";
    }

    /** Dauerhaft speichern. Wird kurz nach einer Änderung aufgerufen, nicht bei jedem Klick. */
    default void speichern() {
    }
}
