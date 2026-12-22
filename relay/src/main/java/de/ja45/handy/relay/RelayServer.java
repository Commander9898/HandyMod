package de.ja45.handy.relay;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * HandyMod-Relay: verbindet die Handys der Spieler – Freunde, Chat (mit „Zugestellt“, „Geöffnet“, „Tippt …“),
 * Snaps, Storys (24 Stunden) und freiwillig geteilte Standorte. Läuft unabhängig vom Minecraft-Server.
 *
 * Start: {@code java -jar handymod-relay.jar [--port 25580] [--daten ./relay-daten] [--offline]}
 */
public final class RelayServer {
    /**
     * 3: Videoanrufe (FaceTime) mit Video-Bildern. 4: Wiederherstellung. 5: Gruppenanrufe. 6: Pixelgram.
     * 7: bestätigte Zustellung, Antworten, Reaktionen, Löschen, Standort, Spiele, verpasste Anrufe.
     * 8: Bild und Ton in Anrufen als Binärpakete, Verbindungsdaten für die Direktverbindung.
     * 9: Datenbremse (Meldung „daten“), Kamera und Bildschirm in einem Sprachanruf dazuschalten.
     */
    static final int PROTOKOLL = 9;
    /** Höchstens so viele Leute gleichzeitig in einem Gruppenanruf. */
    static final int MAX_GRUPPENANRUF = 8;
    static final int MAX_VIDEO_BILD = 200_000; // Base64-Zeichen eines JPEG-Bildes
    static final int MAX_TEXT = 1000;
    static final int MAX_BILD = 2_500_000; // Base64-Zeichen (~1,8 MB PNG)
    static final int MAX_AUDIO = 1_000_000; // Base64-Zeichen (~90 s Sprachnachricht)
    static final int MAX_GRUPPE = 32;
    static final long KLINGELN_MS = 35_000;
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final SecureRandom ZUFALL = new SecureRandom();

