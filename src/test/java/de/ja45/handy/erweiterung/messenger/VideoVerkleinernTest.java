package de.ja45.handy.erweiterung.messenger;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class VideoVerkleinernTest {
    /** 4×4 RGBA, OpenGL-Reihenfolge (unterste Zeile zuerst): unten rot, oben blau. */
    private static byte[] bild() {
        byte[] b = new byte[4 * 4 * 4];
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                int i = (y * 4 + x) * 4;
                boolean unten = y < 2; // erste Zeilen im Speicher = unten im Bild
                b[i] = (byte) (unten ? 255 : 0);
                b[i + 2] = (byte) (unten ? 0 : 255);
                b[i + 3] = (byte) 255;
            }
        }
        return b;
    }

    @Test
    void drehtUmUndMittelt() {
        int[] aus = Video.verkleinern(bild(), 4, 4, 2, 2);
        assertEquals(0xFF0000FF, aus[0], "oben links blau");
        assertEquals(0xFF0000FF, aus[1]);
        assertEquals(0xFFFF0000, aus[2], "unten rot");
        int[] eins = Video.verkleinern(bild(), 4, 4, 1, 1);
        assertEquals(0xFF7F007F, eins[0], "Mittelwert aus allen Punkten");
    }

    @Test
    void stufenSindHochformat() {
        for (int[] s : Video.STUFEN) {
            assertEquals(9f / 16f, s[0] / (float) s[1], 0.001f);
        }
    }
}
