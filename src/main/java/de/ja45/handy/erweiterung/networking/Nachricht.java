package de.ja45.handy.erweiterung.networking;

/**
 * Eine geparste Family-Link-Nachricht.
 *
 * @param absender  Minecraft-Name des Absenders (wie in der Nachricht angegeben)
 * @param zeit      Zeitstempel des Absenders in Millisekunden
 * @param inhalt    Typ-Buchstabe + Nutzdaten, z. B. "p1f" oder "j"
 * @param signatur  22 Zeichen HMAC
 */
public record Nachricht(String absender, long zeit, String inhalt, String signatur) {
    public char typ() {
        return inhalt.charAt(0);
    }

    public String daten() {
        return inhalt.substring(1);
    }
}