    private final int port;
    private final boolean offline;
    private final Speicher speicher;
    private final Pixelgram pixelgram;
    private final Map<String, Sitzung> online = new ConcurrentHashMap<>();
    /** Zuletzt geteilte Standorte (nur im Speicher, gehen bei Neustart verloren). */
    private final Map<String, JsonObject> standorte = new ConcurrentHashMap<>();
    private final ScheduledExecutorService takt = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "Relay-Takt");
        t.setDaemon(true);
        return t;
    });
    private volatile boolean aenderung;
    private ServerSocket server;
    /** Zweite Kopie außerhalb der Festplatte (Supabase) oder null. */
    private final Sicherung sicherung;
    private final Datenzaehler daten;
    private int gemeldeteProzent = -1;
    /** Erst sichern, wenn der alte Stand gelesen wurde – sonst überschreibt ein leerer Server die gute Sicherung. */
    private volatile boolean sicherungErlaubt;
    private volatile boolean sicherungOffen;
    private volatile long letzteSicherung;
    private final java.util.concurrent.atomic.AtomicBoolean sichertGerade = new java.util.concurrent.atomic.AtomicBoolean();
    static final long SICHERN_ALLE_MS = 20_000;
    /** Eine große Sicherung (viele wartende Bilder) kommt seltener dran: im Schnitt höchstens 20 kB pro Sekunde. */
    private static final int SICHERN_BYTES_JE_MS = 20;
    private volatile int letzteSicherungGroesse;
    private static final int MAX_SICHERUNG = 20_000_000;

    public RelayServer(int port, Path daten, boolean offline) throws IOException {
        this(port, daten, offline, pixelgramLager(daten));
    }

    RelayServer(int port, Path daten, boolean offline, PixelgramLager lager) throws IOException {
        this(port, daten, offline, lager, Datenzaehler.grenzeAusUmgebung(System.getenv("HANDY_DATEN_GB"), System.getenv("RENDER") != null));
    }

    RelayServer(int port, Path daten, boolean offline, PixelgramLager lager, long datenGrenze) throws IOException {
        this.port = port;
        this.offline = offline;
        this.speicher = new Speicher(daten);
        this.sicherung = lager instanceof Sicherung si ? si : null;
        this.daten = new Datenzaehler(datenGrenze, daten.resolve("verbrauch.json"), sicherung, System::currentTimeMillis);
        if (lager instanceof SupabaseLager sl) {
            sl.zaehler(this.daten::raus);
        }
        this.pixelgram = new Pixelgram(lager, new Pixelgram.Ausgang() {
            @Override
            public void an(String uuid, JsonObject o) {
                senden(uuid, o);
            }

            @Override
            public Iterable<String> online() {
                return List.copyOf(online.keySet());
            }
        }, MAX_BILD, admins(), System::currentTimeMillis);
    }

    /** Supabase, wenn SUPABASE_URL und SUPABASE_KEY gesetzt sind (dauerhaft), sonst die eigene Festplatte. */
    private static PixelgramLager pixelgramLager(Path daten) throws IOException {
        String url = System.getenv("SUPABASE_URL");
        String key = System.getenv("SUPABASE_KEY");
        if (url != null && !url.isBlank() && key != null && !key.isBlank()) {
            return new SupabaseLager(url, key);
        }
        return new LokalesLager(daten.resolve("pixelgram"));
    }

    /** Minecraft-Namen (Komma-getrennt in HANDY_ADMINS), die jeden Pixelgram-Post und -Kommentar löschen dürfen. */
    private static Set<String> admins() {
        Set<String> a = new HashSet<>();
        String env = System.getenv("HANDY_ADMINS");
        if (env != null) {
            for (String n : env.split("[,;\\s]+")) {
                if (!n.isBlank()) {
                    a.add(n.trim().toLowerCase(java.util.Locale.ROOT));
                }
            }
        }
        return a;
    }

    /** Pixelgram laden – klappt es nicht (Supabase gerade weg), alle 30 Sekunden nochmal. */
    private void pixelgramLaden() {
        Thread.ofVirtual().start(() -> {
            while (server != null && !server.isClosed()) {
                try {
                    pixelgram.laden();
                    System.out.println("[Relay] Pixelgram geladen: " + pixelgram.art());
                    return;
                } catch (Exception e) {
                    System.err.println("[Relay] Pixelgram konnte nicht laden (" + pixelgram.art() + "): " + e.getMessage());
                }
                try {
                    Thread.sleep(30_000);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
    }

    /** Für Tests: ist Pixelgram geladen? */
    boolean pixelgramBereit() {
        return pixelgram.bereit();
    }

    public static void main(String[] args) throws Exception {
        int port = 25580;
        Path daten = Path.of("relay-daten");
        boolean offline = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port" -> port = Integer.parseInt(args[++i]);
                case "--daten" -> daten = Path.of(args[++i]);
                case "--offline" -> offline = true;
                default -> {
                    System.out.println("Benutzung: java -jar handymod-relay.jar [--port 25580] [--daten ordner] [--offline]");
                    return;
                }
            }
        }
        String env = System.getenv("HANDY_RELAY_PORT");
        if (env != null && !env.isBlank()) {
            port = Integer.parseInt(env.trim());
        }
        RelayServer s = new RelayServer(port, daten, offline);
        Runtime.getRuntime().addShutdownHook(new Thread(s::stoppen));
        s.starten();
        System.out.println("[Relay] HandyMod-Relay laeuft auf Port " + s.port() + (offline
                ? " – TESTMODUS ohne Mojang-Anmeldung - jeder kann jeden Namen benutzen!" : " (Anmeldung ueber Mojang)"));
        Thread.currentThread().join();
    }

    public int port() {
        return server == null ? port : server.getLocalPort();
    }

    /** Nach einem Neustart ohne Festplatte: letzten Stand aus der Sicherung holen, bevor sich jemand anmeldet. */
    private void sicherungLaden() {
        if (sicherung == null) {
            return;
        }
        if (speicher.geladenVonPlatte) {
            sicherungErlaubt = true;
            return;
        }
        for (int versuch = 1; versuch <= 2; versuch++) {
            try {
                String json = sicherung.messengerLaden();
                boolean da = json != null && speicher.uebernehmen(json);
                sicherungErlaubt = true;
                System.out.println("[Relay] Messenger-Sicherung: " + (da ? "geladen" : "noch keine vorhanden"));
                return;
            } catch (IOException | RuntimeException e) {
                System.err.println("[Relay] Messenger-Sicherung nicht erreichbar (Versuch " + versuch + "): " + e.getMessage());
            }
        }
    }

    /** Daten auf die Festplatte (und später in die Sicherung). Der Text entsteht unter der Sperre, geschrieben wird danach. */
    private void speichern() {
        String json;
        synchronized (this) {
            aenderung = false;
            json = speicher.alsJson();
        }
        speicher.schreiben(json);
        sicherungOffen = true;
    }

    private void sichern() {
        if (sicherung == null || !sicherungErlaubt || !sicherungOffen || !sichertGerade.compareAndSet(false, true)) {
            return;
        }
        try {
            sicherungOffen = false;
            letzteSicherung = System.currentTimeMillis();
            String json;
            synchronized (this) {
                json = speicher.alsJsonHoechstens(MAX_SICHERUNG);
            }
            letzteSicherungGroesse = json.length();
            sicherung.messengerSpeichern(json);
        } catch (IOException | RuntimeException e) {
            sicherungOffen = true; // beim nächsten Mal wieder
            System.err.println("[Relay] Messenger-Sicherung fehlgeschlagen: " + e.getMessage());
        } finally {
            sichertGerade.set(false);
        }
    }

    public void starten() throws IOException {
        sicherungLaden();
        server = new ServerSocket();
        server.setReuseAddress(true);
        server.bind(new InetSocketAddress(port));
        Thread annahme = new Thread(this::annehmen, "Relay-Annahme");
        annahme.setDaemon(true);
        annahme.start();
        takt.scheduleAtFixedRate(this::takt, 5, 5, TimeUnit.SECONDS);
        pixelgramLaden();
    }

    public void stoppen() {
        try {
            if (server != null) {
                server.close();
            }
        } catch (IOException ignored) {
            // schon zu
        }
        for (Sitzung s : new ArrayList<>(online.values())) {
            s.ws.close();
            unbestaetigtesRetten(s);
        }
        takt.shutdownNow();
        speichern();
        sichern();
        daten.takt(true);
    }

    private void annehmen() {
        while (!server.isClosed()) {
            try {
                Socket s = server.accept();
                Thread.ofVirtual().start(() -> verbindung(s));
            } catch (IOException e) {
                if (server.isClosed()) {
                    return;
                }
            }
        }
    }

    private void takt() {
        try {
            boolean weg;
            synchronized (this) {
                weg = speicher.aufraeumen(System.currentTimeMillis());
            }
            if (weg || aenderung) {
                speichern();
            }
            long jetzt = System.currentTimeMillis();
            if (sicherungOffen && jetzt - letzteSicherung > SICHERN_ALLE_MS + letzteSicherungGroesse / SICHERN_BYTES_JE_MS) {
                Thread.ofVirtual().start(this::sichern);
            }
            datenTakt();
            for (Anruf a : new ArrayList<>(anrufe.values())) {
                if (!a.aktiv && jetzt - a.start > KLINGELN_MS) {
                    anrufEnde(a.id, "keine_antwort");
                }
            }
            standorte.values().removeIf(o -> jetzt - o.get("zeit").getAsLong() > 10 * 60_000);
        } catch (Exception e) {
            System.err.println("[Relay] Takt: " + e);
        }
    }

    private final java.util.concurrent.atomic.AtomicBoolean zaehltGerade = new java.util.concurrent.atomic.AtomicBoolean();

    void datenTakt() {
        if (!daten.begrenzt()) {
            return;
        }
        if (zaehltGerade.compareAndSet(false, true)) {
            Thread.ofVirtual().start(() -> {
                try {
                    daten.takt(false);
                } finally {
                    zaehltGerade.set(false);
                }
            });
        }
        int p = daten.prozent();
        if (p != gemeldeteProzent) {
            gemeldeteProzent = p;
            JsonObject o = datenStand();
            for (Sitzung s : online.values()) {
                if (s.kann >= 9) {
                    s.senden(o);
                }
            }
        }
    }

    /** Wie viel vom Monats-Kontingent weg ist und wie sparsam Anrufe über den Server deshalb sein müssen. */
    private JsonObject datenStand() {
        JsonObject o = obj("daten");
        o.addProperty("stufe", daten.stufe());
        o.addProperty("prozent", daten.prozent());
        return o;
    }

    /** Für Tests. */
    Datenzaehler daten() {
        return daten;
    }

    // ------------------------------------------------------------------ Sitzung

    final class Sitzung {
        final WebSocket ws;
        final String serverId;
        String uuid;
        String name;
        /** Namen (klein), deren Online-Status diese Sitzung wissen will (Family-Link-Verbindungen). */
        final Set<String> beobachtet = ConcurrentHashMap.newKeySet();
        private final LinkedBlockingQueue<Object> ausgang = new LinkedBlockingQueue<>(2000);
        private long fensterStart;
        private int fensterAnzahl;
        /** Protokoll, das die Mod dieser Sitzung beherrscht (alte Mods: 1). */
        volatile int kann = 1;
        /** Verschickte, aber noch nicht bestätigte Ereignisse (Nummer → Ereignis), nur bei Mods ab Protokoll 7. */
        private final Map<String, JsonObject> offen = new java.util.LinkedHashMap<>();
        private long nummer;
        private boolean zu;

        /**
         * Wichtiges Ereignis schicken und merken, bis die Mod es bestätigt. Liefert false, wenn die Sitzung schon
         * zu ist (dann gehört es in die Warteschlange).
         */
        boolean zuverlaessig(JsonObject o) {
            JsonObject k;
            synchronized (offen) {
                if (zu) {
                    return false;
                }
                if (kann < 7) {
                    senden(o);
                    return true;
                }
                k = o.deepCopy();
                String q = Long.toString(++nummer);
                k.addProperty("q", q);
                offen.put(q, o);
                senden(k);
            }
            return true;
        }

        /** Bestätigtes Ereignis (oder null, wenn die Nummer unbekannt ist). */
        JsonObject bestaetigt(String q) {
            synchronized (offen) {
                return offen.remove(q);
            }
        }

        /** Sitzung ist vorbei: alles, was nie bestätigt wurde. */
        List<JsonObject> rest() {
            synchronized (offen) {
                zu = true;
                List<JsonObject> l = new ArrayList<>(offen.values());
                offen.clear();
                return l;
            }
        }

        /** Letzte Nachricht noch rausschicken und erst dann schließen (sonst kommt sie nie an). */
        void abschied(String text) {
            fehler(this, text);
            ende();
        }

        Sitzung(WebSocket ws) {
            this.ws = ws;
            this.serverId = HexFormat.of().formatHex(ZUFALL.generateSeed(10));
            Thread.ofVirtual().start(() -> {
                try {
                    while (true) {
                        Object o = ausgang.take();
                        if (o instanceof byte[] b) {
                            ws.senden(b);
                            wartend.addAndGet(-b.length);
                            continue;
                        }
                        String t = (String) o;
                        if (t.isEmpty()) {
                            ws.verabschieden();
                            return;
                        }
                        ws.senden(t);
                    }
                } catch (Exception e) {
                    ws.close();
                }
            });
        }

        void senden(JsonObject o) {
            if (!ausgang.offer(o.toString())) {
                ws.close(); // hängt hoffnungslos hinterher
            }
        }

        /** Video-Bild nur weitergeben, wenn die Leitung zum Empfänger frei ist – sonst lieber verwerfen als verzögern. */
        void sendenVideo(JsonObject o) {
            if (ausgang.size() > 4) {
                return;
            }
            senden(o);
        }

        /** Bytes, die noch auf dem Weg zu diesem Spieler warten. */
        private final java.util.concurrent.atomic.AtomicInteger wartend = new java.util.concurrent.atomic.AtomicInteger();

        /** Bild oder Ton im Anruf. Staut es sich, fallen Bilder weg – der Ton bleibt. */
        void sendenBinaer(byte[] d, boolean bild) {
            if (bild && wartend.get() > 220_000) {
                return;
            }
            wartend.addAndGet(d.length);
            if (!ausgang.offer(d)) {
                ws.close();
            }
        }

        private long binaerFenster;
        private int binaerAnzahl;
        private int binaerBytes;

        /** Bild und Ton zusammen: höchstens 260 Pakete und 600 kB pro Sekunde. */
        boolean binaerDrosseln(int bytes) {
            long jetzt = System.currentTimeMillis();
            if (jetzt - binaerFenster > 1000) {
                binaerFenster = jetzt;
                binaerAnzahl = 0;
                binaerBytes = 0;
            }
            binaerBytes += bytes;
            return ++binaerAnzahl > 260 || binaerBytes > 600_000;
        }

        void ende() {
            ausgang.offer("");
        }

        private long audioFenster;
        private int audioAnzahl;
        /** Laufender oder klingelnder Anruf dieser Sitzung (Id), sonst null. */
        volatile String anruf;

        long videoFenster;
        int videoAnzahl;

        /** Video-Bilder: höchstens 25 pro Sekunde (8, wenn die Daten knapp werden; keins, wenn sie fast weg sind). */
        boolean videoDrosseln() {
            int stufe = daten.stufe();
            if (stufe == Datenzaehler.NUR_TON) {
                return true;
            }
            long jetzt = System.currentTimeMillis();
            if (jetzt - videoFenster > 1000) {
                videoFenster = jetzt;
                videoAnzahl = 0;
            }
            return ++videoAnzahl > (stufe == Datenzaehler.SPARSAM ? 8 : 25);
        }

        private long bildFenster;
        private int bildAnzahl;

        /** Pixelgram-Bilder beim Durchscrollen: höchstens 60 Anfragen in 10 Sekunden. */
        boolean bildDrosseln() {
            long jetzt = System.currentTimeMillis();
            if (jetzt - bildFenster > 10_000) {
                bildFenster = jetzt;
                bildAnzahl = 0;
            }
            return ++bildAnzahl > 60;
        }

        boolean audioDrosseln() {
            long jetzt = System.currentTimeMillis();
            if (jetzt - audioFenster > 1000) {
                audioFenster = jetzt;
                audioAnzahl = 0;
            }
            return ++audioAnzahl > 60;
        }

        boolean drosseln() {
            long jetzt = System.currentTimeMillis();
            if (jetzt - fensterStart > 10_000) {
                fensterStart = jetzt;
                fensterAnzahl = 0;
            }
            return ++fensterAnzahl > 60;
        }
    }

    private void verbindung(Socket socket) {
        WebSocket ws;
        try {
            ws = WebSocket.annehmen(socket, "HandyMod-Relay läuft (Protokoll " + PROTOKOLL + "). Verbinde dich über die HandyMod.\n"
                    + (daten.begrenzt() ? "Daten in diesem Monat: " + daten.prozent() + " %\n" : ""), daten::raus);
        } catch (IOException e) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // egal
            }
            return;
        }
        if (ws == null) {
            return;
        }
        Sitzung s = new Sitzung(ws);
        try (ws) {
            JsonObject hallo = obj("hallo");
            hallo.addProperty("serverId", s.serverId);
            hallo.addProperty("protokoll", PROTOKOLL);
            hallo.addProperty("offline", offline);
            s.senden(hallo);
            Object nachricht;
            while ((nachricht = ws.lesen()) != null) {
                if (nachricht instanceof byte[] b) {
                    if (s.uuid != null && !s.binaerDrosseln(b.length)) {
                        binaer(s, b);
                    }
                    continue;
                }
                String text = (String) nachricht;
                JsonObject o;
                try {
                    JsonElement e = JsonParser.parseString(text);
                    if (!e.isJsonObject()) {
                        continue;
                    }
                    o = e.getAsJsonObject();
                } catch (Exception e) {
                    continue;
                }
                String typ = str(o, "t");
                boolean audio = "audio".equals(typ);
                boolean video = "video".equals(typ);
                boolean pgBild = "pg_bild".equals(typ);
                if (pgBild ? s.bildDrosseln() : video ? s.videoDrosseln() : audio ? s.audioDrosseln() : s.drosseln()) {
                    if (video || pgBild) {
                        continue; // zu viele Bilder: still verwerfen statt Fehlermeldung
                    }
                    fehler(s, "Zu viele Nachrichten – kurz warten.");
                    continue;
                }
                try {
                    verarbeiten(s, o);
                } catch (Exception e) {
                    fehler(s, "Ungültige Anfrage.");
                }
            }
        } catch (IOException ignored) {
            // Verbindung weg
        } finally {
            s.ende();
            abmelden(s);
        }
    }

    /** Was die Mod nie bestätigt hat, kommt zurück in die Warteschlange – bzw. gleich zur neuen Verbindung desselben Spielers. */
    private void unbestaetigtesRetten(Sitzung s) {
        List<JsonObject> rest = s.rest();
        if (rest.isEmpty()) {
            return;
        }
        Sitzung neu = online.get(s.uuid);
        if (neu != null && neu != s) {
            for (JsonObject o : rest) {
                zustellen(s.uuid, o);
            }
            return;
        }
        synchronized (this) {
            speicher.zurueckreihen(s.uuid, rest);
            aenderung = true;
        }
    }

    /**
     * Wichtiges Ereignis an einen Spieler: online sofort (mit Bestätigung), sonst wartet es, bis er wieder da ist.
     * Liefert false, wenn seine Warteschlange voll ist.
     */
    private boolean zustellen(String uuid, JsonObject o) {
        Sitzung zs = online.get(uuid);
        if (zs != null && zs.zuverlaessig(o)) {
            if (zs.kann < 7) {
                zugestellt(o); // alte Mods bestätigen nichts
            }
            return true;
        }
        synchronized (this) {
            aenderung = true;
            return speicher.einreihen(uuid, o);
        }
    }

    /** Mod bestätigt angekommene Ereignisse. */
    private void angekommen(Sitzung s, JsonObject o) {
        if (!o.has("q") || !o.get("q").isJsonArray()) {
            return;
        }
        for (JsonElement e : o.getAsJsonArray("q")) {
            JsonObject da = s.bestaetigt(e.getAsString());
            if (da != null) {
                zugestellt(da);
            }
        }
    }

    /** „Zugestellt“/„Geöffnet“ an den Absender – ist er offline, erfährt er es beim nächsten Anmelden. */
    private void quittung(String absender, String id, String art, String von) {
        Sitzung s = online.get(absender);
        if (s == null) {
            synchronized (this) {
                speicher.quittungMerken(absender, id, art);
                aenderung = true;
            }
            return;
        }
        s.senden(quittungBauen(id, art, von));
    }

    private static JsonObject quittungBauen(String id, String art, String von) {
        JsonObject z = obj(art);
        if ("geoeffnet".equals(art)) {
            JsonArray ids = new JsonArray();
            ids.add(id);
            z.add("ids", ids);
            if (von != null) {
                z.addProperty("von", von);
            }
        } else {
            z.addProperty("id", id);
        }
        return z;
    }

    private void abmelden(Sitzung s) {
        if (s.uuid == null) {
            return;
        }
        unbestaetigtesRetten(s);
        if (s.anruf != null) {
            if (gruppenAnrufe.containsKey(s.anruf)) {
                gruppenAnrufVerlassen(s, s.anruf);
            } else {
                anrufEnde(s.anruf, "verbindung");
            }
        }
        boolean warAktuell = online.remove(s.uuid, s);
        if (warAktuell) {
            synchronized (this) {
                Speicher.Benutzer b = speicher.benutzer(s.uuid);
                if (b != null) {
                    b.zuletzt = System.currentTimeMillis();
                }
                aenderung = true;
            }
            JsonObject o = obj("status");
            o.addProperty("name", s.name);
            o.addProperty("online", false);
            anFreunde(s.uuid, o);
            praesenzMelden(s.name, false);
        }
    }

    // ------------------------------------------------------------------ Protokoll

    private void verarbeiten(Sitzung s, JsonObject o) throws IOException {
        String t = str(o, "t");
        if (t == null) {
            return;
        }
        if (s.uuid == null) {
            if (t.equals("login")) {
                login(s, o);
            } else {
                fehler(s, "Erst anmelden.");
            }
            return;
        }
        switch (t) {
            case "ping" -> s.senden(obj("pong"));
            case "angekommen" -> angekommen(s, o);
            case "reaktion" -> reaktion(s, o);
            case "loeschen" -> loeschen(s, o);
            case "spiel" -> spiel(s, o);
            case "freunde" -> freundesliste(s);
            case "wiederherstellen" -> wiederherstellen(s, o);
            case "anfrage" -> anfrage(s, str(o, "an"));
            case "annehmen" -> annehmen(s, str(o, "von"));
            case "ablehnen" -> ablehnen(s, str(o, "von"));
            case "entfernen" -> entfernen(s, str(o, "name"));
            case "automatisch" -> automatisch(s, o);
            case "nachricht" -> nachricht(s, o);
            case "gelesen" -> gelesen(s, o);
            case "tippt" -> {
                if (o.has("gruppe")) {
                    tipptGruppe(s, str(o, "gruppe"));
                } else {
                    tippt(s, str(o, "an"));
                }
            }
            case "standort" -> standort(s, o);
            case "standort_aus" -> standortAus(s);
            case "story" -> story(s, o);
            case "story_holen" -> storyHolen(s, str(o, "id"));
            case "story_gesehen" -> storyGesehen(s, str(o, "id"));
            case "story_loeschen" -> storyLoeschen(s, str(o, "id"));
            case "fl" -> familyLink(s, o);
            case "gruppe_neu" -> gruppeNeu(s, o);
            case "gruppe_hinzufuegen" -> gruppeHinzufuegen(s, str(o, "id"), str(o, "name"));
            case "gruppe_verlassen" -> gruppeVerlassen(s, str(o, "id"));
            case "gruppe_umbenennen" -> gruppeUmbenennen(s, str(o, "id"), str(o, "name"));
            case "anruf" -> anruf(s, str(o, "an"), str(o, "id"), o.has("video") && o.get("video").getAsBoolean());
            case "anruf_annehmen" -> anrufAnnehmen(s, str(o, "id"));
            case "anruf_ablehnen", "anruf_ende" -> {
                Anruf a = str(o, "id") == null ? null : anrufe.get(str(o, "id"));
                if (a != null && a.anderer(s) != null) { // nur wer selbst dabei ist, darf ihn beenden
                    anrufEnde(a.id, t.equals("anruf_ablehnen") ? "abgelehnt" : "aufgelegt");
                }
            }
            case "audio" -> {
                if (!gruppenAudio(s, o)) {
                    audio(s, o);
                }
            }
            case "video" -> {
                if (!gruppenVideo(s, o)) {
                    video(s, o);
                }
            }
            case "signal" -> signal(s, o);
            case "video_status" -> {
                if (!gruppenStatus(s, o)) {
                    videoStatus(s, o);
                }
            }
            case "gruppenanruf_start" -> gruppenAnrufStart(s, str(o, "gruppe"), str(o, "id"), o.has("video") && o.get("video").getAsBoolean());
            case "gruppenanruf_beitreten" -> gruppenAnrufBeitreten(s, str(o, "id"));
            case "gruppenanruf_verlassen" -> gruppenAnrufVerlassen(s, str(o, "id"));
            case "gruppenanruf_ablehnen" -> { }
            case "gruppenanruf_stumm" -> gruppenStumm(s, o);
            case "beobachten" -> beobachten(s, o);
            default -> {
                if (t.startsWith("pg_")) {
                    pixelgram.verarbeiten(s.uuid, s.name, o);
                } else {
                    fehler(s, "Unbekannt: " + t);
                }
            }
        }
    }

    private void login(Sitzung s, JsonObject o) {
        String name = str(o, "name");
        if (name == null || !NAME.matcher(name).matches()) {
            s.abschied("Ungültiger Name.");
            return;
        }
        if (o.has("protokoll") && o.get("protokoll").getAsInt() > PROTOKOLL) {
            fehler(s, "Der Relay-Server ist älter als deine Mod – bitte den Server aktualisieren.");
        }
        Mojang.Profil p;
        if (offline) {
            p = new Mojang.Profil(Mojang.offlineUuid(name), name, str(o, "skin"));
        } else {
            p = Mojang.hasJoined(name, s.serverId);
            if (p == null) {
                s.abschied("Anmeldung bei Mojang fehlgeschlagen. Ist dein Minecraft-Konto angemeldet?");
                return;
            }
        }
        s.uuid = p.uuid();
        s.name = p.name();
        s.kann = o.has("kann") ? Math.max(1, Math.min(PROTOKOLL, o.get("kann").getAsInt())) : 1;
        Sitzung alt = online.put(s.uuid, s);
        if (alt != null && alt != s) {
            alt.senden(obj("ersetzt"));
            alt.abschied("Du hast dich woanders angemeldet.");
        }
        List<JsonObject> warten;
        Map<String, String> quittungen;
        synchronized (this) {
            speicher.anmelden(p.uuid(), p.name(), p.skin());
            warten = speicher.abholen(p.uuid());
            quittungen = speicher.quittungenAbholen(p.uuid());
            aenderung = true;
        }
        JsonObject w = obj("willkommen");
        w.addProperty("name", p.name());
        w.addProperty("uuid", p.uuid());
        w.addProperty("offline", offline);
        synchronized (this) {
            w.addProperty("instanz", speicher.instanz());
        }
        if (p.skin() != null) {
            w.addProperty("skin", p.skin());
        }
        s.senden(w);
        if (s.kann >= 9 && daten.begrenzt()) {
            s.senden(datenStand());
        }
        freundesliste(s);
        gruppenSchicken(s.uuid);
        quittungen.forEach((id, art) -> s.senden(quittungBauen(id, art, null)));
        for (JsonObject n : warten) {
            zustellen(s.uuid, n);
        }
        storysSchicken(s);
        Thread.ofVirtual().start(() -> pixelgram.anmelden(p.uuid(), p.name(), p.skin()));
        JsonObject on = obj("status");
        on.addProperty("name", s.name);
        on.addProperty("online", true);
        anFreunde(s.uuid, on);
        praesenzMelden(s.name, true);
        // eigene, noch gemerkte Freigaben (Family Link) erneut prüfen
        pruefeAutomatisch(s.uuid);
    }

    private synchronized JsonObject eintrag(String uuid) {
        Speicher.Benutzer b = speicher.benutzer(uuid);
        JsonObject e = new JsonObject();
        e.addProperty("uuid", uuid);
        e.addProperty("name", b == null || b.name == null ? "?" : b.name);
        if (b != null && b.skin != null) {
            e.addProperty("skin", b.skin);
        }
        e.addProperty("online", online.containsKey(uuid));
        if (b != null) {
            e.addProperty("zuletzt", b.zuletzt);
        }
        return e;
    }

    private void freundesliste(Sitzung s) {
        JsonObject o = obj("freunde");
        JsonArray liste = new JsonArray();
        JsonArray ein = new JsonArray();
        JsonArray aus = new JsonArray();
        List<String> fr;
        Set<String> eingehend;
        Set<String> gesendet;
        Set<String> wartend;
        synchronized (this) {
            wartend = speicher.wartend(s.uuid);
            fr = speicher.freunde(s.uuid);
            eingehend = speicher.eingehend(s.uuid);
            gesendet = speicher.gesendet(s.uuid);
        }
        for (String f : fr) {
            JsonObject e = eintrag(f);
            JsonObject st = standorte.get(f);
            if (st != null) {
                e.add("standort", st);
            }
            liste.add(e);
        }
        eingehend.forEach(u -> ein.add(eintrag(u)));
        gesendet.forEach(u -> aus.add(eintrag(u)));
        o.add("liste", liste);
        o.add("anfragen", ein);
        o.add("gesendet", aus);
        JsonArray wa = new JsonArray();
        for (String u : wartend) {
            wa.add(u);
        }
        o.add("wartend", wa);
        s.senden(o);
    }

    private void liste(String uuid) {
        Sitzung s = online.get(uuid);
        if (s != null) {
            freundesliste(s);
        }
    }

    private void anfrage(Sitzung s, String an) {
        Speicher.Benutzer ziel;
        boolean sofort;
        synchronized (this) {
            ziel = speicher.perName(an);
            if (ziel == null) {
                fehler(s, an + " hat den Messenger noch nie geöffnet.");
                return;
            }
            if (ziel.uuid.equals(s.uuid) || speicher.befreundet(s.uuid, ziel.uuid)) {
                return;
            }
            sofort = speicher.hatAnfrage(ziel.uuid, s.uuid);
            if (sofort) {
                speicher.befreunden(s.uuid, ziel.uuid);
            } else {
                speicher.anfrage(s.uuid, ziel.uuid);
            }
            aenderung = true;
        }
        liste(s.uuid);
        liste(ziel.uuid);
        if (!sofort) {
            JsonObject o = obj("anfrage");
            o.addProperty("von", s.name);
            senden(ziel.uuid, o);
        } else {
            neuerFreund(s.uuid, ziel.uuid);
        }
    }

    private void annehmen(Sitzung s, String von) {
        Speicher.Benutzer b;
        synchronized (this) {
            b = speicher.perName(von);
            if (b == null || !speicher.hatAnfrage(b.uuid, s.uuid)) {
                return;
            }
            speicher.befreunden(s.uuid, b.uuid);
            aenderung = true;
        }
        liste(s.uuid);
        liste(b.uuid);
        neuerFreund(s.uuid, b.uuid);
    }

    private void neuerFreund(String a, String b) {
        Speicher.Benutzer ba;
        Speicher.Benutzer bb;
        synchronized (this) {
            ba = speicher.benutzer(a);
            bb = speicher.benutzer(b);
        }
        JsonObject fa = obj("neuer_freund");
        fa.addProperty("name", bb.name);
        senden(a, fa);
        JsonObject fb = obj("neuer_freund");
        fb.addProperty("name", ba.name);
        senden(b, fb);
    }

    private void ablehnen(Sitzung s, String von) {
        Speicher.Benutzer b;
        synchronized (this) {
            b = speicher.perName(von);
            if (b == null) {
                return;
            }
            speicher.entferneAnfrage(b.uuid, s.uuid);
            aenderung = true;
        }
        liste(s.uuid);
        liste(b.uuid);
    }

    private void entfernen(Sitzung s, String name) {
        Speicher.Benutzer b;
        synchronized (this) {
            b = speicher.perName(name);
            if (b == null) {
                return;
            }
            speicher.entfreunden(s.uuid, b.uuid);
            speicher.anspruchWeg(s.uuid, b.uuid);
            // auch die Family-Link-Freigabe zurücknehmen, sonst entsteht die Freundschaft sofort wieder
            Set<String> auto = new HashSet<>(speicher.automatischNamen(s.uuid));
            auto.remove(b.name.toLowerCase(java.util.Locale.ROOT));
            speicher.automatisch(s.uuid, auto);
            aenderung = true;
        }
        liste(s.uuid);
        liste(b.uuid);
    }

    private void automatisch(Sitzung s, JsonObject o) {
        Set<String> namen = new HashSet<>();
        if (o.has("namen")) {
            for (JsonElement e : o.getAsJsonArray("namen")) {
                String n = e.getAsString();
                if (NAME.matcher(n).matches() && namen.size() < 100) {
                    namen.add(n);
                }
            }
        }
        synchronized (this) {
            speicher.automatisch(s.uuid, namen);
            aenderung = true;
        }
        pruefeAutomatisch(s.uuid);
    }

    private void pruefeAutomatisch(String uuid) {
        List<String> neu = new ArrayList<>();
        synchronized (this) {
            for (String n : speicher.automatischNamen(uuid)) {
                Speicher.Benutzer b = speicher.perName(n);
                if (b != null && !speicher.befreundet(uuid, b.uuid) && speicher.gegenseitigAutomatisch(uuid, b.uuid)) {
                    speicher.befreunden(uuid, b.uuid);
                    neu.add(b.uuid);
                    aenderung = true;
                }
            }
        }
        if (!neu.isEmpty()) {
            liste(uuid);
            for (String b : neu) {
                liste(b);
                neuerFreund(uuid, b);
            }
        }
    }

    private void nachricht(Sitzung s, JsonObject o) {
        String an = str(o, "an");
        String gruppeId = str(o, "gruppe");
        String id = str(o, "id");
        String text = str(o, "text");
        String bild = str(o, "bild");
        String audio = str(o, "audio");
        if (id == null || id.length() > 64 || (text == null && bild == null && audio == null)) {
            return;
        }
        if (text != null && text.length() > MAX_TEXT) {
            nichtGesendet(s, id, "Nachricht zu lang.", true);
            return;
        }
        if ((bild != null && bild.length() > MAX_BILD) || (audio != null && audio.length() > MAX_AUDIO)) {
            nichtGesendet(s, id, bild != null ? "Bild zu groß." : "Sprachnachricht zu lang.", true);
            return;
        }
        List<String> empfaenger = new ArrayList<>();
        String antwortAn;
        synchronized (this) {
            if (gruppeId != null) {
                Speicher.Gruppe g = speicher.gruppe(gruppeId);
                if (g == null || !g.mitglieder.contains(s.uuid)) {
                    nichtGesendet(s, id, "Du bist nicht in dieser Gruppe.", true);
                    return;
                }
                for (String m : g.mitglieder) {
                    if (!m.equals(s.uuid)) {
                        empfaenger.add(m);
                    }
                }
                antwortAn = g.name;
            } else {
                Speicher.Benutzer ziel = speicher.perName(an);
                if (ziel == null || !speicher.befreundet(s.uuid, ziel.uuid)) {
                    // Nach einem Server-Neustart: Freundschaft kommt zurück, sobald der andere online war – Nachricht wartet solange
                    boolean kommtZurueck = !speicher.wartend(s.uuid).isEmpty() && (ziel == null || speicher.wartend(s.uuid).contains(ziel.uuid));
                    nichtGesendet(s, id, kommtZurueck ? "Wartet, bis " + an + " wieder online ist." : "Ihr seid keine Freunde.", !kommtZurueck);
                    return;
                }
                empfaenger.add(ziel.uuid);
                antwortAn = ziel.name;
            }
        }
        JsonObject n = obj("nachricht");
        n.addProperty("von", s.name);
        n.addProperty("id", id);
        n.addProperty("zeit", System.currentTimeMillis());
        if (gruppeId != null) {
            n.addProperty("gruppe", gruppeId);
        }
        if (text != null) {
            n.addProperty("text", text);
        }
        if (bild != null) {
            n.addProperty("bild", bild);
        }
        if (audio != null) {
            n.addProperty("audio", audio);
            if (o.has("dauer")) {
                n.addProperty("dauer", Math.max(0, Math.min(600_000, o.get("dauer").getAsLong())));
            }
        }
        zusatzUebernehmen(o, n);
        JsonObject ok = obj("gesendet");
        ok.addProperty("id", id);
        ok.addProperty("an", antwortAn);
        s.senden(ok);
        for (String u : empfaenger) {
            if (!zustellen(u, n) && gruppeId == null) {
                nichtGesendet(s, id, antwortAn + " hat zu viele ungelesene Nachrichten.", true);
            }
        }
    }

    /** Sagt dem Absender, dass genau diese Nachricht nicht rausging (alte Mods bekommen den Text als Fehler). */
    private static void nichtGesendet(Sitzung s, String id, String grund, boolean endgueltig) {
        if (s.kann < 7) {
            fehler(s, grund);
            return;
        }
        JsonObject f = obj("nicht_gesendet");
        f.addProperty("id", id);
        f.addProperty("grund", grund);
        f.addProperty("endgueltig", endgueltig);
        s.senden(f);
    }

    private static String kurz(String t, int max) {
        return t == null ? null : t.length() > max ? t.substring(0, max) : t;
    }

    /** Antwort-Bezug, Standort und Spiel-Einladung einer Nachricht geprüft übernehmen. */
    private static void zusatzUebernehmen(JsonObject o, JsonObject n) {
        if (o.has("antwort") && o.get("antwort").isJsonObject()) {
            JsonObject a = o.getAsJsonObject("antwort");
            String aid = str(a, "id");
            String von = str(a, "von");
            if (aid != null && aid.length() <= 64 && von != null && NAME.matcher(von).matches()) {
                JsonObject k = new JsonObject();
                k.addProperty("id", aid);
                k.addProperty("von", von);
                k.addProperty("text", kurz(str(a, "text") == null ? "" : str(a, "text"), 120));
                n.add("antwort", k);
            }
        }
        if (o.has("ort") && o.get("ort").isJsonObject()) {
            JsonObject a = o.getAsJsonObject("ort");
            JsonObject k = new JsonObject();
            k.addProperty("x", a.get("x").getAsInt());
            k.addProperty("y", a.get("y").getAsInt());
            k.addProperty("z", a.get("z").getAsInt());
            k.addProperty("dim", kurz(str(a, "dim") == null ? "minecraft:overworld" : str(a, "dim"), 64));
            k.addProperty("welt", kurz(str(a, "welt") == null ? "" : str(a, "welt"), 128));
            k.addProperty("name", kurz(str(a, "name") == null ? "" : str(a, "name"), 40));
            n.add("ort", k);
        }
        if (o.has("spiel") && o.get("spiel").isJsonObject()) {
            JsonObject a = o.getAsJsonObject("spiel");
            if (spielOk(str(a, "sid"), str(a, "art"))) {
                JsonObject k = new JsonObject();
                k.addProperty("sid", str(a, "sid"));
                k.addProperty("art", str(a, "art"));
                n.add("spiel", k);
            }
        }
    }

    private static boolean spielOk(String sid, String art) {
        return sid != null && sid.matches("[A-Za-z0-9_-]{4,40}") && art != null && art.matches("[a-z0-9]{1,16}");
    }

    /** Empfänger eines Ereignisses: der Freund ({@code an}) oder alle anderen Mitglieder ({@code gruppe}); leer = nicht erlaubt. */
    private List<String> empfaenger(Sitzung s, JsonObject o) {
        List<String> l = new ArrayList<>();
        String gruppeId = str(o, "gruppe");
        synchronized (this) {
            if (gruppeId != null) {
                Speicher.Gruppe g = speicher.gruppe(gruppeId);
                if (g != null && g.mitglieder.contains(s.uuid)) {
                    l.addAll(g.mitglieder);
                    l.remove(s.uuid);
                }
            } else {
                Speicher.Benutzer ziel = speicher.perName(str(o, "an"));
                if (ziel != null && speicher.befreundet(s.uuid, ziel.uuid)) {
                    l.add(ziel.uuid);
                }
            }
        }
        return l;
    }

    /** Ereignis zu einer Nachricht (Reaktion, Löschen) mit Absender und – bei Gruppen – der Gruppe. */
    private static JsonObject zuNachricht(String typ, Sitzung s, JsonObject o) {
        JsonObject e = obj(typ);
        e.addProperty("von", s.name);
        e.addProperty("id", str(o, "id"));
        if (str(o, "gruppe") != null) {
            e.addProperty("gruppe", str(o, "gruppe"));
        }
        return e;
    }

    /** Reaktion auf eine Nachricht; leer = Reaktion zurücknehmen. */
    private void reaktion(Sitzung s, JsonObject o) {
        String id = str(o, "id");
        String r = str(o, "r") == null ? "" : str(o, "r");
        if (id == null || id.length() > 64 || !r.matches("[a-z]{0,12}")) {
            return;
        }
        JsonObject e = zuNachricht("reaktion", s, o);
        e.addProperty("r", r);
        for (String u : empfaenger(s, o)) {
            zustellen(u, e);
        }
    }

    /** Eigene Nachricht für alle löschen. Ob sie wirklich vom Absender ist, prüft die Mod des Empfängers. */
    private void loeschen(Sitzung s, JsonObject o) {
        String id = str(o, "id");
        if (id == null || id.length() > 64) {
            return;
        }
        JsonObject e = zuNachricht("geloescht", s, o);
        for (String u : empfaenger(s, o)) {
            boolean wartete;
            synchronized (this) {
                wartete = speicher.ausWarteschlange(u, s.name, id);
                aenderung |= wartete;
            }
            if (!wartete) {
                zustellen(u, e);
            }
        }
    }

    /** Spielstand (ganzer Zugverlauf) an den Mitspieler weiterreichen. Regeln prüfen die Mods. */
    private void spiel(Sitzung s, JsonObject o) {
        String sid = str(o, "sid");
        String art = str(o, "art");
        if (!spielOk(sid, art) || o.has("gruppe") || !o.has("zuege") || !o.get("zuege").isJsonArray()
                || o.getAsJsonArray("zuege").size() > 100) {
            return;
        }
        JsonArray zuege = new JsonArray();
        for (JsonElement z : o.getAsJsonArray("zuege")) {
            zuege.add(z.getAsInt());
        }
        JsonObject e = obj("spiel");
        e.addProperty("von", s.name);
        e.addProperty("sid", sid);
        e.addProperty("art", art);
        e.add("zuege", zuege);
        if (o.has("ende") && !o.get("ende").isJsonNull()) {
            e.addProperty("ende", kurz(str(o, "ende"), 12));
        }
        for (String u : empfaenger(s, o)) {
            zustellen(u, e);
        }
    }

    /** Sagt dem Absender, dass die Nachricht beim Empfänger angekommen ist (nicht bei Gruppen und anderen Ereignissen). */
    private void zugestellt(JsonObject n) {
        if (!"nachricht".equals(str(n, "t")) || n.has("gruppe")) {
            return;
        }
        Speicher.Benutzer von;
        synchronized (this) {
            von = speicher.perName(str(n, "von"));
        }
        if (von != null) {
            quittung(von.uuid, str(n, "id"), "zugestellt", null);
        }
    }

    private void gelesen(Sitzung s, JsonObject o) {
        Speicher.Benutzer von;
        synchronized (this) {
            von = speicher.perName(str(o, "von"));
            if (von == null || !speicher.befreundet(s.uuid, von.uuid)) {
                return;
            }
        }
        if (!o.has("ids") || !o.get("ids").isJsonArray()) {
            return;
        }
        JsonArray ids = o.getAsJsonArray("ids");
        if (online.containsKey(von.uuid)) {
            JsonObject g = obj("geoeffnet");
            g.addProperty("von", s.name);
            g.add("ids", ids);
            senden(von.uuid, g);
            return;
        }
        int n = 0;
        for (JsonElement e : ids) {
            if (n++ < Speicher.MAX_QUITTUNGEN && e.isJsonPrimitive() && e.getAsString().length() <= 64) {
                quittung(von.uuid, e.getAsString(), "geoeffnet", s.name);
            }
        }
    }

    private void tippt(Sitzung s, String an) {
        Speicher.Benutzer ziel;
        synchronized (this) {
            ziel = speicher.perName(an);
            if (ziel == null || !speicher.befreundet(s.uuid, ziel.uuid)) {
                return;
            }
        }
        JsonObject t = obj("tippt");
        t.addProperty("von", s.name);
        senden(ziel.uuid, t);
    }

    private void tipptGruppe(Sitzung s, String gruppeId) {
        List<String> m;
        synchronized (this) {
            Speicher.Gruppe g = speicher.gruppe(gruppeId);
            if (g == null || !g.mitglieder.contains(s.uuid)) {
                return;
            }
            m = new ArrayList<>(g.mitglieder);
        }
        JsonObject t = obj("tippt");
        t.addProperty("von", s.name);
        t.addProperty("gruppe", gruppeId);
        for (String u : m) {
            if (!u.equals(s.uuid)) {
                senden(u, t);
            }
        }
    }

    private void standort(Sitzung s, JsonObject o) {
        JsonObject st = new JsonObject();
        st.addProperty("x", o.get("x").getAsDouble());
        st.addProperty("y", o.get("y").getAsDouble());
        st.addProperty("z", o.get("z").getAsDouble());
        String dim = str(o, "dim");
        String welt = str(o, "welt");
        st.addProperty("dim", dim == null ? "minecraft:overworld" : dim.substring(0, Math.min(64, dim.length())));
        st.addProperty("welt", welt == null ? "" : welt.substring(0, Math.min(128, welt.length())));
        st.addProperty("zeit", System.currentTimeMillis());
        standorte.put(s.uuid, st);
        JsonObject n = obj("standort");
        n.addProperty("von", s.name);
        n.add("standort", st);
        anFreunde(s.uuid, n);
    }

    private void standortAus(Sitzung s) {
        standorte.remove(s.uuid);
        JsonObject n = obj("standort");
        n.addProperty("von", s.name);
        n.addProperty("aus", true);
        anFreunde(s.uuid, n);
    }

    private void story(Sitzung s, JsonObject o) throws IOException {
        String bild = str(o, "bild");
        String id = str(o, "id");
        if (bild == null || id == null || !id.matches("[A-Za-z0-9_-]{4,64}") || bild.length() > MAX_BILD) {
            fehler(s, "Story ungültig.");
            storyAbgelehnt(s, id);
            return;
        }
        String text = str(o, "text");
        if (text != null && text.length() > 200) {
            text = text.substring(0, 200);
        }
        Speicher.Story st;
        synchronized (this) {
            Speicher.Story schon = speicher.story(id);
            if (schon != null) {
                if (schon.von.equals(s.uuid)) {
                    s.senden(storyInfo(schon)); // nochmal geschickt, weil die Bestätigung verloren ging
                }
                return;
            }
            long eigene = speicher.stories().stream().filter(x -> x.von.equals(s.uuid)).count();
            if (eigene >= 20) {
                fehler(s, "Höchstens 20 Storys gleichzeitig.");
                storyAbgelehnt(s, id);
                return;
            }
            st = speicher.storyNeu(s.uuid, id, text, bild);
            aenderung = true;
        }
        JsonObject n = storyInfo(st);
        s.senden(n);
        anFreunde(s.uuid, n);
    }

    private static void storyAbgelehnt(Sitzung s, String id) {
        if (id != null) {
            JsonObject o = obj("story_abgelehnt");
            o.addProperty("id", id);
            s.senden(o);
        }
    }

    private synchronized JsonObject storyInfo(Speicher.Story st) {
        JsonObject n = obj("story");
        Speicher.Benutzer b = speicher.benutzer(st.von);
        n.addProperty("von", b == null ? "?" : b.name);
        n.addProperty("id", st.id);
        n.addProperty("zeit", st.zeit);
        if (st.text != null) {
            n.addProperty("text", st.text);
        }
        JsonArray g = new JsonArray();
        for (String u : st.gesehen) {
            Speicher.Benutzer gb = speicher.benutzer(u);
            if (gb != null) {
                g.add(gb.name);
            }
        }
        n.add("gesehen", g);
        return n;
    }

    private void storysSchicken(Sitzung s) {
        List<JsonObject> l = new ArrayList<>();
        synchronized (this) {
            List<String> fr = speicher.freunde(s.uuid);
            for (Speicher.Story st : speicher.stories()) {
                if (st.von.equals(s.uuid) || fr.contains(st.von)) {
                    l.add(storyInfo(st));
                }
            }
        }
        l.forEach(s::senden);
    }

    private void storyHolen(Sitzung s, String id) throws IOException {
        String bild;
        Speicher.Story st;
        synchronized (this) {
            st = speicher.story(id);
            if (st == null || !(st.von.equals(s.uuid) || speicher.befreundet(s.uuid, st.von))) {
                return;
            }
            bild = speicher.storyBild(id);
        }
        if (bild == null) {
            return;
        }
        JsonObject o = obj("story_bild");
        o.addProperty("id", id);
        o.addProperty("bild", bild);
        s.senden(o);
    }

    private void storyGesehen(Sitzung s, String id) {
        Speicher.Story st;
        synchronized (this) {
            st = speicher.story(id);
            if (st == null || st.von.equals(s.uuid) || !speicher.befreundet(s.uuid, st.von) || !st.gesehen.add(s.uuid)) {
                return;
            }
            aenderung = true;
        }
        senden(st.von, storyInfo(st));
    }

    private void storyLoeschen(Sitzung s, String id) {
        synchronized (this) {
            Speicher.Story st = speicher.story(id);
            if (st == null || !st.von.equals(s.uuid)) {
                return;
            }
            speicher.storyLoeschen(st);
            aenderung = true;
        }
        JsonObject o = obj("story_weg");
        o.addProperty("id", id);
        s.senden(o);
        anFreunde(s.uuid, o);
    }

    // ------------------------------------------------------------------ Gruppen

    private static final Pattern UUID_TEXT = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern GRUPPEN_ID = Pattern.compile("[0-9a-zA-Z_-]{4,40}");

    /**
     * Nach einem Server-Neustart ohne alte Daten: Der Client schickt seine gespeicherte Kopie von Freunden und Gruppen.
     * Freundschaften entstehen nur, wenn beide Seiten sie melden; Gruppen bekommen ihre alte Id zurück.
     */
    synchronized String instanzFuerTest() {
        return speicher.instanz();
    }

    private void wiederherstellen(Sitzung s, JsonObject o) {
        Set<String> neueFreunde = new java.util.LinkedHashSet<>();
        Set<String> gruppenGeaendert = new java.util.LinkedHashSet<>();
        synchronized (this) {
            if (o.has("freunde") && o.get("freunde").isJsonArray()) {
                int n = 0;
                for (JsonElement e : o.getAsJsonArray("freunde")) {
                    if (++n > 500) {
                        break;
                    }
                    String u = e.isJsonPrimitive() ? e.getAsString() : null;
                    if (u != null && UUID_TEXT.matcher(u).matches() && speicher.anspruchFreund(s.uuid, u.toLowerCase(java.util.Locale.ROOT))) {
                        neueFreunde.add(u.toLowerCase(java.util.Locale.ROOT));
                    }
                }
            }
            if (o.has("gruppen") && o.get("gruppen").isJsonArray()) {
                int n = 0;
                for (JsonElement e : o.getAsJsonArray("gruppen")) {
                    if (++n > 100 || !e.isJsonObject()) {
                        break;
                    }
                    JsonObject g = e.getAsJsonObject();
                    String id = str(g, "id");
                    String name = str(g, "name");
                    if (id == null || !GRUPPEN_ID.matcher(id).matches() || name == null || name.isBlank() || name.length() > 40) {
                        continue;
                    }
                    Set<String> m = new java.util.LinkedHashSet<>();
                    if (g.has("mitglieder") && g.get("mitglieder").isJsonArray()) {
                        for (JsonElement me : g.getAsJsonArray("mitglieder")) {
                            String u = me.isJsonPrimitive() ? me.getAsString() : null;
                            if (u != null && UUID_TEXT.matcher(u).matches() && m.size() < MAX_GRUPPE) {
                                m.add(u.toLowerCase(java.util.Locale.ROOT));
                            }
                        }
                    }
                    Speicher.Gruppe gr = speicher.anspruchGruppe(s.uuid, id, name.strip(), m);
                    if (gr != null) {
                        gruppenGeaendert.add(gr.id);
                    }
                }
            }
            aenderung = true;
        }
        freundesliste(s);
        for (String u : neueFreunde) {
            liste(u);
        }
        Set<String> anGruppen = new java.util.LinkedHashSet<>();
        synchronized (this) {
            for (String id : gruppenGeaendert) {
                Speicher.Gruppe g = speicher.gruppe(id);
                if (g != null) {
                    anGruppen.addAll(g.mitglieder);
                }
            }
        }
        anGruppen.add(s.uuid);
        for (String u : anGruppen) {
            gruppenSchicken(u);
        }
        s.senden(obj("wiederhergestellt"));
    }

    private void gruppenSchicken(String uuid) {
        Sitzung s = online.get(uuid);
        if (s == null) {
            return;
        }
        JsonObject o = obj("gruppen");
        JsonArray liste = new JsonArray();
        synchronized (this) {
            for (Speicher.Gruppe g : speicher.gruppenVon(uuid)) {
                JsonObject e = new JsonObject();
                e.addProperty("id", g.id);
                e.addProperty("name", g.name);
                JsonArray m = new JsonArray();
                for (String u : g.mitglieder) {
                    m.add(eintrag(u));
                }
                e.add("mitglieder", m);
                liste.add(e);
            }
        }
        o.add("liste", liste);
        s.senden(o);
    }

    private void gruppeNeu(Sitzung s, JsonObject o) {
        String name = str(o, "name");
        if (name == null || name.isBlank() || name.length() > 40 || !o.has("mitglieder")) {
            fehler(s, "Gruppe braucht einen Namen und Mitglieder.");
            return;
        }
        Set<String> m = new java.util.LinkedHashSet<>();
        Speicher.Gruppe g;
        synchronized (this) {
            for (JsonElement e : o.getAsJsonArray("mitglieder")) {
                Speicher.Benutzer b = speicher.perName(e.getAsString());
                if (b != null && speicher.befreundet(s.uuid, b.uuid) && m.size() < MAX_GRUPPE - 1) {
                    m.add(b.uuid);
                }
            }
            if (m.isEmpty()) {
                fehler(s, "Wähle mindestens einen Freund aus.");
                return;
            }
            String id = HexFormat.of().formatHex(ZUFALL.generateSeed(8));
            g = speicher.gruppeNeu(id, name.strip(), s.uuid, m);
            aenderung = true;
        }
        for (String u : g.mitglieder) {
            gruppenSchicken(u);
        }
        JsonObject neu = obj("gruppe_neu");
        neu.addProperty("id", g.id);
        neu.addProperty("name", g.name);
        neu.addProperty("von", s.name);
        for (String u : g.mitglieder) {
            senden(u, neu);
        }
    }

    private void gruppeHinzufuegen(Sitzung s, String id, String name) {
        Speicher.Gruppe g;
        String neu;
        List<String> mitglieder;
        synchronized (this) {
            g = speicher.gruppe(id);
            Speicher.Benutzer b = speicher.perName(name);
            if (g == null || b == null || !g.mitglieder.contains(s.uuid) || !speicher.befreundet(s.uuid, b.uuid)
                    || g.mitglieder.size() >= MAX_GRUPPE) {
                fehler(s, "Kann nicht hinzugefügt werden.");
                return;
            }
            neu = g.mitglieder.add(b.uuid) ? b.uuid : null;
            mitglieder = new ArrayList<>(g.mitglieder);
            aenderung = true;
        }
        for (String u : mitglieder) {
            gruppenSchicken(u);
        }
        if (neu != null) {
            JsonObject e = obj("gruppe_neu");
            e.addProperty("id", g.id);
            e.addProperty("name", g.name);
            e.addProperty("von", s.name);
            senden(neu, e);
        }
    }

    private void gruppeVerlassen(Sitzung s, String id) {
        Speicher.Gruppe g;
        synchronized (this) {
            g = speicher.gruppe(id);
            if (g == null || !g.mitglieder.remove(s.uuid)) {
                return;
            }
            speicher.gruppeErwartetWeg(id, s.uuid);
            if (g.mitglieder.isEmpty()) {
                speicher.gruppeLoeschen(id);
            }
            aenderung = true;
        }
        GruppenAnruf laeuft = laufenderInGruppe(id);
        if (laeuft != null) {
            gruppenAnrufVerlassen(s, laeuft.id); // wer die Gruppe verlässt, ist auch nicht mehr in ihrem Anruf
        }
        gruppenSchicken(s.uuid);
        for (String u : List.copyOf(g.mitglieder)) {
            gruppenSchicken(u);
        }
    }

    private void gruppeUmbenennen(Sitzung s, String id, String name) {
        Speicher.Gruppe g;
        synchronized (this) {
            g = speicher.gruppe(id);
            if (g == null || !g.mitglieder.contains(s.uuid) || name == null || name.isBlank() || name.length() > 40) {
                return;
            }
            g.name = name.strip();
            aenderung = true;
        }
        for (String u : g.mitglieder) {
            gruppenSchicken(u);
        }
    }

    // ------------------------------------------------------------------ Anrufe (1:1)

    private static final class Anruf {
        final String id;
        final Sitzung anrufer;
        final Sitzung angerufen;
        volatile boolean aktiv;
        final boolean video;
        final long start = System.currentTimeMillis();

        Anruf(String id, Sitzung anrufer, Sitzung angerufen, boolean video) {
            this.id = id;
            this.anrufer = anrufer;
            this.angerufen = angerufen;
            this.video = video;
        }

        Sitzung anderer(Sitzung s) {
            return s == anrufer ? angerufen : s == angerufen ? anrufer : null;
        }
    }

    private final Map<String, Anruf> anrufe = new ConcurrentHashMap<>();

    private void anruf(Sitzung s, String an, String id, boolean video) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{4,64}") || anrufe.containsKey(id)) {
            return;
        }
        Speicher.Benutzer ziel;
        synchronized (this) {
            ziel = speicher.perName(an);
            if (ziel == null || !speicher.befreundet(s.uuid, ziel.uuid)) {
                fehler(s, "Nur Freunde kannst du anrufen.");
                return;
            }
        }
        Sitzung zs = online.get(ziel.uuid);
        String grund = zs == null ? "offline" : (zs.anruf != null || s.anruf != null) ? "besetzt" : null;
        if (grund != null) {
            JsonObject e = obj("anruf_ende");
            e.addProperty("id", id);
            e.addProperty("grund", grund);
            s.senden(e);
            if (s.anruf == null) {
                verpasst(s, ziel.uuid, video);
            }
            return;
        }
        Anruf a = new Anruf(id, s, zs, video);
        anrufe.put(id, a);
        s.anruf = id;
        zs.anruf = id;
        JsonObject k = obj("anruf");
        k.addProperty("id", id);
        k.addProperty("von", s.name);
        if (video) {
            k.addProperty("video", true);
        }
        zs.senden(k);
        JsonObject kl = obj("anruf_klingelt");
        kl.addProperty("id", id);
        kl.addProperty("an", zs.name);
        s.senden(kl);
    }

    /** Angerufener war offline oder telefonierte gerade: Er sieht später „Verpasster Anruf“. */
    private void verpasst(Sitzung s, String an, boolean video) {
        long jetzt = System.currentTimeMillis();
        Sitzung zs = online.get(an);
        if (zs != null && zs.kann < 7) {
            return; // alte Mods kennen das nicht
        }
        JsonObject v = obj("verpasst");
        v.addProperty("von", s.name);
        v.addProperty("zeit", jetzt);
        if (video) {
            v.addProperty("video", true);
        }
        synchronized (this) {
            if (speicher.geradeVerpasst(an, s.name, jetzt - 60_000)) {
                return;
            }
        }
        zustellen(an, v);
    }

    private void anrufAnnehmen(Sitzung s, String id) {
        Anruf a = id == null ? null : anrufe.get(id);
        if (a == null || a.angerufen != s || a.aktiv) {
            return;
        }
        a.aktiv = true;
        for (Sitzung x : new Sitzung[] {a.anrufer, a.angerufen}) {
            JsonObject v = obj("anruf_verbunden");
            v.addProperty("id", id);
            v.addProperty("mit", a.anderer(x).name);
            v.addProperty("kann", a.anderer(x).kann);
            x.senden(v);
        }
    }

    private void anrufEnde(String id, String grund) {
        Anruf a = id == null ? null : anrufe.remove(id);
        if (a == null) {
            return;
        }
        for (Sitzung x : new Sitzung[] {a.anrufer, a.angerufen}) {
            if (id.equals(x.anruf)) {
                x.anruf = null;
            }
            JsonObject e = obj("anruf_ende");
            e.addProperty("id", id);
            e.addProperty("grund", grund);
            x.senden(e);
        }
    }

    private void audio(Sitzung s, JsonObject o) {
        String id = str(o, "id");
        String d = str(o, "d");
        Anruf a = id == null ? null : anrufe.get(id);
        if (a == null || !a.aktiv || d == null || d.length() > 8000) {
            return;
        }
        Sitzung anderer = a.anderer(s);
        if (anderer == null) {
            return;
        }
        JsonObject f = obj("audio");
        f.addProperty("id", id);
        f.addProperty("d", d);
        anderer.senden(f);
    }

    /** Ein Video-Bild (JPEG, Base64) im laufenden Videoanruf an den anderen weiterreichen. */
    private void video(Sitzung s, JsonObject o) {
        String id = str(o, "id");
        String d = str(o, "d");
        Anruf a = id == null ? null : anrufe.get(id);
        if (a == null || !a.aktiv || !a.video || d == null || d.length() > MAX_VIDEO_BILD) {
            return;
        }
        Sitzung anderer = a.anderer(s);
        if (anderer == null) {
            return;
        }
        JsonObject f = obj("video");
        f.addProperty("id", id);
        f.addProperty("d", d);
        anderer.sendenVideo(f);
    }

    /**
     * Bild und Ton im laufenden Anruf (ab Protokoll 8), ohne sie anzusehen: Fassung (1), Anzahl Empfänger (0 = alle),
     * je Länge und Name, dann das Paket. Beim Empfänger steht statt der Liste der Absender.
     */
    private void binaer(Sitzung s, byte[] d) {
        String id = s.anruf;
        if (id == null || d.length < 3 || d[0] != 1) {
            return;
        }
        int o = 2;
        Set<String> nur = d[1] == 0 ? null : new java.util.HashSet<>();
        for (int i = 0; i < d[1]; i++) {
            int l = o < d.length ? d[o] : -1;
            if (l < 1 || o + 1 + l >= d.length) {
                return;
            }
            nur.add(new String(d, o + 1, l, java.nio.charset.StandardCharsets.UTF_8).toLowerCase(java.util.Locale.ROOT));
            o += 1 + l;
        }
        List<Sitzung> an;
        Anruf a = anrufe.get(id);
        if (a != null) {
            Sitzung anderer = a.aktiv ? a.anderer(s) : null;
            an = anderer == null ? List.of() : List.of(anderer);
        } else {
            GruppenAnruf g = gruppenAnrufe.get(id);
            an = g == null ? null : andere(g, s);
        }
        if (an == null || o >= d.length) {
            return;
        }
        if (d[o] == 1 && daten.stufe() == Datenzaehler.NUR_TON) {
            return; // Daten fast aufgebraucht: Bild nur noch auf dem direkten Weg
        }
        byte[] name = s.name.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] f = new byte[2 + name.length + d.length - o];
        f[0] = 1;
        f[1] = (byte) name.length;
        System.arraycopy(name, 0, f, 2, name.length);
        System.arraycopy(d, o, f, 2 + name.length, d.length - o);
        boolean bild = d[o] == 1;
        for (Sitzung x : an) {
            if (x.kann >= 8 && (nur == null || nur.contains(x.name.toLowerCase(java.util.Locale.ROOT)))) {
                x.sendenBinaer(f, bild);
            }
        }
    }

    /** Verbindungsdaten für die Direktverbindung an einen Teilnehmer desselben Anrufs. */
    private void signal(Sitzung s, JsonObject o) {
        String id = str(o, "id");
        if (id == null || !id.equals(s.anruf) || !o.has("d") || !o.get("d").isJsonObject() || o.get("d").toString().length() > 3000) {
            return;
        }
        Sitzung ziel = null;
        Anruf a = anrufe.get(id);
        if (a != null) {
            ziel = a.aktiv ? a.anderer(s) : null;
        } else {
            GruppenAnruf g = gruppenAnrufe.get(id);
            List<Sitzung> an = g == null ? null : andere(g, s);
            String name = str(o, "an");
            if (an != null && name != null) {
                for (Sitzung x : an) {
                    if (x.name.equalsIgnoreCase(name)) {
                        ziel = x;
                    }
                }
            }
        }
        if (ziel == null || ziel.kann < 8) {
            return;
        }
        JsonObject f = obj("signal");
        f.addProperty("id", id);
        f.addProperty("von", s.name);
        f.add("d", o.get("d"));
        ziel.senden(f);
    }

    /** Kamera an/aus im Videoanruf. */
    private void videoStatus(Sitzung s, JsonObject o) {
        String id = str(o, "id");
        Anruf a = id == null ? null : anrufe.get(id);
        if (a == null || !o.has("an")) {
            return;
        }
        Sitzung anderer = a.anderer(s);
        if (anderer == null || !a.video && anderer.kann < 9) { // Bild im Sprachanruf dazuschalten kennen alte Mods nicht
            return;
        }
        JsonObject f = obj("video_status");
        f.addProperty("id", id);
        f.addProperty("an", o.get("an").getAsBoolean());
        anderer.senden(f);
    }

    // ------------------------------------------------------------------ Gruppenanrufe

    private static final class GruppenAnruf {
        final String id;
        final String gruppe;
        final boolean video;
        final long start = System.currentTimeMillis();
        /** Teilnehmer in Beitrittsreihenfolge (UUID → Sitzung). */
        final Map<String, Sitzung> drin = new java.util.LinkedHashMap<>();
        final Map<String, Boolean> kamera = new java.util.HashMap<>();
        final Map<String, Boolean> stumm = new java.util.HashMap<>();
        String von;

        GruppenAnruf(String id, String gruppe, boolean video) {
            this.id = id;
            this.gruppe = gruppe;
            this.video = video;
        }
    }

    private final Map<String, GruppenAnruf> gruppenAnrufe = new ConcurrentHashMap<>();

    private GruppenAnruf laufenderInGruppe(String gruppe) {
        for (GruppenAnruf g : gruppenAnrufe.values()) {
            if (g.gruppe.equals(gruppe)) {
                return g;
            }
        }
        return null;
    }

    /** Anruf in einer Gruppe starten – läuft dort schon einer, tritt man ihm bei (wie bei WhatsApp/Discord). */
    private void gruppenAnrufStart(Sitzung s, String gruppe, String id, boolean video) {
        if (gruppe == null || id == null || !id.matches("[A-Za-z0-9_-]{4,64}") || anrufe.containsKey(id) || gruppenAnrufe.containsKey(id)) {
            return;
        }
        Speicher.Gruppe g;
        synchronized (this) {
            g = speicher.gruppe(gruppe);
            if (g == null || !g.mitglieder.contains(s.uuid)) {
                fehler(s, "Du bist nicht in dieser Gruppe.");
                return;
            }
        }
        if (s.anruf != null) {
            JsonObject e = obj("gruppenanruf_ende");
            e.addProperty("id", id);
            e.addProperty("grund", "besetzt");
            s.senden(e);
            return;
        }
        GruppenAnruf a;
        boolean neu;
        synchronized (gruppenAnrufe) {
            a = laufenderInGruppe(gruppe);
            neu = a == null;
            if (neu) {
                a = new GruppenAnruf(id, gruppe, video);
                a.von = s.name;
                a.drin.put(s.uuid, s);
                a.kamera.put(s.uuid, video);
                s.anruf = id;
                gruppenAnrufe.put(id, a);
            }
        }
        if (!neu) {
            gruppenAnrufBeitreten(s, a.id);
            return;
        }
        // Alle anderen Mitglieder klingeln lassen
        List<String> mitglieder;
        synchronized (this) {
            mitglieder = new ArrayList<>(g.mitglieder);
        }
        for (String u : mitglieder) {
            Sitzung m = online.get(u);
            if (m == null || m == s || m.anruf != null) {
                continue;
            }
            JsonObject k = obj("gruppenanruf");
            k.addProperty("id", a.id);
            k.addProperty("gruppe", g.id);
            k.addProperty("name", g.name);
            k.addProperty("von", s.name);
            if (video) {
                k.addProperty("video", true);
            }
            m.senden(k);
        }
        stand(a);
    }

    private void gruppenAnrufBeitreten(Sitzung s, String id) {
        GruppenAnruf a = id == null ? null : gruppenAnrufe.get(id);
        if (a == null) {
            gruppenAnrufVorbei(s, id);
            return;
        }
        synchronized (this) {
            Speicher.Gruppe g = speicher.gruppe(a.gruppe);
            if (g == null || !g.mitglieder.contains(s.uuid)) {
                return;
            }
        }
        if (s.anruf != null && !s.anruf.equals(a.id)) {
            fehler(s, "Du bist schon in einem Anruf.");
            return;
        }
        synchronized (a) {
            if (gruppenAnrufe.get(id) != a) {
                gruppenAnrufVorbei(s, id); // der Letzte hat gerade aufgelegt
                return;
            }
            if (a.drin.size() >= MAX_GRUPPENANRUF && !a.drin.containsKey(s.uuid)) {
                JsonObject e = obj("gruppenanruf_ende");
                e.addProperty("id", a.id);
                e.addProperty("grund", "voll");
                s.senden(e);
                return;
            }
            a.drin.put(s.uuid, s);
            a.kamera.putIfAbsent(s.uuid, a.video);
            s.anruf = a.id;
        }
        stand(a);
    }

    private static void gruppenAnrufVorbei(Sitzung s, String id) {
        JsonObject e = obj("gruppenanruf_ende");
        e.addProperty("id", id == null ? "" : id);
        e.addProperty("grund", "vorbei");
        s.senden(e);
    }

    private void gruppenAnrufVerlassen(Sitzung s, String id) {
        GruppenAnruf a = id == null ? null : gruppenAnrufe.get(id);
        if (a == null) {
            return;
        }
        boolean leer;
        synchronized (a) {
            if (a.drin.remove(s.uuid) == null) {
                return;
            }
            a.kamera.remove(s.uuid);
            a.stumm.remove(s.uuid);
            leer = a.drin.isEmpty();
            if (leer) {
                gruppenAnrufe.remove(id);
            }
        }
        if (id.equals(s.anruf)) {
            s.anruf = null;
        }
        JsonObject e = obj("gruppenanruf_ende");
        e.addProperty("id", id);
        e.addProperty("grund", "verlassen");
        s.senden(e);
        if (leer) {
            // Mitglieder, die noch klingeln oder das Banner sehen: vorbei
            List<String> mitglieder;
            synchronized (this) {
                Speicher.Gruppe g = speicher.gruppe(a.gruppe);
                mitglieder = g == null ? List.of() : new ArrayList<>(g.mitglieder);
            }
            JsonObject v = obj("gruppenanruf_ende");
            v.addProperty("id", id);
            v.addProperty("grund", "vorbei");
            for (String u : mitglieder) {
                senden(u, v);
            }
        } else {
            stand(a);
        }
    }

    /**
     * Wer gerade drin ist – an alle Teilnehmer und alle Mitglieder der Gruppe (für „Anruf läuft · Beitreten“).
     * Lesen und Senden unter derselben Sperre: Sonst kommt ein alter Stand nach dem Ende an, und „Anruf läuft“ bleibt stehen.
     */
    private void stand(GruppenAnruf a) {
        List<String> mitglieder;
        synchronized (this) {
            Speicher.Gruppe g = speicher.gruppe(a.gruppe);
            mitglieder = g == null ? List.of() : new ArrayList<>(g.mitglieder);
        }
        JsonObject o = obj("gruppenanruf_stand");
        o.addProperty("id", a.id);
        o.addProperty("gruppe", a.gruppe);
        o.addProperty("video", a.video);
        o.addProperty("seit", a.start);
        JsonArray t = new JsonArray();
        o.add("teilnehmer", t);
        synchronized (a) {
            if (a.drin.isEmpty()) {
                return; // alle weg, das Ende ist schon gemeldet
            }
            for (Map.Entry<String, Sitzung> e : a.drin.entrySet()) {
                JsonObject p = new JsonObject();
                p.addProperty("name", e.getValue().name);
                p.addProperty("uuid", e.getKey());
                p.addProperty("kamera", a.kamera.getOrDefault(e.getKey(), false));
                p.addProperty("stumm", a.stumm.getOrDefault(e.getKey(), false));
                p.addProperty("kann", e.getValue().kann);
                t.add(p);
            }
            for (String u : mitglieder) {
                senden(u, o);
            }
        }
    }

    private List<Sitzung> andere(GruppenAnruf a, Sitzung s) {
        synchronized (a) {
            if (!a.drin.containsKey(s.uuid)) {
                return null;
            }
            List<Sitzung> l = new ArrayList<>();
            for (Sitzung x : a.drin.values()) {
                if (x != s) {
                    l.add(x);
                }
            }
            return l;
        }
    }

    private boolean gruppenAudio(Sitzung s, JsonObject o) {
        String id = str(o, "id");
        GruppenAnruf a = id == null ? null : gruppenAnrufe.get(id);
        if (a == null) {
            return false;
        }
        String d = str(o, "d");
        List<Sitzung> an = andere(a, s);
        if (an == null || d == null || d.length() > 8000) {
            return true;
        }
        JsonObject f = obj("audio");
        f.addProperty("id", id);
        f.addProperty("d", d);
        f.addProperty("von", s.name);
        for (Sitzung x : an) {
            x.senden(f);
        }
        return true;
    }

    private boolean gruppenVideo(Sitzung s, JsonObject o) {
        String id = str(o, "id");
        GruppenAnruf a = id == null ? null : gruppenAnrufe.get(id);
        if (a == null) {
            return false;
        }
        String d = str(o, "d");
        List<Sitzung> an = andere(a, s);
        if (an == null || d == null || d.length() > MAX_VIDEO_BILD) {
            return true;
        }
        JsonObject f = obj("video");
        f.addProperty("id", id);
        f.addProperty("d", d);
        f.addProperty("von", s.name);
        for (Sitzung x : an) {
            x.sendenVideo(f);
        }
        return true;
    }

    private boolean gruppenStatus(Sitzung s, JsonObject o) {
        String id = str(o, "id");
        GruppenAnruf a = id == null ? null : gruppenAnrufe.get(id);
        if (a == null) {
            return false;
        }
        if (!o.has("an")) {
            return true;
        }
        synchronized (a) {
            if (!a.drin.containsKey(s.uuid)) {
                return true;
            }
            a.kamera.put(s.uuid, o.get("an").getAsBoolean());
        }
        stand(a);
        return true;
    }

    private void gruppenStumm(Sitzung s, JsonObject o) {
        String id = str(o, "id");
        GruppenAnruf a = id == null ? null : gruppenAnrufe.get(id);
        if (a == null || !o.has("an")) {
            return;
        }
        synchronized (a) {
            if (!a.drin.containsKey(s.uuid)) {
                return;
            }
            a.stumm.put(s.uuid, o.get("an").getAsBoolean());
        }
        stand(a);
    }

    // ------------------------------------------------------------------ Family Link

    /**
     * Family-Link-Protokollzeilen (verschlüsselt/signiert von der Mod selbst). Gehen an jeden angemeldeten Spieler,
     * auch ohne Freundschaft – sonst könnte man einem Code-Beitritt nie zustimmen. Absender ist von Mojang bestätigt.
     */
    private void familyLink(Sitzung s, JsonObject o) {
        String an = str(o, "an");
        String zeile = str(o, "zeile");
        if (an == null || zeile == null || zeile.length() > 600) {
            return;
        }
        Speicher.Benutzer ziel;
        synchronized (this) {
            ziel = speicher.perName(an);
        }
        Sitzung zs = ziel == null ? null : online.get(ziel.uuid);
        if (zs == null) {
            JsonObject f = obj("fl_fehler");
            f.addProperty("an", an);
            f.addProperty("grund", ziel == null ? "unbekannt" : "offline");
            s.senden(f);
            return;
        }
        JsonObject n = obj("fl");
        n.addProperty("von", s.name);
        n.addProperty("zeile", zeile);
        zs.senden(n);
    }

    private void beobachten(Sitzung s, JsonObject o) {
        s.beobachtet.clear();
        if (!o.has("namen")) {
            return;
        }
        int n = 0;
        for (JsonElement e : o.getAsJsonArray("namen")) {
            String name = e.getAsString();
            if (!NAME.matcher(name).matches() || n++ >= 100) {
                continue;
            }
            s.beobachtet.add(name.toLowerCase(java.util.Locale.ROOT));
            Speicher.Benutzer b;
            synchronized (this) {
                b = speicher.perName(name);
            }
            JsonObject p = obj("praesenz");
            p.addProperty("name", b != null && b.name != null ? b.name : name);
            p.addProperty("online", b != null && online.containsKey(b.uuid));
            s.senden(p);
        }
    }

    private void praesenzMelden(String name, boolean on) {
        String klein = name.toLowerCase(java.util.Locale.ROOT);
        JsonObject p = obj("praesenz");
        p.addProperty("name", name);
        p.addProperty("online", on);
        for (Sitzung x : online.values()) {
            if (x.beobachtet.contains(klein)) {
                x.senden(p);
            }
        }
    }

    // ------------------------------------------------------------------ Helfer

    private void anFreunde(String uuid, JsonObject o) {
        List<String> fr;
        synchronized (this) {
            fr = speicher.freunde(uuid);
        }
        for (String f : fr) {
            senden(f, o);
        }
    }

    private void senden(String uuid, JsonObject o) {
        Sitzung s = online.get(uuid);
        if (s != null) {
            s.senden(o);
        }
    }

    private static void fehler(Sitzung s, String text) {
        JsonObject o = obj("fehler");
        o.addProperty("text", text);
        s.senden(o);
    }

    static JsonObject obj(String t) {
        JsonObject o = new JsonObject();
        o.addProperty("t", t);
        return o;
    }

    static String str(JsonObject o, String k) {
        JsonElement e = o.get(k);
        return e == null || e.isJsonNull() ? null : e.getAsString();
    }
}
