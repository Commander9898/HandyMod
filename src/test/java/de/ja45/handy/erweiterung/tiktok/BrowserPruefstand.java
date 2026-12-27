package de.ja45.handy.erweiterung.tiktok;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.ja45.handy.erweiterung.browser.ChromiumSchalter;
import de.ja45.handy.erweiterung.browser.Ffmpeg;
import de.ja45.handy.erweiterung.browser.PruefZugang;
import de.ja45.handy.erweiterung.browser.VideoUmwandler;
import de.ja45.handy.erweiterung.webapp.EingabePruefung;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.cef.CefApp;
import org.cef.CefClient;
import org.cef.CefSettings;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefDevToolsClient;
import org.cef.browser.CefRequestContext;
import org.cef.browser.CustomCefBrowserOsr;

/**
 * Startet das echte Chromium der Mod ohne Minecraft und lässt die TikTok-App gegen die nachgebaute Seite laufen: Sind Videos
 * wirklich mit Bild und Ton zu sehen? Läuft auch unter Windows (siehe {@code .github/workflows/windows.yml}). Die Testvideos
 * wechseln jede Sekunde die Farbe, darum lässt sich am gezeichneten Bild ablesen, welche Sekunde gerade zu sehen ist.
 * <p>
 * Aufruf: {@code ./gradlew browserPruefstand}, Bilder und Protokoll liegen danach in {@code build/browserpruefstand}.
 */
public final class BrowserPruefstand {
    private static final int B = TikTokSeite.CSS_BREITE;
    private static final int H = TikTokSeite.CSS_HOEHE;
    private static final long T0 = System.nanoTime();
    private static int fehler;
    private static volatile long gerechnet;
    private static Path ordner;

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
    static final class Tab extends CustomCefBrowserOsr implements EingabePruefung.Tab {
        volatile int bilder;
        private volatile int[] pixel;
        private volatile int breite;
        private volatile int hoehe;
        private CefDevToolsClient dt;
        private boolean imFokus;

        Tab(CefClient c) throws InterruptedException {
            super(c, "about:blank", false, CefRequestContext.getGlobalContext(), null);
            browserRect.setBounds(0, 0, B, H);
            setCloseAllowed();
            createImmediately();
            Thread.sleep(1200);
        }

        @Override
        public void onPaint(CefBrowser b, boolean popup, java.awt.Rectangle[] r, java.nio.ByteBuffer buf, int w, int h) {
            if (popup) {
                return;
            }
            try {
                int[] p = new int[w * h];
                buf.order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(p);
                breite = w;
                hoehe = h;
                pixel = p;
                bilder++;
            } catch (Throwable e) {
                log("onPaint " + w + "x" + h + ", " + buf + ": " + e);
            }
        }

        /** Wie {@code ChromiumFokusMixin} in der Mod: JCEF setzt den Fokus sonst hunderte Male hintereinander. */
        @Override
        public void setFocus(boolean an) {
            if (!imFokus) {
                imFokus = true;
                super.setFocus(an);
                imFokus = false;
            }
        }

        /** Wie {@code ChromiumZiehenMixin}. */
        @Override
        public boolean startDragging(CefBrowser b, org.cef.callback.CefDragData daten, int erlaubt, int x, int y) {
            return false;
        }

        @Override
        public CefBrowser cef() {
            return this;
        }

        /** Wie MCEF mit {@code McefZiehenMixin}. */
        @Override
        public void maus(int art, int x, int y, int knopf) {
            boolean zieht = art == java.awt.event.MouseEvent.MOUSE_DRAGGED;
            sendMouseEvent(new java.awt.event.MouseEvent(component, art, System.currentTimeMillis(), zieht ? java.awt.event.InputEvent.BUTTON1_DOWN_MASK : 0,
                    x, y, zieht || knopf == 0 ? 0 : 1, false, knopf));
        }

        @Override
        public void mcefTaste(int awt) {
            for (int art : new int[] {java.awt.event.KeyEvent.KEY_PRESSED, java.awt.event.KeyEvent.KEY_RELEASED}) {
                sendKeyEvent(new java.awt.event.KeyEvent(component, art, System.currentTimeMillis(), 0, awt, (char) awt));
            }
        }

