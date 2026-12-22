package de.ja45.handy.erweiterung.messenger;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.familylink.FamilyLink;
import de.ja45.handy.erweiterung.familylink.Verbindung;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;

/**
 * Verbindung zum HandyMod-Relay. Anmeldung wie bei einem Minecraft-Server: Das Handy meldet sich mit deinem
 * Minecraft-Konto bei Mojang an (dein Zugangsschlüssel geht nur an Mojang, nie an den Relay), der Relay prüft das.
 */
public final class Relay {
    public enum Zustand { AUS, VERBINDET, ANGEMELDET, FEHLER }

    public record Story(String id, String von, long zeit, String text, List<String> gesehen) {
    }

    public record Gruppe(String id, String name, List<Freund> mitglieder) {
    }

    public static final int PROTOKOLL = 2;
    /** Was diese Mod wirklich kann (steht getrennt, damit sich ältere Server nicht beschweren). */
    static final int KANN = 9;
    /** Der Server von HandyMod – ein Tipp genügt, niemand muss die Adresse abtippen. */
    public static final String STANDARD_SERVER = "wss://handymod-relay.onrender.com";
    private static volatile int serverProtokoll = 1;
    private static List<Gruppe> gruppen = List.of();
    private static final Map<String, String> TIPPT_GRUPPE = new HashMap<>();

