package de.ja45.handy.erweiterung.messenger.film;

import java.util.Arrays;

/**
 * Was Kodierer und Dekodierer gemeinsam haben: Vorlagen, Infos je Block, Vorhersage und Glättung. Beide rechnen Bild für
 * Bild exakt dasselbe aus – der Dekodierer braucht deshalb nur die Unterschiede.
 *
 * Aufbau eines Bildes: 16×16-Blöcke, zeilenweise in Streifen zusammengefasst, die unabhängig voneinander (auf mehreren
 * Kernen) laufen. Jeder Block ist entweder „wie vorher“ (nur verschoben, kostet fast nichts), verschoben mit
 * Korrektur, in vier Teile zerlegt oder aus seinen Nachbarn neu aufgebaut.
 */
abstract class Film {
    static final int SKIP = 0;
    static final int GANZ = 1;
    static final int VIERTEL = 2;
    static final int NEU = 3;
    static final int MAX_STREIFEN = 8;

    int b;
    int h;
    /** Blöcke (16×16) je Zeile und Spalte. */
    int mb;
    int mh;
    /** Letztes fertiges Bild und das, an dem gerade gearbeitet wird. */
    Bild alt;
    Bild neu;
    /** Je 8×8-Teil: Bewegung in Viertelpixeln, Korrektur vorhanden? */
    short[] mvx;
    short[] mvy;
    boolean[] rest;
    /** Je 16×16-Block. */
    byte[] art;
    final Strom[] stroeme = new Strom[MAX_STREIFEN];

    void groesse(int breite, int hoehe) {
        if (b == breite && h == hoehe) {
            return;
        }
        b = breite;
        h = hoehe;
        mb = b / 16;
        mh = h / 16;
        alt = new Bild(b, h);
        neu = new Bild(b, h);
        mvx = new short[mb * mh * 4];
        mvy = new short[mvx.length];
        rest = new boolean[mvx.length];
        art = new byte[mb * mh];
        for (int i = 0; i < stroeme.length; i++) {
            stroeme[i] = new Strom();
        }
    }

    /** Das fertige Bild wird zur Vorlage für das nächste. */
    void tauschen() {
        Bild t = alt;
        alt = neu;
        neu = t;
    }

    int streifenVon(int i, int n) {
        return mh * i / n;
    }

    /** Arbeitsspeicher eines Streifens. */
    static class Arbeit {
        final byte[] py = new byte[256];
        final byte[] pu = new byte[64];
        final byte[] pv = new byte[64];
        final int[] koeff = new int[64];
        final int[] tmp = new int[64];
        final int[][] w = new int[6][64];
        final byte[] p8 = new byte[64];
        int vx;
        int vy;
    }

    void mv(int o, int s, int x, int y) {
        mvx[o] = mvx[o + 1] = mvx[o + s] = mvx[o + s + 1] = (short) x;
        mvy[o] = mvy[o + 1] = mvy[o + s] = mvy[o + s + 1] = (short) y;
    }

    void rest(int o, int s, boolean da) {
        rest[o] = rest[o + 1] = rest[o + s] = rest[o + s + 1] = da;
    }

    /** Kontext für „hat Korrektur“: hängt davon ab, ob die Nachbarn eine haben. */
    int cbf(int bx, int by, int obenAb) {
        int o = by * mb * 2 + bx;
        return Strom.K_CBF + (bx > 0 && rest[o - 1] ? 1 : 0) + (by > obenAb && rest[o - mb * 2] ? 1 : 0);
    }

    static int modus(Strom s, int m) {
        if (s.bit(Strom.K_MODUS, m == 0 ? 0 : 1) == 0) {
            return 0;
        }
        if (s.bit(Strom.K_MODUS + 1, m <= 2 ? 0 : 1) == 0) {
            return 1 + s.bit(Strom.K_MODUS + 2, m - 1 & 1);
        }
        if (s.bit(Strom.K_MODUS + 3, m == 3 ? 0 : 1) == 0) {
            return 3;
        }
        return 4 + s.bit(Strom.K_MODUS + 4, m & 1);
    }

    static int fmodus(Strom s, int m) {
        if (s.bit(Strom.K_FMODUS, m == 0 ? 0 : 1) == 0) {
            return 0;
        }
        if (s.bit(Strom.K_FMODUS + 1, m == 3 ? 1 : 0) == 1) {
            return 3;
        }
        return 1 + s.bit(Strom.K_FMODUS + 2, m - 1 & 1);
    }

