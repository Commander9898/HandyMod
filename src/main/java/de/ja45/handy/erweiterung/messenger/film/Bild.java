package de.ja45.handy.erweiterung.messenger.film;

/**
 * Ein Videobild in Helligkeit (Y) und zwei halb so großen Farbflächen (U, V), mit Rand ringsum, damit sich Blöcke auch
 * von außerhalb des Bildes holen lassen. Dazu drei Zwischenflächen auf halben Pixeln für feine Bewegungen.
 */
final class Bild {
    static final int RAND = 32;
    static final int RAND_F = 16;
    /** So weit außerhalb darf ein Block höchstens beginnen (Pixel). */
    static final int AUSSEN = 24;

    final int b;
    final int h;
    /** Zeilenlänge der Y-Fläche und der Farbflächen. */
    final int ys;
    final int fs;
    final byte[] y;
    final byte[] u;
    final byte[] v;
    /** Um einen halben Pixel nach rechts, nach unten, beides. */
    byte[] yr;
    byte[] yu;
    byte[] ym;

    Bild(int b, int h) {
        this.b = b;
        this.h = h;
        ys = b + 2 * RAND;
        fs = b / 2 + 2 * RAND_F;
        y = new byte[ys * (h + 2 * RAND)];
        u = new byte[fs * (h / 2 + 2 * RAND_F)];
        v = new byte[u.length];
    }

    int yo(int x, int zeile) {
        return (zeile + RAND) * ys + RAND + x;
    }

    int fo(int x, int zeile) {
        return (zeile + RAND_F) * fs + RAND_F + x;
    }

    /** Ränder mit den äußersten Pixeln füllen und die Zwischenflächen berechnen – danach taugt das Bild als Vorlage. */
    void vorlage() {
        rand(y, b, h, ys, RAND);
        rand(u, b / 2, h / 2, fs, RAND_F);
        rand(v, b / 2, h / 2, fs, RAND_F);
        if (yr == null) {
            yr = new byte[y.length];
            yu = new byte[y.length];
            ym = new byte[y.length];
        }
        final int unten = h + 26;
        final int teile = Parallel.THREADS * 2;
        final int hoehe = unten + 26;
        Parallel.tun(teile, t -> zwischen(-26 + hoehe * t / teile, -26 + hoehe * (t + 1) / teile));
    }

    private void zwischen(int von, int bis) {
        final int s = ys;
        final int n = b + 52;
        // Sechs Zeilen als ganze Zahlen vorhalten (zwei darüber, drei darunter); Java rechnet so mehrere Pixel zugleich
        int[][] z = new int[6][n + 5];
        for (int i = 0; i < 5; i++) {
            holen(y, (von - 2 + i + RAND) * s + RAND - 28, z[i + 1]);
        }
        int[] senk = new int[n + 5];
        int[] waag = new int[n];
        for (int zeile = von; zeile < bis; zeile++) {
            int[] erste = z[0];
            System.arraycopy(z, 1, z, 0, 5);
            z[5] = erste;
            holen(y, (zeile + 3 + RAND) * s + RAND - 28, erste);
            int o = (zeile + RAND) * s + RAND - 26;
            filtern(z[2], waag, n);
            runden(waag, yr, o, n, 16, 5);
            senkrecht(z[0], z[1], z[2], z[3], z[4], z[5], senk);
            for (int x = 0; x < n; x++) {
                int w = senk[x + 2] + 16 >> 5;
                yu[o + x] = (byte) Math.min(255, Math.max(0, w));
            }
            filtern(senk, waag, n);
            runden(waag, ym, o, n, 512, 10);
        }
    }

    private static void holen(byte[] q, int o, int[] z) {
        for (int x = 0; x < z.length; x++) {
            z[x] = q[o + x] & 255;
        }
    }

    private static void filtern(int[] q, int[] z, int n) {
        for (int x = 0; x < n; x++) {
            z[x] = (q[x + 2] + q[x + 3]) * 20 - (q[x + 1] + q[x + 4]) * 5 + q[x] + q[x + 5];
        }
    }

    private static void senkrecht(int[] a, int[] b, int[] c, int[] d, int[] e, int[] f, int[] z) {
        for (int x = 0; x < z.length; x++) {
            z[x] = (c[x] + d[x]) * 20 - (b[x] + e[x]) * 5 + a[x] + f[x];
        }
    }

    private static void runden(int[] q, byte[] z, int o, int n, int dazu, int stellen) {
        for (int x = 0; x < n; x++) {
            z[o + x] = (byte) Math.min(255, Math.max(0, q[x] + dazu >> stellen));
        }
    }

    private static void rand(byte[] p, int b, int h, int s, int r) {
        for (int z = 0; z < h; z++) {
            int o = (z + r) * s;
            java.util.Arrays.fill(p, o, o + r, p[o + r]);
            java.util.Arrays.fill(p, o + r + b, o + s, p[o + r + b - 1]);
        }
        for (int z = 0; z < r; z++) {
            System.arraycopy(p, r * s, p, z * s, s);
            System.arraycopy(p, (r + h - 1) * s, p, (r + h + z) * s, s);
        }
    }
}
