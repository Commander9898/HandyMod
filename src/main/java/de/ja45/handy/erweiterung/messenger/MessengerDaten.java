package de.ja45.handy.erweiterung.messenger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** messenger.json: Server-Adresse, Freigaben und alle Chats (Bilder liegen als PNG daneben). */
public final class MessengerDaten {
    public int version = 1;
    /** z. B. „ws://meinserver.de:25580“ oder „wss://relay.example.org“; leer = kein Server */
    public String server = "";
    public boolean standortTeilen = false;
    public boolean geist = false;
    /** Videoanrufe: 0 = Datensparen, 1 = Normal, 2 = Hoch. */
    public int videoQualitaet = 1;
    /**
     * Kopie von Freunden und Gruppen (vom Server), damit sie einen Server-Neustart ohne Daten überleben:
     * Dann schickt der Client sie zurück, und der Server stellt sie wieder her.
     */
    public String instanz = "";
    /** Server-Adresse, zu der die Kopie gehört. */
    public String kopieServer = "";
    public List<KopieFreund> kopieFreunde = new ArrayList<>();
    public List<KopieGruppe> kopieGruppen = new ArrayList<>();

    public static final class KopieFreund {
        public String uuid;
        public String name;
        public String skin;

        public KopieFreund() {
        }

        public KopieFreund(String uuid, String name, String skin) {
            this.uuid = uuid;
            this.name = name;
            this.skin = skin;
        }
    }

    public static final class KopieGruppe {
        public String id;
        public String name;
        public List<KopieFreund> mitglieder = new ArrayList<>();
    }

    /** Flammen (Snapstreaks) nach Freundesname (klein). */
    public Map<String, Flammen.Daten> flammen = new HashMap<>();
    /** true, sobald die Flammen einmal aus dem alten Verlauf aufgebaut wurden. */
    public boolean flammenAufgebaut;

    /** Chats nach Freundesname (klein) */
    public Map<String, Chat> chats = new HashMap<>();

    public static final class Chat {
        public String name;
        /** Gruppen-Id bei Gruppenchats, sonst null. */
        public String gruppe;
        public List<Nachricht> nachrichten = new ArrayList<>();
        public long zuletzt;
        public int ungelesen;
    }

    public static final class Nachricht {
        public String id;
        public boolean vonMir;
        public String text;
        /** Dateiname in messenger/bilder (Snap), sonst null */
        public String bild;
        /** Dateiname in messenger/audio (Sprachnachricht, IMA-ADPCM 16 kHz), sonst null */
        public String audio;
        public long dauer;
        /** Absender in Gruppenchats */
        public String von;
        public long zeit;
        /** wartet, gesendet, zugestellt, geoeffnet (nur bei eigenen Nachrichten) */
        public String status = "wartet";
        public boolean gesehen;
    }

    public MessengerDaten pruefen() {
        if (server == null) {
            server = "";
        }
        if (chats == null) {
            chats = new HashMap<>();
        }
        if (flammen == null) {
            flammen = new HashMap<>();
        }
        flammen.values().removeIf(f -> f == null);
        for (Flammen.Daten f : flammen.values()) {
            if (f.ich == null) {
                f.ich = new ArrayList<>();
            }
            if (f.er == null) {
                f.er = new ArrayList<>();
            }
            if (f.beide == null) {
                f.beide = new ArrayList<>();
            }
        }
        chats.values().removeIf(c -> c == null || c.name == null);
        if (instanz == null) {
            instanz = "";
        }
        if (kopieServer == null) {
            kopieServer = "";
        }
        if (kopieFreunde == null) {
            kopieFreunde = new ArrayList<>();
        }
        kopieFreunde.removeIf(f -> f == null || f.uuid == null || f.name == null);
        if (kopieGruppen == null) {
            kopieGruppen = new ArrayList<>();
        }
        kopieGruppen.removeIf(g -> g == null || g.id == null || g.name == null);
        for (KopieGruppe g : kopieGruppen) {
            if (g.mitglieder == null) {
                g.mitglieder = new ArrayList<>();
            }
            g.mitglieder.removeIf(f -> f == null || f.uuid == null || f.name == null);
        }
        for (Chat c : chats.values()) {
            if (c.nachrichten == null) {
                c.nachrichten = new ArrayList<>();
            }
        }
        return this;
    }
}
