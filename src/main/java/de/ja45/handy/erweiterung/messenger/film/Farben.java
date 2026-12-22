package de.ja45.handy.erweiterung.messenger.film;

/** Umrechnen zwischen Bildschirmfarben und Helligkeit/Farbe (BT.601, voller Bereich) samt sauberem Verkleinern. */
final class Farben {
    private Farben() {
    }

    /** Gewichte fürs Verkleinern: welche Quellpunkte wie stark (Summe 256) in einen Zielpunkt eingehen. */
    private static final class Gewichte {
        final int[] ab;
        final int[] anzahl;
        final int[] g;
        final int je;

        Gewichte(int quelle, int ziel) {
            je = (int) Math.ceil(quelle / (double) ziel) + 2;
            ab = new int[ziel];
            anzahl = new int[ziel];
            g = new int[ziel * je];
            double f = quelle / (double) ziel;
            for (int i = 0; i < ziel; i++) {
                double a = i * f;
                double e = (i + 1) * f;
                int i0 = (int) Math.floor(a);
                int i1 = Math.min(quelle, (int) Math.ceil(e - 1e-9));
                ab[i] = i0;
                anzahl[i] = i1 - i0;
                int summe = 0;
                int groesste = 0;
                for (int k = i0; k < i1; k++) {
                    int w = (int) Math.round((Math.min(e, k + 1) - Math.max(a, k)) / f * 256);
                    g[i * je + k - i0] = w;
                    summe += w;
                    if (w > g[i * je + groesste]) {
                        groesste = k - i0;
                    }
                }
                g[i * je + groesste] += 256 - summe;
            }
        }
    }

    private static volatile Gewichte letzteX;
    private static volatile Gewichte letzteY;
    private static volatile int[] letzteMasse = new int[4];

    /**
     * RGBA-Bytes ({@code w}×{@code h}, unterste Zeile zuerst wie bei OpenGL) flächentreu auf die Größe von {@code z}
     * verkleinern und umrechnen.
     */
    static void vonRgba(byte[] rgba, int w, int h, Bild z) {
        if (w == z.b && h == z.h) {
            gleichGross(rgba, z);
            return;
        }
        int[] masse = letzteMasse;
        Gewichte gx = letzteX;
        Gewichte gy = letzteY;
        if (gx == null || masse[0] != w || masse[1] != h || masse[2] != z.b || masse[3] != z.h) {
            gx = new Gewichte(w, z.b);
            gy = new Gewichte(h, z.h);
            letzteX = gx;
            letzteY = gy;
            letzteMasse = new int[] {w, h, z.b, z.h};
        }
        final Gewichte fx = gx;
        final Gewichte fy = gy;
        final int teile = Math.min(z.h / 2, Parallel.THREADS * 2);
        Parallel.tun(teile, t -> {
            int b = z.b;
            // Rot, Grün und Blau getrennt: so kann Java mehrere Pixel auf einmal rechnen
            int[] r = new int[b];
            int[] g = new int[b];
            int[] bl = new int[b];
            int[] fr = new int[b / 2];
            int[] fg = new int[b / 2];
            int[] fb = new int[b / 2];
            for (int y = z.h / 2 * t / teile * 2; y < z.h / 2 * (t + 1) / teile * 2; y++) {
                java.util.Arrays.fill(r, 128);
                java.util.Arrays.fill(g, 128);
                java.util.Arrays.fill(bl, 128);
                for (int k = 0; k < fy.anzahl[y]; k++) {
                    int gw = fy.g[y * fy.je + k];
                    if (gw > 0) {
                        zeile(rgba, (h - 1 - fy.ab[y] - k) * w * 4, fx, gw, r, g, bl);
                    }
                }
                zeileFertig(z, y, r, g, bl, fr, fg, fb);
            }
        });
    }

    /** Schon passend (von der Grafikkarte verkleinert): nur umrechnen. */
    private static void gleichGross(byte[] q, Bild z) {
        final int teile = Math.min(z.h / 2, Parallel.THREADS * 2);
        Parallel.tun(teile, t -> {
            int b = z.b;
            int[] r = new int[b];
            int[] g = new int[b];
            int[] bl = new int[b];
            int[] fr = new int[b / 2];
            int[] fg = new int[b / 2];
            int[] fb = new int[b / 2];
            for (int y = z.h / 2 * t / teile * 2; y < z.h / 2 * (t + 1) / teile * 2; y++) {
                int o = (z.h - 1 - y) * b * 4;
                for (int x = 0; x < b; x++) {
                    r[x] = (q[o + x * 4] & 255) << 8;
                    g[x] = (q[o + x * 4 + 1] & 255) << 8;
                    bl[x] = (q[o + x * 4 + 2] & 255) << 8;
                }
                zeileFertig(z, y, r, g, bl, fr, fg, fb);
            }
        });
    }

