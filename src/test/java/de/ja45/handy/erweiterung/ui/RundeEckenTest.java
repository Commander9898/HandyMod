package de.ja45.handy.erweiterung.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RundeEckenTest {
    /** Wie oft jede Pixelzeile bemalt wird – genau so, wie der Mixin zeichnet. */
    private static int[] zeilen(float r, float b, float h, double s) {
        int pb = (int) Math.round(b * s);
        int ph = (int) Math.round(h * s);
        int pr = RundeEcken.radius(r, b, h, s, pb, ph);
        int[] n = new int[ph];
        if (pr <= 0) {
            for (int i = 0; i < ph; i++) {
                n[i]++;
            }
            return n;
        }
        for (int i = pr; i < ph - pr; i++) {
            n[i]++;
        }
        for (int i = 0; i < pr; i++) {
            n[i]++;
            n[ph - 1 - i]++;
        }
        return n;
    }

    @Test
    void jedeZeileGenauEinmal() {
        for (double s : new double[] {1, 1.25, 1.5, 2, 2.5, 3, 4.5}) {
            for (float h = 1; h <= 30; h += 0.5f) {
                for (float r : new float[] {0, 2, 4, h / 2f, 12, 100}) {
                    int[] n = zeilen(r, 60, h, s);
                    for (int i = 0; i < n.length; i++) {
                        assertEquals(1, n[i], "Zeile " + i + " bei h=" + h + " r=" + r + " s=" + s);
                    }
                }
            }
        }
    }

    @Test
    void pilleBeiEinhalbfacherGroesse() {
        // Die Pille „Neu“ ist 14 hoch mit Radius 7; bei 1,5 sind das 21 Pixel – früher Radius 11.
        assertEquals(10, RundeEcken.radius(7, 30, 14, 1.5, 45, 21));
    }

    @Test
    void schmaleFlaecheBegrenztDenRadius() {
        assertEquals(1, RundeEcken.radius(12, 3, 40, 1, 3, 40));
    }
}
