package de.ja45.handy.erweiterung.tiktok;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Nachgebaute TikTok-Seite für Tests: dieselben Merkmale wie TikToks Webseite (data-e2e-Namen, Videoliste im HTML) und Videos
 * auf einem anderen Server, die nur mit Freigabe spielen. Es gibt sie wie bei TikTok in zwei Fassungen.
 */
public final class TikTokNachbau implements AutoCloseable {
    /** Farbe der oberen Bildhälfte in den Farbvideos je Sekunde (Rot, Grün, Blau als Bits). Video n beginnt mit Farbe n. */
    private static final int[] FARBEN = {0b100, 0b010, 0b001, 0b110, 0b101, 0b011};
    static final int FARBVIDEOS = 5;

    /** Was die Seite gemeldet hat, der Reihe nach. */
    public final List<String> gemeldet = new CopyOnWriteArrayList<>();
    /** Wer welches Video angefragt hat. */
    public final Map<String, String> freigabe = new ConcurrentHashMap<>();
    private final HttpServer server;
    private final String feed;
    private final List<byte[]> videos;
    /** Spielt das erste Video von selbst, wie bei TikTok? */
    public volatile boolean startet = true;

    /** @param feed Datei mit der Startseite */
    public TikTokNachbau(String feed, List<byte[]> videos) throws IOException {
        this.feed = feed;
        this.videos = videos;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "TikTok-Nachbau");
            t.setDaemon(true);
            t.setPriority(Thread.MAX_PRIORITY); // steht für einen Server im Internet: Der wird nicht langsam, wenn der PC zu tun hat
            return t;
        }));
        server.createContext("/", this::antworten);
        server.start();
    }

    /** Videos, die jede Sekunde die Farbe wechseln: Am Bild lässt sich ablesen, welche Sekunde gerade zu sehen ist. */
    public static List<byte[]> farbvideos() throws IOException {
        List<byte[]> l = new java.util.ArrayList<>();
        for (int i = 0; i < FARBVIDEOS; i++) {
            l.add(datei("/videos/bild" + i + ".mp4"));
        }
        return l;
    }

    /** Darf die Fläche oben im Bild (gemessene Farbe) zu sehen sein, wenn der Ton zwischen diesen beiden Stellen war? */
    public static boolean passt(int rgb, int video, double von, double bis) {
        int farbe = ((rgb >> 16 & 0xFF) > 128 ? 4 : 0) | ((rgb >> 8 & 0xFF) > 128 ? 2 : 0) | ((rgb & 0xFF) > 128 ? 1 : 0);
        for (double z = von - 0.4; z <= bis + 0.15; z += 0.05) { // ein Bild darf einen Moment hinterher sein
            if (farbe == FARBEN[(int) (Math.floor(((z % 12) + 12) % 12) + video) % 6]) {
                return true;
            }
        }
        return false;
    }

    /** Skript: Zeit, Nummer und Stand des sichtbaren Videos als „3.21|0|spielt“, sonst leer. */
    public static final String UHR = "(function(){var b=null;[].forEach.call(document.querySelectorAll('article video'),function(v){"
            + "var r=v.getBoundingClientRect();if(r.width>100&&r.top<innerHeight/2&&r.bottom>innerHeight/2)b=v});"
            + "return b&&b.currentSrc?b.currentTime.toFixed(3)+'|'+(/v(\\d)\\.mp4/.exec(b.currentSrc)||[0,0])[1]+'|'+(b.paused?'steht':'spielt'):''})()";

    public String adresse() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Adresse eines Videos. Der Port gehört dazu: Umgewandelte Videos bleiben liegen und gelten nur für die Seite, die sie angefragt hat. */
    public String video(int nr) {
        int port = server.getAddress().getPort();
        return "http://localhost:" + port + "/video/tos/t/" + port + "/v" + nr + ".mp4";
    }

    @Override
    public void close() {
        server.stop(0);
    }

    // ---------------------------------------------------------------- Meldungen

    public boolean hat(String anfang) {
        return gemeldet.stream().anyMatch(m -> m.startsWith(anfang));
    }

    public String zeile(String anfang) {
        return gemeldet.stream().filter(m -> m.startsWith(anfang)).reduce((a, b) -> b).orElse("nichts gemeldet");
    }

    // ---------------------------------------------------------------- Server

    private static byte[] datei(String pfad) throws IOException {
        try (InputStream ein = TikTokNachbau.class.getResourceAsStream(pfad)) {
            if (ein == null) {
                throw new IOException("fehlt: " + pfad);
            }
            return ein.readAllBytes();
        }
    }

    private void antworten(HttpExchange ex) throws IOException {
        try (ex) {
            String pfad = ex.getRequestURI().getPath();
            if (pfad.startsWith("/video/tos/")) {
                videoSenden(ex, videos.get(pfad.charAt(pfad.lastIndexOf(".mp4") - 1) - '0'));
                return;
            }
            if (pfad.endsWith("/playback1.mp4")) {
                videoSenden(ex, videos.getFirst()); // TikToks Testvideo für HEVC; H.264 kann Chromium genauso wenig
                return;
            }
            if (pfad.equals("/melde")) {
                gemeldet.add(URLDecoder.decode(ex.getRequestURI().getRawQuery(), StandardCharsets.UTF_8));
                senden(ex, "text/plain", "ok");
                return;
            }
            String html = new String(datei("/tiktok-nachbau/" + (pfad.startsWith("/login") ? "login.html"
                    : pfad.startsWith("/explore") || pfad.startsWith("/search") ? "entdecken.html" : feed)), StandardCharsets.UTF_8);
            int port = server.getAddress().getPort();
            StringBuilder liste = new StringBuilder();
            for (int i = 0; i < videos.size(); i++) {
                String url = video(i);
                liste.append(i == 0 ? "" : ",").append("{\"id\":\"n").append(i).append("\",\"video\":{\"playAddr\":\"").append(url)
                        .append("\",\"bitrateInfo\":[{\"CodecType\":\"h264\",\"Bitrate\":1000000,\"PlayAddr\":{\"Width\":576,\"Height\":1024,\"UrlList\":[\"")
                        .append(url).append("?a=1\"]}}]}}");
            }
            senden(ex, "text/html; charset=utf-8", html.replace("__LISTE__", liste).replace("__PORT__", String.valueOf(port))
                    .replace("__ANZAHL__", String.valueOf(videos.size())).replace("__STARTET__", String.valueOf(startet)));
        }
    }

    private static void senden(HttpExchange ex, String typ, String text) throws IOException {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", typ);
        ex.sendResponseHeaders(200, b.length);
        ex.getResponseBody().write(b);
    }

    /** Wie TikToks Videoserver: Teilbereiche, Freigabe nur für die anfragende Seite, und so schnell wie eine normale Leitung. */
    private void videoSenden(HttpExchange ex, byte[] d) throws IOException {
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
