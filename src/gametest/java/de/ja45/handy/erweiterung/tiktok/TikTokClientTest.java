package de.ja45.handy.erweiterung.tiktok;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.VideoUmwandler;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.BedienScreen;
import de.ja45.handy.mod.ui.HandyAnzeige;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import org.lwjgl.glfw.GLFW;

/**
 * Die TikTok-App im echten Spiel mit echtem Chromium. Gegenüber steht eine nachgebaute Seite mit denselben Merkmalen wie
 * TikToks Webseite (data-e2e-Namen, Videoliste im HTML, Videos auf einem anderen Server, die nur mit Freigabe spielen).
 * Mit HANDY_TIKTOK_ECHT=1 wird stattdessen das echte TikTok geöffnet (nur Bilder, keine Prüfungen).
 */
@SuppressWarnings("UnstableApiUsage")
public final class TikTokClientTest {
    private static final int VIDEOS = 5;
    private final ClientGameTestContext ctx;
    private final BiConsumer<String, Boolean> pruefen;
    private final Consumer<String> info;
    private final List<String> gemeldet = new CopyOnWriteArrayList<>();
    private final Map<String, String> freigabe = new ConcurrentHashMap<>();
    private int port;

    public TikTokClientTest(ClientGameTestContext ctx, BiConsumer<String, Boolean> pruefen, Consumer<String> info) {
        this.ctx = ctx;
        this.pruefen = pruefen;
        this.info = info;
    }

