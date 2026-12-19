package de.ja45.handy.erweiterung.hand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HandyUmrissTest {
    private static final float B = 100, H = 216, R = 15;

    @Test
    void eckpunktWirdAufDieRundungGeschoben() {
        float[] p = HandHalter.inUmriss(-B / 2, -H / 2, B, H, R);
        double d = Math.hypot(p[0] - (-B / 2 + R), p[1] - (-H / 2 + R));
        assertEquals(R, d, 1e-3);
    }

    @Test
    void punkteImInnerenUndAnDenKantenBleiben() {
        float[] mitte = HandHalter.inUmriss(3, -7, B, H, R);
        assertEquals(3, mitte[0], 1e-6);
        assertEquals(-7, mitte[1], 1e-6);
        float[] kante = HandHalter.inUmriss(B / 2, 0, B, H, R);
        assertEquals(B / 2, kante[0], 1e-6);
    }

    @Test
    void keinGitterpunktLiegtAusserhalbDesGehaeuses() {
        for (float x : HandHalter.teilung(B, R, 10)) {
            for (float y : HandHalter.teilung(H, R, 20)) {
                float[] p = HandHalter.inUmriss(x - B / 2, y - H / 2, B, H, R);
                float dx = Math.max(0, Math.abs(p[0]) - (B / 2 - R));
                float dy = Math.max(0, Math.abs(p[1]) - (H / 2 - R));
                assertTrue(Math.hypot(dx, dy) <= R + 1e-3, "Punkt ragt heraus: " + p[0] + "," + p[1]);
            }
        }
    }
}
