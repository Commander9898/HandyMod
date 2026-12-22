package de.ja45.handy.relay;

import java.io.IOException;

/**
 * Zweite Kopie der Messenger-Daten außerhalb der Festplatte (Freunde, Gruppen, wartende Nachrichten). Der kostenlose
 * Server bei Render verliert bei jedem Neustart seine Festplatte – mit einer Sicherung geht es danach nahtlos weiter.
 */
interface Sicherung {
    /** Letzter Stand oder null, wenn es noch keinen gibt. Wirft, wenn die Sicherung gerade nicht erreichbar ist. */
    String messengerLaden() throws IOException;

    void messengerSpeichern(String json) throws IOException;

    /** Datenverbrauch des Monats (siehe {@link Datenzaehler}) oder null, wenn es noch keinen gibt. */
    default String verbrauchLaden() throws IOException {
        return null;
    }

    default void verbrauchSpeichern(String json) throws IOException {
    }
}