    public void test() {
        pruefen.accept("TikTok: App liegt nach dem Update von selbst auf dem Handy", ErweiterungsApps.installationen().installiert(TikTok.APP_ID));
        if (!ctx.computeOnClient(mc -> Browser.verfuegbar())) {
            oeffnen();
            ctx.takeScreenshot("tiktok_00_ohne_chromium");
            info.accept("TikTok: ohne MCEF nur die Oberfläche geprüft (mit HANDY_MIT_MCEF=1 auch Chromium)");
            return;
        }
        if (System.getenv("HANDY_TIKTOK_ECHT") != null) {
            echt();
            return;
        }
        HttpServer server = null;
        try {
            Path[] videos = new Path[VIDEOS];
            for (int i = 0; i < VIDEOS; i++) {
                videos[i] = video(i);
            }
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool());
            port = server.getAddress().getPort();
            server.createContext("/", ex -> antworten(ex, videos));
            server.start();
            System.setProperty("handymod.tiktok.adresse", "http://127.0.0.1:" + port);
            ablauf();
        } catch (Exception e) {
            info.accept("TikTok-Test abgebrochen: " + e);
            pruefen.accept("TikTok: Test läuft durch", false);
        } finally {
            ctx.runOnClient(mc -> TikTok.schliessen());
            if (server != null) {
                server.stop(0);
            }
        }
    }

    private void ablauf() {
        oeffnen();
        pruefen.accept("TikTok: Chromium startet", warten(15 * 60, () -> ctx.computeOnClient(mc -> Browser.bereit())));
        pruefen.accept("TikTok: erstes Video spielt", warten(60, () -> hat("spielt=0")));
        info.accept("TikTok: " + zeile("spielt=0"));
        ctx.waitTicks(20);
        ctx.takeScreenshot("tiktok_01_feed");
        String css = zeile("aussehen=");
        pruefen.accept("TikTok: Video füllt den Schirm, Seitenleiste ist weg (" + css + ")", css.contains("b=390") && css.contains("leiste=0"));
        pruefen.accept("TikTok: Freigabe geht genau an diese Seite", freigabe.values().stream().allMatch(o -> o.equals("http://127.0.0.1:" + port)) && !freigabe.isEmpty());

        // Wischen nach oben: genau ein Video weiter, und zwar sofort
        for (int i = 1; i < 4; i++) {
            ctx.waitTicks(50);
            wischen(-60);
            int nr = i;
            pruefen.accept("TikTok: Wischen zeigt Video " + i, warten(20, () -> hat("spielt=" + nr)));
            info.accept("TikTok: " + zeile("spielt=" + i));
        }
        ctx.takeScreenshot("tiktok_02_gewischt");
        wischen(60);
        pruefen.accept("TikTok: Wischen nach unten geht zurück", warten(20, () -> gemeldet.getLast().startsWith("spielt=2") || hatNach("spielt=3", "spielt=2")));

        info.accept("TikTok: Meldungen bis hier: " + String.join(" | ", gemeldet));
        ctx.waitTicks(20);
        // Tippen pausiert, Doppeltipp gibt ein Herz
        gemeldet.clear();
        klick(0.45f, 0.4f);
        pruefen.accept("TikTok: Tippen pausiert", warten(5, () -> hat("pause")));
        klick(0.45f, 0.4f);
        pruefen.accept("TikTok: Noch ein Tipp spielt weiter", warten(5, () -> hat("weiter")));
        ctx.waitTicks(12);
        doppelt(0.45f, 0.4f);
        pruefen.accept("TikTok: Doppeltipp gibt ein Herz", warten(5, () -> hat("herz=true")));
        ctx.takeScreenshot("tiktok_03_herz");

        info.accept("TikTok: Meldungen bis hier: " + String.join(" | ", gemeldet));
        // Tasten
        gemeldet.clear();
        ctx.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
        pruefen.accept("TikTok: Pfeil nach unten geht weiter", warten(20, () -> hat("spielt=3")));
        ctx.getInput().pressKey(GLFW.GLFW_KEY_SPACE);
        pruefen.accept("TikTok: Leertaste pausiert", warten(5, () -> hat("pause")));
        ctx.getInput().pressKey(GLFW.GLFW_KEY_SPACE);
        ctx.waitTicks(10);

        // App verlassen: Video hält an, beim Zurückkommen läuft es weiter
        gemeldet.clear();
        ctx.runOnClient(mc -> HandyMod.anzeige().home());
        pruefen.accept("TikTok: Pause beim Verlassen der App", warten(6, () -> hat("pause")));
        oeffnen();
        pruefen.accept("TikTok: Läuft beim Zurückkommen weiter", warten(8, () -> hat("weiter")));

        // Anmeldeseite: Tippen, Zeichen wie @, Puzzle ziehen
        gemeldet.clear();
        klickLeiste(4);
        pruefen.accept("TikTok: Reiter Profil führt ohne Konto zur Anmeldung", warten(10, () -> hat("seite=/login")));
        ctx.waitTicks(20);
        ctx.takeScreenshot("tiktok_04_anmelden");
        klick(0.5f, 0.27f);
        warten(4, () -> ctx.computeOnClient(mc -> TikTok.seite().zustand().tippt()));
        ctx.getInput().typeChars("spieler@handy.de");
        pruefen.accept("TikTok: E-Mail lässt sich eintippen (" + zeile("text=") + ")", warten(5, () -> hat("text=spieler@handy.de")));
        pruefen.accept("TikTok: Tasten gehen beim Tippen an die Seite", ctx.computeOnClient(mc -> HandyMod.anzeige().tippt()));
        puzzle();
        ctx.takeScreenshot("tiktok_05_puzzle");
        pruefen.accept("TikTok: Puzzle lässt sich ziehen (" + zeile("puzzle=") + ")", puzzleWeg() > 100);
        pruefen.accept("TikTok: Anmelden über Google/Facebook ist ausgeblendet", hat("tot=none"));
        pruefen.accept("TikTok: Anmeldefeld wird nirgends gespeichert", ctx.computeOnClient(mc -> TikTok.seite().zustand().toString()).indexOf("spieler") < 0);
    }

    /** Das echte TikTok: nur anschauen, nichts anklicken. */
    private void echt() {
        oeffnen();
        warten(15 * 60, () -> ctx.computeOnClient(mc -> Browser.bereit()));
        for (int i = 1; i <= 8; i++) {
            ctx.waitTicks(40);
            ctx.takeScreenshot("tiktok_echt_" + i);
            info.accept("TikTok echt " + i * 2 + " s: " + ctx.computeOnClient(mc -> TikTok.seite() == null ? "-" : TikTok.seite().zustand() + ", Videos " + TikTok.seite().videos.anzahl())
                    + ", umgewandelt " + VideoUmwandler.umgewandelt());
        }
        ctx.runOnClient(mc -> TikTok.schliessen());
    }

    // ---------------------------------------------------------------- Bedienung

    private void oeffnen() {
        ctx.runOnClient(mc -> {
            HandyMod.einstellungen().bedienen = "umschalten";
            HandyAnzeige a = HandyMod.anzeige();
            if (!a.offen()) {
                a.umschalten();
            }
            a.home();
            HandyIntegration.oeffnen(new TikTokSeite());
            if (!(mc.screen instanceof BedienScreen)) {
                mc.setScreen(new BedienScreen(a));
            }
        });
        ctx.waitTicks(12);
    }

    /** Punkt auf der Webseite (Anteile 0–1) in Fenster-Pixeln. */
    private double[] punkt(float ax, float ay) {
        return ctx.computeOnClient(mc -> {
            var b = HandyMod.anzeige().bildschirm();
            float f = ((HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor();
            double s = mc.getWindow().getGuiScale();
            return new double[] {(b.x() + b.b() * ax) * s, (b.y() + (b.h() - 35 * f) * ay) * s, f * s};
        });
    }

    private void klick(float ax, float ay) {
        double[] p = punkt(ax, ay);
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(6); // die Seite meldet, was unter der Maus liegt
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    private void doppelt(float ax, float ay) {
        double[] p = punkt(ax, ay);
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(6);
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(2);
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    private void klickLeiste(int nr) {
        double[] p = ctx.computeOnClient(mc -> {
            var b = HandyMod.anzeige().bildschirm();
            float f = ((HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor();
            double s = mc.getWindow().getGuiScale();
            return new double[] {(b.x() + b.b() * (nr + 0.5) / 5) * s, (b.y() + b.h() - 25 * f) * s};
        });
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(2);
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    private void wischen(float weg) {
        double[] p = punkt(0.45f, 0.5f);
        ziehen(p[0], p[1], 0, weg * p[2]);
    }

    private void puzzle() {
        double[] p = punkt(0.12f, 0.52f);
        ziehen(p[0], p[1], 70 * p[2], 0);
    }

    private void ziehen(double x, double y, double dx, double dy) {
        ctx.getInput().setCursorPos(x, y);
        ctx.waitTicks(6);
        ctx.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTick();
        for (int i = 0; i < 8; i++) {
            ctx.getInput().moveCursor(dx / 8, dy / 8);
            ctx.waitTick();
        }
        ctx.waitTicks(2);
        ctx.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    private boolean warten(int sekunden, BooleanSupplier wahr) {
        long bis = System.currentTimeMillis() + sekunden * 1000L;
        while (System.currentTimeMillis() < bis) {
            if (wahr.getAsBoolean()) {
                return true;
            }
            ctx.waitTicks(2);
        }
        return wahr.getAsBoolean();
    }

    // ---------------------------------------------------------------- Meldungen der Seite

    private boolean hat(String anfang) {
        return gemeldet.stream().anyMatch(m -> m.startsWith(anfang));
    }

    private boolean hatNach(String erst, String dann) {
        boolean da = false;
        for (String m : gemeldet) {
            if (da && m.startsWith(dann)) {
                return true;
            }
            da |= m.startsWith(erst);
        }
        return false;
    }

    private String zeile(String anfang) {
        return gemeldet.stream().filter(m -> m.startsWith(anfang)).reduce((a, b) -> b).orElse("nichts gemeldet");
    }

    private int puzzleWeg() {
        try {
            return Integer.parseInt(zeile("puzzle=").substring(7));
        } catch (RuntimeException e) {
            return 0;
        }
    }

    // ---------------------------------------------------------------- Nachbau der Seite

    /** Ein Hochkant-Video mit Ton, 40 Sekunden, rund 5 MB – groß genug, dass „erst alles laden“ auffällt. */
    private static Path video(int nr) throws IOException, InterruptedException {
        Path p = Path.of(System.getProperty("java.io.tmpdir"), "handymod-tiktok-" + nr + ".mp4");
        if (!Files.exists(p)) {
            Process pr = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "lavfi", "-i", "testsrc2=s=576x1024:r=30,hue=h=" + nr * 72,
                    "-f", "lavfi", "-i", "sine=f=" + (300 + nr * 90), "-t", "40", "-c:v", "libx264", "-preset", "veryfast", "-b:v", "1000k",
                    "-pix_fmt", "yuv420p", "-c:a", "aac", "-movflags", "+faststart", p.toString()).inheritIO().start();
            if (pr.waitFor() != 0) {
                throw new IOException("ffmpeg fehlt für den Test");
            }
        }
        return p;
    }

    private void antworten(HttpExchange ex, Path[] videos) throws IOException {
        try {
            String pfad = ex.getRequestURI().getPath();
            String frage = ex.getRequestURI().getRawQuery();
            if (pfad.startsWith("/video/tos/")) {
                videoSenden(ex, videos[pfad.charAt(pfad.lastIndexOf(".mp4") - 1) - '0']);
                return;
            }
            if (pfad.equals("/melde")) {
                gemeldet.add(URLDecoder.decode(frage, StandardCharsets.UTF_8));
                senden(ex, 200, "text/plain", "ok");
                return;
            }
            String datei = pfad.startsWith("/login") ? "login.html" : "feed.html";
            try (InputStream ein = TikTokClientTest.class.getResourceAsStream("/tiktok-nachbau/" + datei)) {
                String html = new String(ein.readAllBytes(), StandardCharsets.UTF_8);
                StringBuilder liste = new StringBuilder();
                for (int i = 0; i < VIDEOS; i++) {
                    String url = "http://localhost:" + port + "/video/tos/t/b/v" + i + ".mp4";
                    liste.append(i == 0 ? "" : ",").append("{\"id\":\"n").append(i).append("\",\"video\":{\"playAddr\":\"").append(url)
                            .append("\",\"bitrateInfo\":[{\"CodecType\":\"h264\",\"Bitrate\":1000000,\"PlayAddr\":{\"Width\":576,\"Height\":1024,\"UrlList\":[\"")
                            .append(url).append("?a=1\"]}}]}}");
                }
                senden(ex, 200, "text/html; charset=utf-8", html.replace("__LISTE__", liste).replace("__PORT__", String.valueOf(port)));
            }
        } finally {
            ex.close();
        }
    }

    private static void senden(HttpExchange ex, int status, String typ, String text) throws IOException {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", typ);
        ex.sendResponseHeaders(status, b.length);
        ex.getResponseBody().write(b);
    }

    /** Wie TikToks Videoserver: Teilbereiche, Freigabe nur für die anfragende Seite, und so schnell wie eine normale Leitung. */
    private void videoSenden(HttpExchange ex, Path datei) throws IOException {
        byte[] d = Files.readAllBytes(datei);
        String herkunft = ex.getRequestHeaders().getFirst("Origin");
        if (herkunft != null) {
            freigabe.put(ex.getRequestURI().toString(), herkunft);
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
        try (var aus = ex.getResponseBody()) {
            Thread.sleep(60);
            for (int p = von; p <= bis; p += 32768) { // rund 16 MBit/s
                aus.write(d, p, Math.min(32768, bis - p + 1));
                Thread.sleep(16);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
