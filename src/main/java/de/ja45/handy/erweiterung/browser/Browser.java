package de.ja45.handy.erweiterung.browser;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Der Browser des Handys: ein echtes Chromium über die eingebettete Mod MCEF Modern.
 * <p>
 * Es gibt einen Tab. Chromium wird erst beim ersten Öffnen der App gestartet (beim allerersten Mal lädt MCEF
 * die Chromium-Dateien herunter). Anmeldungen und Cookies speichert Chromium selbst im Ordner
 * {@code config/mcef-modern/cache} – die HandyMod liest sie nicht und schickt nichts davon irgendwohin.
 */
public final class Browser {
    public static final String STARTSEITE = "handy:start";
    /** Ohne Bedienung bleibt die Seite so lange offen (z. B. Musik im Hintergrund), dann wird sie geschlossen. */
    private static final long OFFEN_OHNE_ANZEIGE_MS = 3 * 60_000L;

    public static final class Daten {
        public List<Lesezeichen> lesezeichen = new ArrayList<>();
        public List<Lesezeichen> verlauf = new ArrayList<>();
        public boolean desktop;
        public String suche = "duckduckgo";
        /** Seiten über die Grafikkarte zeichnen (siehe {@link ChromiumSchalter}). Gilt ab dem nächsten Spielstart. */
        public boolean grafikkarte;
        /** Wann zuletzt eine Webseite auf dem Handy zu sehen war, und wann TikTok. */
        public long benutzt;
        public long tiktok;
    }

    public record Lesezeichen(String titel, String url) {
    }

    private static JsonDatei<Daten> datei;
    private static Daten daten = new Daten();
    private static Object instanz; // MCEFBrowser – als Object, damit ohne MCEF keine Klasse geladen wird
    private static String adresse = STARTSEITE;
    private static long zuletztAngezeigt;
    private static final long STUNDE = 3_600_000;
    private static final int VORSTART_TICKS = 5 * 20;
    private static final int VORSTART_TAGE = 14;
    private static int inWelt;
    private static boolean vorgestartet;
    private static boolean eingerichtet;

    private Browser() {
    }

    public static void initialisieren(Path ordner) {
        if (verfuegbar()) {
            VideoUmwandler.ordner(ordner);
        }
        datei = new JsonDatei<>(ordner.resolve("browser.json"), Daten.class, Daten::new);
        daten = datei.laden();
        if (daten.lesezeichen == null) {
            daten.lesezeichen = new ArrayList<>();
        }
        if (daten.verlauf == null) {
            daten.verlauf = new ArrayList<>();
        }
        if (daten.benutzt == 0 && zuletztGelaufen(mcefOrdner()) > 0) { // Fassungen vor 0.21.1 haben das nicht mitgeschrieben
            daten.benutzt = zuletztGelaufen(mcefOrdner());
            speichern();
        }
    }

    private static Path mcefOrdner() {
        return FabricLoader.getInstance().getConfigDir().resolve("mcef-modern");
    }

    /** Wann Chromium zuletzt lief (diese Datei schreibt es jedes Mal neu), oder 0. */
    static long zuletztGelaufen(Path mcef) {
        return mcef.resolve("cache/Local State").toFile().lastModified();
    }

    public static Daten daten() {
        return daten;
    }

    public static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    /** Sprache für Chromium aus der Minecraft-Einstellung, z. B. de_de → de-DE. */
    public static String sprache() {
        try {
            String code = net.minecraft.client.Minecraft.getInstance().options.languageCode;
            String[] t = code.split("_");
            return t.length == 2 ? t[0] + "-" + t[1].toUpperCase(Locale.ROOT) : t[0];
        } catch (RuntimeException e) {
            return "de-DE";
        }
    }

    /** Ist MCEF da (in der HandyMod-JAR eingebettet oder separat installiert)? */
    public static boolean verfuegbar() {
        return FabricLoader.getInstance().isModLoaded("mcef-modern");
    }

    private static volatile boolean aufnahme;

