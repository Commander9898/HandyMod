package de.ja45.handy.erweiterung.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class KleineSchriftTest {
    @Test
    void grossGenugBleibtUnveraendert() {
        assertEquals(0.7f, KleineSchrift.skala(0.7f, 2.0));
        assertEquals(0.5f, KleineSchrift.skala(0.5f, 2.0));
        assertEquals(1.5f, KleineSchrift.skala(1.5f, 0.8));
    }

    @Test
    void zuKleinWirdEinPixelProSchriftpixel() {
        float f = KleineSchrift.skala(0.7f, 1.25);
        assertEquals(0.8f, f, 1e-6);
        assertTrue(f * 1.25 >= 0.999);
    }

    @Test
    void platzBleibtGleichBreit() {
        // 100 Schrift-Pixel bei 0,7 sind 70 Einheiten; bei 0,8 passen dort nur 87 Schrift-Pixel hin
        assertEquals(87, KleineSchrift.platz(100, 0.7f, 0.8f));
        assertEquals(100, KleineSchrift.platz(100, 0.7f, 0.7f));
    }

    @Test
    void ganzeWoerterBleibenGanz() {
        java.util.function.BiFunction<String, Integer, String> kuerzen = (t, b) -> t.substring(0, Math.min(t.length(), b)) + "…";
        assertEquals("16:41", KleineSchrift.passend("16:41", 25, 0.7f, 0.8f, kuerzen));
        assertEquals("Nele", KleineSchrift.passend("Nele", 20, 0.7f, 0.8f, kuerzen));
    }

    @Test
    void schonGekuerztesBleibtInSeinerBreite() {
        java.util.List<Integer> breiten = new java.util.ArrayList<>();
        java.util.function.BiFunction<String, Integer, String> kuerzen = (t, b) -> {
            breiten.add(b);
            return "x…";
        };
        assertEquals("x…", KleineSchrift.passend("Minecraft W…", 60, 0.7f, 0.8f, kuerzen));
        assertEquals(52, breiten.get(0));
        // ohne Vergrößerung bleibt alles, wie es ist
        assertEquals("Minecraft W…", KleineSchrift.passend("Minecraft W…", 60, 0.7f, 0.7f, kuerzen));
    }
}
