package de.ja45.handy.erweiterung.familylink;

import de.ja45.handy.erweiterung.permissions.Sperrmaske;

/**
 * Eine Family-Link-Verbindung zu einer anderen Person. Wird als JSON gespeichert
 * (deshalb öffentliche Felder und ein leerer Konstruktor für Gson).
 */
public final class Verbindung {
    /** Minecraft-Name der anderen Person. */
    public String name;
    /** UUID der anderen Person, sobald sie einmal in der Tab-Liste gesehen wurde (sonst null). */
    public String uuid;
    /** Meine Rolle in dieser Verbindung. */
    public Rolle rolle;
    /** Gemeinsamer 128-Bit-Schlüssel (Hex). */
    public String schluessel;
    /**
     * Sperrmaske. Bei {@link Rolle#VERWALTER}: was ich für die andere Person eingestellt habe.
     * Bei {@link Rolle#MITGLIED}: was die andere Person für mich eingestellt hat.
     */
    public int gesperrt;
    /** Nur Verwalter: zuletzt vom Mitglied bestätigte Maske, -1 = noch keine Bestätigung. */
    public int bestaetigt = -1;
    /**
     * Bei {@link Rolle#MITGLIED}: ich habe die Einschränkungen dieser Person pausiert.
     * Bei {@link Rolle#VERWALTER}: das Mitglied hat gemeldet, dass es pausiert hat.
     */
    public boolean pausiert;
    /** Zeitstempel der letzten gültigen eingehenden Nachricht (Schutz gegen Wiederholung). */
    public long letzterEingang;
    /** Lokale Uhrzeit des letzten Kontakts (ms), 0 = nie. */
    public long letzterKontakt;
    /** Lokale Uhrzeit der Verbindungsherstellung (ms). */
    public long seit;
    /** Die Verbindung wurde von einer Seite beendet. Sie bleibt sichtbar, bis sie entfernt wird. */
    public boolean beendet;
    /** Kurzer Grund, warum die Verbindung beendet ist (für die Anzeige). */
    public String beendetGrund;

    public Verbindung() {
    }

    public Verbindung(String name, Rolle rolle, String schluessel, long seit) {
        this.name = name;
        this.rolle = rolle;
        this.schluessel = schluessel;
        this.seit = seit;
        this.letzterKontakt = seit;
    }

    public boolean istVerwalter() {
        return rolle == Rolle.VERWALTER;
    }

    public boolean istMitglied() {
        return rolle == Rolle.MITGLIED;
    }

    /** Nur Verwalter: hat das Mitglied den aktuellen Stand bestätigt? */
    public boolean synchronisiert() {
        return bestaetigt == gesperrt;
    }

    /** Diese Verbindung schränkt mich aktuell wirklich ein. */
    public boolean schraenktMichEin() {
        return istMitglied() && !beendet && !pausiert && Sperrmaske.bereinigen(gesperrt) != 0;
    }

    public boolean gleich(String andererName, Rolle andereRolle) {
        return rolle == andereRolle && name != null && name.equalsIgnoreCase(andererName);
    }
}
