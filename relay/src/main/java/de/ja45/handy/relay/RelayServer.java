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
    static final int PROTOKOLL = 1;
    static final int MAX_TEXT = 1000;
    static final int MAX_BILD = 2_500_000; // Base64-Zeichen (~1,8 MB PNG)
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final SecureRandom ZUFALL = new SecureRandom();

    private final int port;
    private final boolean offline;
    private final Speicher speicher;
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

    public RelayServer(int port, Path daten, boolean offline) throws IOException {
        this.port = port;
        this.offline = offline;
        this.speicher = new Speicher(daten);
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

    public void starten() throws IOException {
        server = new ServerSocket();
        server.setReuseAddress(true);
        server.bind(new InetSocketAddress(port));
        Thread annahme = new Thread(this::annehmen, "Relay-Annahme");
        annahme.setDaemon(true);
        annahme.start();
        takt.scheduleAtFixedRate(this::takt, 5, 5, TimeUnit.SECONDS);
    }

    public void stoppen() {
        try {
            if (server != null) {
                server.close();
            }
        } catch (IOException ignored) {
            // schon zu
        }
        online.values().forEach(s -> s.ws.close());
        speicher.speichern();
        takt.shutdownNow();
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
                aenderung = false;
                speicher.speichern();
            }
            long jetzt = System.currentTimeMillis();
            standorte.values().removeIf(o -> jetzt - o.get("zeit").getAsLong() > 10 * 60_000);
        } catch (Exception e) {
            System.err.println("[Relay] Takt: " + e);
        }
    }

    // ------------------------------------------------------------------ Sitzung

    final class Sitzung {
        final WebSocket ws;
        final String serverId;
        String uuid;
        String name;
        /** Namen (klein), deren Online-Status diese Sitzung wissen will (Family-Link-Verbindungen). */
        final Set<String> beobachtet = ConcurrentHashMap.newKeySet();
        private final LinkedBlockingQueue<String> ausgang = new LinkedBlockingQueue<>(2000);
        private long fensterStart;
        private int fensterAnzahl;

        Sitzung(WebSocket ws) {
            this.ws = ws;
            this.serverId = HexFormat.of().formatHex(ZUFALL.generateSeed(10));
            Thread.ofVirtual().start(() -> {
                try {
                    while (true) {
                        String t = ausgang.take();
                        if (t.isEmpty()) {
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

        void ende() {
            ausgang.offer("");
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
            ws = WebSocket.annehmen(socket, "HandyMod-Relay läuft (Protokoll " + PROTOKOLL + "). Verbinde dich über die HandyMod.\n");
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
            String text;
            while ((text = ws.lesen()) != null) {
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
                if (s.drosseln()) {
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

    private void abmelden(Sitzung s) {
        if (s.uuid == null) {
            return;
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
            case "freunde" -> freundesliste(s);
            case "anfrage" -> anfrage(s, str(o, "an"));
            case "annehmen" -> annehmen(s, str(o, "von"));
            case "ablehnen" -> ablehnen(s, str(o, "von"));
            case "entfernen" -> entfernen(s, str(o, "name"));
            case "automatisch" -> automatisch(s, o);
            case "nachricht" -> nachricht(s, o);
            case "gelesen" -> gelesen(s, o);
            case "tippt" -> tippt(s, str(o, "an"));
            case "standort" -> standort(s, o);
            case "standort_aus" -> standortAus(s);
            case "story" -> story(s, o);
            case "story_holen" -> storyHolen(s, str(o, "id"));
            case "story_gesehen" -> storyGesehen(s, str(o, "id"));
            case "story_loeschen" -> storyLoeschen(s, str(o, "id"));
            case "fl" -> familyLink(s, o);
            case "beobachten" -> beobachten(s, o);
            default -> fehler(s, "Unbekannt: " + t);
        }
    }

    private void login(Sitzung s, JsonObject o) {
        String name = str(o, "name");
        if (name == null || !NAME.matcher(name).matches()) {
            fehler(s, "Ungültiger Name.");
            s.ws.close();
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
                fehler(s, "Anmeldung bei Mojang fehlgeschlagen. Ist dein Minecraft-Konto angemeldet?");
                s.ws.close();
                return;
            }
        }
        s.uuid = p.uuid();
        s.name = p.name();
        Sitzung alt = online.put(s.uuid, s);
        if (alt != null && alt != s) {
            fehler(alt, "Du hast dich woanders angemeldet.");
            alt.ws.close();
        }
        List<JsonObject> warten;
        synchronized (this) {
            speicher.anmelden(p.uuid(), p.name(), p.skin());
            warten = speicher.abholen(p.uuid());
            aenderung = true;
        }
        JsonObject w = obj("willkommen");
        w.addProperty("name", p.name());
        w.addProperty("uuid", p.uuid());
        w.addProperty("offline", offline);
        if (p.skin() != null) {
            w.addProperty("skin", p.skin());
        }
        s.senden(w);
        freundesliste(s);
        for (JsonObject n : warten) {
            s.senden(n);
            zugestellt(n);
        }
        storysSchicken(s);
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
        e.addProperty("name", b == null ? "?" : b.name);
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
        synchronized (this) {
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
        String id = str(o, "id");
        String text = str(o, "text");
        String bild = str(o, "bild");
        if (id == null || id.length() > 64 || (text == null && bild == null)) {
            return;
        }
        if (text != null && text.length() > MAX_TEXT) {
            fehler(s, "Nachricht zu lang.");
            return;
        }
        if (bild != null && bild.length() > MAX_BILD) {
            fehler(s, "Bild zu groß.");
            return;
        }
        Speicher.Benutzer ziel;
        synchronized (this) {
            ziel = speicher.perName(an);
            if (ziel == null || !speicher.befreundet(s.uuid, ziel.uuid)) {
                fehler(s, "Nur an Freunde.");
                return;
            }
        }
        JsonObject n = obj("nachricht");
        n.addProperty("von", s.name);
        n.addProperty("id", id);
        n.addProperty("zeit", System.currentTimeMillis());
        if (text != null) {
            n.addProperty("text", text);
        }
        if (bild != null) {
            n.addProperty("bild", bild);
        }
        JsonObject ok = obj("gesendet");
        ok.addProperty("id", id);
        ok.addProperty("an", ziel.name);
        s.senden(ok);
        Sitzung zs = online.get(ziel.uuid);
        if (zs != null) {
            zs.senden(n);
            zugestellt(n);
        } else {
            boolean drin;
            synchronized (this) {
                drin = speicher.einreihen(ziel.uuid, n);
                aenderung = true;
            }
            if (!drin) {
                fehler(s, ziel.name + " hat zu viele ungelesene Nachrichten.");
            }
        }
    }

    /** Sagt dem Absender, dass die Nachricht beim Empfänger angekommen ist. */
    private void zugestellt(JsonObject n) {
        Speicher.Benutzer von;
        synchronized (this) {
            von = speicher.perName(str(n, "von"));
        }
        if (von == null) {
            return;
        }
        // Empfänger ist der, an den gerade gesendet wurde – steht nicht in der Nachricht, also über Sitzungen suchen
        JsonObject z = obj("zugestellt");
        z.addProperty("id", str(n, "id"));
        senden(von.uuid, z);
    }

    private void gelesen(Sitzung s, JsonObject o) {
        Speicher.Benutzer von;
        synchronized (this) {
            von = speicher.perName(str(o, "von"));
            if (von == null || !speicher.befreundet(s.uuid, von.uuid)) {
                return;
            }
        }
        JsonObject g = obj("geoeffnet");
        g.addProperty("von", s.name);
        if (o.has("ids")) {
            g.add("ids", o.getAsJsonArray("ids"));
        }
        senden(von.uuid, g);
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
            return;
        }
        String text = str(o, "text");
        if (text != null && text.length() > 200) {
            text = text.substring(0, 200);
        }
        Speicher.Story st;
        synchronized (this) {
            if (speicher.story(id) != null) {
                return;
            }
            long eigene = speicher.stories().stream().filter(x -> x.von.equals(s.uuid)).count();
            if (eigene >= 20) {
                fehler(s, "Höchstens 20 Storys gleichzeitig.");
                return;
            }
            st = speicher.storyNeu(s.uuid, id, text, bild);
            aenderung = true;
        }
        JsonObject n = storyInfo(st);
        s.senden(n);
        anFreunde(s.uuid, n);
    }

    private JsonObject storyInfo(Speicher.Story st) {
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
