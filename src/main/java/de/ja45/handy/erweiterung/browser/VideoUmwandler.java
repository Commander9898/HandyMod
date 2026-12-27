package de.ja45.handy.erweiterung.browser;

import de.ja45.handy.erweiterung.HandyErweiterung;
import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.callback.CefCallback;
import org.cef.handler.CefLoadHandlerAdapter;
import org.cef.handler.CefRequestHandlerAdapter;
import org.cef.handler.CefResourceHandler;
import org.cef.handler.CefResourceHandlerAdapter;
import org.cef.handler.CefResourceRequestHandler;
import org.cef.handler.CefResourceRequestHandlerAdapter;
import org.cef.misc.BoolRef;
import org.cef.misc.IntRef;
import org.cef.misc.StringRef;
import org.cef.network.CefCookie;
import org.cef.network.CefCookieManager;
import org.cef.network.CefRequest;
import org.cef.network.CefResponse;

/**
 * Das eingebaute Chromium kann kein H.264/AAC (freie Chromium-Builds enthalten diese Codecs nicht). Videos, die als
 * Datei geladen werden (z. B. bei TikTok), fängt dieser Teil ab und wandelt sie mit ffmpeg in WebM (VP8 + Opus) um.
 * <p>
 * Damit es schnell geht, läuft alles gleichzeitig: Was vom Server kommt, geht sofort weiter an ffmpeg, und was ffmpeg
 * ausgibt, sofort weiter an Chromium. Es wird nur so weit vorausgearbeitet, wie Chromium braucht. Videos, die als Nächstes
 * drankommen, lassen sich mit {@link #vorbereiten} anwärmen – dann liegt ihr Anfang schon bereit.
 * Fertige Videos werden zwischengespeichert, damit Wiederholen und Spulen gehen.
 * <p>
 * Videos, die Seiten stückweise über JavaScript nachladen (Media Source, z. B. Livestreams), wandelt {@link MedienStrom} um.
 */
public final class VideoUmwandler {
    /**
     * Kennung der Umwandlung. Immer hochzählen, wenn sich an den fertigen Videos etwas ändert: Zwischengespeicherte mit
     * anderer Kennung werden weggeworfen. Ohne sie spielte 0.21 die Videos von 0.20 weiter ab, denen der Bildanfang fehlt.
     */
    private static final String FASSUNG = "fassung 2";
    private static final long MAX_DATEI = 300L * 1024 * 1024;
    private static final long MAX_CACHE = 600L * 1024 * 1024;
    /** So weit darf die Umwandlung vor dem liegen, was Chromium schon abgeholt hat (rund 20 Sekunden Video). */
    private static final long VORSPRUNG = 4L * 1024 * 1024;
    /** So viel liegt von einem vorbereiteten Video bereit (rund 5 Sekunden). */
    private static final long VORRAT = 1200L * 1024;
    /** Weniger Vorsprung heißt: Dieses Video hat Vorrang vor allen, die schon genug haben. */
    private static final long KNAPP = 500L * 1024;
    /** Höchstens so viele angefangene Videos gleichzeitig; die am längsten unbenutzten fliegen zuerst raus. */
    private static final int MAX_OFFEN = 7;
    /** Ein angefangenes Video, das niemand mehr anschaut, wird nach dieser Zeit verworfen. */
    private static final long UNBENUTZT_MS = 90_000;
    /** Hochkant höchstens 576 breit, quer höchstens 1024: Der Handy-Bildschirm zeigt nicht mehr, und es rechnet sich doppelt so schnell. */
    private static final String GROESSE = "scale='if(gt(iw,ih),min(1024,iw),min(576,iw))':-2";
    /** Sagt Seiten, dass Videodateien mit H.264 gehen (wir wandeln sie um). Für Media Source siehe {@link SeitenLeitung#mediensource}. */
    static final String SHIM = "(function(){try{if(window.__handyShim)return;window.__handyShim=1;var o=HTMLMediaElement.prototype.canPlayType;"
            + "HTMLMediaElement.prototype.canPlayType=function(t){var r=o.call(this,t);"
            + "if(!r&&/^(video|audio)\\/(mp4|quicktime|x-m4v)/i.test(t||''))return 'probably';return r;};}catch(e){}})();";

    private static final String SPERRE = SeitenLeitung.sperre("");

    /** Damit prüft TikTok, ob der Browser HEVC kann. Chromium soll daran scheitern, sonst schickt TikTok lauter HEVC-Videos. */
    private static final Pattern HEVC_PROBE = Pattern.compile("/tiktok/webapp/.*/playback\\d*\\.mp4$");

