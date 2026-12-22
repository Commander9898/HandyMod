package de.ja45.handy.erweiterung.api;

import java.util.List;
import java.util.Set;

/**
 * Eine Zeile mit einer Einstellung. {@link #art()} bestimmt, wie die HandyMod sie zeichnet und welche Methoden sie
 * benutzt. Am einfachsten baut man eigene Zeilen mit {@link AddonBau}.
 */
public interface AddonEinstellung {
    enum Art {
        /** An/aus. {@link #wert()} ist ein {@link Boolean}. */
        SCHALTER,
        /** Ganze Zahl mit Regler. {@link #wert()} ist ein {@link Integer}. */
        ZAHL,
        /** Kommazahl mit Regler. {@link #wert()} ist ein {@link Double}. */
        KOMMAZAHL,
        /** Eine der {@link #optionen()}. {@link #wert()} ist ein {@link String}. */
        AUSWAHL,
        /** Farbe. {@link #wert()} ist ein {@link Integer} (ARGB). */
        FARBE,
        /** Taste. {@link #setzen} bekommt eine {@link AddonTaste}, angezeigt wird {@link #text()}. */
        TASTE,
        /** Freier Text: {@link #text()} und {@link #textSetzen}. */
        TEXT,
        /** Einträge aus einer langen Liste auswählen (Blöcke, Items …): {@link #moegliche()}, {@link #gewaehlte()}, {@link #waehlen}. */
        LISTE,
        /** Öffnet eine eigene Seite mit weiteren Zeilen: {@link #inhalt()}. */
        SEITE,
        /** Knopf mit der Beschriftung {@link #name()}: {@link #ausfuehren()}. */
        AKTION,
        /** Nur Anzeige von {@link #text()}. */
        INFO
    }

    /** Eindeutig innerhalb der Gruppe. */
    String id();

    String name();

    /** Erklärung, erscheint beim Zeigen auf die Zeile. */
    default String beschreibung() {
        return "";
    }

    Art art();

    /** false = gerade ausgeblendet (hängt z. B. von einem Schalter ab). */
    default boolean sichtbar() {
        return true;
    }

    /** Aktueller Wert, siehe {@link Art}. */
    default Object wert() {
        return null;
    }

    /** Neuer Wert, siehe {@link Art}. Liefert false, wenn er ungültig war. */
    default boolean setzen(Object wert) {
        return false;
    }

    /** Wert als Text. */
    default String text() {
        Object w = wert();
        return w == null ? "" : String.valueOf(w);
    }

    /** Wert aus Text einlesen. Liefert false, wenn der Text ungültig war. */
    default boolean textSetzen(String text) {
        return false;
    }

    /** Was rechts steht, solange der Text leer ist. */
    default String leer() {
        return "leer";
    }

    /** Wie der Text aussehen muss (z. B. „x, y, z“), oder leer. */
    default String textHinweis() {
        return "";
    }

    default void zuruecksetzen() {
    }

    // ---- ZAHL, KOMMAZAHL

    default double min() {
        return 0;
    }

    default double max() {
        return 1;
    }

    /** Linkes Ende des Reglers. Durch Eintippen gehen auch Werte daneben. */
    default double reglerMin() {
        return min();
    }

    default double reglerMax() {
        return max();
    }

    default int nachkomma() {
        return 2;
    }

    /** true = beim Ziehen am Regler erst am Ende übernehmen. */
    default boolean erstBeimLoslassen() {
        return false;
    }

    // ---- AUSWAHL

    default List<String> optionen() {
        return List.of();
    }

    // ---- FARBE

    /** true, wenn die Farbe auch durch alle Farbtöne laufen kann. */
    default boolean hatRegenbogen() {
        return false;
    }

    default boolean regenbogen() {
        return false;
    }

    default void regenbogenSetzen(boolean an) {
    }

    // ---- LISTE

    /** true = genau ein Eintrag, false = beliebig viele. */
    default boolean einzeln() {
        return false;
    }

    /** Alle Einträge zur Auswahl. Wird einmal beim Öffnen der Liste abgefragt. */
    default List<AddonWahl> moegliche() {
        return List.of();
    }

    /** IDs der ausgewählten Einträge. */
    default Set<String> gewaehlte() {
        return Set.of();
    }

    /** Auswahl ersetzen. Bei {@link #einzeln()} enthält sie genau eine ID. */
    default void waehlen(Set<String> ids) {
    }

    // ---- SEITE

    default List<AddonGruppe> inhalt() {
        return List.of();
    }

    // ---- AKTION

    /** true = vor dem Ausführen einmal nachfragen. */
    default boolean nachfragen() {
        return false;
    }

    /** Liefert eine kurze Meldung für den Spieler, oder null. */
    default String ausfuehren() {
        return null;
    }

    /** true = nach dem Ausführen zurück zur vorigen Seite (z. B. nach „Löschen“). */
    default boolean schliesst() {
        return false;
    }
}
