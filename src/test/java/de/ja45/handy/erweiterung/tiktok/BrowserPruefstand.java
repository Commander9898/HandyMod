package de.ja45.handy.erweiterung.tiktok;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.ja45.handy.erweiterung.browser.ChromiumSchalter;
import de.ja45.handy.erweiterung.browser.Ffmpeg;
import de.ja45.handy.erweiterung.browser.PruefZugang;
import de.ja45.handy.erweiterung.browser.VideoUmwandler;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.cef.CefApp;
import org.cef.CefClient;
import org.cef.CefSettings;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefDevToolsClient;
import org.cef.browser.CefRequestContext;
import org.cef.browser.CustomCefBrowserOsr;

/**
 * Startet das echte Chromium der Mod ohne Minecraft und prüft, ob Videos wirklich mit Bild und Ton laufen – auch unter
 * Windows (siehe {@code .github/workflows/windows.yml}). Die Testvideos wechseln jede Sekunde die Farbe, darum lässt sich am
 * gezeichneten Bild ablesen, welche Sekunde gerade zu sehen ist.
 * <p>
 * Aufruf: {@code ./gradlew browserPruefstand}, Bilder und Protokoll liegen danach in {@code build/browserpruefstand}.
 */
public final class BrowserPruefstand {
    private static final int B = 390;
    private static final int H = 785;
    /** Farbe der oberen Bildhälfte je Sekunde (Rot, Grün, Blau als Bits). */
    private static final int[] FARBEN = {0b100, 0b010, 0b001, 0b110, 0b101, 0b011};
    private static final long T0 = System.nanoTime();
    private static int fehler;
    private static Path ordner;
    private static int port;

    private BrowserPruefstand() {
    }

    static void log(String s) {
        System.out.printf(Locale.ROOT, "%7.2f %s%n", (System.nanoTime() - T0) / 1e9, s);
        System.out.flush();
    }

    static void pruefen(String was, boolean ok) {
        if (!ok) {
            fehler++;
        }
        log((ok ? "OK      " : "FEHLER  ") + was);
    }

    /** Ein Tab, der wie im Spiel ohne Fenster zeichnet. */
    static final class Tab extends CustomCefBrowserOsr {
        volatile int bilder;
        private volatile int[] pixel;
        private volatile int breite;
        private volatile int hoehe;
        private CefDevToolsClient dt;

        Tab(CefClient c) throws InterruptedException {
            super(c, "about:blank", false, CefRequestContext.getGlobalContext(), null);
            browserRect.setBounds(0, 0, B, H);
            setCloseAllowed();
            createImmediately();
            Thread.sleep(1200);
        }

        @Override
        public void onPaint(CefBrowser b, boolean popup, java.awt.Rectangle[] r, java.nio.ByteBuffer buf, int w, int h) {
            if (!popup) {
                int[] p = new int[w * h];
                buf.order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(p);
                breite = w;
                hoehe = h;
                pixel = p;
                bilder++;
            }
        }

        /** Farbe an einer Stelle der Seite als drei Bits (Rot, Grün, Blau), oder -1. */
        int farbe(double ax, double ay) {
            int[] p = pixel;
            if (p == null || p.length != breite * hoehe) {
                return -1;
            }
            int c = p[(int) (ay * hoehe) * breite + (int) (ax * breite)];
            return ((c >> 16 & 0xFF) > 128 ? 4 : 0) | ((c >> 8 & 0xFF) > 128 ? 2 : 0) | ((c & 0xFF) > 128 ? 1 : 0);
        }

        void bild(String name) throws IOException {
            int[] p = pixel;
            if (p != null && p.length == breite * hoehe) {
                BufferedImage i = new BufferedImage(breite, hoehe, BufferedImage.TYPE_INT_RGB);
                i.setRGB(0, 0, breite, hoehe, p, 0, breite);
                javax.imageio.ImageIO.write(i, "png", ordner.resolve(name + ".png").toFile());
            }
        }

        String js(String ausdruck) {
            JsonObject o = new JsonObject();
            o.addProperty("expression", ausdruck);
            o.addProperty("returnByValue", true);
            o.addProperty("awaitPromise", true);
            try {
                if (dt == null || dt.isClosed()) {
                    dt = getDevToolsClient();
                }
                JsonElement v = JsonParser.parseString(dt.executeDevToolsMethod("Runtime.evaluate", o.toString()).get(1500, TimeUnit.MILLISECONDS))
                        .getAsJsonObject().getAsJsonObject("result").get("value");
                return v == null ? "" : v.getAsString();
            } catch (Exception e) {
                return ""; // Beim Wechsel der Seite geht eine Antwort auch mal verloren
            }
        }
    }

