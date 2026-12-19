package de.ja45.handy.erweiterung.browser;

import de.ja45.handy.erweiterung.HandyErweiterung;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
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
 * Datei geladen werden (z. B. bei TikTok), fängt dieser Teil ab: Er lädt die Datei mit den Cookies der Seite, prüft
 * mit ffmpeg die Codecs und wandelt H.264/HEVC/AAC in WebM (VP8 + Opus) um. Chromium bekommt das umgewandelte Video,
 * schon während es entsteht. Fertige Videos werden zwischengespeichert, damit Wiederholen und Spulen gehen.
 * <p>
 * Videos, die Seiten stückweise über JavaScript nachladen (Media Source, z. B. Twitch), lassen sich so nicht
 * umwandeln.
 */
public final class VideoUmwandler {
    private static final long MAX_DATEI = 300L * 1024 * 1024;
    private static final long MAX_CACHE = 600L * 1024 * 1024;
    /** Sagt Seiten, dass MP4/H.264 geht (wir wandeln es um). Media Source bleibt ehrlich auf „nein“. */
    static final String SHIM = "(function(){try{if(window.__handyShim)return;window.__handyShim=1;var o=HTMLMediaElement.prototype.canPlayType;"
            + "HTMLMediaElement.prototype.canPlayType=function(t){var r=o.call(this,t);"
            + "if(!r&&/^(video|audio)\\/(mp4|quicktime|x-m4v)/i.test(t||''))return 'probably';return r;};}catch(e){}})();";