    /** Wurde Chromium so gestartet, dass Seiten Mikrofon, Kamera und Bildschirm bekommen können (nur für Discord, siehe sperre.js)? */
    public static boolean aufnahme() {
        return aufnahme;
    }

    public static void aufnahme(boolean an) {
        aufnahme = an;
    }

    // ------------------------------------------------------------------ Start von Chromium

    /** Ist Chromium schon heruntergeladen? Dann dauert der Start nur ein paar Sekunden. */
    public static boolean eingerichtet() {
        if (!eingerichtet) {
            eingerichtet = java.nio.file.Files.exists(mcefOrdner().resolve("jcef/install.lock"));
        }
        return eingerichtet;
    }

    /** Läuft Chromium schon oder startet es gerade? */
    public static boolean laeuft() {
        return verfuegbar() && Mcef.gestartet();
    }

    /** Nur für Tests: als wäre das Spiel neu gestartet. */
    public static void wieNachNeustart() {
        vorgestartet = false;
        inWelt = 0;
    }

    /** Eine Webseite ist zu sehen. Wer das öfter macht, soll beim nächsten Mal nicht mehr auf Chromium warten. */
    public static void benutzt() {
        long jetzt = System.currentTimeMillis();
        if (jetzt - daten.benutzt > STUNDE) {
            daten.benutzt = jetzt;
            speichern();
        }
    }

