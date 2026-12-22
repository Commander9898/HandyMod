package de.ja45.handy.erweiterung.messenger.film;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class CodecTest {
    private static final int W = 480;
    private static final int H = 860;

    /** Minecraft-artiges Bild: grobe Pixel-Textur, die sich verschiebt, davor ein Kopf. */
    static byte[] szene(double x, double y) {
        byte[] d = new byte[W * H * 4];
        for (int z = 0; z < H; z++) {
            for (int s = 0; s < W; s++) {
                int a = (int) Math.floor((s + x) / 6);
                int b = (int) Math.floor((z + y) / 6);
                int r = new Random(a * 7919L + b * 104729L).nextInt(60);
                int rot = 90 + r;
                int gruen = 130 + r;
                int blau = 60 + r / 2;
                if (s > 150 && s < 330 && z > 300 && z < 520) {
                    rot = 170;
                    gruen = 120;
                    blau = 90;
                    if (z > 380 && z < 400 && (s > 180 && s < 220 || s > 260 && s < 300)) {
                        rot = gruen = blau = 250;
                    }
                }
                int o = ((H - 1 - z) * W + s) * 4;
                d[o] = (byte) rot;
                d[o + 1] = (byte) gruen;
                d[o + 2] = (byte) blau;
                d[o + 3] = -1;
            }
        }
        return d;
    }

    private static double psnr(byte[] quelle, int zb, int zh, int[] bild) {
        Bild ref = new Bild(zb, zh);
        Farben.vonRgba(quelle, W, H, ref);
        int[] soll = new int[zb * zh];
        Farben.zuAbgr(ref, soll);
        double e = 0;
        for (int i = 0; i < soll.length; i++) {
            for (int k = 0; k < 24; k += 8) {
                int d = (soll[i] >> k & 255) - (bild[i] >> k & 255);
                e += d * d;
            }
        }
        return 10 * Math.log10(65025 / Math.max(0.001, e / soll.length / 3));
    }

    @Test
    void empfaengerSiehtGenauDasBildDesSenders() {
        Kodierer k = new Kodierer();
        Dekodierer d = new Dekodierer();
        int[] a = new int[432 * 768];
        int[] b = new int[432 * 768];
        long bytes = 0;
        double schlecht = 99;
        for (int i = 0; i < 40; i++) {
            // schwenken, schnell schwenken, stehen
            byte[] q = szene(i < 12 ? i * 2.3 : i < 24 ? 27 + (i - 12) * 31 : 400, i < 24 ? i * 1.1 : 26);
            byte[] f = k.bild(q, W, H, 432, 768, false, 1_000_000 / 30);
            assertTrue(d.bild(f), "Bild " + i);
            k.abgr(a);
            d.abgr(b);
            assertArrayEquals(a, b, "Bild " + i + " ungleich");
            if (i > 5) {
                schlecht = Math.min(schlecht, psnr(q, 432, 768, b));
                bytes += f.length;
            }
        }
        assertTrue(schlecht > 27, "schlechtestes Bild nur " + schlecht + " dB");
        double kbit = bytes * 8 * 30 / 34.0 / 1000;
        assertTrue(kbit < 1300, "zu viele Daten: " + kbit + " kbit/s");
    }

    @Test
    void stillstandKostetFastNichts() {
        Kodierer k = new Kodierer();
        byte[] q = szene(0, 0);
        byte[] f = null;
        for (int i = 0; i < 25; i++) {
            f = k.bild(q, W, H, 432, 768, false, 1_000_000 / 30);
        }
        assertTrue(f.length < 200, "Standbild braucht " + f.length + " Bytes");
    }

    @Test
    void groesseWechseltMittendrin() {
        Kodierer k = new Kodierer();
        Dekodierer d = new Dekodierer();
        int[][] g = {{288, 512}, {432, 768}, {144, 256}, {432, 768}};
        for (int i = 0; i < 12; i++) {
            int[] x = g[i / 3];
            byte[] f = k.bild(szene(i * 3, 0), W, H, x[0], x[1], false, 30_000);
            assertTrue(d.bild(f));
            assertTrue(Dekodierer.vollbild(f) == (i % 3 == 0));
            assertTrue(d.breite() == x[0] && d.hoehe() == x[1]);
        }
    }

    @Test
    void fehlendesBildBrauchtVollbild() {
        Kodierer k = new Kodierer();
        Dekodierer d = new Dekodierer();
        assertFalse(d.bild(new byte[0]));
        byte[] erstes = k.bild(szene(0, 0), W, H, 288, 512, false, 30_000);
        assertTrue(d.bild(erstes));
        k.bild(szene(5, 0), W, H, 288, 512, false, 30_000); // geht verloren
        assertFalse(d.bild(k.bild(szene(10, 0), W, H, 288, 512, false, 30_000)));
        assertFalse(d.bild(k.bild(szene(15, 0), W, H, 288, 512, false, 30_000)));
        assertTrue(d.bild(k.bild(szene(20, 0), W, H, 288, 512, true, 30_000)));
        assertTrue(d.bild(k.bild(szene(25, 0), W, H, 288, 512, false, 30_000)));
    }

    @Test
    void kaputteDatenStuerzenNichtAb() {
        Random z = new Random(5);
        Kodierer k = new Kodierer();
        byte[] voll = k.bild(szene(0, 0), W, H, 288, 512, false, 30_000);
        byte[] folge = k.bild(szene(7, 3), W, H, 288, 512, false, 30_000);
        for (int i = 0; i < 300; i++) {
            Dekodierer d = new Dekodierer();
            byte[] a = voll.clone();
            byte[] b = folge.clone();
            for (int j = 0; j < 1 + z.nextInt(6); j++) {
                (z.nextBoolean() ? a : b)[z.nextInt(Math.min(a.length, b.length))] = (byte) z.nextInt();
            }
            d.bild(a);
            d.bild(b);
            byte[] c = new byte[z.nextInt(200)];
            z.nextBytes(c);
            d.bild(c);
        }
    }

    @Test
    void datenrateWirdEingehalten() {
        for (int kbit : new int[] {300, 900, 2500}) {
            Kodierer k = new Kodierer();
            long bytes = 0;
            int groesstes = 0;
            for (int i = 0; i < 60; i++) {
                byte[] f = k.bild(szene(i * 7.7, Math.sin(i / 5.0) * 40), W, H, 432, 768, false, kbit * 1000 / 30);
                if (i >= 15) {
                    bytes += f.length;
                    groesstes = Math.max(groesstes, f.length);
                }
            }
            double ist = bytes * 8 * 30 / 45.0 / 1000;
            assertTrue(ist < kbit * 1.25, kbit + " kbit/s gewünscht, " + ist + " geworden");
            assertTrue(groesstes * 8 < kbit * 1000 / 30 * 4, "einzelnes Bild zu groß: " + groesstes);
        }
    }
}
