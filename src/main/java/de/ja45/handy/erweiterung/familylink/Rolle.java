package de.ja45.handy.erweiterung.familylink;

/**
 * Die Rolle, die ICH in einer Verbindung habe.
 *
 * <ul>
 *   <li>{@link #VERWALTER}: Ich habe die Einladung erstellt und stelle die Berechtigungen der anderen Person ein.</li>
 *   <li>{@link #MITGLIED}: Ich habe den Code eingegeben; die andere Person stellt meine Berechtigungen ein.
 *       Ich sehe diese Einschränkungen jederzeit und kann sie pausieren oder die Verbindung beenden.</li>
 * </ul>
 */
public enum Rolle {
    VERWALTER('v'),
    MITGLIED('m');

    private final char kuerzel;

    Rolle(char kuerzel) {
        this.kuerzel = kuerzel;
    }

    public char kuerzel() {
        return kuerzel;
    }

    public Rolle gegenteil() {
        return this == VERWALTER ? MITGLIED : VERWALTER;
    }

    public static Rolle vonKuerzel(char c) {
        for (Rolle r : values()) {
            if (r.kuerzel == c) {
                return r;
            }
        }
        return null;
    }
}
