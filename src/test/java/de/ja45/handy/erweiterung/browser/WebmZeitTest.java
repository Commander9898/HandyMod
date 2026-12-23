package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.util.Random;
import org.junit.jupiter.api.Test;

class WebmZeitTest {
    private static void element(ByteArrayOutputStream aus, long id, byte[] inhalt, boolean offen) {
        for (int i = 3; i >= 0; i--) {
            int b = (int) (id >> i * 8) & 0xFF;
            if (b != 0 || id >> i * 8 != 0) {
                aus.write(b);
            }
        }
        aus.write(offen ? 0x01 : 0x08); // Länge in 8 oder 5 Bytes
        int n = offen ? 7 : 4;
        for (int i = n - 1; i >= 0; i--) {
            aus.write(offen ? 0xFF : (int) ((long) inhalt.length >> i * 8) & 0xFF);
        }
        aus.writeBytes(inhalt);
    }

    private static byte[] block(int abstand, int groesse) {
        byte[] b = new byte[4 + groesse];
        b[0] = (byte) 0x81;
        b[1] = (byte) (abstand >> 8);
        b[2] = (byte) abstand;
        java.util.Arrays.fill(b, 4, b.length, (byte) 0x1F); // sieht aus wie ein Cluster-Anfang, ist aber Bild
        return b;
    }

    private static byte[] beispiel(boolean offen, int... abstaende) {
        ByteArrayOutputStream innen = new ByteArrayOutputStream();
        element(innen, 0x1549A966L, new byte[40], false); // Info
        element(innen, 0x1654AE6BL, new byte[90], false); // Tracks
        for (int c = 0; c < 5; c++) {
            ByteArrayOutputStream cluster = new ByteArrayOutputStream();
            int ms = 70_000 + c * 200;
            element(cluster, 0xE7, new byte[] {(byte) (ms >> 16), (byte) (ms >> 8), (byte) ms}, false);
            for (int i = 0; i < abstaende.length; i++) {
                if (i == 2) { // wie ffmpeg den letzten Ton schreibt
                    ByteArrayOutputStream gruppe = new ByteArrayOutputStream();
                    element(gruppe, 0xA1, block(abstaende[i], 500 + i), false);
                    element(gruppe, 0x75A2, new byte[3], false);
                    element(cluster, 0xA0, gruppe.toByteArray(), false);
                    continue;
                }
                element(cluster, 0xA3, block(abstaende[i], 500 + i), false);
            }
            element(innen, 0x1F43B675L, cluster.toByteArray(), offen);
        }
        ByteArrayOutputStream aus = new ByteArrayOutputStream();
        element(aus, 0x1A45DFA3L, new byte[31], false);
        element(aus, 0x18538067L, innen.toByteArray(), true);
        return aus.toByteArray();
    }

    /** Schickt alles in Happen durch, so wie es beim Lesen von ffmpeg geschieht. */
    private static byte[] durch(WebmZeit z, byte[] d, Random zufall, int hoechstens) {
        ByteArrayOutputStream aus = new ByteArrayOutputStream();
        byte[] puffer = new byte[hoechstens + 64];
        int n = 0;
        for (int p = 0; p < d.length;) {
            int k = Math.min(d.length - p, 1 + zufall.nextInt(hoechstens));
            System.arraycopy(d, p, puffer, n, k);
            p += k;
            n += k;
            int fertig = z.dazu(puffer, n);
            aus.write(puffer, 0, fertig);
            n -= fertig;
            assertTrue(n < 24, "hält zu viel zurück");
            System.arraycopy(puffer, fertig, puffer, 0, n);
        }
        aus.write(puffer, 0, n);
        return aus.toByteArray();
    }

    @Test
    void liestDieLetzteZeitBeiJederStueckelung() {
        Random zufall = new Random(3);
        for (boolean offen : new boolean[] {false, true}) {
            byte[] d = beispiel(offen, 0, 33, 66, 99, 132, 165);
            for (int versuch = 0; versuch < 30; versuch++) {
                WebmZeit z = new WebmZeit();
                assertTrue(Double.isNaN(z.bis()));
                assertArrayEquals(d, durch(z, d, zufall, versuch < 5 ? 3 : 900), "darf nichts ändern");
                assertEquals(70.8 + 5 * 0.033, z.bis(), 1e-9);
                assertEquals(5, z.cluster());
                assertEquals(0, z.rueckwaerts());
            }
        }
    }

    @Test
    void kleineRuecksprungeWerdenGeglaettet() {
        byte[] schief = beispiel(true, -1, 21, 41, 40, 61, 81, 80, 101);
        byte[] glatt = beispiel(true, 0, 21, 41, 41, 61, 81, 81, 101);
        Random zufall = new Random(5);
        for (int versuch = 0; versuch < 30; versuch++) {
            WebmZeit z = new WebmZeit();
            assertArrayEquals(glatt, durch(z, schief, zufall, versuch < 5 ? 3 : 900));
            assertEquals(0, z.rueckwaerts());
        }
        // Große Sprünge sind ein anderer Fehler und sollen auffallen
        WebmZeit z = new WebmZeit();
        byte[] kaputt = beispiel(true, 0, 160, 20);
        assertArrayEquals(kaputt, durch(z, kaputt, zufall, 900));
        assertEquals(5, z.rueckwaerts());
    }
}
