package de.ja45.handy.erweiterung.permissions;

import java.util.Locale;

/**
 * Die sechs Family-Link-Berechtigungen. Jede belegt ein festes Bit in der Sperrmaske.
 * Die Bit-Position ist Teil des Netzwerkprotokolls und darf nie geändert werden.
 */
public enum Berechtigung {
    ABBAUEN(0, "abbauen", "Abbauen", "Blöcke abbauen"),
    BAUEN(1, "bauen", "Bauen", "Blöcke platzieren"),
    RENNEN(2, "rennen", "Rennen", "Sprinten"),
    KAEMPFEN(3, "kaempfen", "Kämpfen", "Spieler und Mobs angreifen"),
    ESSEN(4, "essen", "Essen", "Nahrung essen"),
    INTERAGIEREN(5, "interagieren", "Interagieren", "Türen, Truhen, Knöpfe, Dorfbewohner …");

    private final int bit;
    private final String schluessel;
    private final String anzeigeName;
    private final String beschreibung;

    Berechtigung(int bit, String schluessel, String anzeigeName, String beschreibung) {
        this.bit = bit;
        this.schluessel = schluessel;
        this.anzeigeName = anzeigeName;
        this.beschreibung = beschreibung;
    }

    public int bit() {
        return bit;
    }

    public int maske() {
        return 1 << bit;
    }

    public String schluessel() {
        return schluessel;
    }

    public String anzeigeName() {
        return anzeigeName;
    }

    public String beschreibung() {
        return beschreibung;
    }

    /** Maske, in der alle bekannten Bits gesetzt sind. */
    public static int alleBits() {
        int m = 0;
        for (Berechtigung b : values()) {
            m |= b.maske();
        }
        return m;
    }

    public static Berechtigung vonSchluessel(String s) {
        if (s == null) {
            return null;
        }
        String k = s.toLowerCase(Locale.ROOT).trim();
        for (Berechtigung b : values()) {
            if (b.schluessel.equals(k)) {
                return b;
            }
        }
        return null;
    }
}
