package de.ja45.handy.erweiterung.spotify;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SpotifyStandTest {
    @Test
    void fenstertitelWindows() {
        SpotifyStand s = SpotifyStand.ausFenstertitel("Daft Punk - One More Time - Radio Edit", null, 0);
        assertEquals("Daft Punk", s.kuenstler());
        assertEquals("One More Time - Radio Edit", s.titel());
        assertTrue(s.spielt());
        SpotifyStand p = SpotifyStand.ausFenstertitel("Spotify Premium", s, 5);
        assertEquals("One More Time - Radio Edit", p.titel());
        assertFalse(p.spielt());
        assertFalse(SpotifyStand.ausFenstertitel("Spotify", null, 0).hatLied());
        assertNull(SpotifyStand.ausFenstertitel(null, null, 0));
    }

    @Test
    void playerctlZeile() {
        SpotifyStand s = SpotifyStand.ausPlayerctl("Playing\tLinkin Park\tNumb\tMeteora\t185000000\t62500000\thttps://i.scdn.co/image/abc", 1000);
        assertEquals("Numb", s.titel());
        assertEquals("Linkin Park", s.kuenstler());
        assertEquals("Meteora", s.album());
        assertEquals(185000, s.laengeMs());
        assertEquals(62500, s.positionMs());
        assertEquals(64500, s.positionJetzt(3000));
        assertEquals("https://i.scdn.co/image/abc", s.coverUrl());
        SpotifyStand p = SpotifyStand.ausPlayerctl("Paused\tA\tB\t\t\t\t", 0);
        assertFalse(p.spielt());
        assertNull(p.coverUrl());
        assertEquals(-1, p.laengeMs());
        assertNull(SpotifyStand.ausPlayerctl("Stopped\t\t\t\t\t\t", 0));
        assertNull(SpotifyStand.ausPlayerctl("kaputt", 0));
        assertEquals(1500, SpotifyStand.ausPlayerctl("Playing\tA\tB\tC\t1500000,0\t0\t", 0).laengeMs());
    }

    @Test
    void dbusAntwort() {
        String meta = """
                method return time=1 sender=:1.2 -> destination=:1.3 serial=4 reply_serial=2
                   variant       array [
                         dict entry(
                            string "mpris:length"
                            variant                   uint64 200000000
                         )
                         dict entry(
                            string "mpris:artUrl"
                            variant                   string "https://i.scdn.co/image/xyz"
                         )
                         dict entry(
                            string "xesam:album"
                            variant                   string "Album X"
                         )
                         dict entry(
                            string "xesam:artist"
                            variant                   array [
                                  string "Künstlerin"
                               ]
                         )
                         dict entry(
                            string "xesam:title"
                            variant                   string "Lied Y"
                         )
                      ]
                """;
        SpotifyStand s = SpotifyQuelle.ausDbus(meta, "   variant       string \"Paused\"", "   variant       int64 30000000", 0);
        assertEquals("Lied Y", s.titel());
        assertEquals("Künstlerin", s.kuenstler());
        assertEquals("Album X", s.album());
        assertEquals(200000, s.laengeMs());
        assertEquals(30000, s.positionMs());
        assertFalse(s.spielt());
        assertEquals("https://i.scdn.co/image/xyz", s.coverUrl());
    }
}
