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
    /** Chats nach Freundesname (klein) */
    public Map<String, Chat> chats = new HashMap<>();

    public static final class Chat {
        public String name;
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
