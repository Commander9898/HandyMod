package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VideoUmwandlerTest {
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
