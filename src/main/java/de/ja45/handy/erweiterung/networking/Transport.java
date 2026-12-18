package de.ja45.handy.erweiterung.networking;

/**
 * Abstraktion des Übertragungswegs. Im Spiel: private Nachrichten über den Minecraft-Server.
 * In Tests: ein Speicher-Transport, der zwei simulierte Clients verbindet.
 */
public interface Transport {
    /** Eigener Spielername oder null, wenn nicht in einer Welt. */
    String meinName();

    /** true, wenn der Spieler gerade auf demselben Server online ist (Tab-Liste). */
    boolean istOnline(String name);

    /** Verschickt eine fertige Protokollzeile. Liefert false, wenn das gerade nicht möglich ist. */
    boolean senden(String empfaenger, String zeile);
}