    private static void zeileFertig(Bild z, int y, int[] r, int[] g, int[] bl, int[] fr, int[] fg, int[] fb) {
        hell(r, g, bl, z.y, z.yo(0, y), z.b);
        boolean zweite = (y & 1) == 1;
        halb(r, fr, zweite);
        halb(g, fg, zweite);
        halb(bl, fb, zweite);
        if (zweite) {
            farbe(fr, fg, fb, z.u, -43, -85, 128, z.fo(0, y >> 1));
            farbe(fr, fg, fb, z.v, 128, -107, -21, z.fo(0, y >> 1));
        }
    }

    /** Eine Quellzeile, waagrecht verkleinert, mit Gewicht {@code gw} aufaddieren (Ergebnis × 256). */
    private static void zeile(byte[] q, int o, Gewichte f, int gw, int[] zr, int[] zg, int[] zb) {
        final int[] gewicht = f.g;
        for (int x = 0; x < zr.length; x++) {
            int r = 128;
            int g = 128;
            int b = 128;
            int i = o + f.ab[x] * 4;
            int gi = x * f.je;
            int ende = gi + f.anzahl[x];
            for (; gi < ende; gi++) {
                int w = gewicht[gi];
                r += (q[i] & 255) * w;
                g += (q[i + 1] & 255) * w;
                b += (q[i + 2] & 255) * w;
                i += 4;
            }
            zr[x] += (r >> 8) * gw;
            zg[x] += (g >> 8) * gw;
            zb[x] += (b >> 8) * gw;
        }
    }

    private static void hell(int[] r, int[] g, int[] b, byte[] y, int o, int n) {
        for (int x = 0; x < n; x++) {
            y[o + x] = (byte) (77 * (r[x] >> 8) + 150 * (g[x] >> 8) + 29 * (b[x] >> 8) + 128 >> 8);
        }
    }

    private static void halb(int[] q, int[] z, boolean dazu) {
        for (int x = 0; x < z.length; x++) {
            int w = (q[2 * x] >> 8) + (q[2 * x + 1] >> 8);
            z[x] = dazu ? z[x] + w : w;
        }
    }

    private static void farbe(int[] r, int[] g, int[] b, byte[] z, int gr, int gg, int gb, int o) {
        for (int x = 0; x < r.length; x++) {
            int w = (gr * r[x] + gg * g[x] + gb * b[x] + 512 >> 10) + 128;
            z[o + x] = (byte) Math.min(255, Math.max(0, w));
        }
    }

    /** ABGR-Pixel (oberste Zeile zuerst). */
    static void zuAbgr(Bild q, int[] aus) {
        final int teile = Parallel.THREADS;
        Parallel.tun(teile, t -> {
            int[] l = new int[q.b];
            int[] u = new int[q.b];
            int[] v = new int[q.b];
            for (int y = q.h * t / teile; y < q.h * (t + 1) / teile; y++) {
                int yo = q.yo(0, y);
                int fo = q.fo(0, y >> 1);
                for (int x = 0; x < q.b; x++) {
                    l[x] = (q.y[yo + x] & 255) << 8;
                }
                for (int x = 0; x < q.b / 2; x++) {
                    u[2 * x] = u[2 * x + 1] = (q.u[fo + x] & 255) - 128;
                    v[2 * x] = v[2 * x + 1] = (q.v[fo + x] & 255) - 128;
                }
                zeileAbgr(l, u, v, aus, y * q.b);
            }
        });
    }

    private static void zeileAbgr(int[] l, int[] u, int[] v, int[] aus, int o) {
        for (int x = 0; x < l.length; x++) {
            int r = Math.min(255, Math.max(0, l[x] + 359 * v[x] + 128 >> 8));
            int g = Math.min(255, Math.max(0, l[x] - 88 * u[x] - 183 * v[x] + 128 >> 8));
            int b = Math.min(255, Math.max(0, l[x] + 454 * u[x] + 128 >> 8));
            aus[o + x] = 0xFF000000 | b << 16 | g << 8 | r;
        }
    }
}
