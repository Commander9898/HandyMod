package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VideoUmwandlerTest {
    private static final String BILD0 = "/video/tos/t/b/bild0.mp4";

    /** Kleiner Videoserver mit Teilbereichen; zählt mit, wie oft er gefragt wurde. */
    private static HttpServer server(int[] anfragen) throws IOException {
        byte[] d;
        try (var ein = VideoUmwandlerTest.class.getResourceAsStream("/videos/bild0.mp4")) {
            d = ein.readAllBytes();
        }
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/", ex -> {
            anfragen[0]++;
            String r = ex.getRequestHeaders().getFirst("Range");
            String[] t = (r == null ? "bytes=0-" : r).substring(6).split("-", 2);
            int von = Integer.parseInt(t[0]);
            int bis = t[1].isEmpty() ? d.length - 1 : Math.min(d.length - 1, Integer.parseInt(t[1]));
            ex.getResponseHeaders().add("Content-Range", "bytes " + von + "-" + bis + "/" + d.length);
            ex.sendResponseHeaders(206, bis - von + 1);
            ex.getResponseBody().write(d, von, bis - von + 1);
            ex.close();
        });
        s.start();
        return s;
    }

    private static VideoUmwandler.Auftrag umwandeln(HttpServer s) throws InterruptedException {
        VideoUmwandler.Auftrag a = VideoUmwandler.auftrag("http://127.0.0.1:" + s.getAddress().getPort() + BILD0, new HashMap<>());
        a.eilig = true;
        for (int i = 0; i < 600 && !a.fertig && !a.fehler; i++) {
            Thread.sleep(50);
        }
        return a;
    }

    /** Zeiten (ms) aller Bilder und Töne in einer WebM-Datei von ffmpeg, der Reihe nach: Spur 1 ist das Bild, Spur 2 der Ton. */
    private static Map<Integer, List<Long>> zeiten(Path webm) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(Ffmpeg.pfad().toString(), "-hide_banner", "-loglevel", "error", "-i", webm.toString(), "-map", "0", "-c", "copy",
                "-f", "framecrc", "-").redirectErrorStream(true).start();
        Map<Integer, List<Long>> m = new HashMap<>();
        for (String z : new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
            String[] t = z.split(",");
            if (!z.startsWith("#") && t.length > 4) {
                m.computeIfAbsent(Integer.parseInt(t[0].trim()), k -> new java.util.ArrayList<>()).add(Long.parseLong(t[2].trim()));
            }
        }
        p.waitFor(20, TimeUnit.SECONDS);
        return m;
    }

    @Test
    void bildIstVomErstenMomentAnDa(@TempDir Path tmp) throws Exception {
        Assumptions.assumeTrue(Ffmpeg.finden() != null, "kein ffmpeg da");
        HttpServer s = server(new int[1]);
        try {
            VideoUmwandler.ordner(tmp);
            VideoUmwandler.Auftrag a = umwandeln(s);
            assertTrue(a.fertig, "umgewandelt");
            Map<Integer, List<Long>> z = zeiten(a.datei);
            // Das Video hat sein zweites Schlüsselbild erst nach 8,3 Sekunden. Bis dahin fehlte früher das Bild, der Ton lief.
            assertTrue(z.get(0).getFirst() <= 40, "erstes Bild bei " + z.get(0).getFirst() + " ms");
            assertTrue(z.get(0).size() >= 355, z.get(0).size() + " von 360 Bildern");
            assertTrue(z.get(1).getFirst() <= 40, "erster Ton bei " + z.get(1).getFirst() + " ms");
        } finally {
            s.stop(0);
            VideoUmwandler.vorratVerwerfen(true);
        }
    }

    @Test
    void umwandlungenAelterVersionenWerdenWeggeworfen(@TempDir Path tmp) throws Exception {
        Assumptions.assumeTrue(Ffmpeg.finden() != null, "kein ffmpeg da");
        int[] anfragen = new int[1];
        HttpServer s = server(anfragen);
        try {
            // So lag es nach 0.20 auf der Platte: ein Video, dem die ersten Sekunden Bild fehlen
            Path o = Files.createDirectories(tmp.resolve("browser-videos"));
            String k = VideoUmwandler.schluessel("http://127.0.0.1" + BILD0);
            Files.write(o.resolve(k + ".webm"), new byte[5000]);
            Files.writeString(o.resolve(k + ".ok"), "video/webm\nhttps://www.tiktok.com mit\n6734176\n");
            Files.write(o.resolve("fremd.txt"), new byte[1]);
            VideoUmwandler.ordner(tmp);
            assertFalse(Files.exists(o.resolve(k + ".webm")), "alte Umwandlung ist weg");
            assertFalse(Files.exists(o.resolve(k + ".ok")), "alte Markierung ist weg");
            VideoUmwandler.Auftrag a = umwandeln(s);
            assertTrue(a.fertig && anfragen[0] > 0, "neu geholt und umgewandelt");
            assertTrue(Files.size(a.datei) > 50_000);

            // Neuer Spielstart: Was diese Version umgewandelt hat, wird weiter benutzt
            VideoUmwandler.vergessen();
            VideoUmwandler.ordner(tmp);
            int vorher = anfragen[0];
            VideoUmwandler.Auftrag b = umwandeln(s);
            assertTrue(b.fertig);
            assertEquals(vorher, anfragen[0], "liegt noch bereit");
            assertEquals(a.gesamt, b.gesamt);
            assertEquals(Files.size(a.datei), Files.size(b.datei));
        } finally {
            s.stop(0);
            VideoUmwandler.vergessen();
        }
    }

    @Test
    void neuerAnlaufStoertSichNichtAnOffenenDateien(@TempDir Path tmp) throws Exception {
        Assumptions.assumeTrue(Ffmpeg.finden() != null, "kein ffmpeg da");
        HttpServer s = server(new int[1]);
        try {
            VideoUmwandler.ordner(tmp);
            VideoUmwandler.Auftrag a = umwandeln(s);
            assertTrue(a.fertig);
            // Chromium liest noch aus der alten Datei (unter Windows lässt sie sich dann nicht löschen)
            try (var offen = new java.io.RandomAccessFile(a.datei.toFile(), "r")) {
                offen.read();
                Files.delete(a.datei.resolveSibling(a.schluessel + ".ok"));
                a.fehler = true;
                VideoUmwandler.Auftrag b = umwandeln(s);
                assertTrue(b != a && b.fertig, "zweiter Anlauf klappt");
                assertNotEquals(a.datei, b.datei);
                assertTrue(Files.size(b.datei) > 50_000);
            }
        } finally {
            s.stop(0);
            VideoUmwandler.vergessen();
        }
    }

    @Test
    void einKodiererFadenJeVideo() {
        // Mehrere Fäden des VP8-Kodierers warten unter Volllast aufeinander. Ist der PC ausgelastet, schaffen zwei weit weniger als
        // einer, und beim Öffnen von TikTok laufen vier Umwandlungen zugleich.
        List<String> b = VideoUmwandler.befehl("ffmpeg", "pipe:0", "x.webm", 12, 16, "libvpx", "libopus");
        int i = b.lastIndexOf("-threads");
        assertTrue(i > b.indexOf("-c:v"), "gilt für den Kodierer");
        assertEquals("1", b.get(i + 1));
        assertFalse(b.contains("-row-mt"));
    }

    @Test
    void faedenKommenAuchAufEinemAusgelastetenPcDran() throws Exception {
        // Unter Windows bekommt ein Faden mit weniger Vorrang als das Spiel sekundenlang gar keine Rechenzeit
        assertTrue(VideoUmwandler.ARBEIT.submit(() -> Thread.currentThread().getPriority()).get() > Thread.NORM_PRIORITY);
        assertTrue(VideoUmwandler.WECKER.submit(() -> Thread.currentThread().getPriority()).get() > Thread.NORM_PRIORITY);
    }

    @Test
    void tikToksTestvideoFuerHevcBleibtWieEsIst() {
        // Damit prüft TikTok, ob der Browser HEVC kann. Umgewandelt spielte es ab, und TikTok schickte danach HEVC statt H.264
        assertFalse(VideoUmwandler.kandidat("https://lf16-tiktok-web.tiktokcdn-us.com/obj/tiktok-web-tx/tiktok/webapp/main/webapp-desktop/playback1.mp4"));
        assertFalse(VideoUmwandler.kandidat("https://sf16-website-login.neutral.ttwstatic.com/obj/tiktok_web_static/tiktok/webapp/main/webapp-desktop/playback1.mp4"));
        assertTrue(VideoUmwandler.kandidat("https://example.com/playback1.mp4"));
    }

    @Test
    void bereiche() {
        assertArrayEquals(new long[] {0, 999}, VideoUmwandler.bereich("bytes=0-", 1000));
        assertArrayEquals(new long[] {100, 199}, VideoUmwandler.bereich("bytes=100-199", 1000));
        assertArrayEquals(new long[] {900, 999}, VideoUmwandler.bereich("bytes=-100", 1000));
        assertArrayEquals(new long[] {500, 999}, VideoUmwandler.bereich("bytes=500-5000", 1000));
        assertNull(VideoUmwandler.bereich("bytes=2000-", 1000));
        assertNull(VideoUmwandler.bereich("kaputt", 1000));
    }

    @Test
    void welcheVideosUmgewandeltWerden() {
        assertTrue(VideoUmwandler.umwandelnNoetig("stream #0:0[0x1](und): video: h264 (high) (avc1 / 0x31637661), yuv420p\nstream #0:1: audio: aac (lc)"));
        assertTrue(VideoUmwandler.umwandelnNoetig("stream #0:0: video: hevc (main)"));
        assertTrue(VideoUmwandler.umwandelnNoetig("stream #0:0: video: vp9\nstream #0:1: audio: aac (lc)"));
        assertFalse(VideoUmwandler.umwandelnNoetig("stream #0:0: video: vp9 (profile 0)\nstream #0:1: audio: opus"));
        assertFalse(VideoUmwandler.umwandelnNoetig("stream #0:0: video: av1 (main)"));
        assertFalse(VideoUmwandler.umwandelnNoetig(""));
    }

    @Test
    void nurPassendeAdressenWerdenAbgefangen() {
        assertTrue(VideoUmwandler.kandidat("https://v16-webapp-prime.tiktok.com/video/tos/useast2a/abc/?a=1988&expire=1"));
        assertTrue(VideoUmwandler.kandidat("https://v19.tiktokcdn-eu.com/obj/xyz"));
        assertTrue(VideoUmwandler.kandidat("http://127.0.0.1:8080/h264.mp4"));
        assertFalse(VideoUmwandler.kandidat("https://radio.example.com/live"));
        assertFalse(VideoUmwandler.kandidat("https://example.com/film.webm"));
        assertFalse(VideoUmwandler.kandidat("blob:https://www.tiktok.com/123"));
    }

    @Test
    void schluesselOhneAblaufendeSignatur() {
        assertEquals(VideoUmwandler.schluessel("https://v16.tiktok.com/video/a?expire=1&sig=x"),
                VideoUmwandler.schluessel("https://v16.tiktok.com/video/a?expire=2&sig=y"));
    }

    @Test
    void gleichesVideoTrotzNeuerSignaturImPfad() {
        // TikTok schreibt Signatur und Ablaufzeit in den Pfad, die Datei dahinter bleibt gleich
        assertEquals(VideoUmwandler.schluessel("https://v16m-webapp.tiktokcdn-us.com/285145a5/6b2d7188/video/tos/useast2a/ve-0068/oI6At/?a=1988"),
                VideoUmwandler.schluessel("https://v19-webapp-prime.tiktok.com/video/tos/useast2a/ve-0068/oI6At/?a=1&x=2"));
        assertNotEquals(VideoUmwandler.schluessel("https://v16.tiktok.com/video/tos/a/b/eins/"),
                VideoUmwandler.schluessel("https://v16.tiktok.com/video/tos/a/b/zwei/"));
    }

    @Test
    void abspielAdresseMitDateinummer() {
        // Hier steckt das Video in der Abfrage: Ohne sie käme für jedes Video dasselbe aus dem Zwischenspeicher
        String b = "https://www.tiktok.com/aweme/v1/play/?faid=1988&line=0&file_id=";
        assertNotEquals(VideoUmwandler.schluessel(b + "aaa&sig=1"), VideoUmwandler.schluessel(b + "bbb&sig=1"));
        assertEquals(VideoUmwandler.schluessel(b + "aaa&sig=1"), VideoUmwandler.schluessel(b + "aaa&sig=2"));
    }

    @Test
    void kleinesFfmpegPaketMitFesterPruefsumme() {
        Ffmpeg.Paket w = Ffmpeg.kleinesPaket("Windows 11", "amd64");
        assertEquals("ffmpeg-7.1.1-1.5.12-windows-x86_64.jar", w.name());
        assertEquals(64, w.sha256().length());
        assertEquals("ffmpeg-7.1.1-1.5.12-linux-x86_64.jar", Ffmpeg.kleinesPaket("Linux", "amd64").name());
        assertNull(Ffmpeg.kleinesPaket("Windows 11", "aarch64"));
        assertNull(Ffmpeg.kleinesPaket("Mac OS X", "aarch64"));
    }

    @Test
    void ffmpegPaketJeSystem() {
        assertEquals("ffmpeg-master-latest-win64-lgpl.zip", Ffmpeg.paketName("Windows 11", "amd64"));
        assertEquals("ffmpeg-master-latest-linux64-lgpl.tar.xz", Ffmpeg.paketName("Linux", "amd64"));
        assertEquals("ffmpeg-master-latest-linuxarm64-lgpl.tar.xz", Ffmpeg.paketName("Linux", "aarch64"));
        assertNull(Ffmpeg.paketName("Mac OS X", "aarch64"));
    }

    @Test
    void fuellungIstEinLeererBlockMitGenauDieserLaenge() {
        for (long laenge : new long[] {2, 3, 8, 9, 10, 300, 70_000, 20_000_000, 5_000_000_000L}) {
            byte[] b = VideoUmwandler.fuellung(laenge);
            assertEquals(0xEC, b[0] & 0xFF, "Kennung bei " + laenge);
            long inhalt = b.length == 2 ? b[1] & 0x7F : java.nio.ByteBuffer.wrap(b, 1, 8).getLong() & 0x00FF_FFFF_FFFF_FFFFL;
            assertEquals(b.length == 2 ? 0x80 : 0x01, b.length == 2 ? b[1] & 0x80 : b[1], "Längenmarke bei " + laenge);
            assertEquals(laenge, b.length + inhalt, "Länge " + laenge);
        }
        assertEquals(0, VideoUmwandler.fuellung(1).length);
        assertEquals(0, VideoUmwandler.fuellung(-5).length);
    }

    @Test
    void zusageReichtFuerDieHoechsteBitrate() {
        for (double s : new double[] {0.5, 15, 71.3, 600}) {
            assertTrue(VideoUmwandler.zusage(s) > s * (3_200_000 + 96_000) / 8);
        }
    }
}