    private static final ExecutorService ARBEIT = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "HandyMod-Videoumwandlung");
        t.setDaemon(true);
        return t;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(20)).build();
    private static final Map<String, Auftrag> AUFTRAEGE = new ConcurrentHashMap<>();
    private static final AtomicInteger LAUFEND = new AtomicInteger();
    private static Path cacheOrdner;
    private static volatile boolean installiert;
    private static volatile int umgewandelt;

    private VideoUmwandler() {
    }

    public static void ordner(Path o) {
        cacheOrdner = o.resolve("browser-videos");
        Ffmpeg.ordner(o);
    }

    /** Wie viele Videos gerade geladen oder umgewandelt werden (für die Anzeige im Browser). */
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
            public CefResourceRequestHandler getResourceRequestHandler(CefBrowser browser, CefFrame frame, CefRequest request,
                    boolean navigation, boolean download, String initiator, BoolRef standardAus) {
                if (!abfangen(request)) {
                    return null;
                }
                return new CefResourceRequestHandlerAdapter() {
                    @Override
                    public CefResourceHandler getResourceHandler(CefBrowser b, CefFrame f, CefRequest r) {
                        return new Lieferung(r.getURL(), kopfzeilen(r));
                    }
                };
            }
        });
        client.addLoadHandler(new CefLoadHandlerAdapter() {
            @Override
            public void onLoadStart(CefBrowser browser, CefFrame frame, CefRequest.TransitionType typ) {
                frame.executeJavaScript(SHIM, frame.getURL(), 0);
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
        if (host.contains("tiktok") || host.endsWith("byteoversea.com") || host.endsWith("ibytedtos.com") || host.endsWith("muscdn.com")) {
            return true;
        }
        return pfad.endsWith(".mp4") || pfad.endsWith(".m4v") || pfad.endsWith(".mov") || pfad.endsWith(".m4a");
    }

    private static Map<String, String> kopfzeilen(CefRequest r) {
        Map<String, String> m = new HashMap<>();
        r.getHeaderMap(m);
        String ref = r.getReferrerURL();
        if (ref != null && !ref.isEmpty()) {
            m.put("Referer", ref);
        }
        return m;
    }

    // ------------------------------------------------------------------ Aufträge (einmal pro Video)

    /** Ein Video: Download, Prüfen, Umwandeln. Mehrere Anfragen für dieselbe Adresse teilen sich einen Auftrag. */
    static final class Auftrag {
        final String schluessel;
        final Path datei;
        volatile String mime = "video/webm";
        volatile boolean fertig;
        volatile boolean fehler;
        volatile boolean wird; // wird gerade geschrieben (Live-Ausgabe von ffmpeg)
        final CompletableFuture<Void> start = new CompletableFuture<>();

        Auftrag(String schluessel, Path datei) {
            this.schluessel = schluessel;
            this.datei = datei;
        }

        long laenge() {
            try {
                return Files.size(datei);
            } catch (IOException e) {
                return 0;
            }
        }
    }

    /** Schlüssel ohne Abfrageteil (TikTok-Adressen tragen ablaufende Signaturen). */
    static String schluessel(String url) {
        int q = url.indexOf('?');
        String basis = q < 0 ? url : url.substring(0, q);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(md.digest(basis.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return Integer.toHexString(basis.hashCode());
        }
    }

    static Auftrag auftrag(String url, Map<String, String> kopf) {
        String k = schluessel(url);
        return AUFTRAEGE.compute(k, (key, alt) -> {
            if (alt != null && !alt.fehler && (alt.fertig || alt.wird || !alt.start.isDone())) {
                return alt;
            }
            Auftrag a = new Auftrag(key, cacheOrdner.resolve(key + ".webm"));
            if (Files.exists(a.datei) && Files.exists(ok(a)) && a.laenge() > 0) {
                a.fertig = true;
                a.start.complete(null);
                return a;
            }
            ARBEIT.submit(() -> ausfuehren(a, url, kopf));
            return a;
        });
    }

    private static void ausfuehren(Auftrag a, String url, Map<String, String> kopf) {
        LAUFEND.incrementAndGet();
        Path roh = null;
        try {
            Files.createDirectories(cacheOrdner);
            aufraeumen();
            roh = cacheOrdner.resolve(a.schluessel + ".roh");
            laden(url, kopf, roh);
            Path ff = Ffmpeg.holen().get(20, TimeUnit.MINUTES);
            String codecs = pruefen(ff, roh);
            if (!umwandelnNoetig(codecs)) {
                // Chromium kann das selbst – Original durchreichen
                Path original = cacheOrdner.resolve(a.schluessel + ".original");
                Files.move(roh, original, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                a.mime = codecs.contains("webm") || codecs.contains("matroska") ? "video/webm" : "video/mp4";
                Files.deleteIfExists(a.datei);
                Files.move(original, a.datei);
                Files.writeString(ok(a), a.mime);
                a.fertig = true;
                a.start.complete(null);
                return;
            }
            // direkt in die endgültige Datei schreiben (unter Windows ließe sich eine offene Datei nicht umbenennen);
            // fertig ist sie erst mit der .ok-Markierung
            Path teil = a.datei;
            Files.deleteIfExists(ok(a));
            Files.deleteIfExists(teil);
            Files.createFile(teil);
            List<String> befehl = new ArrayList<>(List.of(ff.toString(), "-hide_banner", "-loglevel", "error", "-y", "-i", roh.toString(),
                    "-map", "0:v:0?", "-map", "0:a:0?",
                    "-c:v", Ffmpeg.videoKodierer(), "-deadline", "realtime", "-cpu-used", "8", "-b:v", "1400k",
                    "-vf", "scale='min(720,iw)':-2", "-row-mt", "1", "-threads", "4",
                    "-c:a", Ffmpeg.tonKodierer()));
            if (Ffmpeg.tonKodierer().equals("opus")) {
                befehl.addAll(List.of("-strict", "-2"));
            }
            befehl.addAll(List.of("-b:a", "96k", "-ac", "2", "-ar", "48000", "-f", "webm", "-cluster_time_limit", "500", teil.toString()));
            Process p = new ProcessBuilder(befehl).redirectErrorStream(true).start();
            a.wird = true;
            a.start.complete(null);
            String log = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            boolean ok = p.waitFor(10, TimeUnit.MINUTES) && p.exitValue() == 0;
            if (!ok) {
                p.destroyForcibly();
                throw new IOException("ffmpeg: " + log.strip());
            }
            Files.writeString(ok(a), a.mime);
            umgewandelt++;
            a.fertig = true;
            a.wird = false;
        } catch (Exception e) {
            HandyErweiterung.LOG.warn("[HandyErweiterung] Video konnte nicht umgewandelt werden ({}): {}", kurz(url), e.toString());
            a.fehler = true;
            a.wird = false;
            a.start.complete(null);
        } finally {
            LAUFEND.decrementAndGet();
            if (roh != null) {
                try {
                    Files.deleteIfExists(roh);
                } catch (IOException ignored) {
                    // egal
                }
            }
        }
    }

    private static Path ok(Auftrag a) {
        return a.datei.resolveSibling(a.schluessel + ".ok");
    }

    private static String kurz(String url) {
        return url.length() > 80 ? url.substring(0, 80) + "…" : url;
    }

    /** Lädt die Datei mit den Kopfzeilen und Cookies, die Chromium auch schicken würde. */
    private static void laden(String url, Map<String, String> kopf, Path ziel) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(5)).GET();
        for (var e : kopf.entrySet()) {
            String n = e.getKey();
            String l = n.toLowerCase(Locale.ROOT);
            if (l.equals("range") || l.equals("host") || l.equals("connection") || l.equals("content-length") || l.equals("expect")
                    || l.equals("upgrade") || l.startsWith("sec-") || l.equals("accept-encoding")) {
                continue;
            }
            try {
                b.header(n, e.getValue());
            } catch (IllegalArgumentException ignored) {
                // eingeschränkte Kopfzeile
            }
        }
        if (kopf.keySet().stream().noneMatch(k -> k.equalsIgnoreCase("User-Agent"))) {
            b.header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/146.0 Safari/537.36");
        }
        String cookies = cookies(url);
        if (!cookies.isEmpty()) {
            b.header("Cookie", cookies);
        }
        HttpResponse<InputStream> antwort = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofInputStream());
        if (antwort.statusCode() / 100 != 2) {
            throw new IOException("HTTP " + antwort.statusCode());
        }
        try (InputStream ein = antwort.body(); var aus = Files.newOutputStream(ziel)) {
            byte[] puffer = new byte[1 << 16];
            long n = 0;
            int r;
            while ((r = ein.read(puffer)) > 0) {
                n += r;
                if (n > MAX_DATEI) {
                    throw new IOException("Video zu groß");
                }
                aus.write(puffer, 0, r);
            }
        }
    }

    private static String cookies(String url) {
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
                fertig.await(800, TimeUnit.MILLISECONDS); // ohne Cookies wird der Besucher nie aufgerufen
            }
        } catch (Exception e) {
            // ohne Cookies versuchen
        }
        synchronized (sb) {
            return sb.toString();
        }
    }

    /** Codec-Zeilen aus „ffmpeg -i“. */
    static String pruefen(Path ff, Path datei) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(ff.toString(), "-hide_banner", "-i", datei.toString()).redirectErrorStream(true).start();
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

    private static void aufraeumen() {
        try (var s = Files.list(cacheOrdner)) {
            List<Path> alle = s.filter(p -> p.toString().endsWith(".webm") && Files.exists(p.resolveSibling(
                    p.getFileName().toString().replace(".webm", ".ok"))))
                    .sorted(Comparator.comparingLong(p -> p.toFile().lastModified())).toList();
            long summe = 0;
            for (Path p : alle) {
                summe += p.toFile().length();
            }
            for (Path p : alle) {
                if (summe <= MAX_CACHE) {
                    break;
                }
                summe -= p.toFile().length();
                Files.deleteIfExists(p.resolveSibling(p.getFileName().toString().replace(".webm", ".ok")));
                Files.deleteIfExists(p);
            }
        } catch (IOException ignored) {
            // egal
        }
    }

    // ------------------------------------------------------------------ an Chromium liefern

    /**
     * Liefert ein umgewandeltes Video. Ist es fertig: mit Länge und Bereichen (Spulen). Wird es noch erzeugt: als
     * fortlaufender Strom, der wächst, bis ffmpeg fertig ist.
     */
    static final class Lieferung extends CefResourceHandlerAdapter {
        private final String url;
        private final Map<String, String> kopf;
        private Auftrag auftrag;
        private RandomAccessFile datei;
        private long pos;
        private long ende = -1; // exklusiv; -1 = bis zum Ende des Stroms
        private long von;
        private boolean bereich;
        private boolean strom;
        private volatile boolean abgebrochen;

        Lieferung(String url, Map<String, String> kopf) {
            this.url = url;
            this.kopf = kopf;
        }

        @Override
        public boolean processRequest(CefRequest request, CefCallback callback) {
            auftrag = auftrag(url, kopf);
            String range = kopf.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase("Range")).map(Map.Entry::getValue).findFirst().orElse(null);
            auftrag.start.whenComplete((v, t) -> {
                if (abgebrochen) {
                    return;
                }
                try {
                    if (!auftrag.fehler) {
                        datei = new RandomAccessFile(auftrag.datei.toFile(), "r");
                        strom = !auftrag.fertig;
                        if (!strom && range != null) {
                            long[] r = bereich(range, datei.length());
                            if (r != null) {
                                bereich = true;
                                von = r[0];
                                pos = r[0];
                                ende = r[1] + 1;
                            }
                        }
                        if (!strom && ende < 0) {
                            ende = datei.length();
                        }
                    }
                } catch (IOException e) {
                    auftrag.fehler = true;
                }
                callback.Continue();
            });
            return true;
        }

        @Override
        public void getResponseHeaders(CefResponse response, IntRef laenge, StringRef umleitung) {
            if (auftrag == null || auftrag.fehler || datei == null) {
                response.setStatus(502);
                response.setStatusText("Video konnte nicht umgewandelt werden");
                laenge.set(0);
                return;
            }
            response.setMimeType(auftrag.mime);
            Map<String, String> h = new HashMap<>();
            h.put("Access-Control-Allow-Origin", "*");
            h.put("Cache-Control", "no-store");
            if (strom) {
                response.setStatus(200);
                h.put("Accept-Ranges", "none");
                laenge.set(-1);
            } else {
                long gesamt;
                try {
                    gesamt = datei.length();
                } catch (IOException e) {
                    gesamt = ende;
                }
                h.put("Accept-Ranges", "bytes");
                if (bereich) {
                    response.setStatus(206);
                    h.put("Content-Range", "bytes " + von + "-" + (ende - 1) + "/" + gesamt);
                } else {
                    response.setStatus(200);
                }
                laenge.set((int) Math.min(Integer.MAX_VALUE, ende - pos));
            }
            response.setHeaderMap(h);
        }

        @Override
        public boolean readResponse(byte[] ziel, int anzahl, IntRef gelesen, CefCallback callback) {
            try {
                if (datei == null) {
                    gelesen.set(0);
                    return false;
                }
                long grenze = strom ? datei.length() : ende;
                if (pos >= grenze) {
                    if (strom && auftrag.wird) {
                        // ffmpeg schreibt noch: gleich wieder nachsehen
                        gelesen.set(0);
                        CompletableFuture.delayedExecutor(60, TimeUnit.MILLISECONDS).execute(callback::Continue);
                        return true;
                    }
                    if (strom && datei.length() > pos) {
                        grenze = datei.length();
                    } else {
                        gelesen.set(0);
                        return false; // fertig
                    }
                }
                datei.seek(pos);
                int n = datei.read(ziel, 0, (int) Math.min(anzahl, grenze - pos));
                if (n <= 0) {
                    gelesen.set(0);
                    return false;
                }
                pos += n;
                gelesen.set(n);
                return true;
            } catch (IOException e) {
                gelesen.set(0);
                return false;
            }
        }

        @Override
        public void cancel() {
            abgebrochen = true;
            try {
                if (datei != null) {
                    datei.close();
                }
            } catch (IOException ignored) {
                // egal
            }
        }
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