    /** Was das sichtbare Video gerade tut: Zeit, Anhalten, Bereitschaft, gezeichnete Bilder, Breite. */
    record Stand(double zeit, boolean pause, int bereit, int bilder, int breite, String fehler) {
        static Stand lesen(Tab t) {
            String[] s = t.js("(function(){var v=window.aktiv?aktiv():document.querySelector('video');if(!v)return '';var q=v.getVideoPlaybackQuality();"
                    + "return [v.currentTime,v.paused,v.readyState,q.totalVideoFrames,v.videoWidth,v.error?v.error.code+':'+v.error.message:''].join('|')})()").split("\\|", -1);
            return s.length < 6 ? null : new Stand(Double.parseDouble(s[0]), s[1].equals("true"), Integer.parseInt(s[2]), Integer.parseInt(s[3]),
                    Integer.parseInt(s[4]), s[5]);
        }
    }

    public static void main(String[] a) throws Exception {
        Thread.setDefaultUncaughtExceptionHandler((faden, e) -> {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            log("Ausnahme in " + faden.getName() + ": " + w);
        });
        ordner = Path.of(System.getProperty("pruefstand.ordner", "build/browserpruefstand")).toAbsolutePath();
        Files.createDirectories(ordner);
        log(System.getProperty("os.name") + ", " + Runtime.getRuntime().availableProcessors() + " Kerne, Java " + System.getProperty("java.version"));
        server();

        var bau = new me.friwi.jcefmaven.CefAppBuilder();
        bau.setInstallDir(new File(System.getProperty("pruefstand.jcef", ordner.resolve("jcef").toString())));
        bau.setProgressHandler((schritt, prozent) -> {
            if (prozent <= 0) {
                log("Chromium: " + schritt);
            }
        });
        List<String> schalter = new ArrayList<>(ChromiumSchalter.liste(new String[]{"--autoplay-policy=no-user-gesture-required"}, "de-DE",
                Boolean.getBoolean("pruefstand.grafikkarte"), System.getProperty("os.name")));
        schalter.addAll(List.of(System.getProperty("pruefstand.schalter", "").trim().split("\\s+")));
        schalter.removeIf(String::isBlank);
        log("Schalter: " + schalter);
        bau.addJcefArgs(schalter.toArray(String[]::new));
        CefApp app = bau.build();
        CefSettings s = new CefSettings();
        s.root_cache_path = ordner.resolve("profil").toString();
        s.windowless_rendering_enabled = true;
        app.setSettings(s);
        CefClient client = app.createClient();
        leeren(ordner.resolve("mod/browser-videos"));
        VideoUmwandler.ordner(ordner.resolve("mod"));
        PruefZugang.installieren(client);
        long t = System.nanoTime();
        Path ff = Ffmpeg.holen().get(10, TimeUnit.MINUTES);
        log("Video-Umwandler nach " + (System.nanoTime() - t) / 1_000_000 + " ms: " + ff);

        Tab tab = new Tab(client);
        log("Grafik: " + tab.js("(function(){var g=document.createElement('canvas').getContext('webgl');var e=g&&g.getExtension('WEBGL_debug_renderer_info');"
                + "return g?g.getParameter(e.UNMASKED_RENDERER_WEBGL):'ohne WebGL'})()"));
        tab.loadURL("chrome://gpu");
        Thread.sleep(3000);
        log("Zeichnen: " + tab.js("(function(){function t(e){return e.shadowRoot?t(e.shadowRoot):[].map.call(e.childNodes,function(c){return c.nodeType===3?c.data:t(c)}).join(' ')}"
                + "var s=t(document.body).replace(/\\s+/g,' '),i=s.indexOf('Canvas:');return s.slice(Math.max(0,i),i+700)})()"));
        String basis = "http://127.0.0.1:" + port + "/seite.html?n=";
        for (int i = 0; i < 4; i++) {
            tab.loadURL(basis + i);
            schauen(tab, "Video " + i, i, 5000);
        }
        tab.loadURL(basis + 0);
        schauen(tab, "Video 0 noch einmal (aus dem Zwischenspeicher)", 0, 3000);

        // Handy weg und wieder da: anhalten, unsichtbar, zurück
        tab.js("aktiv().pause()");
        tab.setWindowVisibility(false);
        Thread.sleep(2500);
        tab.setWindowVisibility(true);
        tab.js("aktiv().play()");
        schauen(tab, "Nach dem Wegstecken", 0, 3000);
        // unsichtbar, während es noch läuft
        tab.setWindowVisibility(false);
        Thread.sleep(2500);
        tab.setWindowVisibility(true);
        schauen(tab, "War unsichtbar, lief aber weiter", 0, 3000);
        log(fehler == 0 ? "ALLES OK" : fehler + " FEHLER");
        Files.writeString(ordner.resolve("ergebnis.txt"), fehler + "\n");
        Runtime.getRuntime().halt(fehler == 0 ? 0 : 1);
    }

