package de.ja45.handy.erweiterung.hand;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HandyLageTest {
    @Test
    void beimBedienenFlachSonstRaeumlich() {
        HandyLage l = new HandyLage();
        l.schritt(0.016f, false, 0, 0, 100);
        float[] oben = l.projektion(10, 20, 100, 200, true).punkt(-50, -100, 0);
        assertNotEquals(10f, oben[0], 0.5f, "schräg: Ecke verschoben");
        for (int i = 0; i < 120; i++) {
            l.schritt(0.016f, true, 0, 0, 100);
        }
        assertEquals(0f, l.schraeg(), 1e-3);
        HandyLage.Projektion flach = l.projektion(10, 20, 100, 200, true);
        float[] a = flach.punkt(-50, -100, 0);
        float[] b = flach.punkt(50, 100, 0);
        assertEquals(10f, a[0], 0.01f);
        assertEquals(20f, a[1], 0.01f);
        assertEquals(110f, b[0], 0.01f);
        assertEquals(220f, b[1], 0.01f, "flach = Tippflächen stimmen genau");
    }

    @Test
    void perspektive_abgewandteKanteKleiner() {
        HandyLage l = new HandyLage();
        l.schritt(0.016f, false, 0, 0, 100);
        HandyLage.Projektion p = l.projektion(0, 0, 100, 200, true);
        float linksH = p.punkt(-50, 100, 0)[1] - p.punkt(-50, -100, 0)[1];
        float rechtsH = p.punkt(50, 100, 0)[1] - p.punkt(50, -100, 0)[1];
        assertTrue(rechtsH < linksH, "links gehalten: rechte Kante ist weiter weg und kürzer");
        float obenB = p.punkt(50, -100, 0)[0] - p.punkt(-50, -100, 0)[0];
        float untenB = p.punkt(50, 100, 0)[0] - p.punkt(-50, 100, 0)[0];
        assertTrue(obenB < untenB, "oben nach hinten gekippt");
    }

    @Test
    void linksUndRechtsGespiegelt() {
        HandyLage l = new HandyLage();
        l.schritt(0.016f, false, 0, 0, 100);
        float[] a = l.projektion(0, 0, 100, 200, true).punkt(-50, -100, 0);
        float[] b = l.projektion(0, 0, 100, 200, false).punkt(50, -100, 0);
        assertEquals(50f - a[0], b[0] - 50f, 0.01f);
        assertEquals(a[1], b[1], 0.01f);
    }

    @Test
    void schwingtBeimUmsehenUndBeruhigtSich() {
        HandyLage l = new HandyLage();
        l.schritt(0.016f, false, 0, 0, 100);
        float ruhe = l.projektion(0, 0, 100, 200, true).punkt(0, 0, 0)[0];
        l.schritt(0.016f, false, 30, 0, 100);
        float bewegt = l.projektion(0, 0, 100, 200, true).punkt(0, 0, 0)[0];
        assertTrue(Math.abs(bewegt - ruhe) > 3f, "hängt beim schnellen Umsehen hinterher");
        for (int i = 0; i < 200; i++) {
            l.schritt(0.016f, false, 30, 0, 100);
        }
        assertEquals(ruhe, l.projektion(0, 0, 100, 200, true).punkt(0, 0, 0)[0], 1.5f, "schwingt zurück");
    }
}