    /**
     * Startet Chromium schon beim Spielen, kurz nachdem man eine Welt betreten hat: Sonst dauert das erste Öffnen einer App mit
     * Webseite jedes Mal ein paar Sekunden. Nur, wenn so eine App in letzter Zeit benutzt wurde und nichts mehr zu laden ist.
     */
    private static void vorstarten() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        inWelt = mc.level == null || mc.player == null ? 0 : inWelt + 1;
        if (vorgestartet || inWelt < VORSTART_TICKS) {
            return;
        }
        vorgestartet = true;
        if (System.currentTimeMillis() - daten.benutzt < VORSTART_TAGE * 24 * STUNDE && verfuegbar() && eingerichtet()) {
            HandyErweiterung.LOG.info("[HandyErweiterung] Chromium startet schon im Hintergrund");
            stand();
            if (Ffmpeg.geladen()) {
                Ffmpeg.holen();
            }
        }
    }

    /** Startet MCEF (beim ersten Mal mit Download) und liefert einen Text zum Stand, oder null, wenn fertig. */
    public static String stand() {
        if (!verfuegbar()) {
            return "Der Browser-Teil (MCEF) fehlt.";
        }
        return Mcef.stand();
    }

    public static boolean fehlgeschlagen() {
        return verfuegbar() && Mcef.fehlgeschlagen();
    }

    public static boolean bereit() {
        return verfuegbar() && Mcef.bereit();
    }

    // ------------------------------------------------------------------ Seite

    public static String adresse() {
        if (instanz != null && Mcef.verbunden(instanz)) {
            String u = Mcef.url(instanz);
            if (u != null && !u.isEmpty() && !u.equals("about:blank")) {
                adresse = u;
            }
        }
        return adresse;
    }

    public static boolean aufStartseite() {
        return STARTSEITE.equals(adresse);
    }

    public static String titel() {
        return instanz == null ? "" : Mcef.titel(instanz);
    }

    /** Öffnet eine Adresse oder sucht nach dem Text. */
    public static void oeffnen(String eingabe) {
        String url = zuAdresse(eingabe, daten.suche);
        if (url == null) {
            return;
        }
        if (STARTSEITE.equals(url)) {
            startseite();
            return;
        }
        adresse = url;
        if (instanz != null && Mcef.verbunden(instanz)) {
            Mcef.laden(instanz, url);
        }
        // sonst wird die Adresse geladen, sobald der Tab so weit ist
    }

    public static void startseite() {
        adresse = STARTSEITE;
        if (instanz != null) {
            Mcef.schliessen(instanz);
            instanz = null;
        }
    }

    /** Der Chromium-Tab in der gewünschten Größe (Pixel), oder null, solange Chromium nicht bereit ist. */
    static Object holen(int breite, int hoehe) {
        zuletztAngezeigt = System.currentTimeMillis();
        if (aufStartseite() || !bereit()) {
            return null;
        }
        benutzt();
        if (instanz == null) {
            instanz = Mcef.erzeugen("about:blank", breite, hoehe);
            if (instanz != null) {
                Mcef.verbinden(instanz, () -> adresse);
            }
        } else {
            Mcef.groesse(instanz, breite, hoehe);
        }
        return instanz;
    }

    static Object instanz() {
        return instanz;
    }

    public static void tick() {
        vorstarten();
        if (instanz != null && System.currentTimeMillis() - zuletztAngezeigt > OFFEN_OHNE_ANZEIGE_MS) {
            String a = adresse();
            Mcef.schliessen(instanz);
            instanz = null;
            adresse = a; // beim nächsten Öffnen wieder laden
        }
        if (instanz != null) {
            merkeVerlauf();
        }
    }

    private static String gemerkt = "";

    private static void merkeVerlauf() {
        String u = adresse();
        if (u.equals(gemerkt) || u.startsWith("data:") || u.equals("about:blank") || Mcef.laedt(instanz)) {
            return;
        }
        gemerkt = u;
        String t = titel();
        daten.verlauf.removeIf(l -> l.url().equals(u));
        daten.verlauf.add(0, new Lesezeichen(t == null || t.isBlank() ? kurz(u) : t, u));
        while (daten.verlauf.size() > 30) {
            daten.verlauf.remove(daten.verlauf.size() - 1);
        }
        speichern();
    }

    public static boolean istLesezeichen(String url) {
        return daten.lesezeichen.stream().anyMatch(l -> l.url().equals(url));
    }

    public static void lesezeichenUmschalten() {
        String u = adresse();
        if (aufStartseite()) {
            return;
        }
        if (!daten.lesezeichen.removeIf(l -> l.url().equals(u))) {
            String t = titel();
            daten.lesezeichen.add(new Lesezeichen(t == null || t.isBlank() ? kurz(u) : t, u));
        }
        speichern();
    }

    public static void verlaufLoeschen() {
        daten.verlauf.clear();
        gemerkt = "";
        speichern();
    }

    // ------------------------------------------------------------------ Adressen (ohne Minecraft testbar)

    /**
     * Macht aus der Eingabe in der Adressleiste eine Adresse: echte Adressen bleiben (https:// wird ergänzt),
     * alles andere wird gesucht. {@code null} bei leerer Eingabe.
     */
    public static String zuAdresse(String eingabe, String suche) {
        String t = eingabe == null ? "" : eingabe.trim();
        if (t.isEmpty()) {
            return null;
        }
        if (t.equalsIgnoreCase(STARTSEITE)) {
            return STARTSEITE;
        }
        String klein = t.toLowerCase(Locale.ROOT);
        if (klein.startsWith("https://") || klein.startsWith("http://")) {
            return t;
        }
        if (klein.startsWith("javascript:") || klein.startsWith("file:") || klein.startsWith("data:")) {
            return suchAdresse(t, suche); // nie als Adresse ausführen
        }
        if (!t.contains(" ") && siehtAusWieDomain(t)) {
            // eigene Rechner im Heimnetz haben meist kein HTTPS
            return (lokal(t) ? "http://" : "https://") + t;
        }
        return suchAdresse(t, suche);
    }

    static boolean lokal(String t) {
        String host = t.split("[/:]", 2)[0].toLowerCase(Locale.ROOT);
        return host.equals("localhost") || host.matches("127(\\.\\d{1,3}){3}") || host.matches("192\\.168(\\.\\d{1,3}){2}")
                || host.matches("10(\\.\\d{1,3}){3}");
    }

    static boolean siehtAusWieDomain(String t) {
        String host = t;
        int ende = host.indexOf('/');
        if (ende >= 0) {
            host = host.substring(0, ende);
        }
        int port = host.indexOf(':');
        if (port >= 0) {
            host = host.substring(0, port);
        }
        if (host.equalsIgnoreCase("localhost")) {
            return true;
        }
        if (host.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
            return true;
        }
        int punkt = host.lastIndexOf('.');
        return punkt > 0 && punkt < host.length() - 2 && host.substring(punkt + 1).matches("[A-Za-z]{2,24}")
                && host.matches("[A-Za-z0-9.-]+");
    }

    public static String suchAdresse(String text, String suche) {
        String q = URLEncoder.encode(text, StandardCharsets.UTF_8);
        return switch (suche == null ? "" : suche) {
            case "google" -> "https://www.google.com/search?q=" + q;
            case "bing" -> "https://www.bing.com/search?q=" + q;
            case "ecosia" -> "https://www.ecosia.org/search?q=" + q;
            default -> "https://duckduckgo.com/?q=" + q;
        };
    }

    /** Kurzform für die Adressleiste: nur der Host ohne www. */
    public static String kurz(String url) {
        if (url == null || url.equals(STARTSEITE)) {
            return "";
        }
        try {
            String h = URI.create(url).getHost();
            if (h != null) {
                return h.startsWith("www.") ? h.substring(4) : h;
            }
        } catch (IllegalArgumentException e) {
            // unten
        }
        return url;
    }

    public static boolean sicher(String url) {
        return url != null && url.toLowerCase(Locale.ROOT).startsWith("https://");
    }

    // ------------------------------------------------------------------ alles, was MCEF-Klassen braucht

    /**
     * Alle Zugriffe auf MCEF stehen hier, damit die HandyMod auch ohne MCEF startet (die Klasse wird
     * erst geladen, wenn sie gebraucht wird).
     */
    static final class Mcef {
        private Mcef() {
        }

        static CompletableFuture<net.dimaskama.mcef.api.MCEFApi> zukunft() {
            return net.dimaskama.mcef.api.MCEFApi.getInstanceFuture();
        }

        static String stand() {
            var init = net.dimaskama.mcef.api.MCEFApi.initialize();
            if (init.getFuture().isCompletedExceptionally()) {
                return "Der Browser konnte nicht starten. Details stehen im Minecraft-Log (latest.log).";
            }
            if (init.isDone()) {
                return null;
            }
            float p = init.getPercentage();
            String schritt = switch (init.getStage()) {
                case NOT_STARTED -> "Starte …";
                case DOWNLOADING -> "Lade Chromium herunter (nur beim ersten Mal)";
                case EXTRACTING -> "Entpacke Chromium";
                case INSTALL -> "Richte Chromium ein";
                case INITIALIZING -> "Starte Chromium";
                case DONE -> "Fertig";
            };
            return p >= 0 ? schritt + " – " + Math.round(p) + " %" : schritt + " …";
        }

        static boolean fehlgeschlagen() {
            return net.dimaskama.mcef.api.MCEFApi.initialize().getFuture().isCompletedExceptionally();
        }

        /** Nur nachsehen: {@code MCEFApi} selbst würde Chromium schon beim Fragen starten und beim ersten Mal herunterladen. */
        static boolean gestartet() {
            try {
                return net.dimaskama.mcef.impl.MCEFApiImpl.getInitialization() != null;
            } catch (LinkageError e) {
                return true; // eine andere Fassung von MCEF: dann eben wie früher
            }
        }

        static boolean bereit() {
            if (!gestartet()) {
                return false;
            }
            var f = zukunft();
            return f.isDone() && !f.isCompletedExceptionally();
        }

        static Object erzeugen(String url, int b, int h) {
            try {
                var browser = zukunft().join().createBrowser(url, false);
                VideoUmwandler.installieren(browser.getCefBrowser().getClient());
                Tab.beobachten(browser.getCefBrowser().getClient());
                browser.resize(Math.max(1, b), Math.max(1, h));
                return new Tab(browser, b, h);
            } catch (RuntimeException e) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Browser-Tab konnte nicht erzeugt werden", e);
                return null;
            }
        }

        /**
         * Setzt das Skript für Livestreams und Mediatheken ein (siehe {@link MedienStrom}), es muss vor der ersten Seite da sein.
         * Danach öffnet sich die Adresse.
         */
        static void verbinden(Object o, java.util.function.Supplier<String> adresse) {
            Tab t = (Tab) o;
            var cef = t.browser.getCefBrowser();
            boolean[] erste = {true};
            SeitenLeitung l = new SeitenLeitung(cef, n -> {
                if (erste[0]) {
                    erste[0] = false;
                    t.leitung.befehl("Page.resetNavigationHistory", new com.google.gson.JsonObject()); // „Zurück“ soll nicht auf die leere Seite führen
                }
            }, null, null);
            t.leitung = l;
            t.verbunden = false;
            Thread faden = new Thread(() -> {
                l.verbinden(SeitenLeitung.sperre("") + SeitenLeitung.mediensource() + "\nif(window.top===window){fetch('" + SeitenLeitung.POST
                        + "?start',{cache:'no-store',credentials:'omit'}).catch(function(){});}");
                t.verbunden = true;
                cef.loadURL(adresse.get());
            }, "HandyMod-Browser");
            faden.setDaemon(true);
            faden.start();
        }

        static boolean verbunden(Object o) {
            return ((Tab) o).verbunden;
        }

        static void groesse(Object o, int b, int h) {
            groesse(o, b, h, 1);
        }

        static void groesse(Object o, int b, int h, float skala) {
            Tab t = (Tab) o;
            if (t.breite != b || t.hoehe != h || t.skala != skala) {
                t.breite = b;
                t.hoehe = h;
                t.skala = skala;
                SKALA.put(t.browser.getCefBrowser(), skala);
                t.browser.resize(Math.max(1, b), Math.max(1, h));
            }
        }

        static void laden(Object o, String url) {
            ((Tab) o).browser.getCefBrowser().loadURL(url);
        }

        static String url(Object o) {
            return ((Tab) o).browser.getCefBrowser().getURL();
        }

        static String titel(Object o) {
            return ((Tab) o).titel;
        }

        static boolean laedt(Object o) {
            return !((Tab) o).verbunden || ((Tab) o).browser.getCefBrowser().isLoading();
        }

        static void schliessen(Object o) {
            try {
                Tab t = (Tab) o;
                if (t.leitung != null) {
                    t.leitung.trennen();
                }
                Tab.TABS.remove(t.browser.getCefBrowser());
                SKALA.remove(t.browser.getCefBrowser());
                t.browser.close();
            } catch (RuntimeException e) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Browser-Tab schließen", e);
            }
        }
    }

    // ------------------------------------------------------------------ weitere Tabs (für Apps, die eine Webseite zeigen)

    /** Öffnet einen eigenen Tab, unabhängig vom Browser. {@code null}, solange Chromium nicht bereit ist. */
    public static Tab tabErzeugen(String url, int breite, int hoehe) {
        return bereit() && Mcef.erzeugen(url, breite, hoehe) instanceof Tab t ? t : null;
    }

    public static void tabGroesse(Tab t, int breite, int hoehe) {
        Mcef.groesse(t, breite, hoehe);
    }

    /**
     * @param skala echte Bildpunkte pro Seiten-Pixel. Passt sie genau zur Größe auf dem Monitor, ist die Schrift der Seite so
     *              scharf wie in einem normalen Browser, egal wie groß das Handy gerade ist.
     */
    public static void tabGroesse(Tab t, int breite, int hoehe, float skala) {
        Mcef.groesse(t, breite, hoehe, skala);
    }

    /** Skala je Tab, so wie Chromium sie erfragt (siehe {@code ChromiumSkalaMixin}). */
    private static final java.util.Map<Object, Float> SKALA = new java.util.concurrent.ConcurrentHashMap<>();

    public static float skala(Object cefBrowser) {
        return SKALA.getOrDefault(cefBrowser, 1f);
    }

    public static void tabSchliessen(Tab t) {
        Mcef.schliessen(t);
    }

    /** Ein Chromium-Tab mit seiner aktuellen Pixelgröße. */
    public static final class Tab {
        public final net.dimaskama.mcef.api.MCEFBrowser browser;
        int breite;
        int hoehe;
        float skala = 1;
        volatile String titel = "";
        /** Nur beim Browser: die Leitung für das Video-Skript, und ob sie steht. */
        private SeitenLeitung leitung;
        private volatile boolean verbunden = true;
        /** Zeigt die Seite gerade etwas im Vollbild? */
        private volatile boolean vollbild;
        private static final java.util.Map<org.cef.browser.CefBrowser, Tab> TABS = new java.util.concurrent.ConcurrentHashMap<>();
        private static boolean beobachtet;

        /**
         * Die Rechtsklick-Menüs von Chromium selbst wären eigene Fenster neben dem Spiel. Man sieht sie hier nicht, aber das nächste
         * Antippen ginge dafür drauf, sie zu schließen. Menüs, die eine Seite selbst zeichnet, betrifft das nicht.
         */
        static void ohneMenues(org.cef.CefClient client) {
            client.addContextMenuHandler(new org.cef.handler.CefContextMenuHandlerAdapter() {
                @Override
                public void onBeforeContextMenu(org.cef.browser.CefBrowser b, org.cef.browser.CefFrame f, org.cef.callback.CefContextMenuParams p,
                        org.cef.callback.CefMenuModel m) {
                    m.clear();
                }
            });
        }

        /** Titel und Vollbild jedes Tabs mitbekommen (einmal pro Chromium-Client). */
        static synchronized void beobachten(org.cef.CefClient client) {
            if (beobachtet) {
                return;
            }
            beobachtet = true;
            ohneMenues(client);
            client.addDisplayHandler(new org.cef.handler.CefDisplayHandlerAdapter() {
                @Override
                public void onTitleChange(org.cef.browser.CefBrowser b, String titel) {
                    Tab t = TABS.get(b);
                    if (t != null && titel != null) {
                        t.titel = titel;
                    }
                }

                @Override
                public void onFullscreenModeChange(org.cef.browser.CefBrowser b, boolean an) {
                    Tab t = TABS.get(b);
                    if (t != null) {
                        t.vollbild = an;
                    }
                }
            });
        }

        /** Wertet etwas auf der Seite des Browsers aus; der Text kommt später, oder null. */
        java.util.concurrent.CompletableFuture<String> fragen(String ausdruck) {
            SeitenLeitung l = leitung;
            return l == null || !verbunden ? java.util.concurrent.CompletableFuture.completedFuture(null) : l.auswerten(ausdruck);
        }

        /**
         * Flüssig, solange jemand hinschaut (Streams und Wischen mit 60 Bildern pro Sekunde), sonst fast gar nicht zeichnen. JCEFs
         * {@code setWindowVisibility} tut ohne echtes Fenster nichts. Erst aufrufen, wenn die Leitung zum Tab steht: Vorher gibt es
         * ihn in Chromium noch nicht, und die Bildrate bliebe bei 30.
         */
        public static void bildrate(org.cef.browser.CefBrowser b, boolean zeigen) {
            b.setWindowlessFrameRate(zeigen ? 60 : 4);
        }

        Tab(net.dimaskama.mcef.api.MCEFBrowser browser, int breite, int hoehe) {
            this.browser = browser;
            this.breite = breite;
            this.hoehe = hoehe;
            TABS.put(browser.getCefBrowser(), this);
        }

        public boolean vollbild() {
            return vollbild;
        }

        public String titel() {
            return titel;
        }

        public int breite() {
            return breite;
        }

        public int hoehe() {
            return hoehe;
        }

        /** Ist der Prozess dieser Seite abgestürzt? Dann hilft nur ein neuer Tab. */
        public boolean abgestuerzt() {
            return VideoUmwandler.ABGESTUERZT.contains(browser.getCefBrowser().getIdentifier());
        }
    }
}
