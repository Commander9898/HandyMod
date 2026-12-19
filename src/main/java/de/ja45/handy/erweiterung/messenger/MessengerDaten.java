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
        chats.values().removeIf(c -> c == null || c.name == null);
        for (Chat c : chats.values()) {
            if (c.nachrichten == null) {
                c.nachrichten = new ArrayList<>();
            }
        }
        return this;
    }
}
