package de.ja45.handy.erweiterung.storage;

import de.ja45.handy.erweiterung.familylink.Verbindung;
import java.util.ArrayList;
import java.util.List;

/** Alles, was Family Link dauerhaft speichert (familylink.json). */
public final class FamilyLinkDaten {
    public static final int AKTUELLE_VERSION = 1;

    public int version = AKTUELLE_VERSION;
    /** Befehl für private Nachrichten. Vanilla: msg. Andere Server: tell, w, whisper, m … */
    public String flusterBefehl = "msg";
    /** Name der in der App ausgewählten Person (oder null). */
    public String ausgewaehlt;
    public List<Verbindung> verbindungen = new ArrayList<>();

    /** Repariert Daten aus älteren oder beschädigten Dateien. */
    public FamilyLinkDaten pruefen() {
        if (verbindungen == null) {
            verbindungen = new ArrayList<>();
        }
        verbindungen.removeIf(v -> v == null || v.name == null || v.rolle == null || v.schluessel == null
                || !v.schluessel.matches("[0-9a-f]{32}") || !v.name.matches("[A-Za-z0-9_]{1,16}"));
        if (flusterBefehl == null || !flusterBefehl.matches("[a-zA-Z0-9_:]{1,32}")) {
            flusterBefehl = "msg";
        }
        version = AKTUELLE_VERSION;
        return this;
    }
}