    private static void leeren(Path p) throws IOException {
        if (Files.isDirectory(p)) {
            try (var alle = Files.list(p)) {
                for (Path q : alle.toList()) {
                    Files.delete(q);
                }
            }
        }
    }

    /** Schaut eine Weile zu: Wann kommt der Ton, wann das Bild, und passt das Bild zur Zeit des Tons? */
    static void schauen(Tab t, String was, int anfang, int dauerMs) throws Exception {
        long start = System.nanoTime();
        long ton = -1;
        long bild = -1;
        int proben = 0;
        int passt = 0;
        double erste = -1;
        Stand s = null;
        while ((System.nanoTime() - start) / 1_000_000 < (ton < 0 ? 25_000 : ton + dauerMs)) {
            s = Stand.lesen(t);
            int f = t.farbe(0.5, 0.25);
            long ms = (System.nanoTime() - start) / 1_000_000;
            if (s != null && s.zeit() > 0.05 && !s.pause()) {
                if (ton < 0) {
                    ton = ms;
                    erste = s.zeit();
                }
                proben++;
                boolean ok = f == farbeBei(s.zeit(), anfang) || f == farbeBei(Math.max(0, s.zeit() - 0.4), anfang) || f == farbeBei(s.zeit() + 0.15, anfang);
                if (ok) {
                    passt++;
                    if (bild < 0) {
                        bild = ms;
                    }
                }
            }
            Thread.sleep(100);
        }
        t.bild(was.replaceAll("[^A-Za-z0-9]+", "_"));
        log(String.format(Locale.ROOT, "%s: Ton nach %d ms (bei %.2f s), Bild nach %d ms, passend %d von %d, zuletzt %s, gezeichnet %d", was, ton, erste, bild, passt,
                proben, s, t.bilder));
        pruefen(was + ": Ton läuft", ton >= 0);
        pruefen(was + ": Bild kommt gleich mit dem Ton", bild >= 0 && bild - ton < 700);
        pruefen(was + ": Bild läuft mit", proben > 5 && passt >= proben * 0.85);
    }

    private static int farbeBei(double zeit, int anfang) {
        return FARBEN[((int) Math.floor(zeit % 12) + anfang) % 6];
    }

    // ------------------------------------------------------------------ kleiner Server: Seite und Videos wie bei TikTok

    private static final String SEITE = """
            <!doctype html><html><body style="margin:0;background:#000;overflow:hidden">
            <video id="v" loop playsinline crossorigin="use-credentials" style="width:100vw;height:100vh;object-fit:cover"></video>
            <script>function aktiv(){return document.getElementById('v')}
            var n=new URLSearchParams(location.search).get('n');
            aktiv().src='http://localhost:__PORT__/video/tos/t/b/bild'+n+'.mp4?a='+Date.now();aktiv().play();</script></body></html>""";

    private static void server() throws IOException {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "Server");
            t.setDaemon(true);
            return t;
        }));
        port = s.getAddress().getPort();
        s.createContext("/", BrowserPruefstand::antworten);
        s.start();
    }

    private static void antworten(HttpExchange ex) throws IOException {
        try (ex) {
            String pfad = ex.getRequestURI().getPath();
            if (!pfad.startsWith("/video/tos/")) {
                byte[] b = SEITE.replace("__PORT__", String.valueOf(port)).getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
                ex.sendResponseHeaders(pfad.equals("/seite.html") ? 200 : 404, b.length);
                ex.getResponseBody().write(b);
                return;
            }
            byte[] d;
            try (InputStream ein = BrowserPruefstand.class.getResourceAsStream("/videos" + pfad.substring(pfad.lastIndexOf('/')))) {
                d = ein.readAllBytes();
            }
            String herkunft = ex.getRequestHeaders().getFirst("Origin");
            if (herkunft != null) {
                ex.getResponseHeaders().add("Access-Control-Allow-Origin", herkunft);
                ex.getResponseHeaders().add("Access-Control-Allow-Credentials", "true");
            }
            String r = ex.getRequestHeaders().getFirst("Range");
            int von = 0;
            int bis = d.length - 1;
            if (r != null) {
                String[] t = r.substring(6).split("-", 2);
                von = Integer.parseInt(t[0]);
                bis = t[1].isEmpty() ? bis : Math.min(bis, Integer.parseInt(t[1]));
                ex.getResponseHeaders().add("Content-Range", "bytes " + von + "-" + bis + "/" + d.length);
            }
            ex.getResponseHeaders().add("Content-Type", "video/mp4");
            ex.sendResponseHeaders(r == null ? 200 : 206, bis - von + 1);
            ex.getResponseBody().write(d, von, bis - von + 1);
        }
    }
}