    static final ExecutorService ARBEIT = Executors.newCachedThreadPool(VideoUmwandler::faden);
    /** Weckt Chromium, wenn es auf Nachschub von ffmpeg wartet. */
    static final ScheduledExecutorService WECKER = Executors.newSingleThreadScheduledExecutor(VideoUmwandler::faden);
    private static final Map<String, Auftrag> AUFTRAEGE = new ConcurrentHashMap<>();
    static final AtomicInteger LAUFEND = new AtomicInteger();
    /** Andere Fassungen eines vorbereiteten Videos → sein Schlüssel. */
    private static final Map<String, String> GLEICHES_VIDEO = java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> e) {
            return size() > 3000;
        }
    });
    /** Tabs, deren Seitenprozess abgestürzt ist. */
    static final Set<Integer> ABGESTUERZT = ConcurrentHashMap.newKeySet();
    private static final Map<String, String[]> COOKIES = new ConcurrentHashMap<>();
    private static volatile Consumer<String> beobachter = u -> { };
    private static volatile Map<String, String> letzterKopf = Map.of();
    private static Path cacheOrdner;
    private static volatile boolean installiert;
    private static volatile int umgewandelt;

    /**
     * Diese Fäden warten fast nur (Netz, Platte, ffmpeg) und rechnen selbst kaum etwas, darum gehen sie dem Spiel vor. Mit weniger
     * Vorrang kommen sie unter Windows gar nicht an die Reihe, solange Minecraft alle Kerne braucht, und das Video bleibt hängen.
     */
    private static Thread faden(Runnable r) {
        Thread t = new Thread(r, "HandyMod-Videoumwandlung");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY + 2);
        return t;
    }

    private VideoUmwandler() {
    }

    public static void ordner(Path o) {
        cacheOrdner = o.resolve("browser-videos");
        Ffmpeg.ordner(o);
        resteLoeschen();
        // ffmpeg überlebt sonst das Spiel und rechnet weiter
        Runtime.getRuntime().addShutdownHook(new Thread(() -> AUFTRAEGE.values().forEach(Auftrag::abbrechen), "HandyMod-Videos-beenden"));
    }

    /** Wird mit der Adresse aufgerufen, sobald eine Seite ein Video anfordert (für das Vorladen der nächsten). */
    public static void beobachter(Consumer<String> b) {
        beobachter = b;
    }

    /** Wie viele Videos eine Seite gerade haben will, von denen noch nichts da ist (für die Anzeige im Browser). */
    public static int laufend() {
        return LAUFEND.get();
    }

    public static int umgewandelt() {
        return umgewandelt;
    }

    /** Einmal pro Chromium-Client: Anfragen abfangen und den Codec-Hinweis in jede Seite setzen. */
    static synchronized void installieren(org.cef.CefClient client) {
        if (installiert) {
            return;
        }
        installiert = true;
        client.addRequestHandler(new CefRequestHandlerAdapter() {
            @Override
            public void onRenderProcessTerminated(CefBrowser browser, TerminationStatus status, int code, String text) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Browser-Seite abgestürzt: {} {}", status, text);
                ABGESTUERZT.add(browser.getIdentifier());
            }

            @Override
            public CefResourceRequestHandler getResourceRequestHandler(CefBrowser browser, CefFrame frame, CefRequest request,
                    boolean navigation, boolean download, String initiator, BoolRef standardAus) {
                if (StromAntwort.zustaendig(request.getURL())) {
                    return new CefResourceRequestHandlerAdapter() {
                        @Override
                        public CefResourceHandler getResourceHandler(CefBrowser b, CefFrame f, CefRequest r) {
                            return new StromAntwort();
                        }
                    };
                }
                if (request.getURL().contains("/.handymod-") && SeitenLeitung.annehmen(request.getURL())) {
                    return new CefResourceRequestHandlerAdapter() {
                        @Override
                        public CefResourceHandler getResourceHandler(CefBrowser b, CefFrame f, CefRequest r) {
                            return new Leer();
                        }
                    };
                }
                if (!abfangen(request)) {
                    return null;
                }
                return new CefResourceRequestHandlerAdapter() {
                    @Override
                    public CefResourceHandler getResourceHandler(CefBrowser b, CefFrame f, CefRequest r) {
                        return new VideoLieferung(r.getURL(), kopfzeilen(r, initiator));
                    }
                };
            }
        });
        client.addLoadHandler(new CefLoadHandlerAdapter() {
            @Override
            public void onLoadStart(CefBrowser browser, CefFrame frame, CefRequest.TransitionType typ) {
                frame.executeJavaScript(SHIM, frame.getURL(), 0);
                if (Browser.aufnahme() && !frame.isMain()) {
                    frame.executeJavaScript(SPERRE, frame.getURL(), 0); // eingebettete fremde Seiten laufen in eigenen Prozessen
                }
            }

            @Override
            public void onLoadEnd(CefBrowser browser, CefFrame frame, int status) {
                // spätestens jetzt: Player wie bei TikTok prüfen die Codecs erst, wenn ein Video erscheint
                frame.executeJavaScript(SHIM, frame.getURL(), 0);
            }
        });
    }

    /** Nur Video-Dateien über http(s), bei denen H.264 zu erwarten ist – Radiostreams, WebM usw. bleiben unberührt. */
    static boolean abfangen(CefRequest r) {
        if (r.getResourceType() != CefRequest.ResourceType.RT_MEDIA || !"GET".equalsIgnoreCase(r.getMethod())) {
            return false;
        }
        return kandidat(r.getURL());
    }

    static boolean kandidat(String url) {
        String u = url.toLowerCase(Locale.ROOT);
        if (!(u.startsWith("http://") || u.startsWith("https://"))) {
            return false;
        }
        String host;
        String pfad;
        try {
            URI uri = URI.create(url);
            host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            pfad = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (HEVC_PROBE.matcher(pfad).find()) {
            return false;
        }
        if (host.contains("tiktok") || host.endsWith("byteoversea.com") || host.endsWith("ibytedtos.com") || host.endsWith("muscdn.com")) {
            return true;
        }
        return pfad.endsWith(".mp4") || pfad.endsWith(".m4v") || pfad.endsWith(".mov") || pfad.endsWith(".m4a");
    }

    /** Leere Antwort („204 kein Inhalt“) für Nachrichten eigener Skripte. */
    private static final class Leer extends CefResourceHandlerAdapter {
        @Override
        public boolean processRequest(CefRequest request, CefCallback callback) {
            callback.Continue();
            return true;
        }

        @Override
        public void getResponseHeaders(CefResponse response, IntRef laenge, StringRef umleitung) {
            response.setStatus(204);
            laenge.set(0);
        }

        @Override
        public boolean readResponse(byte[] ziel, int anzahl, IntRef gelesen, CefCallback callback) {
            gelesen.set(0);
            return false;
        }
    }

    private static Map<String, String> kopfzeilen(CefRequest r, String seite) {
        Map<String, String> m = new HashMap<>();
        r.getHeaderMap(m);
        if (seite != null && seite.startsWith("http") && !r.getURL().startsWith(seite + "/")) {
            m.put("Origin", seite); // der Server entscheidet, ob diese Seite das Video verwenden darf
        }
        String ref = r.getReferrerURL();
        if (ref != null && !ref.isEmpty()) {
            m.put("Referer", ref);
        }
        return m;
    }

    // ------------------------------------------------------------------ Aufträge (einmal pro Video)

    /** Ein Video: Download, Prüfen, Umwandeln. Mehrere Anfragen für dasselbe Video teilen sich einen Auftrag. */
    static final class Auftrag {
        final String schluessel;
        /** Jeder Anlauf hat seine eigene Datei: Aus einer alten liest Chromium vielleicht noch, dann lässt Windows sie nicht löschen. */
        final Path datei;
        final long angelegt = System.nanoTime();
        volatile String mime = "video/webm";
        /** Siehe {@link Quelle#freigabe()}. */
        volatile String freigabe = "";
        volatile boolean fertig;
        volatile boolean fehler;
        volatile boolean wird; // wird gerade geschrieben (Live-Ausgabe von ffmpeg)
        /** Eine Seite will es sehen (sonst nur auf Vorrat). */
        volatile boolean gefragt;
        /** Beim Spulen: so schnell wie möglich fertig werden. */
        volatile boolean eilig;
        volatile boolean abgebrochen;
        volatile long abgeholt;
        /** So groß ist das Video für Chromium, siehe {@link #zusage}; 0 = so groß wie die Datei. */
        volatile long gesamt;
        volatile long benutzt = System.currentTimeMillis();
        final AtomicInteger leser = new AtomicInteger();
        final CompletableFuture<Void> start = new CompletableFuture<>();
        volatile Process prozess;
        volatile CompletableFuture<String> meldungen;
        volatile Quelle quelle;

        Auftrag(String schluessel, Path datei) {
            this.schluessel = schluessel;
            this.datei = datei;
        }

        long laenge() {
            return datei.toFile().length();
        }

        long vorsprung() {
            return laenge() - abgeholt;
        }

        /** Hat Chromium genug auf Vorrat? Dann wartet die Umwandlung. */
        boolean genug() {
            return !eilig && vorsprung() > (gefragt ? VORSPRUNG : VORRAT);
        }

        boolean hungrig() {
            return gefragt && !fertig && !fehler && !abgebrochen && leser.get() > 0 && vorsprung() < KNAPP;
        }

        /** Zeitablauf fürs Protokoll (Stufe DEBUG), damit man sieht, welcher Schritt dauert. */
        void schritt(String was) {
            HandyErweiterung.LOG.debug("[HandyErweiterung] Video {} {} ms: {}", schluessel.substring(0, 6), (System.nanoTime() - angelegt) / 1_000_000, was);
        }

        void abbrechen() {
            abgebrochen = true;
            Quelle q = quelle;
            if (q != null) {
                q.close();
            }
            Process p = prozess;
            if (p != null) {
                p.destroyForcibly();
            }
        }
    }

    /**
     * Fängt schon mal an: Der Anfang dieses Videos liegt dann bereit, wenn eine Seite eine seiner Adressen anfordert.
     *
     * @param seite die Seite, die es zeigen wird, z. B. {@code https://www.tiktok.com} – nur für sie gibt der Server es frei
     */
    public static void vorbereiten(String seite, String url, List<String> adressen, long bitrate) {
        if (cacheOrdner == null) {
            return;
        }
        String k = schluessel(url);
        for (String a : adressen) {
            String anderer = schluessel(a);
            if (!anderer.equals(k)) {
                GLEICHES_VIDEO.put(anderer, k);
            }
        }
        long happen = Math.clamp(bitrate / 8 * 6 + 150_000, 500_000, 3_000_000);
        Map<String, String> kopf = new HashMap<>(letzterKopf);
        kopf.put("Origin", seite);
        kopf.put("Referer", seite + "/");
        holen(k, url, kopf, happen);
    }

    /** Beim Spulen in einem Video, das noch umgewandelt wird. */
    public static void eilig(String url) {
        Auftrag a = AUFTRAEGE.get(echter(schluessel(url)));
        if (a != null) {
            a.eilig = true;
        }
    }

    /** Ist der Anfang dieses Videos schon da? (für Tests und die Anzeige) */
    public static boolean liegtBereit(String url) {
        Auftrag a = AUFTRAEGE.get(echter(schluessel(url)));
        return a != null && !a.fehler && a.start.isDone();
    }

    /**
     * Angefangene Videos beenden, die gerade niemand abholt.
     *
     * @param auchHalbe auch die, von denen eine Seite schon einen Teil hat – nur, wenn diese Seite geschlossen wird
     */
    public static void vorratVerwerfen(boolean auchHalbe) {
        for (Auftrag a : AUFTRAEGE.values()) {
            if (!a.fertig && a.leser.get() == 0 && (auchHalbe || a.abgeholt == 0)) {
                verwerfen(a);
            }
        }
    }

    /** Dieses umgewandelte Video zeigt kein Bild: vergessen, die nächste Anfrage wandelt es neu um. */
    public static void verwerfen(String url) {
        String k = echter(schluessel(url));
        entfernen(cacheOrdner.resolve(k + MARKE));
        AUFTRAEGE.computeIfPresent(k, (key, a) -> a.fertig ? null : a);
    }

    /** Nur für Tests: alles vergessen, wie nach einem Neustart des Spiels. */
    static void vergessen() {
        AUFTRAEGE.values().stream().filter(a -> !a.fertig).forEach(Auftrag::abbrechen);
        AUFTRAEGE.clear();
        GLEICHES_VIDEO.clear();
    }

    private static String echter(String schluessel) {
        return GLEICHES_VIDEO.getOrDefault(schluessel, schluessel);
    }

    /**
     * Schlüssel für dieselbe Datei. Ohne Abfrageteil (dort stehen ablaufende Signaturen); bei TikTok steht die Signatur
     * auch vorne im Pfad, und Abspiel-Adressen tragen die Nummer der Datei in der Abfrage.
     */
    public static String schluessel(String url) {
        int q = url.indexOf('?');
        String basis = q < 0 ? url : url.substring(0, q);
        int tos = basis.indexOf("/video/tos/");
        if (tos >= 0) {
            basis = basis.substring(tos);
        } else if (q >= 0 && basis.contains("/play")) {
            for (String teil : url.substring(q + 1).split("&")) {
                if (teil.startsWith("file_id=") || teil.startsWith("video_id=")) {
                    basis += "?" + teil;
                }
            }
        }
        while (basis.endsWith("/")) {
            basis = basis.substring(0, basis.length() - 1);
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(md.digest(basis.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return Integer.toHexString(basis.hashCode());
        }
    }

    static Auftrag auftrag(String url, Map<String, String> kopf) {
        letzterKopf = Map.copyOf(kopf); // Browser-Kennung und Sprache, für vorbereitete Videos
        String k = schluessel(url);
        String anderer = echter(k);
        Auftrag a = anderer.equals(k) ? null : AUFTRAEGE.get(anderer);
        if (a == null || a.fehler || a.abgebrochen) {
            a = holen(k, url, kopf, 0);
        }
        a.gefragt = true;
        a.benutzt = System.currentTimeMillis();
        try {
            beobachter.accept(url);
        } catch (RuntimeException e) {
            HandyErweiterung.LOG.warn("[HandyErweiterung] Vorladen", e);
        }
        return a;
    }

    private static Auftrag holen(String k, String url, Map<String, String> kopf, long ersterHappen) {
        Auftrag neu = AUFTRAEGE.compute(k, (key, alt) -> {
            if (alt != null && !alt.fehler && !alt.abgebrochen && (alt.fertig ? alt.laenge() > 0 : alt.wird || !alt.start.isDone())) {
                return alt;
            }
            Auftrag da = gespeichert(key);
            if (da != null) {
                return da;
            }
            Auftrag a = new Auftrag(key, cacheOrdner.resolve(key + "-" + Long.toString(System.nanoTime(), 36) + ENDUNG));
            ARBEIT.submit(() -> ausfuehren(a, url, kopf, ersterHappen));
            return a;
        });
        neu.benutzt = System.currentTimeMillis();
        platzSchaffen(neu);
        return neu;
    }

    /** Nicht mehr gebrauchte, angefangene Videos beenden, damit nie zu viele ffmpeg gleichzeitig laufen. */
    private static void platzSchaffen(Auftrag behalten) {
        long jetzt = System.currentTimeMillis();
        List<Auftrag> offen = AUFTRAEGE.values().stream().filter(a -> !a.fertig && !a.fehler && a != behalten && a.leser.get() == 0)
                .sorted(Comparator.comparingLong(a -> a.benutzt)).toList();
        long alle = AUFTRAEGE.values().stream().filter(a -> !a.fertig && !a.fehler).count();
        for (Auftrag a : offen) {
            if (alle > MAX_OFFEN || jetzt - a.benutzt > UNBENUTZT_MS) {
                verwerfen(a);
                alle--;
            }
        }
    }

    private static void verwerfen(Auftrag a) {
        AUFTRAEGE.remove(a.schluessel, a);
        a.abbrechen();
    }

    private static void ausfuehren(Auftrag a, String url, Map<String, String> kopf, long ersterHappen) {
        try {
            Files.createDirectories(cacheOrdner);
            Path ff = Ffmpeg.holen().get(20, TimeUnit.MINUTES);
            a.schritt("ffmpeg gefunden");
            // Vorrat erst anlegen, wenn das sichtbare Video versorgt ist
            for (int i = 0; i < 400 && !a.gefragt && !a.abgebrochen && vorrangFuerAndere(a); i++) {
                Thread.sleep(20);
            }
            try (Quelle q = new Quelle(url, kopf, VideoUmwandler::cookies, ersterHappen)) {
                a.quelle = q;
                byte[] puffer = new byte[1 << 16];
                byte[] anfang = new byte[1 << 18];
                int n = 0;
                Mp4Kopf k = Mp4Kopf.lesen(anfang, 0);
                while (k.art() == Mp4Kopf.Art.UNKLAR && n < 24 << 20) {
                    int r = q.lesen(puffer);
                    if (r < 0) {
                        break;
                    }
                    if (n + r > anfang.length) {
                        anfang = java.util.Arrays.copyOf(anfang, Math.max(anfang.length * 2, n + r));
                    }
                    System.arraycopy(puffer, 0, anfang, n, r);
                    n += r;
                    k = Mp4Kopf.lesen(anfang, n);
                }
                a.freigabe = q.freigabe();
                a.schritt("Kopf gelesen: " + k + ", " + n + " von " + q.gesamt() + " Bytes");
                if (k.art() == Mp4Kopf.Art.VORNE && k.umwandeln()) {
                    durchreichen(a, ff, q, anfang, n, k.dauer());
                } else {
                    ganzeDatei(a, ff, q, anfang, n);
                }
            }
            if (!a.fertig) {
                throw new IOException("nicht fertig geworden");
            }
            aufraeumen();
        } catch (Exception e) {
            a.fehler = true;
            a.wird = false;
            if (!a.abgebrochen) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Video konnte nicht umgewandelt werden ({}): {}", kurz(url), e.toString());
            }
            a.start.complete(null);
            loeschen(a);
        }
    }

    /** Schneller Weg: Download → ffmpeg → Datei, alles gleichzeitig. */
    private static void durchreichen(Auftrag a, Path ff, Quelle q, byte[] anfang, int n, double dauer) throws Exception {
        Process p = starten(a, ff, "pipe:0", dauer);
        IOException[] schreibfehler = {null};
        int gewartet = 0;
        try (var ein = p.getOutputStream()) {
            ein.write(anfang, 0, n);
            byte[] puffer = new byte[1 << 16];
            int r;
            while ((r = q.lesen(puffer)) > 0) {
                ein.write(puffer, 0, r);
                while (a.genug() && !a.abgebrochen && p.isAlive()) {
                    Thread.sleep(15);
                }
                // Andere zuerst: höchstens 1,5 s insgesamt, falls deren Download hängt, und nie gleich am Anfang
                while (gewartet < 1500 && !a.eilig && !a.abgebrochen && vorrangFuerAndere(a)) {
                    Thread.sleep(20);
                    gewartet += 20;
                }
                if (q.gelesen() > MAX_DATEI) {
                    throw new IOException("Video zu groß");
                }
            }
        } catch (IOException e) {
            // Leitung zu: Entweder ist der Download abgebrochen oder ffmpeg hat aufgegeben – dessen Meldung sagt mehr
            schreibfehler[0] = e;
        }
        abschliessen(a, p, schreibfehler[0]);
    }

    /**
     * Soll dieses Video kurz warten, weil ein anderes die Rechenzeit dringender braucht?
     * Vorrat wartet auf alles, was jemand sehen will. Fehlt noch das erste Bild, geht nur ein früher angefordertes vor,
     * dem es auch noch fehlt. Wer genug Vorsprung hat, lässt alle vor, bei denen es knapp wird.
     */
    private static boolean vorrangFuerAndere(Auftrag a) {
        for (Auftrag b : AUFTRAEGE.values()) {
            if (b != a && b.hungrig() && geht(a, b)) {
                return true;
            }
        }
        return false;
    }

    private static boolean geht(Auftrag a, Auftrag b) {
        if (!a.gefragt) {
            return true;
        }
        return a.start.isDone() ? !a.hungrig() : !b.start.isDone() && b.angelegt < a.angelegt;
    }

    /** Langsamer Weg für Dateien, deren Inhaltsverzeichnis hinten steht oder die Chromium selbst abspielen kann. */
    private static void ganzeDatei(Auftrag a, Path ff, Quelle q, byte[] anfang, int n) throws Exception {
        Path roh = a.datei.resolveSibling(a.datei.getFileName() + ".roh");
        try {
            try (var aus = Files.newOutputStream(roh)) {
                aus.write(anfang, 0, n);
                byte[] puffer = new byte[1 << 16];
                int r;
                while ((r = q.lesen(puffer)) > 0) {
                    aus.write(puffer, 0, r);
                    if (q.gelesen() > MAX_DATEI) {
                        throw new IOException("Video zu groß");
                    }
                }
            }
            String codecs = pruefen(ff, roh);
            if (!umwandelnNoetig(codecs)) {
                // Chromium kann das selbst – Original durchreichen
                a.mime = codecs.contains("webm") || codecs.contains("matroska") ? "video/webm" : "video/mp4";
                Files.move(roh, a.datei, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                speichern(a);
                a.fertig = true;
                a.start.complete(null);
                return;
            }
            abschliessen(a, starten(a, ff, roh.toString(), 0), null);
        } finally {
            Files.deleteIfExists(roh);
        }
    }

    /** Der Aufruf von ffmpeg: VP8 und Opus in WebM, so geschrieben, dass Chromium schon während der Umwandlung abspielen kann. */
    static List<String> befehl(String ff, String eingabe, String ausgabe, double dauer, int kerne, String videoKodierer, String tonKodierer) {
        List<String> b = new ArrayList<>(List.of(ff, "-hide_banner", "-loglevel", "error", "-y"));
        if (eingabe.equals("pipe:0")) {
            // nicht erst lange untersuchen: Was drin ist, steht im Kopf der Datei. Kein „nobuffer“: Damit wirft ffmpeg das
            // Untersuchte weg, und dem Video fehlt alles bis zum zweiten Schlüsselbild.
            b.addAll(List.of("-probesize", "200000", "-analyzeduration", "0"));
        } else {
            b.add("-nostdin");
        }
        b.addAll(List.of("-threads", "2", "-i", eingabe, "-map", "0:v:0?", "-map", "0:a:0?", "-sn", "-dn",
                "-c:v", videoKodierer, "-deadline", "realtime", "-cpu-used", kerne >= 8 ? "8" : "14", "-lag-in-frames", "0",
                "-b:v", "1600k", "-maxrate", "3200k", "-bufsize", "3200k", "-g", "90",
                // Nur ein Faden: Mehrere warten beim VP8-Kodierer unter Volllast aufeinander. Lastet das Spiel den Prozessor aus, kommt
                // die Umwandlung dann kaum noch voran, und beim Öffnen von TikTok laufen gleich vier davon.
                "-vf", GROESSE, "-threads", "1", "-c:a", tonKodierer));
        if (tonKodierer.equals("opus")) {
            b.addAll(List.of("-strict", "-2"));
        }
        b.addAll(List.of("-b:a", "96k", "-ac", "2", "-ar", "48000"));
        if (dauer > 0) {
            // Länge gleich in den Kopf schreiben, damit der Player sie kennt, bevor das Video fertig ist
            b.addAll(List.of("-metadata:s:v", "DURATION=" + zeit(dauer)));
        }
        b.addAll(List.of("-f", "webm", "-cluster_time_limit", "250", "-flush_packets", "1", ausgabe));
        return b;
    }

    /** ffmpeg starten. Es schreibt direkt in die endgültige Datei; fertig ist sie erst mit der .ok-Markierung. */
    private static Process starten(Auftrag a, Path ff, String eingabe, double dauer) throws IOException {
        Files.createFile(a.datei);
        if (dauer > 0) {
            a.gesamt = zusage(dauer);
        }
        List<String> befehl = befehl(ff.toString(), eingabe, a.datei.toString(), dauer, Runtime.getRuntime().availableProcessors(),
                Ffmpeg.videoKodierer(), Ffmpeg.tonKodierer());
        Process p = Ffmpeg.starten(befehl).redirectErrorStream(true).start();
        a.prozess = p;
        // Meldungen immer mitlesen, sonst bleibt ffmpeg irgendwann an der vollen Leitung hängen
        a.meldungen = CompletableFuture.supplyAsync(() -> {
            try {
                return new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                return e.toString();
            }
        }, ARBEIT);
        if (a.abgebrochen) {
            p.destroyForcibly();
        }
        a.wird = true;
        // los geht es, sobald das erste Bild da ist – vorher könnte ffmpeg das Video noch ablehnen
        ARBEIT.submit(() -> {
            try {
                while (p.isAlive() && a.laenge() < 2000) {
                    Thread.sleep(5);
                }
            } catch (InterruptedException e) {
                // dann ohne zu warten
            }
            if (a.laenge() >= 2000) {
                a.schritt("erste Bilder da");
                a.start.complete(null);
            }
        });
        return p;
    }

    private static void abschliessen(Auftrag a, Process p, IOException vorher) throws Exception {
        boolean ok = p.waitFor(10, TimeUnit.MINUTES) && p.exitValue() == 0;
        if (!ok) {
            p.destroyForcibly();
        }
        if (!ok || vorher != null) {
            String text = a.meldungen.get(5, TimeUnit.SECONDS).strip();
            throw new IOException((vorher == null ? "" : vorher.getMessage() + " – ") + "ffmpeg: " + text);
        }
        speichern(a);
        umgewandelt++;
        a.schritt("fertig");
        a.fertig = true;
        a.wird = false;
        a.start.complete(null);
    }

    /**
     * Spulen kann Chromium nur, wenn es die Größe der Datei kennt. Die steht aber erst nach dem Umwandeln fest. Darum
     * bekommt es gleich eine, die sicher reicht (höchste Bitrate mal Länge); den Rest füllt {@link #fuellung} auf.
     */
    static long zusage(double dauer) {
        return (long) (dauer * 1.15 * (3_200_000 + 96_000) / 8) + (1 << 20);
    }

    /** Anfang eines leeren WebM-Blocks (Void), der samt Nullen genau {@code laenge} Bytes lang ist. Player überspringen ihn. */
    static byte[] fuellung(long laenge) {
        if (laenge < 9) {
            return laenge < 2 ? new byte[0] : new byte[] {(byte) 0xEC, (byte) (0x80 | laenge - 2)};
        }
        byte[] b = ByteBuffer.allocate(9).put((byte) 0xEC).putLong(laenge - 9).array();
        b[1] = 1; // Länge steht in den folgenden sieben Bytes
        return b;
    }

    /** 71.3 → 00:01:11.300000000 (so erwartet es der WebM-Schreiber von ffmpeg). */
    static String zeit(double sekunden) {
        long ms = Math.round(sekunden * 1000);
        return String.format(Locale.ROOT, "%02d:%02d:%02d.%03d000000", ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60, ms % 1000);
    }

    // ------------------------------------------------------------------ Zwischenspeicher

    private static final String ENDUNG = ".webm";
    private static final String MARKE = ".ok";

    /** Fertig: Erst mit dieser Markierung zählt die Datei beim nächsten Mal. */
    static void speichern(Auftrag a) throws IOException {
        Files.write(cacheOrdner.resolve(a.schluessel + MARKE), List.of(FASSUNG, a.datei.getFileName().toString(), a.mime, a.freigabe, String.valueOf(a.gesamt)));
    }

    /** Name der Videodatei zu einer Markierung, oder null, wenn sie aus einer anderen Fassung stammt. */
    private static String dateiZu(List<String> marke) {
        return marke.size() >= 5 && marke.get(0).equals(FASSUNG) ? marke.get(1) : null;
    }

    /** Liegt dieses Video schon umgewandelt auf der Platte? Sonst null. */
    private static Auftrag gespeichert(String schluessel) {
        try {
            Path marke = cacheOrdner.resolve(schluessel + MARKE);
            List<String> z = Files.exists(marke) ? Files.readAllLines(marke) : List.of();
            String name = dateiZu(z);
            if (name == null) {
                return null;
            }
            Auftrag a = new Auftrag(schluessel, cacheOrdner.resolve(name));
            a.mime = z.get(2);
            a.freigabe = z.get(3);
            a.gesamt = Long.parseLong(z.get(4));
            if (a.laenge() <= 0) {
                return null;
            }
            a.fertig = true;
            a.start.complete(null);
            return a;
        } catch (IOException | RuntimeException e) {
            return null; // Markierung kaputt: neu umwandeln
        }
    }

    private static void loeschen(Auftrag a) {
        try {
            Process p = a.prozess;
            if (p != null) {
                p.waitFor(2, TimeUnit.SECONDS); // unter Windows lässt sich eine offene Datei nicht löschen
            }
            Files.deleteIfExists(a.datei);
        } catch (IOException | InterruptedException e) {
            // wird beim nächsten Start aufgeräumt
        }
    }

    /** Beim Start: halbe Videos (Absturz, Beenden mitten im Umwandeln) und alles aus anderen Fassungen wegwerfen. */
    private static void resteLoeschen() {
        Set<String> behalten = new java.util.HashSet<>();
        for (Path p : dateien(MARKE)) {
            try {
                String name = dateiZu(Files.readAllLines(p));
                if (name != null && Files.exists(p.resolveSibling(name))) {
                    behalten.add(name);
                    behalten.add(p.getFileName().toString());
                }
            } catch (IOException e) {
                // unlesbar: weg damit
            }
        }
        for (Path p : dateien(MARKE, ENDUNG, ".roh")) {
            if (!behalten.contains(p.getFileName().toString())) {
                entfernen(p);
            }
        }
    }

    /** Die ältesten Videos löschen, wenn der Zwischenspeicher zu voll wird. */
    private static void aufraeumen() {
        List<Path> alle = dateien(ENDUNG);
        long summe = alle.stream().mapToLong(p -> p.toFile().length()).sum();
        for (Path p : alle.stream().sorted(Comparator.comparingLong(p -> p.toFile().lastModified())).toList()) {
            if (summe <= MAX_CACHE) {
                return;
            }
            String schluessel = p.getFileName().toString().split("-")[0];
            Auftrag a = AUFTRAEGE.get(schluessel);
            if (a == null || !a.datei.equals(p) || a.fertig && a.leser.get() == 0) { // sonst schaut es gerade jemand
                summe -= p.toFile().length();
                entfernen(p.resolveSibling(schluessel + MARKE));
                entfernen(p);
            }
        }
    }

    private static List<Path> dateien(String... endungen) {
        try (var s = Files.list(cacheOrdner)) {
            return s.filter(p -> java.util.Arrays.stream(endungen).anyMatch(p.getFileName().toString()::endsWith)).toList();
        } catch (IOException e) {
            return List.of(); // Ordner gibt es noch nicht
        }
    }

    private static void entfernen(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            // noch in Gebrauch: beim nächsten Start
        }
    }

    private static String kurz(String url) {
        return url.length() > 80 ? url.substring(0, 80) + "…" : url;
    }

    /** Cookies, die Chromium an diese Adresse schicken würde; kurz gemerkt, denn das Nachfragen kostet Zeit. */
    private static String cookies(String url) {
        String host = String.valueOf(URI.create(url).getHost());
        String[] gemerkt = COOKIES.get(host);
        if (gemerkt != null && System.currentTimeMillis() - Long.parseLong(gemerkt[0]) < 20_000) {
            return gemerkt[1];
        }
        StringBuilder sb = new StringBuilder();
        CountDownLatch fertig = new CountDownLatch(1);
        try {
            boolean ok = CefCookieManager.getGlobalManager().visitUrlCookies(url, true, (CefCookie c, int i, int gesamt, BoolRef loeschen) -> {
                synchronized (sb) {
                    if (sb.length() > 0) {
                        sb.append("; ");
                    }
                    sb.append(c.name).append('=').append(c.value);
                }
                if (i == gesamt - 1) {
                    fertig.countDown();
                }
                return true;
            });
            if (ok) {
                fertig.await(150, TimeUnit.MILLISECONDS); // ohne Cookies wird der Besucher nie aufgerufen
            }
        } catch (Exception | LinkageError e) {
            // ohne Cookies versuchen
        }
        synchronized (sb) {
            COOKIES.put(host, new String[] {String.valueOf(System.currentTimeMillis()), sb.toString()});
            return sb.toString();
        }
    }

    /** Codec-Zeilen aus „ffmpeg -i“. */
    static String pruefen(Path ff, Path datei) throws IOException, InterruptedException {
        Process p = Ffmpeg.starten(List.of(ff.toString(), "-hide_banner", "-i", datei.toString())).redirectErrorStream(true).start();
        String aus = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor(30, TimeUnit.SECONDS);
        StringBuilder sb = new StringBuilder();
        for (String z : aus.split("\n")) {
            String t = z.trim().toLowerCase(Locale.ROOT);
            if (t.startsWith("input #") || t.contains("stream #")) {
                sb.append(t).append('\n');
            }
        }
        return sb.toString();
    }

    /** Muss umgewandelt werden? Ja bei H.264, HEVC, MPEG-4, AAC und anderen Codecs, die freies Chromium nicht kann. */
    static boolean umwandelnNoetig(String codecs) {
        if (codecs.isBlank()) {
            return false; // ffmpeg kennt es nicht – Chromium soll es selbst versuchen
        }
        for (String z : codecs.split("\n")) {
            if (z.contains("video:")) {
                if (!(z.contains("video: vp8") || z.contains("video: vp9") || z.contains("video: av1") || z.contains("video: theora"))) {
                    return true;
                }
            }
            if (z.contains("audio:")) {
                if (!(z.contains("audio: opus") || z.contains("audio: vorbis") || z.contains("audio: flac") || z.contains("audio: mp3")
                        || z.contains("audio: pcm"))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** „bytes=a-b“ → {a, b} (b inklusive), oder null. */
    static long[] bereich(String range, long gesamt) {
        if (range == null || !range.startsWith("bytes=") || gesamt <= 0) {
            return null;
        }
        String r = range.substring(6).split(",")[0].trim();
        try {
            if (r.startsWith("-")) {
                long n = Long.parseLong(r.substring(1));
                return new long[] {Math.max(0, gesamt - n), gesamt - 1};
            }
            String[] t = r.split("-", -1);
            long a = Long.parseLong(t[0]);
            long b = t.length > 1 && !t[1].isEmpty() ? Math.min(gesamt - 1, Long.parseLong(t[1])) : gesamt - 1;
            return a > b || a >= gesamt ? null : new long[] {a, b};
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