    // ------------------------------------------------------------------ Bewegung vorhersagen

    /** Vorhersage aus links, oben und oben rechts (mittlerer Wert). {@code bx}/{@code by} in 8×8-Teilen, {@code w} Breite in Teilen. */
    void vorhersage(Arbeit a, int bx, int by, int w, int obenAb, boolean rechtsDa) {
        int s = mb * 2;
        int o = by * s + bx;
        boolean links = bx > 0;
        boolean oben = by > obenAb;
        int ax = 0;
        int ay = 0;
        int bbx = 0;
        int bby = 0;
        int cx = 0;
        int cy = 0;
        if (links) {
            ax = mvx[o - 1];
            ay = mvy[o - 1];
        }
        if (oben) {
            bbx = mvx[o - s];
            bby = mvy[o - s];
            if (rechtsDa && bx + w < s) {
                cx = mvx[o - s + w];
                cy = mvy[o - s + w];
            } else if (links) {
                cx = mvx[o - s - 1];
                cy = mvy[o - s - 1];
            }
        } else if (links) {
            a.vx = ax;
            a.vy = ay;
            return;
        }
        a.vx = mitte(ax, bbx, cx);
        a.vy = mitte(ay, bby, cy);
    }

    static int mitte(int a, int b, int c) {
        return Math.max(Math.min(a, b), Math.min(Math.max(a, b), c));
    }

    /** Bewegung so begrenzen, dass der Block höchstens {@link Bild#AUSSEN} Pixel außerhalb liegt. */
    int klemmX(int mv, int x, int w) {
        int min = (-Bild.AUSSEN - x) * 4;
        int max = (b + Bild.AUSSEN - w - x) * 4;
        return mv < min ? min : mv > max ? max : mv;
    }

    int klemmY(int mv, int y, int w) {
        int min = (-Bild.AUSSEN - y) * 4;
        int max = (h + Bild.AUSSEN - w - y) * 4;
        return mv < min ? min : mv > max ? max : mv;
    }

    // ------------------------------------------------------------------ Blöcke aus der Vorlage holen

    private static final int[] TEIL0 = {0, 1, 1, 1, 0, 1, 1, 1, 2, 3, 3, 3, 0, 1, 1, 1};
    private static final int[] TEIL1 = {0, 0, 1, 0, 2, 2, 3, 2, 2, 2, 3, 2, 2, 2, 3, 2};

    static void holeY(Bild r, int x, int y, int vx, int vy, int w, byte[] ziel, int zo, int zs) {
        int fx = vx & 3;
        int fy = vy & 3;
        int i = fy << 2 | fx;
        int o = r.yo(x + (vx >> 2), y + (vy >> 2));
        int s = r.ys;
        byte[] q0 = flaeche(r, TEIL0[i]);
        int o0 = o + (fy == 3 ? s : 0);
        if ((i & 5) == 0) {
            for (int z = 0; z < w; z++) {
                System.arraycopy(q0, o0 + z * s, ziel, zo + z * zs, w);
            }
            return;
        }
        byte[] q1 = flaeche(r, TEIL1[i]);
        int o1 = o + (fx == 3 ? 1 : 0);
        for (int z = 0; z < w; z++) {
            int a = o0 + z * s;
            int c = o1 + z * s;
            int d = zo + z * zs;
            for (int k = 0; k < w; k++) {
                ziel[d + k] = (byte) ((q0[a + k] & 255) + (q1[c + k] & 255) + 1 >> 1);
            }
        }
    }

    private static byte[] flaeche(Bild r, int i) {
        return switch (i) {
            case 0 -> r.y;
            case 1 -> r.yr;
            case 2 -> r.yu;
            default -> r.ym;
        };
    }

    static void holeF(Bild r, byte[] q, int x, int y, int vx, int vy, int w, byte[] ziel, int zo, int zs) {
        int fx = vx & 7;
        int fy = vy & 7;
        int o = r.fo(x + (vx >> 3), y + (vy >> 3));
        int s = r.fs;
        if ((fx | fy) == 0) {
            for (int z = 0; z < w; z++) {
                System.arraycopy(q, o + z * s, ziel, zo + z * zs, w);
            }
            return;
        }
        int g00 = (8 - fx) * (8 - fy);
        int g10 = fx * (8 - fy);
        int g01 = (8 - fx) * fy;
        int g11 = fx * fy;
        for (int z = 0; z < w; z++) {
            int a = o + z * s;
            int d = zo + z * zs;
            for (int k = 0; k < w; k++) {
                ziel[d + k] = (byte) (g00 * (q[a + k] & 255) + g10 * (q[a + k + 1] & 255) + g01 * (q[a + k + s] & 255)
                        + g11 * (q[a + k + s + 1] & 255) + 32 >> 6);
            }
        }
    }

