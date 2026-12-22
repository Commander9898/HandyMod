package de.ja45.handy.erweiterung.messenger.film;

/** 8×8-Kosinustransformation in ganzen Zahlen und Quantisierung (Zahlen wie bei HEVC, damit überall dasselbe herauskommt). */
final class Umformung {
    static final int[] ZICKZACK = new int[64];
    private static final int[] TEILEN = {26214, 23302, 20560, 18396, 16384, 14564};
    private static final int[] MAL = {40, 45, 51, 57, 64, 72};

    static {
        int i = 0;
        for (int s = 0; s < 15; s++) {
            for (int j = 0; j <= s; j++) {
                int x = s % 2 == 0 ? j : s - j;
                int y = s - x;
                if (x < 8 && y < 8) {
                    ZICKZACK[i++] = y * 8 + x;
                }
            }
        }
    }

    private Umformung() {
    }

    static void hin(int[] a, int[] t) {
        hin1(a, t, 2, 2);
        hin1(t, a, 9, 256);
    }

    private static void hin1(int[] s, int[] d, int shift, int add) {
        for (int i = 0; i < 8; i++) {
            int o = i * 8;
            int s0 = s[o];
            int s1 = s[o + 1];
            int s2 = s[o + 2];
            int s3 = s[o + 3];
            int s4 = s[o + 4];
            int s5 = s[o + 5];
            int s6 = s[o + 6];
            int s7 = s[o + 7];
            int e0 = s0 + s7;
            int e1 = s1 + s6;
            int e2 = s2 + s5;
            int e3 = s3 + s4;
            int o0 = s0 - s7;
            int o1 = s1 - s6;
            int o2 = s2 - s5;
            int o3 = s3 - s4;
            int g0 = e0 + e3;
            int g1 = e1 + e2;
            int u0 = e0 - e3;
            int u1 = e1 - e2;
            d[i] = 64 * (g0 + g1) + add >> shift;
            d[i + 32] = 64 * (g0 - g1) + add >> shift;
            d[i + 16] = 83 * u0 + 36 * u1 + add >> shift;
            d[i + 48] = 36 * u0 - 83 * u1 + add >> shift;
            d[i + 8] = 89 * o0 + 75 * o1 + 50 * o2 + 18 * o3 + add >> shift;
            d[i + 24] = 75 * o0 - 18 * o1 - 89 * o2 - 50 * o3 + add >> shift;
            d[i + 40] = 50 * o0 - 89 * o1 + 18 * o2 + 75 * o3 + add >> shift;
            d[i + 56] = 18 * o0 - 50 * o1 + 75 * o2 - 89 * o3 + add >> shift;
        }
    }

    static void zurueck(int[] a, int[] t) {
        zurueck1(a, t, 7, 64);
        zurueck1(t, a, 12, 2048);
    }

    private static void zurueck1(int[] s, int[] d, int shift, int add) {
        for (int i = 0; i < 8; i++) {
            int s1 = s[i + 8];
            int s2 = s[i + 16];
            int s3 = s[i + 24];
            int s4 = s[i + 32];
            int s5 = s[i + 40];
            int s6 = s[i + 48];
            int s7 = s[i + 56];
            int g0 = 64 * s[i];
            int o0 = 89 * s1 + 75 * s3 + 50 * s5 + 18 * s7;
            int o1 = 75 * s1 - 18 * s3 - 89 * s5 - 50 * s7;
            int o2 = 50 * s1 - 89 * s3 + 18 * s5 + 75 * s7;
            int o3 = 18 * s1 - 50 * s3 + 75 * s5 - 89 * s7;
            int u0 = 83 * s2 + 36 * s6;
            int u1 = 36 * s2 - 83 * s6;
            int v0 = g0 + 64 * s4 + add;
            int v1 = g0 - 64 * s4 + add;
            int e0 = v0 + u0;
            int e3 = v0 - u0;
            int e1 = v1 + u1;
            int e2 = v1 - u1;
            int o = i * 8;
            d[o] = klemmen(e0 + o0 >> shift);
            d[o + 1] = klemmen(e1 + o1 >> shift);
            d[o + 2] = klemmen(e2 + o2 >> shift);
            d[o + 3] = klemmen(e3 + o3 >> shift);
            d[o + 4] = klemmen(e3 - o3 >> shift);
            d[o + 5] = klemmen(e2 - o2 >> shift);
            d[o + 6] = klemmen(e1 - o1 >> shift);
            d[o + 7] = klemmen(e0 - o0 >> shift);
        }
    }

    private static int klemmen(int x) {
        return x < -32768 ? -32768 : x > 32767 ? 32767 : x;
    }

    /** Werte vergröbern; {@code rund} in 1/512 (171 = ein Drittel). Liefert, wie viele ungleich 0 sind. */
    static int vergroebern(int[] a, int[] w, int qp, int rund) {
        int m = TEILEN[qp % 6];
        int bits = 18 + qp / 6;
        int add = rund << bits - 9;
        int n = 0;
        for (int i = 0; i < 64; i++) {
            int x = a[i];
            int l = (int) (Math.abs(x) * (long) m + add >> bits);
            if (l != 0) {
                n++;
            }
            w[i] = x < 0 ? -l : l;
        }
        return n;
    }

    static void verfeinern(int[] w, int[] a, int qp) {
        int m = MAL[qp % 6] << qp / 6;
        for (int i = 0; i < 64; i++) {
            int x = w[i];
            a[i] = x == 0 ? 0 : klemmen(x * m + 2 >> 2);
        }
    }

    /** Schrittweite zu einem QP (für Ratensteuerung und Abwägungen). */
    static double schritt(int qp) {
        return Math.pow(2, (qp - 4) / 6.0);
    }

    static int farbQp(int qp) {
        return qp <= 30 ? qp : 30 + (qp - 30) * 2 / 3;
    }
}