        /** Farbe an einer Stelle der Seite (Anteile 0–1). */
        int rgb(double ax, double ay) {
            int[] p = pixel;
            return p == null || p.length != breite * hoehe ? 0 : p[(int) (ay * hoehe) * breite + (int) (ax * breite)] & 0xFFFFFF;
        }

        void bild(String name) throws IOException {
            int[] p = pixel;
            if (p != null && p.length == breite * hoehe) {
                BufferedImage i = new BufferedImage(breite, hoehe, BufferedImage.TYPE_INT_RGB);
                i.setRGB(0, 0, breite, hoehe, p, 0, breite);
                javax.imageio.ImageIO.write(i, "png", ordner.resolve(name + ".png").toFile());
            }
        }

        @Override
        public String js(String ausdruck) {
            JsonObject o = new JsonObject();
            o.addProperty("expression", ausdruck);
            o.addProperty("returnByValue", true);
            try {
                if (dt == null || dt.isClosed()) {
                    dt = getDevToolsClient();
                }
                JsonElement v = JsonParser.parseString(dt.executeDevToolsMethod("Runtime.evaluate", o.toString()).get(1500, TimeUnit.MILLISECONDS))
                        .getAsJsonObject().getAsJsonObject("result").get("value");
                return v == null ? "" : v.getAsString();
            } catch (Exception e) {
                return ""; // beim Wechsel der Seite geht eine Antwort auch mal verloren
            }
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

        var bau = new me.friwi.jcefmaven.CefAppBuilder();
        bau.setInstallDir(new File(System.getProperty("pruefstand.jcef", ordner.resolve("jcef").toString())));
        bau.setProgressHandler((schritt, prozent) -> {
            if (prozent <= 0) {
                log("Chromium: " + schritt);
            }
        });
        List<String> schalter = new ArrayList<>(ChromiumSchalter.liste(new String[] {"--autoplay-policy=no-user-gesture-required"}, "de-DE",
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

        Tab eingabe = new Tab(client);
        new EingabePruefung(eingabe, BrowserPruefstand::pruefen, BrowserPruefstand::log).ablauf();
        eingabe.bild("Eingabe");
        eingabe.close(true);

        int last = Integer.getInteger("pruefstand.last", 0);
        for (int i = 0; i < last; i++) { // wie Minecraft, wenn es den Prozessor auslastet
            Thread rechner = new Thread(() -> {
                while (true) {
                    gerechnet++;
                }
            }, "Last-" + i);
            rechner.setDaemon(true);
            rechner.start();
        }
        log(last + " Rechner lasten den PC aus");
        Thread.currentThread().setPriority(Thread.MAX_PRIORITY); // der Zuschauer selbst soll nicht warten
        try (TikTokNachbau seite = new TikTokNachbau("feed-neu.html", TikTokNachbau.farbvideos())) {
            System.setProperty("handymod.tiktok.adresse", seite.adresse());
            PruefZugang.kaputtesVideo(ordner.resolve("mod"), seite.adresse(), seite.video(4), TikTokNachbau.farbvideos().get(4));
            ablauf(client, seite);
        }
        log(fehler == 0 ? "ALLES OK" : fehler + " FEHLER");
        Files.writeString(ordner.resolve("ergebnis.txt"), fehler + "\n");
        Runtime.getRuntime().halt(fehler == 0 ? 0 : 1);
    }

    private static void ablauf(CefClient client, TikTokNachbau seite) throws Exception {
        Tab tab = new Tab(client);
        TikTokTab tiktok = new TikTokTab(tab);
        // Im Voraus geladen: Alles liegt bereit, aber nichts spielt
        tiktok.pause(true);
        tiktok.starten(seite.adresse() + "/foryou");
        warten(20, () -> tiktok.zustand().da());
        Thread.sleep(2500);
        pruefen("Im Voraus geladen: Seite ist da, nichts spielt (" + tab.js(TikTokNachbau.UHR) + ")",
                tiktok.zustand().da() && !tiktok.zustand().ton() && !tab.js(TikTokNachbau.UHR).endsWith("spielt"));
        tiktok.pause(false);
        schauen(tab, "Video 0, beim Öffnen", 5000);
        String css = seite.zeile("aussehen=");
        pruefen("Video füllt den Schirm, Knöpfe sind im Bild (" + css + ")", css.contains("x=0 b=390") && css.contains("leiste=0") && css.contains("knopf=true"));
        pruefen("Ganze Datei statt Häppchen, kein HEVC versprochen (" + seite.zeile("codecs=") + ", " + seite.zeile("hevc=") + ")",
                seite.hat("mse=false") && seite.hat("codecs= h264=probably hevc=nein") && seite.hat("hevc=spielt nicht"));
        for (int i = 1; i < 4; i++) {
            tiktok.weiter(1);
            Thread.sleep(150);
            schauen(tab, "Video " + i + ", gewischt", 3000);
        }
        tiktok.weiter(-1);
        Thread.sleep(150);
        schauen(tab, "Video 2 noch einmal", 2000);
        tiktok.weiter(-1);
        Thread.sleep(150);

        // Handy weg und wieder da
        tiktok.pause(true);
        Thread.sleep(500);
        int vorher = tab.bilder;
        Thread.sleep(2500);
        pruefen("Handy weg: Video steht, Chromium zeichnet nichts (" + (tab.bilder - vorher) + " Bilder)",
                tab.js(TikTokNachbau.UHR).endsWith("steht") && tab.bilder - vorher < 12);
        tiktok.pause(false);
        schauen(tab, "Video 1 nach dem Wegstecken", 3000);
        pruefen("Der Wächter hatte nichts zu tun", tiktok.videos.anzahl() == 5 && VideoUmwandler.umgewandelt() >= 4);

        // Ein kaputtes Video, bei dem nur der Ton läuft, repariert sich selbst
        for (int i = 0; i < 3; i++) {
            tiktok.weiter(1);
            Thread.sleep(700);
        }
        int umgewandelt = VideoUmwandler.umgewandelt();
        boolean kaputt = !passt(tab, tab.js(TikTokNachbau.UHR));
        boolean repariert = warten(9, () -> passt(tab, tab.js(TikTokNachbau.UHR)) && VideoUmwandler.umgewandelt() > umgewandelt);
        pruefen("Kaputtes Video: erst ohne Bild (" + kaputt + "), dann neu umgewandelt", kaputt && repariert);
        schauen(tab, "Video 4 nach der Reparatur", 2000);
    }

    private static boolean passt(Tab t, String uhr) {
        String[] u = uhr.split("\\|");
        return u.length == 3 && u[2].equals("spielt") && TikTokNachbau.passt(t.rgb(0.5, 0.25), Integer.parseInt(u[1]), Double.parseDouble(u[0]), Double.parseDouble(u[0]));
    }

    private static boolean warten(int sekunden, java.util.function.BooleanSupplier wahr) throws InterruptedException {
        long bis = System.nanoTime() + sekunden * 1_000_000_000L;
        while (System.nanoTime() < bis) {
            if (wahr.getAsBoolean()) {
                return true;
            }
            Thread.sleep(60);
        }
        return wahr.getAsBoolean();
    }

    /** Schaut eine Weile zu: Wann kommt der Ton, wann das Bild, und passt das Bild zur Zeit des Tons? */
    private static void schauen(Tab t, String was, int dauerMs) throws Exception {
        long start = System.nanoTime();
        long ton = -1;
        long bild = -1;
        int proben = 0;
        int passt = 0;
        int gezeichnet = t.bilder;
        String erste = "";
        String uhr = "";
        long ms = 0;
        while (ms < (ton < 0 ? 25_000 : ton + dauerMs)) {
            uhr = t.js(TikTokNachbau.UHR);
            ms = (System.nanoTime() - start) / 1_000_000;
            if (uhr.endsWith("spielt") && !uhr.startsWith("0.000")) {
                if (ton < 0) {
                    ton = ms;
                    erste = uhr;
                }
                proben++;
                if (passt(t, uhr)) {
                    passt++;
                    if (bild < 0) {
                        bild = ms;
                    }
                }
            }
            Thread.sleep(80);
        }
        t.bild(was.replaceAll("[^A-Za-z0-9]+", "_"));
        log(String.format(Locale.ROOT, "%s: Ton nach %d ms (%s), Bild nach %d ms, passend %d von %d, zuletzt %s, %d Bilder gezeichnet", was, ton, erste, bild,
                passt, proben, uhr, t.bilder - gezeichnet));
        pruefen(was + ": Ton läuft", ton >= 0);
        pruefen(was + ": Bild kommt gleich mit dem Ton", bild >= 0 && bild - ton < 500);
        pruefen(was + ": Bild läuft mit", proben > 5 && passt >= proben * 0.9);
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
}