    /** Vorhersage eines ganzen 16×16-Blocks aus der Vorlage (Bewegungen stehen schon in mvx/mvy). */
    void holeBlock(Arbeit a, int x, int y, boolean viertel) {
        int o = y * 2 * mb * 2 + x * 2;
        if (!viertel) {
            holeY(alt, x * 16, y * 16, mvx[o], mvy[o], 16, a.py, 0, 16);
            holeF(alt, alt.u, x * 8, y * 8, mvx[o], mvy[o], 8, a.pu, 0, 8);
            holeF(alt, alt.v, x * 8, y * 8, mvx[o], mvy[o], 8, a.pv, 0, 8);
            return;
        }
        for (int i = 0; i < 4; i++) {
            int dx = i & 1;
            int dy = i >> 1;
            int p = o + dx + dy * mb * 2;
            holeY(alt, x * 16 + dx * 8, y * 16 + dy * 8, mvx[p], mvy[p], 8, a.py, dy * 128 + dx * 8, 16);
            holeF(alt, alt.u, x * 8 + dx * 4, y * 8 + dy * 4, mvx[p], mvy[p], 4, a.pu, dy * 32 + dx * 4, 8);
            holeF(alt, alt.v, x * 8 + dx * 4, y * 8 + dy * 4, mvx[p], mvy[p], 4, a.pv, dy * 32 + dx * 4, 8);
        }
    }

    // ------------------------------------------------------------------ Aus den Nachbarn aufbauen

    static final int MODI = 6;

