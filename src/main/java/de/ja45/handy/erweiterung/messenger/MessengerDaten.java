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
    /** Anrufe mit Freunden direkt statt über den Server (bessere Qualität; der Freund sieht technisch die IP-Adresse). */
    public boolean anrufDirekt = true;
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

    /** Gelesen, während keine Verbindung bestand: Name → Nachrichten-Ids, die noch als „geöffnet“ gemeldet werden müssen. */
    public Map<String, List<String>> gelesenOffen = new HashMap<>();
    /** Storys, die der Server noch nicht bestätigt hat (z. B. offline gepostet). */
    public List<OffeneStory> offeneStorys = new ArrayList<>();
    /** Brettspiele mit Freunden (Vier gewinnt, Tic-Tac-Toe) nach Spiel-Id. */
    public Map<String, Partie> spiele = new HashMap<>();

    public static final class OffeneStory {
        public String id;
        /** Dateiname in messenger/stories */
        public String datei;
        public String text;
        public long zeit;
    }

    /** Ein Spiel mit einem Freund: Art, Gegner und alle Züge – daraus ergibt sich das Brett. */
    public static final class Partie {
        public String sid;
        /** „vier“ oder „ttt“ */
        public String art;
        public String mit;
        /** 1 = ich habe eingeladen und fange an, 2 = der andere */
        public int ichBin = 1;
        public List<Integer> zuege = new ArrayList<>();
        /** null oder „ich“/„er“: wer aufgegeben hat */
        public String aufgegeben;
        public long zeit;
    }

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
        /** wartet, gesendet, zugestellt, geoeffnet oder fehler (nur bei eigenen Nachrichten) */
        public String status = "wartet";
        public boolean gesehen;
        /** Warum sie nicht rausging (bei status = fehler). */
        public String grund;
        /** Antwort auf eine andere Nachricht, sonst null. */
        public Antwort antwort;
        /** Spielername → Reaktion (z. B. „herz“), null = keine. */
        public Map<String, String> reaktionen;
        /** Für alle gelöscht: Inhalt ist weg, es bleibt „Nachricht gelöscht“. */
        public boolean geloescht;
        /** Geteilter Standort, sonst null. */
        public Ort ort;
        /** Spiel-Einladung, sonst null. */
        public Einladung spiel;
        /** Eintrag über einen Anruf: „ein“, „aus“, „verpasst“ oder „keine_antwort“, sonst null. */
        public String anruf;
        public boolean video;

        /** Etwas, worauf man antworten oder reagieren kann (kein Anruf-Eintrag, nicht gelöscht)? */
        public boolean normal() {
            return anruf == null && !geloescht;
        }
    }

    public static final class Antwort {
        public String id;
        public String von;
        public String text;
    }

    public static final class Ort {
        public int x;
        public int y;
        public int z;
        public String dim;
        public String welt;
        public String name;
    }

    public static final class Einladung {
        public String sid;
        public String art;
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
        if (gelesenOffen == null) {
            gelesenOffen = new HashMap<>();
        }
        gelesenOffen.values().removeIf(l -> l == null);
        if (offeneStorys == null) {
            offeneStorys = new ArrayList<>();
        }
        offeneStorys.removeIf(s -> s == null || s.id == null || s.datei == null);
        if (spiele == null) {
            spiele = new HashMap<>();
        }
        spiele.values().removeIf(p -> p == null || p.sid == null || p.art == null || p.mit == null || p.zuege == null);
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
            c.nachrichten.removeIf(n -> n == null);
            for (Nachricht n : c.nachrichten) {
                if (n.status == null) {
                    n.status = "wartet";
                }
                if (n.id == null) {
                    n.id = "alt" + n.zeit;
                }
            }
        }
        return this;
    }
}