    private static final ScheduledExecutorService TAKT = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "HandyMod-Relay");
        t.setDaemon(true);
        return t;
    });

    private static JsonDatei<MessengerDaten> datei;
    private static MessengerDaten daten = new MessengerDaten();
    private static Path ordner;

    private static volatile WebSocket ws;
    /** Die aktuelle Verbindung. Meldungen von älteren (z. B. nach einem Server-Wechsel) werden ignoriert. */
    private static volatile Hoerer verbindung;
    private static volatile long verbindetSeit;
    /** Seit wann ein Ping ohne jede Antwort ist (0 = alles beantwortet). */
    private static volatile long pingOffenSeit;
    /** So lange darf Verbinden + Anmelden dauern (der kostenlose Server muss evtl. erst aufwachen). */
    static final long ANMELDEN_MAX_MS = 40_000;
    /** So lange darf der Server auf einen Ping schweigen, dann gilt die Leitung als tot. */
    static final long PING_MAX_MS = 40_000;
    private static final long NOCHMAL_NACH_MS = 60_000;
    private static final Map<String, Long> UNTERWEGS = new HashMap<>();
    private static long letztesNachsenden;
    private static volatile Zustand zustand = Zustand.AUS;
    private static volatile String fehler;
    private static volatile String ich;
    private static int versuch;
    private static long naechsterVersuch;
    private static long letzterStandort;
    private static long letzterPing;
    private static String letzteAuto = "";
    private static long letzteAutoPruefung;
    private static volatile String ichSkin;

    private static List<Freund> freunde = List.of();
    private static List<Freund> anfragen = List.of();
    private static List<String> gesendet = List.of();
    private static final Map<String, Story> STORYS = new LinkedHashMap<>();
    private static final Map<String, Long> TIPPT = new HashMap<>();
    private static final Map<String, Boolean> PRAESENZ = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, Long> ICH_TIPPE = new HashMap<>();
    /** Gerade offener Chat – dort gibt es keine Mitteilung, sondern gleich „gelesen“. */
    private static volatile String offenerChat;

    private Relay() {
    }

    public static void initialisieren(Path basis) {
        ordner = basis.resolve("messenger");
        try {
            Files.createDirectories(ordner.resolve("bilder"));
            Files.createDirectories(ordner.resolve("galerie"));
            Files.createDirectories(ordner.resolve("stories"));
            Files.createDirectories(ordner.resolve("audio"));
            SnapKamera.rohAufraeumen();
            alteStorysWeg();
        } catch (Exception e) {
            HandyErweiterung.LOG.warn("[HandyErweiterung] Messenger-Ordner fehlt", e);
        }
        datei = new JsonDatei<>(ordner.resolve("messenger.json"), MessengerDaten.class, MessengerDaten::new);
        daten = datei.laden().pruefen();
        if (!daten.flammenAufgebaut) {
            Flammen.aufbauen(daten);
            datei.speichern(daten);
        }
        // Kontakte und Gruppen aus der Kopie zeigen, auch bevor der Server antwortet
        kopieAnwenden(false);
    }

    /** Bilder von Storys gibt es nur 24 Stunden – danach nehmen sie nur noch Platz weg. */
    private static void alteStorysWeg() {
        long grenze = System.currentTimeMillis() - 48 * 3_600_000L;
        try (var l = Files.list(ordner.resolve("stories"))) {
            for (Path p : l.toList()) {
                if (Files.getLastModifiedTime(p).toMillis() < grenze) {
                    Files.deleteIfExists(p);
                }
            }
        } catch (Exception ignored) {
            // nicht wichtig
        }
    }

    /** Läuft gerade eine Wiederherstellung (Server ohne alte Daten)? */
    private static volatile boolean wiederherstellung;
    /** UUIDs (klein) von Freunden aus der Kopie, die der Server (noch) nicht kennt. */
    private static volatile Set<String> wartend = Set.of();

    /** Freund aus der Kopie, der nach einem Server-Neustart noch nicht wiederhergestellt ist? */
    public static boolean wartet(Freund f) {
        return f != null && f.uuid() != null && wartend.contains(f.uuid().toString().toLowerCase(Locale.ROOT));
    }

    /** Freunde/Gruppen aus der gespeicherten Kopie übernehmen (offline angezeigt). */
    private static void kopieAnwenden(boolean nurWennLeer) {
        if (nurWennLeer && (!freunde.isEmpty() || !gruppen.isEmpty())) {
            return;
        }
        List<Freund> fl = new ArrayList<>();
        for (MessengerDaten.KopieFreund k : daten.kopieFreunde) {
            fl.add(new Freund(k.name, MessengerKopie.uuid(k.uuid), k.skin, false, 0, null));
        }
        fl.sort((a1, b1) -> a1.name().compareToIgnoreCase(b1.name()));
        freunde = Collections.unmodifiableList(fl);
        List<Gruppe> gl = new ArrayList<>();
        for (MessengerDaten.KopieGruppe g : daten.kopieGruppen) {
            List<Freund> m = new ArrayList<>();
            for (MessengerDaten.KopieFreund k : g.mitglieder) {
                m.add(new Freund(k.name, MessengerKopie.uuid(k.uuid), k.skin, false, 0, null));
            }
            gl.add(new Gruppe(g.id, g.name, m));
        }
        gruppen = Collections.unmodifiableList(gl);
    }

    private static MessengerDaten.KopieFreund kopie(Freund f) {
        return new MessengerDaten.KopieFreund(f.uuid().toString(), f.name(), f.skin());
    }

    private static void wiederherstellenSchicken() {
        JsonObject o = obj("wiederherstellen");
        com.google.gson.JsonArray fr = new com.google.gson.JsonArray();
        for (MessengerDaten.KopieFreund k : daten.kopieFreunde) {
            fr.add(k.uuid);
        }
        o.add("freunde", fr);
        com.google.gson.JsonArray gr = new com.google.gson.JsonArray();
        for (MessengerDaten.KopieGruppe g : daten.kopieGruppen) {
            JsonObject e = new JsonObject();
            e.addProperty("id", g.id);
            e.addProperty("name", g.name);
            com.google.gson.JsonArray m = new com.google.gson.JsonArray();
            for (MessengerDaten.KopieFreund k : g.mitglieder) {
                m.add(k.uuid);
            }
            e.add("mitglieder", m);
            gr.add(e);
        }
        o.add("gruppen", gr);
        senden(o);
    }

    public static Path ordner() {
        return ordner;
    }

    public static MessengerDaten daten() {
        return daten;
    }

    public static synchronized void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    // ------------------------------------------------------------------ Zustand

    public static Zustand zustand() {
        return zustand;
    }

    public static String fehler() {
        return fehler;
    }

    public static String ich() {
        return ich;
    }

    public static String ichSkin() {
        return ichSkin;
    }

    public static boolean angemeldet() {
        return zustand == Zustand.ANGEMELDET;
    }

    public static List<Freund> freunde() {
        return freunde;
    }

    public static List<Freund> anfragen() {
        return anfragen;
    }

    public static List<String> gesendeteAnfragen() {
        return gesendet;
    }

    public static Freund freund(String name) {
        for (Freund f : freunde) {
            if (f.name().equalsIgnoreCase(name)) {
                return f;
            }
        }
        return null;
    }

    public static synchronized List<Story> storys() {
        List<Story> l = new ArrayList<>(STORYS.values());
        l.sort((a, b) -> Long.compare(b.zeit(), a.zeit()));
        return l;
    }

    public static boolean tippt(String name) {
        Long bis = TIPPT.get(name.startsWith("#") ? name : name.toLowerCase(Locale.ROOT));
        return bis != null && bis > System.currentTimeMillis();
    }

    /** Wer in einer Gruppe gerade tippt (Schlüssel „#id“). */
    public static String tipptInGruppe(String schluessel) {
        return tippt(schluessel) ? TIPPT_GRUPPE.get(schluessel.substring(1)) : null;
    }

    public static List<Gruppe> gruppen() {
        return gruppen;
    }

    public static Gruppe gruppe(String id) {
        for (Gruppe g : gruppen) {
            if (g.id().equals(id)) {
                return g;
            }
        }
        return null;
    }

    /** Kann der verbundene Server Videoanrufe (Relay ab Protokoll 3)? */
    public static boolean serverGruppenanruf() {
        return serverProtokoll >= 5;
    }

    /** Kann der verbundene Server Pixelgram (Relay ab Protokoll 6)? */
    public static boolean serverPixelgram() {
        return serverProtokoll >= 6;
    }

    /** Pixelgram-Anfrage an den Relay. */
    public static void pixelgramSenden(JsonObject o) {
        senden(o);
    }

    public static boolean serverVideo() {
        return serverProtokoll >= 3;
    }

    /** Kann der verbundene Server Reaktionen, Löschen und Spiele (Relay ab Protokoll 7)? */
    public static boolean serverNeu() {
        return serverProtokoll >= 7;
    }

    /** Kann der verbundene Server Anrufe in voller Qualität (Relay ab Protokoll 8)? */
    public static boolean serverAnrufe() {
        return serverProtokoll >= 8;
    }

    /** Kann man in einem Sprachanruf Kamera oder Bildschirm dazuschalten (Relay ab Protokoll 9)? */
    public static boolean serverDazuschalten() {
        return serverProtokoll >= 9;
    }

    static int serverProtokoll() {
        return serverProtokoll;
    }

    private static volatile int datenStufe;
    private static volatile int datenProzent = -1;

    /** Wie sparsam Anrufe über den Server sein müssen: 0 = gar nicht, 1 = kleines Bild, 2 = nur Ton. */
    public static int datenStufe() {
        return datenStufe;
    }

    /** Verbrauchter Anteil der Server-Daten dieses Monats oder -1, wenn der Server keine Grenze hat. */
    public static int datenProzent() {
        return datenProzent;
    }

    /** Für Tests. */
    public static void testDaten(int stufe, int prozent) {
        JsonObject o = obj("daten");
        o.addProperty("stufe", stufe);
        o.addProperty("prozent", prozent);
        datenStand(o);
    }

    private static void datenStand(JsonObject o) {
        datenStufe = o.has("stufe") ? o.get("stufe").getAsInt() : 0;
        datenProzent = o.has("prozent") ? o.get("prozent").getAsInt() : -1;
        for (var g : new de.ja45.handy.erweiterung.messenger.leitung.Gespraech[] {Anrufe.gespraech(), GruppenAnruf.gespraech()}) {
            if (g != null) {
                g.serverStufe(datenStufe);
            }
        }
    }

    /** Kann der verbundene Server schon Gruppen, Sprachnachrichten und Anrufe? */
    public static boolean serverAktuell() {
        return serverProtokoll >= 2;
    }

    public static void gruppeAnlegen(String name, List<String> mitglieder) {
        JsonObject o = obj("gruppe_neu");
        o.addProperty("name", name);
        JsonArray a = new JsonArray();
        mitglieder.forEach(a::add);
        o.add("mitglieder", a);
        senden(o);
    }

    public static void gruppeHinzufuegen(String id, String name) {
        JsonObject o = obj("gruppe_hinzufuegen");
        o.addProperty("id", id);
        o.addProperty("name", name);
        senden(o);
    }

    public static void gruppeUmbenennen(String id, String name) {
        JsonObject o = obj("gruppe_umbenennen");
        o.addProperty("id", id);
        o.addProperty("name", name.strip());
        senden(o);
    }

    public static void gruppeVerlassen(String id) {
        JsonObject o = obj("gruppe_verlassen");
        o.addProperty("id", id);
        senden(o);
        daten.chats.remove("#" + id);
        speichern();
    }

    /** Wird jedes Bild aufgerufen, solange ein Chat zu sehen ist. */
    /** Online-Status eines beobachteten Spielers (Family Link) oder null, wenn unbekannt. */
    public static Boolean praesenz(String name) {
        return PRAESENZ.get(name.toLowerCase(Locale.ROOT));
    }

    /** Family-Link-Protokollzeile über den Relay schicken. */
    public static void familyLinkSenden(String an, String zeile) {
        JsonObject o = obj("fl");
        o.addProperty("an", an);
        o.addProperty("zeile", zeile);
        senden(o);
    }

    public static void offenerChat(String name) {
        offenerChat = name == null ? null : name.toLowerCase(Locale.ROOT);
        offenerBis = name == null ? 0 : System.currentTimeMillis() + 500;
    }

    private static volatile long offenerBis;

    // ------------------------------------------------------------------ Verbinden

    public static void serverSetzen(String adresse) {
        daten.server = adresse == null ? "" : adresse.trim();
        speichern();
        trennen();
        fehler = null;
        versuch = 0;
        naechsterVersuch = 0;
    }

    /** Jetzt gleich nochmal versuchen (z. B. nachdem man sich woanders angemeldet hatte). */
    public static void neuVerbinden() {
        trennen();
        fehler = null;
        versuch = 0;
        naechsterVersuch = 0;
    }

    /** War dasselbe Konto woanders angemeldet? Dann hier wieder verbinden und true liefern. */
    static boolean wiederHierher() {
        if (!woandersAngemeldet) {
            return false;
        }
        neuVerbinden();
        return true;
    }

    private static volatile boolean woandersAngemeldet;

    public static synchronized void trennen() {
        woandersAngemeldet = false;
        Hoerer h = verbindung;
        verbindung = null;
        ws = null;
        if (h != null) {
            h.zumachen();
        }
        zustand = Zustand.AUS;
    }

    /** Jeden Client-Tick: (wieder) verbinden, Standort teilen, Ping, Nachsenden. */
    public static void tick() {
        long jetzt = System.currentTimeMillis();
        if (daten.server.isEmpty()) {
            return;
        }
        Hoerer h = verbindung;
        if (h == null && jetzt >= naechsterVersuch) {
            verbinden();
            return;
        }
        if (zustand == Zustand.VERBINDET && h != null && jetzt - verbindetSeit > ANMELDEN_MAX_MS) {
            verloren(h, "Server antwortet nicht");
            return;
        }
        if (zustand != Zustand.ANGEMELDET) {
            return;
        }
        if (pingOffenSeit != 0 && jetzt - pingOffenSeit > PING_MAX_MS) {
            verloren(h, "Verbindung unterbrochen"); // Leitung ist tot, ohne dass es jemand gemerkt hat
            return;
        }
        if (jetzt - letzterPing > 25_000) {
            letzterPing = jetzt;
            if (pingOffenSeit == 0) {
                pingOffenSeit = jetzt;
            }
            senden(obj("ping"));
        }
        Minecraft mc = Minecraft.getInstance();
        if (daten.standortTeilen && !daten.geist && mc.player != null && jetzt - letzterStandort > 4000) {
            letzterStandort = jetzt;
            JsonObject o = obj("standort");
            o.addProperty("x", Math.round(mc.player.getX() * 10) / 10.0);
            o.addProperty("y", Math.round(mc.player.getY() * 10) / 10.0);
            o.addProperty("z", Math.round(mc.player.getZ() * 10) / 10.0);
            o.addProperty("dim", mc.player.level().dimension().identifier().toString());
            o.addProperty("welt", welt());
            senden(o);
        }
        if (jetzt - letzteAutoPruefung > 20_000) {
            letzteAutoPruefung = jetzt;
            automatischSchicken(false);
        }
        if (serverNeu() && jetzt - letztesNachsenden > 15_000) {
            letztesNachsenden = jetzt;
            wartendeSenden();
        }
    }

    /** Kennung der Welt, damit Koordinaten nur verglichen werden, wenn ihr am selben Ort spielt. */
    public static String welt() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getCurrentServer() != null) {
            return mc.getCurrentServer().ip.toLowerCase(Locale.ROOT);
        }
        if (mc.getSingleplayerServer() != null) {
            return "einzelspieler:" + mc.getSingleplayerServer().getWorldData().getLevelName();
        }
        return "";
    }

    private static void verbinden() {
        String adresse = daten.server;
        if (!adresse.contains("://")) {
            adresse = "ws://" + adresse;
        }
        URI uri = null;
        if (adresse.matches("(?i)wss?://[^/\\s]+(:\\d+)?(/.*)?")) {
            try {
                uri = URI.create(adresse);
            } catch (IllegalArgumentException e) {
                uri = null; // z. B. Leerzeichen mitten in der Adresse
            }
        }
        if (uri == null || uri.getHost() == null) {
            fehler = "Adresse muss so aussehen: ws://server:25580";
            zustand = Zustand.FEHLER;
            naechsterVersuch = Long.MAX_VALUE;
            return;
        }
        Hoerer h = new Hoerer();
        verbindung = h;
        verbindetSeit = System.currentTimeMillis();
        pingOffenSeit = 0;
        zustand = Zustand.VERBINDET;
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build().newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(35)).buildAsync(uri, h)
                .whenComplete((w, e) -> {
                    if (e != null) {
                        verloren(h, "Server nicht erreichbar");
                    }
                });
    }

    /** Verbindung {@code h} ist weg oder unbrauchbar. Gehört sie nicht (mehr) zur aktuellen, passiert nichts. */
    private static synchronized void verloren(Hoerer h, String grund) {
        if (h == null) {
            return;
        }
        h.zumachen();
        if (h != verbindung) {
            return;
        }
        verbindung = null;
        ws = null;
        zustand = Zustand.FEHLER;
        if (fehler == null || !h.meldungVomServer) {
            fehler = grund;
        }
        if (h.ersetzt) {
            // Dasselbe Konto ist woanders angemeldet: nicht sofort zurückdrängeln, sonst werfen sich beide dauernd raus
            woandersAngemeldet = true;
            fehler = "Du bist auf einem anderen PC angemeldet. Tippe hier, um dich hier zu verbinden.";
            naechsterVersuch = System.currentTimeMillis() + 10 * 60_000L;
            return;
        }
        versuch = Math.min(versuch + 1, 6);
        naechsterVersuch = System.currentTimeMillis() + Math.min(60_000, 2500L << versuch);
    }

    private static final class Hoerer implements WebSocket.Listener {
        private final StringBuilder teil = new StringBuilder();
        private volatile WebSocket leitung;
        private volatile boolean zu;
        /** Der Server hat selbst einen Grund geschickt – der ist besser als „Verbindung getrennt“. */
        volatile boolean meldungVomServer;
        volatile boolean ersetzt;

        void zumachen() {
            zu = true;
            WebSocket w = leitung;
            if (w != null) {
                w.abort();
            }
        }

        @Override
        public void onOpen(WebSocket w) {
            leitung = w;
            if (zu || this != verbindung) {
                w.abort();
                return;
            }
            ws = w;
            w.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
            if (this != verbindung) {
                return null;
            }
            pingOffenSeit = 0; // es kommt etwas an: die Leitung lebt
            teil.append(data);
            if (last) {
                String text = teil.toString();
                teil.setLength(0);
                try {
                    JsonObject o = JsonParser.parseString(text).getAsJsonObject();
                    vorverarbeiten(this, w, o);
                } catch (Exception e) {
                    HandyErweiterung.LOG.warn("[HandyErweiterung] Relay: kaputte Nachricht", e);
                }
            }
            w.request(1);
            return null;
        }

        private final java.io.ByteArrayOutputStream teilB = new java.io.ByteArrayOutputStream();

        /** Bild und Ton in Anrufen: Fassung (1), Länge und Name des Absenders, Paket. */
        @Override
        public CompletionStage<?> onBinary(WebSocket w, java.nio.ByteBuffer data, boolean last) {
            if (this != verbindung) {
                return null;
            }
            pingOffenSeit = 0;
            byte[] d = new byte[data.remaining()];
            data.get(d);
            if (!last || teilB.size() > 0) {
                teilB.writeBytes(d);
                if (!last) {
                    w.request(1);
                    return null;
                }
                d = teilB.toByteArray();
                teilB.reset();
            }
            int l = d.length < 3 || d[0] != 1 ? 0 : d[1];
            if (l > 0 && d.length > 2 + l) {
                String von = new String(d, 2, l, java.nio.charset.StandardCharsets.UTF_8);
                de.ja45.handy.erweiterung.messenger.leitung.Gespraech g = GruppenAnruf.gespraech() != null ? GruppenAnruf.gespraech() : Anrufe.gespraech();
                if (g != null) {
                    g.binaer(von, java.util.Arrays.copyOfRange(d, 2 + l, d.length));
                }
            }
            w.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket w, int code, String reason) {
            verloren(this, "Verbindung getrennt");
            return null;
        }

        @Override
        public void onError(WebSocket w, Throwable error) {
            verloren(this, "Verbindung unterbrochen");
        }
    }

    /** Läuft im Netzwerk-Thread: Anmeldung und Bilder; der Rest geht in den Spiel-Thread. */
    private static void vorverarbeiten(Hoerer h, WebSocket w, JsonObject o) {
        String t = str(o, "t");
        if ("hallo".equals(t)) {
            serverProtokoll = o.has("protokoll") ? o.get("protokoll").getAsInt() : 1;
            datenStufe = 0;
            datenProzent = -1;
            boolean offline = o.has("offline") && o.get("offline").getAsBoolean();
            anmelden(h, w, str(o, "serverId"), offline);
            return;
        }
        if ("ersetzt".equals(t)) {
            h.ersetzt = true;
            return;
        }
        if ("fehler".equals(t) && zustand == Zustand.VERBINDET) {
            h.meldungVomServer = true; // z. B. „Anmeldung bei Mojang fehlgeschlagen“ – danach macht der Server zu
            fehler = str(o, "text");
            return; // steht im Messenger, muss nicht bei jedem Versuch als Mitteilung aufploppen
        }
        if ("nachricht".equals(t) && o.has("bild")) {
            String datei = bildSpeichern("bilder", str(o, "id"), str(o, "bild"));
            o.remove("bild");
            if (datei != null) {
                o.addProperty("bilddatei", datei);
            }
        }
        if ("nachricht".equals(t) && o.has("audio")) {
            String datei = audioSpeichern(str(o, "id"), str(o, "audio"));
            o.remove("audio");
            if (datei != null) {
                o.addProperty("audiodatei", datei);
            }
        }
        if ("audio".equals(t)) {
            if (o.has("von") && GruppenAnruf.istId(str(o, "id"))) {
                GruppenAnruf.audioEmpfangen(str(o, "von"), str(o, "d"));
            } else {
                Anrufe.audioEmpfangen(str(o, "id"), str(o, "d"));
            }
            return;
        }
        if ("video".equals(t)) {
            if (o.has("von") && GruppenAnruf.istId(str(o, "id"))) {
                GruppenAnruf.videoEmpfangen(str(o, "von"), str(o, "d"));
                return;
            }
            Anrufe.videoEmpfangen(str(o, "id"), str(o, "d"));
            return;
        }
        if ("story_bild".equals(t)) {
            bildSpeichern("stories", str(o, "id"), str(o, "bild"));
            return;
        }
        if ("pg_bild".equals(t)) {
            de.ja45.handy.erweiterung.pixelgram.Pixelgram.bildEmpfangen(str(o, "id"), str(o, "bild"));
            return;
        }
        Minecraft.getInstance().execute(() -> {
            if (h != verbindung) {
                return; // gehört zu einer alten Verbindung – der Server schickt es über die neue nochmal
            }
            try {
                verarbeiten(o);
            } catch (RuntimeException e) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Relay: „{}“ konnte nicht verarbeitet werden", t, e);
            }
            // Erst jetzt ist alles gespeichert – vorher bestätigen hieße, sie bei einem Abbruch zu verlieren
            bestaetigen(o);
        });
    }

    /** Sagt dem Server, dass ein wichtiges Ereignis angekommen ist (sonst schickt er es nach dem nächsten Anmelden nochmal). */
    private static void bestaetigen(JsonObject o) {
        String q = str(o, "q");
        if (q == null) {
            return;
        }
        JsonObject a = obj("angekommen");
        JsonArray l = new JsonArray();
        l.add(q);
        a.add("q", l);
        senden(a);
    }

    private static void anmelden(Hoerer h, WebSocket w, String serverId, boolean offlineServer) {
        Minecraft mc = Minecraft.getInstance();
        var user = mc.getUser();
        try {
            if (!offlineServer) {
                mc.services().sessionService().joinServer(user.getProfileId(), user.getAccessToken(), serverId);
            }
        } catch (Exception e) {
            // abort() meldet sich nicht von selbst – ohne verloren() bliebe der Messenger für immer bei „Verbinde …“
            verloren(h, "Mojang-Anmeldung fehlgeschlagen – ist dein Minecraft-Konto angemeldet? Neuer Versuch gleich.");
            return;
        }
        JsonObject login = obj("login");
        login.addProperty("name", user.getName());
        login.addProperty("protokoll", PROTOKOLL);
        login.addProperty("kann", KANN);
        w.sendText(login.toString(), true);
    }

    private static String audioSpeichern(String id, String base64) {
        if (id == null || base64 == null || ordner == null) {
            return null;
        }
        try {
            String name = id.replaceAll("[^A-Za-z0-9_-]", "") + ".hma";
            Files.write(ordner.resolve("audio").resolve(name), Base64.getDecoder().decode(base64));
            return name;
        } catch (Exception e) {
            return null;
        }
    }

    private static String bildSpeichern(String unterordner, String id, String base64) {
        if (id == null || base64 == null || ordner == null) {
            return null;
        }
        try {
            String name = id.replaceAll("[^A-Za-z0-9_-]", "") + ".png";
            byte[] bytes = Base64.getDecoder().decode(base64);
            if (bytes.length < 8 || bytes[0] != (byte) 0x89 || bytes[1] != 'P') {
                return null; // nur PNG
            }
            Files.write(ordner.resolve(unterordner).resolve(name), bytes);
            return name;
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ Eingang (Spiel-Thread)

    static void verarbeiten(JsonObject o) {
        String t = str(o, "t");
        if (t == null) {
            return;
        }
        switch (t) {
            case "willkommen" -> {
                ich = str(o, "name");
                String inst = str(o, "instanz");
                wiederherstellung = MessengerKopie.wiederherstellen(inst, daten);
                if (inst != null) {
                    daten.instanz = inst;
                    daten.kopieServer = daten.server;
                    speichern();
                }
                PRAESENZ.clear();
                synchronized (Relay.class) {
                    STORYS.clear(); // der Server schickt gleich die, die es noch gibt
                }
                ANGEFORDERT.clear();
                UNTERWEGS.clear();
                ichSkin = str(o, "skin");
                zustand = Zustand.ANGEMELDET;
                fehler = null;
                woandersAngemeldet = false;
                versuch = 0;
                letzteAuto = "";
                automatischSchicken(true);
                if (daten.geist || !daten.standortTeilen) {
                    senden(obj("standort_aus"));
                }
                letztesNachsenden = System.currentTimeMillis();
                wartendeSenden();
                gelesenNachmelden();
                offeneStorysSenden();
                Spiele.verbunden();
                de.ja45.handy.erweiterung.pixelgram.Pixelgram.verbunden();
                if (wiederherstellung) {
                    wiederherstellenSchicken();
                }
            }
            case "wiederhergestellt" -> wiederherstellung = false;
            case "daten" -> datenStand(o);
            case "fehler" -> {
                fehler = str(o, "text");
                Mitteilungen.hinzufuegen("Messenger", "app_messenger", "Messenger", fehler, null);
            }
            case "freunde" -> {
                Set<String> wartendVorher = wartend;
                List<Freund> vomServer = liste(o.getAsJsonArray("liste"));
                List<String> warteListe = new ArrayList<>();
                if (o.has("wartend")) {
                    for (JsonElement e : o.getAsJsonArray("wartend")) {
                        warteListe.add(e.getAsString());
                    }
                }
                if (o.has("wartend") || wiederherstellung) {
                    List<MessengerDaten.KopieFreund> sk = new ArrayList<>();
                    for (Freund f : vomServer) {
                        sk.add(kopie(f));
                    }
                    List<MessengerDaten.KopieFreund> neu = MessengerKopie.freunde(sk, warteListe, daten.kopieFreunde, wiederherstellung);
                    Set<String> serverUuids = new java.util.HashSet<>();
                    for (Freund f : vomServer) {
                        serverUuids.add(f.uuid().toString().toLowerCase(Locale.ROOT));
                    }
                    List<Freund> alle = new ArrayList<>(vomServer);
                    Set<String> w = new java.util.HashSet<>();
                    for (MessengerDaten.KopieFreund k : neu) {
                        if (!serverUuids.contains(k.uuid.toLowerCase(Locale.ROOT))) {
                            alle.add(new Freund(k.name, MessengerKopie.uuid(k.uuid), k.skin, false, 0, null));
                            w.add(k.uuid.toLowerCase(Locale.ROOT));
                        }
                    }
                    alle.sort((a1, b1) -> a1.name().compareToIgnoreCase(b1.name()));
                    vomServer = Collections.unmodifiableList(alle);
                    wartend = w;
                    daten.kopieFreunde = new ArrayList<>(neu);
                } else {
                    wartend = Set.of();
                    List<MessengerDaten.KopieFreund> sk = new ArrayList<>();
                    for (Freund f : vomServer) {
                        sk.add(kopie(f));
                    }
                    daten.kopieFreunde = sk;
                }
                boolean jemandZurueck = !wartendVorher.isEmpty() && !wartend.containsAll(wartendVorher);
                speichern();
                freunde = vomServer;
                if (jemandZurueck && angemeldet()) {
                    UNTERWEGS.clear();
                    wartendeSenden(); // Freundschaft wiederhergestellt: liegengebliebene Nachrichten jetzt schicken
                }
                anfragen = liste(o.getAsJsonArray("anfragen"));
                List<String> g = new ArrayList<>();
                for (Freund f : liste(o.getAsJsonArray("gesendet"))) {
                    g.add(f.name());
                }
                gesendet = g;
            }
            case "status" -> {
                String n = str(o, "name");
                boolean on = o.get("online").getAsBoolean();
                List<Freund> neu = new ArrayList<>();
                for (Freund f : freunde) {
                    neu.add(f.name().equalsIgnoreCase(n) ? f.mit(on, on ? f.standort() : null) : f);
                }
                freunde = neu;
            }
            case "anfrage" -> Mitteilungen.hinzufuegen("Messenger", "app_messenger", "Freundschaftsanfrage",
                    str(o, "von") + " möchte mit dir befreundet sein.", () -> HandyIntegration.oeffnen(new FreundeSeite()));
            case "neuer_freund" -> Mitteilungen.hinzufuegen("Messenger", "app_messenger", str(o, "name"),
                    "Ihr seid jetzt Freunde.", () -> HandyIntegration.oeffnen(new ChatSeite(str(o, "name"))));
            case "nachricht" -> eingang(o);
            case "gesendet" -> {
                UNTERWEGS.remove(str(o, "id"));
                statusSetzen(str(o, "id"), "gesendet");
            }
            case "zugestellt" -> statusSetzen(str(o, "id"), "zugestellt");
            case "nicht_gesendet" -> nichtGesendet(str(o, "id"), str(o, "grund"), o.has("endgueltig") && o.get("endgueltig").getAsBoolean());
            case "reaktion" -> {
                MessengerDaten.Chat c = chatVon(o);
                if (c != null && ChatLogik.reagieren(c, str(o, "id"), str(o, "von"), str(o, "r"))) {
                    speichern();
                    reaktionMelden(c, o);
                }
            }
            case "geloescht" -> {
                MessengerDaten.Chat c = chatVon(o);
                if (c != null && ChatLogik.vomAbsenderGeloescht(c, str(o, "id"), str(o, "von"))) {
                    speichern();
                }
            }
            case "verpasst" -> Anrufe.verpasst(str(o, "von"), o.has("video") && o.get("video").getAsBoolean(),
                    o.has("zeit") ? o.get("zeit").getAsLong() : System.currentTimeMillis());
            case "spiel" -> Spiele.empfangen(o);
            case "geoeffnet" -> {
                if (o.has("ids")) {
                    for (JsonElement e : o.getAsJsonArray("ids")) {
                        statusSetzen(e.getAsString(), "geoeffnet");
                    }
                }
            }
            case "tippt" -> {
                if (o.has("gruppe")) {
                    TIPPT_GRUPPE.put(str(o, "gruppe"), str(o, "von"));
                    TIPPT.put("#" + str(o, "gruppe"), System.currentTimeMillis() + 3500);
                } else {
                    TIPPT.put(str(o, "von").toLowerCase(Locale.ROOT), System.currentTimeMillis() + 3500);
                }
            }
            case "gruppen" -> {
                List<Gruppe> l = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("liste")) {
                    JsonObject g = e.getAsJsonObject();
                    l.add(new Gruppe(str(g, "id"), str(g, "name"), liste(g.getAsJsonArray("mitglieder"))));
                    MessengerDaten.Chat c = chat("#" + str(g, "id"));
                    c.gruppe = str(g, "id");
                    c.name = str(g, "name");
                }
                List<MessengerDaten.KopieGruppe> sk = new ArrayList<>();
                for (Gruppe g : l) {
                    MessengerDaten.KopieGruppe k = new MessengerDaten.KopieGruppe();
                    k.id = g.id();
                    k.name = g.name();
                    for (Freund f : g.mitglieder()) {
                        k.mitglieder.add(kopie(f));
                    }
                    sk.add(k);
                }
                List<MessengerDaten.KopieGruppe> neu = MessengerKopie.gruppen(sk, daten.kopieGruppen, wiederherstellung);
                for (MessengerDaten.KopieGruppe k : neu.subList(sk.size(), neu.size())) {
                    List<Freund> m = new ArrayList<>();
                    for (MessengerDaten.KopieFreund kf : k.mitglieder) {
                        m.add(new Freund(kf.name, MessengerKopie.uuid(kf.uuid), kf.skin, false, 0, null));
                    }
                    l.add(new Gruppe(k.id, k.name, m));
                }
                daten.kopieGruppen = new ArrayList<>(neu);
                speichern();
                gruppen = Collections.unmodifiableList(l);
            }
            case "gruppe_neu" -> {
                if (!str(o, "von").equalsIgnoreCase(ich)) {
                    String id = str(o, "id");
                    Mitteilungen.hinzufuegen("Messenger", "app_messenger", str(o, "name"), str(o, "von") + " hat dich zur Gruppe hinzugefügt.",
                            () -> HandyIntegration.oeffnen(new ChatSeite("#" + id)));
                }
            }
            case "anruf", "anruf_klingelt", "anruf_verbunden", "anruf_ende", "video_status" -> Anrufe.nachricht(t, o);
            case "signal" -> {
                String id = str(o, "id");
                if (id != null && o.has("d") && o.get("d").isJsonObject()) {
                    if (id.equals(Anrufe.id()) && Anrufe.gespraech() != null) {
                        Anrufe.gespraech().signal(str(o, "von"), o.getAsJsonObject("d"));
                    } else if (id.equals(GruppenAnruf.id()) && GruppenAnruf.gespraech() != null) {
                        GruppenAnruf.gespraech().signal(str(o, "von"), o.getAsJsonObject("d"));
                    }
                }
            }
            case "gruppenanruf", "gruppenanruf_stand", "gruppenanruf_ende" -> GruppenAnruf.nachricht(t, o);
            case "standort" -> {
                String n = str(o, "von");
                Freund.Standort st = o.has("aus") ? null : standort(o.getAsJsonObject("standort"));
                List<Freund> neu = new ArrayList<>();
                for (Freund f : freunde) {
                    neu.add(f.name().equalsIgnoreCase(n) ? f.mit(f.online(), st) : f);
                }
                freunde = neu;
            }
            case "story" -> {
                List<String> g = new ArrayList<>();
                if (o.has("gesehen")) {
                    o.getAsJsonArray("gesehen").forEach(e -> g.add(e.getAsString()));
                }
                synchronized (Relay.class) {
                    STORYS.put(str(o, "id"), new Story(str(o, "id"), str(o, "von"), o.get("zeit").getAsLong(), str(o, "text"), g));
                }
                if (daten.offeneStorys.removeIf(x -> x.id.equals(str(o, "id")))) {
                    speichern(); // eigene Story ist beim Server angekommen
                }
            }
            case "fl" -> de.ja45.handy.erweiterung.familylink.FamilyLink.verarbeiten(str(o, "zeile"), str(o, "von"));
            case "praesenz" -> PRAESENZ.put(str(o, "name").toLowerCase(Locale.ROOT), o.get("online").getAsBoolean());
            case "fl_fehler" -> PRAESENZ.put(str(o, "an").toLowerCase(Locale.ROOT), false);
            case "story_abgelehnt" -> {
                if (daten.offeneStorys.removeIf(x -> x.id.equals(str(o, "id")))) {
                    speichern();
                }
            }
            case "story_weg" -> {
                synchronized (Relay.class) {
                    STORYS.remove(str(o, "id"));
                }
            }
            default -> {
                if (t.startsWith("pg_")) {
                    de.ja45.handy.erweiterung.pixelgram.Pixelgram.verarbeiten(t, o);
                }
                // sonst pong und Unbekanntes
            }
        }
    }

    private static List<Freund> liste(JsonArray a) {
        if (a == null) {
            return List.of();
        }
        List<Freund> l = new ArrayList<>();
        for (JsonElement e : a) {
            JsonObject f = e.getAsJsonObject();
            UUID u;
            try {
                u = UUID.fromString(str(f, "uuid"));
            } catch (Exception ex) {
                u = new UUID(0, 0);
            }
            String name = str(f, "name");
            l.add(new Freund(name == null ? "?" : name, u, str(f, "skin"), f.has("online") && f.get("online").getAsBoolean(),
                    f.has("zuletzt") ? f.get("zuletzt").getAsLong() : 0, f.has("standort") ? standort(f.getAsJsonObject("standort")) : null));
        }
        l.sort((a1, b1) -> a1.name().compareToIgnoreCase(b1.name()));
        return Collections.unmodifiableList(l);
    }

    private static Freund.Standort standort(JsonObject s) {
        return new Freund.Standort(s.get("x").getAsDouble(), s.get("y").getAsDouble(), s.get("z").getAsDouble(), str(s, "dim"),
                str(s, "welt"), s.get("zeit").getAsLong());
    }

    private static void eingang(JsonObject o) {
        String von = str(o, "von");
        String gruppe = str(o, "gruppe");
        String schluessel = gruppe != null ? "#" + gruppe : von;
        MessengerDaten.Chat c = chat(schluessel);
        if (gruppe != null) {
            c.gruppe = gruppe;
            Gruppe g = gruppe(gruppe);
            if (g != null) {
                c.name = g.name();
            }
        }
        String id = str(o, "id");
        for (MessengerDaten.Nachricht n : c.nachrichten) {
            if (!n.vonMir && id.equals(n.id)) {
                return; // doppelt
            }
        }
        MessengerDaten.Nachricht n = new MessengerDaten.Nachricht();
        n.id = id;
        n.vonMir = false;
        n.text = str(o, "text");
        n.bild = str(o, "bilddatei");
        n.audio = str(o, "audiodatei");
        n.dauer = o.has("dauer") ? o.get("dauer").getAsLong() : 0;
        n.von = von;
        n.zeit = o.has("zeit") ? o.get("zeit").getAsLong() : System.currentTimeMillis();
        ChatLogik.zusatzLesen(o, n);
        if (n.spiel != null && gruppe == null) {
            Spiele.eingeladen(von, n.spiel, n.zeit);
        }
        c.nachrichten.add(n);
        c.zuletzt = Math.max(c.zuletzt, n.zeit);
        if (gruppe == null && n.bild != null) {
            Flammen.snap(von, false, n.zeit);
        }
        TIPPT.remove(gruppe != null ? schluessel : von.toLowerCase(Locale.ROOT));
        if (schluessel.toLowerCase(Locale.ROOT).equals(offenerChat) && System.currentTimeMillis() < offenerBis) {
            gelesenMelden(schluessel);
        } else {
            c.ungelesen++;
            String inhalt = n.audio != null ? "🎤 Sprachnachricht" : n.bild != null && n.text == null ? "📷 hat dir einen Snap geschickt"
                    : (n.bild != null ? "📷 " : "") + ChatLogik.vorschau(n);
            Mitteilungen.hinzufuegen("Messenger", "app_messenger", gruppe != null ? von + " in " + c.name : von, inhalt,
                    () -> HandyIntegration.oeffnen(new ChatSeite(schluessel)));
        }
        kuerzen(c);
        speichern();
    }

    /** Höchstens 500 Nachrichten pro Chat; Bilder und Töne der ältesten verschwinden mit. */
    static void kuerzen(MessengerDaten.Chat c) {
        while (c.nachrichten.size() > 500) {
            MessengerDaten.Nachricht alt = c.nachrichten.remove(0);
            dateiWeg("bilder", alt.bild);
            dateiWeg("audio", alt.audio);
        }
    }

    static void dateiWeg(String unterordner, String datei) {
        if (datei == null || ordner == null) {
            return;
        }
        try {
            Path p = ordner.resolve(unterordner).resolve(datei);
            Bilder.vergessen(p);
            Files.deleteIfExists(p);
        } catch (Exception ignored) {
            // bleibt eben liegen
        }
    }

    /** Chat zu einem Ereignis vom Server („von“ bzw. „gruppe“), ohne einen neuen anzulegen. */
    private static MessengerDaten.Chat chatVon(JsonObject o) {
        String g = str(o, "gruppe");
        String von = str(o, "von");
        return daten.chats.get(g != null ? "#" + g : von == null ? "" : von.toLowerCase(Locale.ROOT));
    }

    private static void reaktionMelden(MessengerDaten.Chat c, JsonObject o) {
        String r = str(o, "r");
        MessengerDaten.Nachricht n = ChatLogik.finden(c, str(o, "id"));
        String schluessel = c.gruppe != null ? "#" + c.gruppe : c.name;
        boolean offen = schluessel.toLowerCase(Locale.ROOT).equals(offenerChat) && System.currentTimeMillis() < offenerBis;
        if (n == null || !n.vonMir || r == null || r.isEmpty() || offen) {
            return;
        }
        Mitteilungen.hinzufuegen("Messenger", "app_messenger", str(o, "von"), "hat auf deine Nachricht reagiert: " + Reaktion.name(r),
                () -> HandyIntegration.oeffnen(new ChatSeite(schluessel)));
    }

    private static void nichtGesendet(String id, String grund, boolean endgueltig) {
        UNTERWEGS.remove(id);
        for (MessengerDaten.Chat c : daten.chats.values()) {
            MessengerDaten.Nachricht n = ChatLogik.finden(c, id);
            if (n != null && n.vonMir) {
                n.grund = grund;
                if (endgueltig) {
                    n.status = "fehler";
                } else {
                    UNTERWEGS.put(id, System.currentTimeMillis()); // erst später wieder versuchen
                }
                speichern();
                return;
            }
        }
    }

    private static void statusSetzen(String id, String status) {
        if (id == null) {
            return;
        }
        List<String> rang = List.of("wartet", "gesendet", "zugestellt", "geoeffnet");
        for (MessengerDaten.Chat c : daten.chats.values()) {
            for (MessengerDaten.Nachricht n : c.nachrichten) {
                if (n.vonMir && id.equals(n.id) && rang.indexOf(status) > rang.indexOf(n.status)) {
                    n.status = status;
                    speichern();
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ Ausgang

    /** Chat mit einem Freund (Name) oder einer Gruppe („#id“). */
    public static MessengerDaten.Chat chat(String schluessel) {
        String k = schluessel.startsWith("#") ? schluessel : schluessel.toLowerCase(Locale.ROOT);
        return daten.chats.computeIfAbsent(k, x -> {
            MessengerDaten.Chat c = new MessengerDaten.Chat();
            c.name = schluessel;
            if (schluessel.startsWith("#")) {
                c.gruppe = schluessel.substring(1);
                Gruppe g = gruppe(c.gruppe);
                c.name = g == null ? "Gruppe" : g.name();
            }
            return c;
        });
    }

    /** Text und/oder Bild (PNG-Datei) an einen Freund. */
    public static void schreiben(String an, String text, Path bild) {
        schreiben(an, text, bild, null, 0);
    }

    /** Text als Antwort auf eine Nachricht (oder ohne, wenn {@code auf} null ist). */
    public static void antworten(String an, String text, MessengerDaten.Nachricht auf) {
        MessengerDaten.Nachricht n = neueNachricht(text);
        if (n.text == null) {
            return;
        }
        if (auf != null) {
            n.antwort = ChatLogik.antwortAuf(auf, ich != null ? ich : Minecraft.getInstance().getUser().getName(), an);
        }
        abschicken(an, n);
    }

    /** Koordinaten in den Chat schicken. Der Text ist für Leute mit einer älteren Mod. */
    public static void ortSenden(String an, MessengerDaten.Ort ort) {
        MessengerDaten.Nachricht n = neueNachricht("📍 " + (ort.name == null || ort.name.isBlank() ? "" : ort.name + ": ")
                + ort.x + " / " + ort.y + " / " + ort.z);
        n.ort = ort;
        abschicken(an, n);
    }

    static void spielEinladen(String an, MessengerDaten.Einladung e, String name) {
        MessengerDaten.Nachricht n = neueNachricht("🎮 " + name + " – spiel mit!");
        n.spiel = e;
        abschicken(an, n);
    }

    private static MessengerDaten.Nachricht neueNachricht(String text) {
        MessengerDaten.Nachricht n = new MessengerDaten.Nachricht();
        n.id = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        n.vonMir = true;
        n.text = text == null || text.isBlank() ? null : text.strip();
        n.zeit = System.currentTimeMillis();
        return n;
    }

    private static void abschicken(String an, MessengerDaten.Nachricht n) {
        MessengerDaten.Chat c = chat(an);
        c.nachrichten.add(n);
        c.zuletzt = n.zeit;
        kuerzen(c);
        if (n.bild != null) {
            Flammen.snap(an, true, n.zeit);
        }
        speichern();
        uebertragen(an, n);
    }

    /** Eine fehlgeschlagene Nachricht nochmal versuchen. */
    public static void nochmalSenden(String an, MessengerDaten.Nachricht n) {
        n.status = "wartet";
        n.grund = null;
        UNTERWEGS.remove(n.id);
        speichern();
        uebertragen(an, n);
    }

    /** Reaktion setzen; nochmal dieselbe nimmt sie zurück. */
    public static void reagieren(String an, MessengerDaten.Nachricht n, String reaktion) {
        String name = ich != null ? ich : Minecraft.getInstance().getUser().getName();
        String neu = n.reaktionen != null && reaktion.equals(n.reaktionen.get(name)) ? "" : reaktion;
        ChatLogik.reagieren(chat(an), n.id, name, neu);
        speichern();
        JsonObject o = obj("reaktion");
        o.addProperty(an.startsWith("#") ? "gruppe" : "an", an.startsWith("#") ? an.substring(1) : an);
        o.addProperty("id", n.id);
        o.addProperty("r", neu);
        senden(o);
    }

    /** Nachricht löschen: eigene bei allen, fremde nur auf diesem PC. */
    public static void loeschen(String an, MessengerDaten.Nachricht n) {
        MessengerDaten.Chat c = chat(an);
        if (n.vonMir && n.anruf == null && !n.geloescht && !"wartet".equals(n.status) && !"fehler".equals(n.status)) {
            JsonObject o = obj("loeschen");
            o.addProperty(an.startsWith("#") ? "gruppe" : "an", an.startsWith("#") ? an.substring(1) : an);
            o.addProperty("id", n.id);
            senden(o);
            dateiWeg("bilder", n.bild);
            dateiWeg("audio", n.audio);
            ChatLogik.leeren(n);
        } else {
            dateiWeg("bilder", n.bild);
            dateiWeg("audio", n.audio);
            c.nachrichten.remove(n);
        }
        speichern();
    }

    /** Eintrag über einen Anruf in den Chat schreiben (für Chat und Anrufliste). */
    static void anrufEintragen(String schluessel, String art, boolean video, long dauerMs, long zeit) {
        if (schluessel == null || schluessel.isBlank()) {
            return;
        }
        MessengerDaten.Chat c = chat(schluessel);
        MessengerDaten.Nachricht n = new MessengerDaten.Nachricht();
        n.id = "ruf" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        n.vonMir = "aus".equals(art) || "keine_antwort".equals(art);
        n.status = "gesendet"; // wird nie verschickt
        n.anruf = art;
        n.video = video;
        n.dauer = dauerMs;
        n.zeit = zeit;
        n.gesehen = !"verpasst".equals(art);
        n.von = c.gruppe == null ? c.name : null;
        c.nachrichten.add(n);
        c.nachrichten.sort((a, b) -> Long.compare(a.zeit, b.zeit));
        c.zuletzt = Math.max(c.zuletzt, zeit);
        if ("verpasst".equals(art)) {
            c.ungelesen++;
        }
        kuerzen(c);
        speichern();
    }

    /** Sprachnachricht (IMA-ADPCM-Bytes) an einen Freund oder eine Gruppe („#id“). */
    public static void sprachnachricht(String an, byte[] adpcm, long dauerMs) {
        try {
            Path tmp = Files.createTempFile("handy-sprache", ".hma");
            Files.write(tmp, adpcm);
            schreiben(an, null, null, tmp, dauerMs);
            Files.deleteIfExists(tmp);
        } catch (Exception e) {
            fehler = "Sprachnachricht konnte nicht gespeichert werden.";
        }
    }

    private static void schreiben(String an, String text, Path bild, Path audio, long dauer) {
        MessengerDaten.Nachricht n = neueNachricht(text);
        if (bild != null) {
            try {
                Path ziel = ordner.resolve("bilder").resolve(n.id + ".png");
                Files.copy(bild, ziel);
                n.bild = ziel.getFileName().toString();
            } catch (Exception e) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Snap konnte nicht kopiert werden", e);
            }
        }
        if (audio != null) {
            try {
                Path ziel = ordner.resolve("audio").resolve(n.id + ".hma");
                Files.copy(audio, ziel);
                n.audio = ziel.getFileName().toString();
                n.dauer = dauer;
            } catch (Exception e) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Sprachnachricht konnte nicht kopiert werden", e);
            }
        }
        if (n.text == null && n.bild == null && n.audio == null) {
            return;
        }
        abschicken(an, n);
    }

    private static void uebertragen(String an, MessengerDaten.Nachricht n) {
        if (!angemeldet()) {
            return; // bleibt „wartet“ und geht beim Anmelden raus
        }
        UNTERWEGS.put(n.id, System.currentTimeMillis());
        JsonObject o = obj("nachricht");
        if (an.startsWith("#")) {
            o.addProperty("gruppe", an.substring(1));
        } else {
            o.addProperty("an", an);
        }
        o.addProperty("id", n.id);
        if (n.text != null) {
            o.addProperty("text", n.text);
        }
        if (n.bild != null) {
            try {
                o.addProperty("bild", Base64.getEncoder().encodeToString(Files.readAllBytes(ordner.resolve("bilder").resolve(n.bild))));
            } catch (Exception e) {
                nichtGesendet(n.id, "Das Bild ist nicht mehr da.", true);
                return;
            }
        }
        if (n.audio != null) {
            try {
                o.addProperty("audio", Base64.getEncoder().encodeToString(Files.readAllBytes(ordner.resolve("audio").resolve(n.audio))));
                o.addProperty("dauer", n.dauer);
            } catch (Exception e) {
                nichtGesendet(n.id, "Die Aufnahme ist nicht mehr da.", true);
                return;
            }
        }
        ChatLogik.zusatzSchreiben(n, o);
        senden(o);
    }

    /** Alles, was noch „wartet“, (wieder) schicken – höchstens 20 auf einmal, der Server bremst sonst. */
    private static void wartendeSenden() {
        long jetzt = System.currentTimeMillis();
        List<Object[]> raus = new ArrayList<>();
        for (MessengerDaten.Chat c : daten.chats.values()) {
            for (MessengerDaten.Nachricht n : c.nachrichten) {
                if (raus.size() < 20 && n.vonMir && n.anruf == null && "wartet".equals(n.status)
                        && jetzt - UNTERWEGS.getOrDefault(n.id, 0L) > NOCHMAL_NACH_MS) {
                    raus.add(new Object[] {c.gruppe != null ? "#" + c.gruppe : c.name, n});
                }
            }
        }
        for (Object[] x : raus) {
            uebertragen((String) x[0], (MessengerDaten.Nachricht) x[1]);
        }
    }

    /** Was ohne Verbindung gelesen wurde, jetzt als „geöffnet“ melden. */
    private static void gelesenNachmelden() {
        if (daten.gelesenOffen.isEmpty()) {
            return;
        }
        for (Map.Entry<String, List<String>> e : daten.gelesenOffen.entrySet()) {
            JsonObject o = obj("gelesen");
            o.addProperty("von", e.getKey());
            JsonArray ids = new JsonArray();
            e.getValue().forEach(ids::add);
            o.add("ids", ids);
            senden(o);
        }
        daten.gelesenOffen.clear();
        speichern();
    }

    /** Chat ist offen: alles als gelesen melden. */
    public static void gelesenMelden(String von) {
        MessengerDaten.Chat c = chat(von);
        JsonArray ids = new JsonArray();
        for (MessengerDaten.Nachricht n : c.nachrichten) {
            if (!n.vonMir && !n.gesehen) {
                n.gesehen = true;
                if (n.anruf == null) {
                    ids.add(n.id);
                }
            }
        }
        boolean war = c.ungelesen > 0;
        c.ungelesen = 0;
        if (war && ids.isEmpty()) {
            speichern(); // z. B. nur ein verpasster Anruf
        }
        if (c.gruppe != null) {
            if (!ids.isEmpty()) {
                speichern();
            }
            return;
        }
        if (!ids.isEmpty()) {
            if (!angemeldet()) {
                List<String> l = daten.gelesenOffen.computeIfAbsent(c.name, x -> new ArrayList<>());
                ids.forEach(e -> l.add(e.getAsString()));
            }
            speichern();
            JsonObject o = obj("gelesen");
            o.addProperty("von", c.name);
            o.add("ids", ids);
            senden(o);
        }
    }

    public static void tippe(String an) {
        long jetzt = System.currentTimeMillis();
        Long zuletzt = ICH_TIPPE.get(an);
        if (zuletzt == null || jetzt - zuletzt > 2000) {
            ICH_TIPPE.put(an, jetzt);
            JsonObject o = obj("tippt");
            if (an.startsWith("#")) {
                o.addProperty("gruppe", an.substring(1));
            } else {
                o.addProperty("an", an);
            }
            senden(o);
        }
    }

    public static void anfrageSenden(String name) {
        JsonObject o = obj("anfrage");
        o.addProperty("an", name.trim());
        senden(o);
    }

    public static void annehmen(String name) {
        JsonObject o = obj("annehmen");
        o.addProperty("von", name);
        senden(o);
    }

    public static void ablehnen(String name) {
        JsonObject o = obj("ablehnen");
        o.addProperty("von", name);
        senden(o);
    }

    public static void entfernen(String name) {
        JsonObject o = obj("entfernen");
        o.addProperty("name", name);
        senden(o);
    }

    public static void standortTeilen(boolean an) {
        daten.standortTeilen = an;
        speichern();
        if (!an) {
            senden(obj("standort_aus"));
        }
        letzterStandort = 0;
    }

    /** Direkte Verbindung zu Freunden in Anrufen erlauben (sie sehen dann technisch deine IP-Adresse). */
    public static void anrufDirekt(boolean an) {
        daten.anrufDirekt = an;
        speichern();
    }

    private static final java.util.concurrent.atomic.AtomicInteger BINAER_WARTEND = new java.util.concurrent.atomic.AtomicInteger();

    /** Bild und Ton eines Anrufs über den Server. */
    static de.ja45.handy.erweiterung.messenger.leitung.Gespraech.Draht draht(String anrufId) {
        return new de.ja45.handy.erweiterung.messenger.leitung.Gespraech.Draht() {
            @Override
            public void signal(String an, JsonObject d) {
                JsonObject o = obj("signal");
                o.addProperty("id", anrufId);
                o.addProperty("an", an);
                o.add("d", d);
                senden(o);
            }

            @Override
            public boolean binaer(List<String> an, byte[] paket, boolean bild) {
                return sendenBinaer(an, paket);
            }

            @Override
            public int wartend() {
                return BINAER_WARTEND.get();
            }
        };
    }

    private static boolean sendenBinaer(List<String> an, byte[] paket) {
        WebSocket w = ws;
        Hoerer h = verbindung;
        if (w == null || h == null || zustand != Zustand.ANGEMELDET || BINAER_WARTEND.get() > 400_000) {
            return false;
        }
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(paket.length + 64);
        b.write(1);
        b.write(an.size());
        for (String n : an) {
            byte[] x = n.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            b.write(x.length);
            b.writeBytes(x);
        }
        b.writeBytes(paket);
        byte[] d = b.toByteArray();
        BINAER_WARTEND.addAndGet(d.length);
        TAKT.execute(() -> {
            try {
                if (h == verbindung) {
                    w.sendBinary(java.nio.ByteBuffer.wrap(d), true).get(20, TimeUnit.SECONDS);
                }
            } catch (Exception e) {
                verloren(h, "Senden fehlgeschlagen");
            } finally {
                BINAER_WARTEND.addAndGet(-d.length);
            }
        });
        return true;
    }

    public static void videoQualitaet(int stufe) {
        daten.videoQualitaet = Math.max(0, Math.min(2, stufe));
        speichern();
    }

    /** Video-Bild senden – aber nur, wenn das letzte schon raus ist (sonst staut sich alles und der Ton hängt hinterher). */
    static boolean sendenVideo(JsonObject o) {
        WebSocket w = ws;
        if (w == null || VIDEO_AUSSTEHEND.get() > 0) {
            return false;
        }
        VIDEO_AUSSTEHEND.incrementAndGet();
        String text = o.toString();
        Hoerer h = verbindung;
        TAKT.execute(() -> {
            try {
                w.sendText(text, true).get(20, TimeUnit.SECONDS);
            } catch (Exception e) {
                verloren(h, "Senden fehlgeschlagen");
            } finally {
                VIDEO_AUSSTEHEND.decrementAndGet();
            }
        });
        return true;
    }

    private static final java.util.concurrent.atomic.AtomicInteger VIDEO_AUSSTEHEND = new java.util.concurrent.atomic.AtomicInteger();

    public static void geist(boolean an) {
        daten.geist = an;
        speichern();
        if (an) {
            senden(obj("standort_aus"));
        }
        letzterStandort = 0;
    }

    /** Story posten. Ohne Verbindung wartet sie und geht beim nächsten Anmelden raus. */
    public static void storyPosten(Path bild, String text) {
        try {
            MessengerDaten.OffeneStory s = new MessengerDaten.OffeneStory();
            s.id = UUID.randomUUID().toString().replace("-", "");
            s.datei = s.id + ".png"; // liegt damit auch gleich im Zwischenspeicher zum Ansehen
            s.text = text == null || text.isBlank() ? null : text;
            s.zeit = System.currentTimeMillis();
            Files.copy(bild, ordner.resolve("stories").resolve(s.datei));
            daten.offeneStorys.add(s);
            speichern();
            offeneStorySenden(s);
        } catch (Exception e) {
            fehler = "Story konnte nicht gelesen werden.";
        }
    }

    /** Wartet noch eine eigene Story auf den Server? */
    public static boolean storyOffen() {
        return !daten.offeneStorys.isEmpty();
    }

    private static void offeneStorysSenden() {
        long jetzt = System.currentTimeMillis();
        daten.offeneStorys.removeIf(s -> jetzt - s.zeit > 24 * 3_600_000L); // wäre sowieso schon abgelaufen
        for (MessengerDaten.OffeneStory s : List.copyOf(daten.offeneStorys)) {
            offeneStorySenden(s);
        }
    }

    private static void offeneStorySenden(MessengerDaten.OffeneStory s) {
        if (!angemeldet()) {
            return;
        }
        try {
            JsonObject o = obj("story");
            o.addProperty("id", s.id);
            o.addProperty("bild", Base64.getEncoder().encodeToString(Files.readAllBytes(ordner.resolve("stories").resolve(s.datei))));
            if (s.text != null) {
                o.addProperty("text", s.text);
            }
            senden(o);
        } catch (Exception e) {
            daten.offeneStorys.remove(s);
        }
    }

    public static void storyLoeschen(String id) {
        JsonObject o = obj("story_loeschen");
        o.addProperty("id", id);
        senden(o);
    }

    /** Pfad zum Story-Bild; lädt es beim ersten Mal vom Server. */
    public static Path storyBild(String id) {
        Path p = ordner.resolve("stories").resolve(id.replaceAll("[^A-Za-z0-9_-]", "") + ".png");
        if (Files.exists(p)) {
            return p;
        }
        long jetzt = System.currentTimeMillis();
        if (jetzt - ANGEFORDERT.getOrDefault(id, 0L) > 10_000) { // kam nichts an, nach 10 s nochmal fragen
            ANGEFORDERT.put(id, jetzt);
            JsonObject o = obj("story_holen");
            o.addProperty("id", id);
            senden(o);
        }
        return null;
    }

    private static final Map<String, Long> ANGEFORDERT = new java.util.concurrent.ConcurrentHashMap<>();

    public static void storyGesehen(String id) {
        JsonObject o = obj("story_gesehen");
        o.addProperty("id", id);
        senden(o);
    }

    /** Family-Link-Personen automatisch als Freunde (nur wenn beide sich gegenseitig eingetragen haben). */
    private static void automatischSchicken(boolean immer) {
        if (!FamilyLink.bereit()) {
            return;
        }
        List<String> namen = new ArrayList<>();
        for (Verbindung v : FamilyLink.dienst().verbindungen()) {
            if (v.name != null) {
                namen.add(v.name);
            }
        }
        Collections.sort(namen);
        String schluessel = String.join(",", namen);
        if (!immer && schluessel.equals(letzteAuto)) {
            return;
        }
        letzteAuto = schluessel;
        JsonObject o = obj("automatisch");
        JsonArray a = new JsonArray();
        namen.forEach(a::add);
        o.add("namen", a);
        senden(o);
        JsonObject b = obj("beobachten");
        b.add("namen", a.deepCopy());
        senden(b);
    }

    /** Hörbares Senden ohne Warteschlange, für Anrufe. */
    static void sendenSofort(JsonObject o) {
        senden(o);
    }

    static void senden(JsonObject o) {
        WebSocket w = ws;
        if (w == null || zustand != Zustand.ANGEMELDET) {
            return;
        }
        String text = o.toString();
        Hoerer h = verbindung;
        // WebSocket erlaubt nur einen ausstehenden Sendevorgang – deshalb nacheinander
        TAKT.execute(() -> {
            if (h == null || h != verbindung) {
                return; // Verbindung hat inzwischen gewechselt
            }
            try {
                w.sendText(text, true).get(20, TimeUnit.SECONDS);
            } catch (Exception e) {
                verloren(h, "Senden fehlgeschlagen");
            }
        });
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

    /** Für Tests. */
    public static Map<String, Long> tipptListe() {
        return TIPPT;
    }
}