    /** 8×8 aus den Pixeln links und darüber schätzen. Modus: 0 Mittel, 1 senkrecht, 2 waagrecht, 3 Verlauf, 4 weich, 5 schräg. */
    static void nachbarn(byte[] p, int o, int s, boolean links, boolean oben, int modus, byte[] z) {
        if (!links && !oben) {
            Arrays.fill(z, 0, 64, (byte) 128);
            return;
        }
        if (modus == 0 || modus == 1 && !oben || modus == 2 && !links || modus >= 3 && !(links && oben)) {
            int summe = 0;
            int n = 0;
            if (oben) {
                for (int i = 0; i < 8; i++) {
                    summe += p[o - s + i] & 255;
                }
                n += 8;
            }
            if (links) {
                for (int i = 0; i < 8; i++) {
                    summe += p[o - 1 + i * s] & 255;
                }
                n += 8;
            }
            Arrays.fill(z, 0, 64, (byte) ((summe + n / 2) / n));
            return;
        }
        switch (modus) {
            case 1 -> {
                for (int i = 0; i < 8; i++) {
                    System.arraycopy(p, o - s, z, i * 8, 8);
                }
            }
            case 2 -> {
                for (int i = 0; i < 8; i++) {
                    Arrays.fill(z, i * 8, i * 8 + 8, p[o - 1 + i * s]);
                }
            }
            case 3 -> {
                int ecke = p[o - s - 1] & 255;
                for (int i = 0; i < 8; i++) {
                    int l = (p[o - 1 + i * s] & 255) - ecke;
                    for (int j = 0; j < 8; j++) {
                        int w = l + (p[o - s + j] & 255);
                        z[i * 8 + j] = (byte) (w < 0 ? 0 : w > 255 ? 255 : w);
                    }
                }
            }
            case 4 -> {
                int ro = p[o - s + 7] & 255;
                int lu = p[o - 1 + 7 * s] & 255;
                for (int i = 0; i < 8; i++) {
                    int l = p[o - 1 + i * s] & 255;
                    for (int j = 0; j < 8; j++) {
                        int t = p[o - s + j] & 255;
                        z[i * 8 + j] = (byte) ((7 - j) * l + (j + 1) * ro + (7 - i) * t + (i + 1) * lu + 8 >> 4);
                    }
                }
            }
            default -> {
                // schräg von oben links nach unten rechts
                for (int i = 0; i < 8; i++) {
                    for (int j = 0; j < 8; j++) {
                        int d = j - i;
                        int w;
                        if (d > 0) {
                            w = (p[o - s + d - 1] & 255) * 2 + (p[o - s + d] & 255) + (p[o - s + d - 2] & 255);
                        } else if (d < 0) {
                            int k = -d - 1;
                            w = (p[o - 1 + k * s] & 255) * 2 + (p[o - 1 + (k + 1) * s] & 255) + (p[o - 1 + (k - 1) * s] & 255);
                        } else {
                            w = (p[o - s - 1] & 255) * 2 + (p[o - s] & 255) + (p[o - 1] & 255);
                        }
                        z[i * 8 + j] = (byte) (w + 2 >> 2);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ Zusammensetzen

    /** Vorhersage (8×8 ab {@code po}) + Korrektur in {@code a.koeff} → Bild. */
    static void addieren(byte[] p, int po, int ps, int[] k, byte[] z, int o, int s) {
        for (int i = 0; i < 8; i++) {
            int a = po + i * ps;
            int d = o + i * s;
            int e = i * 8;
            for (int j = 0; j < 8; j++) {
                int w = (p[a + j] & 255) + k[e + j];
                z[d + j] = (byte) (w < 0 ? 0 : w > 255 ? 255 : w);
            }
        }
    }

    static void kopieren(byte[] p, int po, int ps, byte[] z, int o, int s, int w) {
        for (int i = 0; i < w; i++) {
            System.arraycopy(p, po + i * ps, z, o + i * s, w);
        }
    }

    // ------------------------------------------------------------------ Blockkanten glätten

    private static final int[] BETA = new int[52];
    private static final int[] TC = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3,
            4, 4, 4, 5, 5, 6, 6, 7, 8, 9, 10, 11, 13, 14, 16, 18, 20, 22, 24};

    static {
        for (int q = 16; q < 52; q++) {
            BETA[q] = q <= 28 ? q - 10 : 18 + (q - 28) * 2;
        }
    }

    /** Glättet sichtbare Kanten zwischen 8×8-Blöcken, erst alle senkrechten, dann alle waagrechten. */
    void glaetten(int qp) {
        if (qp < 18) {
            return;
        }
        final int zeilen = mh * 2;
        final int n = Math.max(1, Parallel.THREADS * 2);
        Parallel.tun(n, t -> {
            for (int by = zeilen * t / n; by < zeilen * (t + 1) / n; by++) {
                for (int bx = 1; bx < mb * 2; bx++) {
                    kante(bx, by, true, qp);
                }
            }
        });
        Parallel.tun(n, t -> {
            for (int by = Math.max(1, zeilen * t / n); by < zeilen * (t + 1) / n; by++) {
                for (int bx = 0; bx < mb * 2; bx++) {
                    kante(bx, by, false, qp);
                }
            }
        });
    }

    private void kante(int bx, int by, boolean senkrecht, int qp) {
        int s = mb * 2;
        int q = by * s + bx;
        int p = senkrecht ? q - 1 : q - s;
        int mq = (by >> 1) * mb + (bx >> 1);
        int mp = senkrecht ? (by >> 1) * mb + (bx - 1 >> 1) : (by - 1 >> 1) * mb + (bx >> 1);
        int staerke;
        if (art[mq] == NEU || art[mp] == NEU) {
            staerke = 2;
        } else if (rest[q] || rest[p] || Math.abs(mvx[q] - mvx[p]) >= 4 || Math.abs(mvy[q] - mvy[p]) >= 4) {
            staerke = 1;
        } else {
            return;
        }
        int beta = BETA[qp];
        int tc = TC[Math.min(53, qp + (staerke == 2 ? 2 : 0))];
        int o = neu.yo(bx * 8, by * 8);
        int quer = senkrecht ? 1 : neu.ys;
        int lang = senkrecht ? neu.ys : 1;
        vier(neu.y, o, quer, lang, beta, tc);
        vier(neu.y, o + 4 * lang, quer, lang, beta, tc);
        if (staerke == 2 && ((senkrecht ? bx : by) & 1) == 0) {
            int tf = TC[Math.min(53, Umformung.farbQp(qp) + 2)];
            int of = neu.fo(bx * 4, by * 4);
            int qf = senkrecht ? 1 : neu.fs;
            int lf = senkrecht ? neu.fs : 1;
            farbe(neu.u, of, qf, lf, tf);
            farbe(neu.v, of, qf, lf, tf);
        }
    }

    private static void farbe(byte[] d, int o, int q, int l, int tc) {
        for (int i = 0; i < 4; i++) {
            int p1 = d[o - 2 * q] & 255;
            int p0 = d[o - q] & 255;
            int q0 = d[o] & 255;
            int q1 = d[o + q] & 255;
            int e = ((q0 - p0 << 2) + p1 - q1 + 4) >> 3;
            e = e < -tc ? -tc : e > tc ? tc : e;
            d[o - q] = byt(p0 + e);
            d[o] = byt(q0 - e);
            o += l;
        }
    }

    private static byte byt(int w) {
        return (byte) (w < 0 ? 0 : w > 255 ? 255 : w);
    }

    private static void vier(byte[] d, int o, int q, int l, int beta, int tc) {
        int e = o + 3 * l;
        int p10 = d[o - 2 * q] & 255;
        int q10 = d[o + q] & 255;
        int p13 = d[e - 2 * q] & 255;
        int q13 = d[e + q] & 255;
        int dp0 = Math.abs((d[o - 3 * q] & 255) - 2 * p10 + (d[o - q] & 255));
        int dq0 = Math.abs((d[o + 2 * q] & 255) - 2 * q10 + (d[o] & 255));
        int dp3 = Math.abs((d[e - 3 * q] & 255) - 2 * p13 + (d[e - q] & 255));
        int dq3 = Math.abs((d[e + 2 * q] & 255) - 2 * q13 + (d[e] & 255));
        if (dp0 + dq0 + dp3 + dq3 >= beta) {
            return; // echte Struktur (z. B. eine Textur), keine Blockkante
        }
        boolean stark = stark(d, o, q, 2 * (dp0 + dq0), beta, tc) && stark(d, e, q, 2 * (dp3 + dq3), beta, tc);
        boolean pp = dp0 + dp3 < beta + (beta >> 1) >> 3;
        boolean qq = dq0 + dq3 < beta + (beta >> 1) >> 3;
        for (int i = 0; i < 4; i++) {
            int p3 = d[o - 4 * q] & 255;
            int p2 = d[o - 3 * q] & 255;
            int p1 = d[o - 2 * q] & 255;
            int p0 = d[o - q] & 255;
            int q0 = d[o] & 255;
            int q1 = d[o + q] & 255;
            int q2 = d[o + 2 * q] & 255;
            int q3 = d[o + 3 * q] & 255;
            if (stark) {
                int t2 = 2 * tc;
                d[o - q] = nah(p2 + 2 * p1 + 2 * p0 + 2 * q0 + q1 + 4 >> 3, p0, t2);
                d[o - 2 * q] = nah(p2 + p1 + p0 + q0 + 2 >> 2, p1, t2);
                d[o - 3 * q] = nah(2 * p3 + 3 * p2 + p1 + p0 + q0 + 4 >> 3, p2, t2);
                d[o] = nah(p1 + 2 * p0 + 2 * q0 + 2 * q1 + q2 + 4 >> 3, q0, t2);
                d[o + q] = nah(p0 + q0 + q1 + q2 + 2 >> 2, q1, t2);
                d[o + 2 * q] = nah(p0 + q0 + q1 + 3 * q2 + 2 * q3 + 4 >> 3, q2, t2);
            } else {
                int x = 9 * (q0 - p0) - 3 * (q1 - p1) + 8 >> 4;
                if (Math.abs(x) < tc * 10) {
                    x = x < -tc ? -tc : x > tc ? tc : x;
                    d[o - q] = byt(p0 + x);
                    d[o] = byt(q0 - x);
                    int th = tc >> 1;
                    if (pp) {
                        int y = (p2 + p0 + 1 >> 1) - p1 + x >> 1;
                        d[o - 2 * q] = byt(p1 + (y < -th ? -th : y > th ? th : y));
                    }
                    if (qq) {
                        int y = (q2 + q0 + 1 >> 1) - q1 - x >> 1;
                        d[o + q] = byt(q1 + (y < -th ? -th : y > th ? th : y));
                    }
                }
            }
            o += l;
        }
    }

    private static byte nah(int w, int alt, int t) {
        return byt(w < alt - t ? alt - t : w > alt + t ? alt + t : w);
    }

    private static boolean stark(byte[] d, int o, int q, int dd, int beta, int tc) {
        int p3 = d[o - 4 * q] & 255;
        int p0 = d[o - q] & 255;
        int q0 = d[o] & 255;
        int q3 = d[o + 3 * q] & 255;
        return dd < beta >> 2 && Math.abs(p3 - p0) + Math.abs(q0 - q3) < beta >> 3 && Math.abs(p0 - q0) < 5 * tc + 1 >> 1;
    }
}
