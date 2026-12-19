package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    void ffmpegPaketJeSystem() {
        assertEquals("ffmpeg-master-latest-win64-lgpl.zip", Ffmpeg.paketName("Windows 11", "amd64"));
        assertEquals("ffmpeg-master-latest-linux64-lgpl.tar.xz", Ffmpeg.paketName("Linux", "amd64"));
        assertEquals("ffmpeg-master-latest-linuxarm64-lgpl.tar.xz", Ffmpeg.paketName("Linux", "aarch64"));
        assertNull(Ffmpeg.paketName("Mac OS X", "aarch64"));
    }
}
