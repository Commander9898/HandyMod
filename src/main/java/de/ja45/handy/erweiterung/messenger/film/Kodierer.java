package de.ja45.handy.erweiterung.messenger.film;

import java.util.Arrays;

/**
 * Macht aus Kamerabildern einen kompakten Videostrom: Vollbild am Anfang (und wenn beim Empfänger etwas fehlt), danach
 * nur noch, was sich bewegt oder verändert hat. Die Bildgröße in Bytes regelt sich nach der gewünschten Datenrate.
 */
public final class Kodierer extends Film {
    static final int FASSUNG = 1;
    static final int KOPF = 6;
    private static final int QP_MIN = 16;
    private static final int QP_MAX = 47;

    private Bild quelle;
    private final Helfer[] helfer = new Helfer[MAX_STREIFEN];
    private final Strom[] sicherung = new Strom[MAX_STREIFEN];
    private int nr;
    private boolean hatVorlage;
    private int qp = 30;
    // Ratensteuerung: Bits × Schrittweite je „Schwierigkeit“, getrennt für Vollbilder und Folgebilder
    private double kVoll = 1.2;
    private double kFolge = 1.2;
    private double ueberzogen;
    // Kleine Fassungen (1/8 und 1/16) für die grobe Bewegungssuche
    private byte[] k8 = new byte[0];
    private byte[] k8alt = new byte[0];
    private byte[] k16 = new byte[0];
    private byte[] k16alt = new byte[0];
    private int[] gx = new int[0];
    private int[] gy = new int[0];
    private int gb;
    private int gh;

    /** Kosten-Schätzung für Bewegungsunterschiede (1/4 Bit). */
    private static final int[] MV_BITS = new int[4096];

    static {
        for (int i = 0; i < MV_BITS.length; i++) {
            MV_BITS[i] = i == 0 ? 2 : 4 * (3 + 2 * (31 - Integer.numberOfLeadingZeros(i)));
        }
    }

    private static final class Helfer extends Arbeit {
        final byte[] b1 = new byte[256];
        final byte[] b2 = new byte[256];
        final int[] d = new int[64];
        final int[] modus = new int[4];
        int bx;
        int by;
        int kosten;
    }

    public Kodierer() {
        for (int i = 0; i < helfer.length; i++) {
            helfer[i] = new Helfer();
            sicherung[i] = new Strom();
        }
    }

    public int qp() {
        return qp;
    }

    public int breite() {
        return b;
    }

    public int hoehe() {
        return h;
    }

    /**
     * Ein Bild kodieren.
     *
     * @param rgba  Quellbild, unterste Zeile zuerst (wie von OpenGL gelesen)
     * @param zb    Zielbreite, Vielfaches von 16
     * @param zh    Zielhöhe, Vielfaches von 16
     * @param voll  Vollbild erzwingen
     * @param bits  so viele Bits soll ein Folgebild im Schnitt haben
     */
    public byte[] bild(byte[] rgba, int w, int hoehe, int zb, int zh, boolean voll, int bits) {
        if (quelle == null || quelle.b != zb || quelle.h != zh) {
            quelle = new Bild(zb, zh);
            hatVorlage = false;
            groesse(zb, zh);
            gb = (mb + 2) / 3;
            gh = (mh + 2) / 3;
            gx = new int[gb * gh];
            gy = new int[gb * gh];
            k8 = new byte[zb / 8 * (zh / 8)];
            k8alt = new byte[k8.length];
            k16 = new byte[zb / 16 * (zh / 16)];
            k16alt = new byte[k16.length];
        }
        Farben.vonRgba(rgba, w, hoehe, quelle);
        return kodieren(voll || !hatVorlage, bits);
    }

    private byte[] kodieren(boolean voll, int jeBild) {
        verkleinern();
        double mass;
        double ziel;
        double k;
        if (voll) {
            mass = unruhe();
            k = kVoll;
            ziel = Math.max(1, jeBild) * 5.0;
        } else {
            mass = grobeSuche();
            k = kFolge;
            ziel = Math.max(jeBild * 0.35, jeBild - ueberzogen * 0.2);
        }
        int neuQp = (int) Math.round(4 + 6 * Math.log(Math.max(1e-6, k * mass / ziel)) / Math.log(2));
        if (!voll) {
            neuQp = Math.max(qp - 3, Math.min(qp + 6, neuQp));
        }
        qp = Math.max(QP_MIN, Math.min(QP_MAX, neuQp));
        int n = Math.max(1, Math.min(MAX_STREIFEN, Math.min(mh / 4, 4)));
        for (int i = 0; i < n; i++) {
            if (voll) {
                stroeme[i].neu();
            }
            sicherung[i].gelerntVon(stroeme[i]);
        }
        byte[][] teile = streifen(n, voll);
        int bits = summe(teile);
        if (bits > ziel * 2.2 && bits > jeBild * 2.2 && qp < QP_MAX - 2) {
            // Szenenwechsel o. Ä.: einmal gröber wiederholen, sonst stockt die Leitung
            for (int i = 0; i < n; i++) {
                stroeme[i].gelerntVon(sicherung[i]);
            }
            qp = Math.min(QP_MAX, qp + (int) Math.ceil(6 * Math.log(bits / ziel / 1.2) / Math.log(2)));
            teile = streifen(n, voll);
            bits = summe(teile);
        }
        double gemessen = bits * Umformung.schritt(qp) / Math.max(1, mass);
        if (voll) {
            kVoll = kVoll * 0.4 + gemessen * 0.6;
            ueberzogen = 0;
        } else {
            kFolge = Math.max(0.02, Math.min(50, kFolge * 0.6 + gemessen * 0.4));
            ueberzogen = Math.max(-2.0 * jeBild, Math.min(8.0 * jeBild, ueberzogen + bits - jeBild));
        }
        glaetten(qp);
        neu.vorlage();
        tauschen();
        hatVorlage = true;
        byte[] t = k8;
        k8 = k8alt;
        k8alt = t;
        t = k16;
        k16 = k16alt;
        k16alt = t;
        byte[] aus = new byte[KOPF + n * 3 + bits / 8];
        aus[0] = (byte) (FASSUNG << 4 | n - 1 << 1 | (voll ? 1 : 0));
        aus[1] = (byte) qp;
        aus[2] = (byte) mb;
        aus[3] = (byte) mh;
        aus[4] = (byte) (nr >> 8);
        aus[5] = (byte) nr;
        nr = nr + 1 & 0xFFFF;
        int o = KOPF + n * 3;
        for (int i = 0; i < n; i++) {
            int l = teile[i].length;
            aus[KOPF + i * 3] = (byte) (l >> 16);
            aus[KOPF + i * 3 + 1] = (byte) (l >> 8);
            aus[KOPF + i * 3 + 2] = (byte) l;
            System.arraycopy(teile[i], 0, aus, o, l);
            o += l;
        }
        return aus;
    }

    private static int summe(byte[][] t) {
        int s = 0;
        for (byte[] x : t) {
            s += x.length * 8;
        }
        return s;
    }

    private byte[][] streifen(int n, boolean voll) {
        byte[][] teile = new byte[n][];
        Parallel.tun(n, i -> {
            Strom s = stroeme[i];
            s.schreiben();
            Helfer a = helfer[i];
            int ab = streifenVon(i, n);
            for (int y = ab; y < streifenVon(i + 1, n); y++) {
                for (int x = 0; x < mb; x++) {
                    block(a, s, x, y, ab, voll);
                }
            }
            teile[i] = s.fertig();
        });
        return teile;
    }

    // ------------------------------------------------------------------ Grobe Suche auf kleinen Bildern

    private void verkleinern() {
        int kb = b / 8;
        for (int y = 0; y < h / 8; y++) {
            for (int x = 0; x < kb; x++) {
                int o = quelle.yo(x * 8, y * 8);
                int s = 0;
                for (int i = 0; i < 8; i++) {
                    for (int j = 0; j < 8; j++) {
                        s += quelle.y[o + j] & 255;
                    }
                    o += quelle.ys;
                }
                k8[y * kb + x] = (byte) (s + 32 >> 6);
            }
        }
        for (int y = 0; y < mh; y++) {
            for (int x = 0; x < mb; x++) {
                int o = y * 2 * kb + x * 2;
                k16[y * mb + x] = (byte) ((k8[o] & 255) + (k8[o + 1] & 255) + (k8[o + kb] & 255) + (k8[o + kb + 1] & 255) + 2 >> 2);
            }
        }
    }

    /** Wie viel Struktur das Bild hat (für die Größe von Vollbildern). */
    private double unruhe() {
        long s = 0;
        for (int y = 1; y < h; y += 2) {
            int o = quelle.yo(1, y);
            for (int x = 1; x < b; x++, o++) {
                int c = quelle.y[o] & 255;
                s += Math.abs(c - (quelle.y[o - 1] & 255)) + Math.abs(c - (quelle.y[o - quelle.ys] & 255));
            }
        }
        return s + b * h * 0.2;
    }

    /** Verschiebung des ganzen Bildes (Umschauen) und dann je Gruppe aus 3×3 Blöcken. Liefert die verbleibende Änderung. */
    private double grobeSuche() {
        int best = Integer.MAX_VALUE;
        int gvx = 0;
        int gvy = 0;
        for (int dy = -9; dy <= 9; dy++) {
            for (int dx = -12; dx <= 12; dx++) {
                int x0 = Math.max(0, -dx);
                int x1 = Math.min(mb, mb - dx);
                int y0 = Math.max(0, -dy);
                int y1 = Math.min(mh, mh - dy);
                if ((x1 - x0) * 5 < mb * 2 || (y1 - y0) * 5 < mh * 2) {
                    continue;
                }
                long s = 0;
                for (int y = y0; y < y1; y++) {
                    int o = y * mb;
                    int p = (y + dy) * mb + dx;
                    int z = 0;
                    for (int x = x0; x < x1; x++) {
                        z += Math.abs((k16[o + x] & 255) - (k16alt[p + x] & 255));
                    }
                    s += z;
                }
                int m = (int) (s * 256 / ((long) (x1 - x0) * (y1 - y0))) + (dx == 0 && dy == 0 ? 0 : 64);
                if (m < best) {
                    best = m;
                    gvx = dx * 2;
                    gvy = dy * 2;
                }
            }
        }
        long rest = 0;
        for (int y = 0; y < gh; y++) {
            for (int x = 0; x < gb; x++) {
                int i = y * gb + x;
                int bx = gx[i];
                int by = gy[i];
                int bs = k8Unterschied(x, y, bx, by);
                int[] vx = {0, gvx, x > 0 ? gx[i - 1] : 0, y > 0 ? gx[i - gb] : 0};
                int[] vy = {0, gvy, x > 0 ? gy[i - 1] : 0, y > 0 ? gy[i - gb] : 0};
                for (int k = 0; k < 4; k++) {
                    int s = k8Unterschied(x, y, vx[k], vy[k]);
                    if (s < bs || s == bs && k == 0) {
                        bs = s;
                        bx = vx[k];
                        by = vy[k];
                    }
                }
                for (int runde = 0; runde < 10 && bs > 0; runde++) {
                    int mx = bx;
                    int my = by;
                    for (int k = 0; k < 8; k++) {
                        int s = k8Unterschied(x, y, mx + DX[k], my + DY[k]);
                        if (s < bs) {
                            bs = s;
                            bx = mx + DX[k];
                            by = my + DY[k];
                        }
                    }
                    if (bx == mx && by == my) {
                        break;
                    }
                }
                gx[i] = bx;
                gy[i] = by;
                rest += bs;
            }
        }
        return rest * 16.0 + b * h * 0.15;
    }

    private static final int[] DX = {-1, 1, 0, 0, -1, 1, -1, 1};
    private static final int[] DY = {0, 0, -1, 1, -1, -1, 1, 1};

    private int k8Unterschied(int gxi, int gyi, int dx, int dy) {
        int kb = b / 8;
        int kh = h / 8;
        int x0 = Math.min(gxi * 6, kb - 6);
        int y0 = Math.min(gyi * 6, kh - 6);
        if (x0 + dx < 0 || y0 + dy < 0 || x0 + dx + 6 > kb || y0 + dy + 6 > kh) {
            return Integer.MAX_VALUE / 4;
        }
        int s = 0;
        for (int y = 0; y < 6; y++) {
            int o = (y0 + y) * kb + x0;
            int p = o + dy * kb + dx;
            for (int x = 0; x < 6; x++) {
                s += Math.abs((k8[o + x] & 255) - (k8alt[p + x] & 255));
            }
        }
        return s;
    }

    // ------------------------------------------------------------------ Ein Block

    private void block(Helfer a, Strom s, int x, int y, int ab, boolean voll) {
        int m = y * mb + x;
        int bs = mb * 2;
        int o = y * 2 * bs + x * 2;
        if (voll) {
            mv(o, bs, 0, 0);
            art[m] = NEU;
            neuAufbauen(a, s, x, y, ab, o, bs);
            return;
        }
        final byte[] q = quelle.y;
        final int qs = quelle.ys;
        final int qo = quelle.yo(x * 16, y * 16);
        // Abwägung: 1 Bit ist so viel wert wie lam/4 Unterschied
        final int lam = Math.max(1, (int) Math.round(Umformung.schritt(qp) * 0.55 * 4));
        vorhersage(a, x * 2, y * 2, 2, ab * 2, true);
        final int pvx = a.vx;
        final int pvy = a.vy;
        final int svx = klemmX(pvx, x * 16, 16);
        final int svy = klemmY(pvy, y * 16, 16);
        holeY(alt, x * 16, y * 16, svx, svy, 16, a.b1, 0, 16);
        int skipKosten = sad(q, qo, qs, a.b1, 0, 16, 16);
        mv(o, bs, svx, svy);
        if (skipKosten < 256 * 6 && leer(a, x, y, skipKosten)) {
            skip(a, s, x, y, ab, o, bs, m);
            return;
        }
        // Bewegungssuche in ganzen Pixeln
        int gi = y / 3 * gb + x / 3;
        a.kosten = Integer.MAX_VALUE;
        ganz(a, x, y, q, qo, qs, pvx, pvy, pvx + 2 >> 2, pvy + 2 >> 2, lam);
        ganz(a, x, y, q, qo, qs, pvx, pvy, 0, 0, lam);
        ganz(a, x, y, q, qo, qs, pvx, pvy, gx[gi] * 8, gy[gi] * 8, lam);
        if (x > 0) {
            ganz(a, x, y, q, qo, qs, pvx, pvy, mvx[o - 1] + 2 >> 2, mvy[o - 1] + 2 >> 2, lam);
        }
        if (y > ab) {
            ganz(a, x, y, q, qo, qs, pvx, pvy, mvx[o - bs] + 2 >> 2, mvy[o - bs] + 2 >> 2, lam);
        }
        if (a.kosten > 256 * 2) {
            for (int weite = a.kosten > 256 * 6 ? 4 : 2; weite >= 1; weite >>= 1) {
                for (int runde = 0; runde < 8; runde++) {
                    int mx = a.bx;
                    int my = a.by;
                    for (int k = 0; k < 4; k++) {
                        ganz(a, x, y, q, qo, qs, pvx, pvy, mx + DX[k] * weite, my + DY[k] * weite, lam);
                    }
                    if (a.bx == mx && a.by == my) {
                        break;
                    }
                }
            }
        }
        // Feinsuche: halbe, dann Viertelpixel
        int fx = a.bx * 4;
        int fy = a.by * 4;
        holeY(alt, x * 16, y * 16, fx, fy, 16, a.b2, 0, 16);
        int best = satd16(a, q, qo, qs, a.b2) + (lam * (mvBits(fx - pvx) + mvBits(fy - pvy)) >> 4);
        if (best > 256) {
            for (int weite = 2; weite >= 1; weite--) {
                for (int runde = 0; runde < 2; runde++) {
                    int mx = fx;
                    int my = fy;
                    for (int k = 0; k < 4; k++) {
                        int vx = mx + DX[k] * weite;
                        int vy = my + DY[k] * weite;
                        if (klemmX(vx, x * 16, 16) != vx || klemmY(vy, y * 16, 16) != vy) {
                            continue;
                        }
                        holeY(alt, x * 16, y * 16, vx, vy, 16, a.b2, 0, 16);
                        int c = satd16(a, q, qo, qs, a.b2) + (lam * (mvBits(vx - pvx) + mvBits(vy - pvy)) >> 4);
                        if (c < best) {
                            best = c;
                            fx = vx;
                            fy = vy;
                        }
                    }
                    if (fx == mx && fy == my) {
                        break;
                    }
                }
            }
        }
        // „Wie vorhergesagt“ spart die Bewegung – im Zweifel bevorzugen
        int sk = satd16(a, q, qo, qs, a.b1);
        if (sk <= best) {
            best = sk;
            fx = svx;
            fy = svy;
        }
        mv(o, bs, fx, fy);
        int g = GANZ;
        if (best > 256 * 3 + lam * 16) {
            int vier = viertel(a, x, y, ab, q, qo, qs, fx, fy, lam, best, o, bs);
            if (vier < best) {
                best = vier;
                g = VIERTEL;
            } else {
                mv(o, bs, fx, fy);
            }
            if (best > 256 * 5 + lam * 16 && neuKosten(a, x, y, lam) < best) {
                mv(o, bs, 0, 0);
                art[m] = NEU;
                s.bit(Strom.K_SKIP + nahSkip(m, x, y, ab), 0);
                s.bit(Strom.K_ART, 1);
                s.bit(Strom.K_ART + 1, 1);
                neuAufbauen(a, s, x, y, ab, o, bs);
                return;
            }
        }
        verschoben(a, s, x, y, ab, o, bs, m, g, pvx, pvy, svx, svy);
    }

    private int nahSkip(int m, int x, int y, int ab) {
        return (x > 0 && art[m - 1] == SKIP ? 1 : 0) + (y > ab && art[m - mb] == SKIP ? 1 : 0);
    }

    private static int mvBits(int d) {
        d = Math.abs(d);
        return MV_BITS[Math.min(MV_BITS.length - 1, d)];
    }

    private void ganz(Helfer a, int x, int y, byte[] q, int qo, int qs, int pvx, int pvy, int vx, int vy, int lam) {
        vx = klemmX(vx * 4, x * 16, 16) >> 2;
        vy = klemmY(vy * 4, y * 16, 16) >> 2;
        if (a.kosten != Integer.MAX_VALUE && vx == a.bx && vy == a.by) {
            return;
        }
        int c = lam * (mvBits(vx * 4 - pvx) + mvBits(vy * 4 - pvy)) >> 4;
        if (c >= a.kosten) {
            return;
        }
        c += sadBis(q, qo, qs, alt.y, alt.yo(x * 16 + vx, y * 16 + vy), alt.ys, 16, a.kosten - c);
        if (c < a.kosten) {
            a.kosten = c;
            a.bx = vx;
            a.by = vy;
        }
    }

    private static int sad(byte[] p, int po, int ps, byte[] q, int qo, int qs, int w) {
        int s = 0;
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < w; j++) {
                s += Math.abs((p[po + j] & 255) - (q[qo + j] & 255));
            }
            po += ps;
            qo += qs;
        }
        return s;
    }

    private static int sadBis(byte[] p, int po, int ps, byte[] q, int qo, int qs, int w, int max) {
        int s = 0;
        for (int i = 0; i < w; i += 4) {
            for (int z = 0; z < 4; z++) {
                for (int j = 0; j < w; j++) {
                    s += Math.abs((p[po + j] & 255) - (q[qo + j] & 255));
                }
                po += ps;
                qo += qs;
            }
            if (s >= max) {
                return s;
            }
        }
        return s;
    }

    private static int satd16(Helfer a, byte[] q, int qo, int qs, byte[] p) {
        return satd8(a.d, q, qo, qs, p, 0, 16) + satd8(a.d, q, qo + 8, qs, p, 8, 16) + satd8(a.d, q, qo + 8 * qs, qs, p, 128, 16)
                + satd8(a.d, q, qo + 8 * qs + 8, qs, p, 136, 16);
    }

    /** Unterschied nach einer groben Umformung – sagt viel besser als der einfache Unterschied, was die Korrektur kostet. */
    static int satd8(int[] d, byte[] q, int qo, int qs, byte[] p, int po, int ps) {
        for (int i = 0; i < 8; i++) {
            int a0 = (q[qo] & 255) - (p[po] & 255);
            int a1 = (q[qo + 1] & 255) - (p[po + 1] & 255);
            int a2 = (q[qo + 2] & 255) - (p[po + 2] & 255);
            int a3 = (q[qo + 3] & 255) - (p[po + 3] & 255);
            int a4 = (q[qo + 4] & 255) - (p[po + 4] & 255);
            int a5 = (q[qo + 5] & 255) - (p[po + 5] & 255);
            int a6 = (q[qo + 6] & 255) - (p[po + 6] & 255);
            int a7 = (q[qo + 7] & 255) - (p[po + 7] & 255);
            int b0 = a0 + a4;
            int b1 = a1 + a5;
            int b2 = a2 + a6;
            int b3 = a3 + a7;
            int b4 = a0 - a4;
            int b5 = a1 - a5;
            int b6 = a2 - a6;
            int b7 = a3 - a7;
            a0 = b0 + b2;
            a1 = b1 + b3;
            a2 = b0 - b2;
            a3 = b1 - b3;
            a4 = b4 + b6;
            a5 = b5 + b7;
            a6 = b4 - b6;
            a7 = b5 - b7;
            int o = i * 8;
            d[o] = a0 + a1;
            d[o + 1] = a0 - a1;
            d[o + 2] = a2 + a3;
            d[o + 3] = a2 - a3;
            d[o + 4] = a4 + a5;
            d[o + 5] = a4 - a5;
            d[o + 6] = a6 + a7;
            d[o + 7] = a6 - a7;
            qo += qs;
            po += ps;
        }
        int s = 0;
        for (int i = 0; i < 8; i++) {
            int b0 = d[i] + d[i + 32];
            int b1 = d[i + 8] + d[i + 40];
            int b2 = d[i + 16] + d[i + 48];
            int b3 = d[i + 24] + d[i + 56];
            int b4 = d[i] - d[i + 32];
            int b5 = d[i + 8] - d[i + 40];
            int b6 = d[i + 16] - d[i + 48];
            int b7 = d[i + 24] - d[i + 56];
            int a0 = b0 + b2;
            int a1 = b1 + b3;
            int a2 = b0 - b2;
            int a3 = b1 - b3;
            int a4 = b4 + b6;
            int a5 = b5 + b7;
            int a6 = b4 - b6;
            int a7 = b5 - b7;
            s += Math.abs(a0 + a1) + Math.abs(a0 - a1) + Math.abs(a2 + a3) + Math.abs(a2 - a3) + Math.abs(a4 + a5) + Math.abs(a4 - a5)
                    + Math.abs(a6 + a7) + Math.abs(a6 - a7);
        }
        return s + 2 >> 2;
    }

    /** Vier 8×8-Teile mit eigener Bewegung. Trägt die Bewegungen ein und liefert die Kosten. */
    private int viertel(Helfer a, int x, int y, int ab, byte[] q, int qo, int qs, int fx, int fy, int lam, int grenze, int o, int bs) {
        int summe = lam * 6 >> 2;
        for (int i = 0; i < 4 && summe < grenze; i++) {
            int bx = x * 2 + (i & 1);
            int by = y * 2 + (i >> 1);
            vorhersage(a, bx, by, 1, ab * 2, i != 3);
            int pvx = a.vx;
            int pvy = a.vy;
            int so = qo + (i & 1) * 8 + (i >> 1) * 8 * qs;
            int vx = klemmX(fx, bx * 8, 8);
            int vy = klemmY(fy, by * 8, 8);
            int best = kosten8(a, q, so, qs, bx, by, vx, vy, pvx, pvy, lam);
            int[] kx = {pvx, gx[y / 3 * gb + x / 3] * 32, 0};
            int[] ky = {pvy, gy[y / 3 * gb + x / 3] * 32, 0};
            for (int k = 0; k < 3; k++) {
                int nx = klemmX(kx[k], bx * 8, 8);
                int ny = klemmY(ky[k], by * 8, 8);
                int c = kosten8(a, q, so, qs, bx, by, nx, ny, pvx, pvy, lam);
                if (c < best) {
                    best = c;
                    vx = nx;
                    vy = ny;
                }
            }
            for (int weite = 8; weite >= 1; weite >>= 1) {
                for (int runde = 0; runde < 3; runde++) {
                    int mx = vx;
                    int my = vy;
                    for (int k = 0; k < 4; k++) {
                        int nx = klemmX(mx + DX[k] * weite, bx * 8, 8);
                        int ny = klemmY(my + DY[k] * weite, by * 8, 8);
                        int c = kosten8(a, q, so, qs, bx, by, nx, ny, pvx, pvy, lam);
                        if (c < best) {
                            best = c;
                            vx = nx;
                            vy = ny;
                        }
                    }
                    if (vx == mx && vy == my) {
                        break;
                    }
                }
            }
            int p = o + (i & 1) + (i >> 1) * bs;
            mvx[p] = (short) vx;
            mvy[p] = (short) vy;
            summe += best;
        }
        return summe;
    }

    private int kosten8(Helfer a, byte[] q, int so, int qs, int bx, int by, int vx, int vy, int pvx, int pvy, int lam) {
        holeY(alt, bx * 8, by * 8, vx, vy, 8, a.b2, 0, 8);
        return satd8(a.d, q, so, qs, a.b2, 0, 8) + (lam * (mvBits(vx - pvx) + mvBits(vy - pvy)) >> 4);
    }

    /** Geschätzte Kosten, den Block aus seinen Nachbarn neu aufzubauen (Nachbarn aus dem Original). */
    private int neuKosten(Helfer a, int x, int y, int lam) {
        int s = lam * 12 >> 2;
        for (int i = 0; i < 4; i++) {
            int bx = x * 2 + (i & 1);
            int by = y * 2 + (i >> 1);
            int o = quelle.yo(bx * 8, by * 8);
            int best = Integer.MAX_VALUE;
            for (int m = 0; m < MODI; m++) {
                nachbarn(quelle.y, o, quelle.ys, bx > 0, by > 0, m, a.p8);
                best = Math.min(best, satd8(a.d, quelle.y, o, quelle.ys, a.p8, 0, 8) + (lam * (m == 0 ? 1 : 3) >> 2));
            }
            s += best;
        }
        return s + (s >> 3); // die echten Nachbarn sind etwas schlechter als das Original
    }

    // ------------------------------------------------------------------ Schreiben

    private void skip(Helfer a, Strom s, int x, int y, int ab, int o, int bs, int m) {
        s.bit(Strom.K_SKIP + nahSkip(m, x, y, ab), 1);
        art[m] = SKIP;
        rest(o, bs, false);
        kopieren(a.py, 0, 16, neu.y, neu.yo(x * 16, y * 16), neu.ys, 16);
        int zf = neu.fo(x * 8, y * 8);
        kopieren(a.pu, 0, 8, neu.u, zf, neu.fs, 8);
        kopieren(a.pv, 0, 8, neu.v, zf, neu.fs, 8);
    }

    /** Wäre die Korrektur nach dem Vergröbern überall 0? Füllt nebenbei die Vorhersage. */
    private boolean leer(Helfer a, int x, int y, int sad) {
        holeBlock(a, x, y, false);
        int qo = quelle.yo(x * 16, y * 16);
        int fo = quelle.fo(x * 8, y * 8);
        if (sad > 0) {
            for (int i = 0; i < 4; i++) {
                if (umformen(a, quelle.y, qo + (i & 1) * 8 + (i >> 1) * 8 * quelle.ys, quelle.ys, a.py, (i & 1) * 8 + (i >> 1) * 128, 16, qp,
                        85, a.w[0]) != 0) {
                    return false;
                }
            }
        }
        int fq = Umformung.farbQp(qp);
        return umformen(a, quelle.u, fo, quelle.fs, a.pu, 0, 8, fq, 85, a.w[0]) == 0
                && umformen(a, quelle.v, fo, quelle.fs, a.pv, 0, 8, fq, 85, a.w[0]) == 0;
    }

    /** Unterschied → Transformation → vergröbert in {@code w}; einzelne Winzlinge fallen weg. */
    private static int umformen(Helfer a, byte[] q, int qo, int qs, byte[] p, int po, int ps, int qp, int rund, int[] w) {
        int[] k = a.koeff;
        int da = 0;
        for (int i = 0; i < 8; i++) {
            for (int j = 0; j < 8; j++) {
                int d = (q[qo + j] & 255) - (p[po + j] & 255);
                k[i * 8 + j] = d;
                da |= d;
            }
            qo += qs;
            po += ps;
        }
        if (da == 0) {
            return 0;
        }
        Umformung.hin(k, a.tmp);
        int n = Umformung.vergroebern(k, w, qp, rund);
        if (n == 1 && rund < 128) {
            for (int i = 6; i < 64; i++) {
                int x = w[Umformung.ZICKZACK[i]];
                if (x == 1 || x == -1) {
                    w[Umformung.ZICKZACK[i]] = 0;
                    return 0;
                }
            }
        }
        return n;
    }

    private void verschoben(Helfer a, Strom s, int x, int y, int ab, int o, int bs, int m, int g, int pvx, int pvy, int svx, int svy) {
        holeBlock(a, x, y, g == VIERTEL);
        int qo = quelle.yo(x * 16, y * 16);
        int fo = quelle.fo(x * 8, y * 8);
        int fq = Umformung.farbQp(qp);
        int summe = 0;
        int[] n = new int[6];
        for (int i = 0; i < 4; i++) {
            n[i] = umformen(a, quelle.y, qo + (i & 1) * 8 + (i >> 1) * 8 * quelle.ys, quelle.ys, a.py, (i & 1) * 8 + (i >> 1) * 128, 16, qp, 85,
                    a.w[i]);
            summe += n[i];
        }
        n[4] = umformen(a, quelle.u, fo, quelle.fs, a.pu, 0, 8, fq, 85, a.w[4]);
        n[5] = umformen(a, quelle.v, fo, quelle.fs, a.pv, 0, 8, fq, 85, a.w[5]);
        summe += n[4] + n[5];
        if (summe == 0 && g == GANZ && mvx[o] == svx && mvy[o] == svy) {
            skip(a, s, x, y, ab, o, bs, m);
            return;
        }
        s.bit(Strom.K_SKIP + nahSkip(m, x, y, ab), 0);
        art[m] = (byte) g;
        if (g == GANZ) {
            s.bit(Strom.K_ART, 0);
            s.bewegung(0, mvx[o] - pvx);
            s.bewegung(1, mvy[o] - pvy);
        } else {
            s.bit(Strom.K_ART, 1);
            s.bit(Strom.K_ART + 1, 0);
            for (int i = 0; i < 4; i++) {
                int p = o + (i & 1) + (i >> 1) * bs;
                vorhersage(a, x * 2 + (i & 1), y * 2 + (i >> 1), 1, ab * 2, i != 3);
                s.bewegung(0, mvx[p] - a.vx);
                s.bewegung(1, mvy[p] - a.vy);
            }
        }
        int zy = neu.yo(x * 16, y * 16);
        int zf = neu.fo(x * 8, y * 8);
        for (int i = 0; i < 4; i++) {
            boolean da = n[i] != 0;
            s.bit(cbf(x * 2 + (i & 1), y * 2 + (i >> 1), ab * 2), da ? 1 : 0);
            rest[o + (i & 1) + (i >> 1) * bs] = da;
            teil(a, s, da, a.w[i], 0, qp, a.py, (i & 1) * 8 + (i >> 1) * 128, 16, neu.y, zy + (i & 1) * 8 + (i >> 1) * 8 * neu.ys, neu.ys);
        }
        s.bit(Strom.K_CBF + 3, n[4] != 0 ? 1 : 0);
        teil(a, s, n[4] != 0, a.w[4], 1, fq, a.pu, 0, 8, neu.u, zf, neu.fs);
        s.bit(Strom.K_CBF + 4, n[5] != 0 ? 1 : 0);
        teil(a, s, n[5] != 0, a.w[5], 1, fq, a.pv, 0, 8, neu.v, zf, neu.fs);
    }

    private static void teil(Helfer a, Strom s, boolean da, int[] w, int f, int qp, byte[] p, int po, int ps, byte[] z, int o, int zs) {
        if (!da) {
            kopieren(p, po, ps, z, o, zs, 8);
            return;
        }
        s.werte(w, Umformung.ZICKZACK, f);
        Umformung.verfeinern(w, a.koeff, qp);
        Umformung.zurueck(a.koeff, a.tmp);
        addieren(p, po, ps, a.koeff, z, o, zs);
    }

    private void neuAufbauen(Helfer a, Strom s, int x, int y, int ab, int o, int bs) {
        int lam = Math.max(1, (int) Math.round(Umformung.schritt(qp) * 0.55 * 4));
        for (int i = 0; i < 4; i++) {
            int bx = x * 2 + (i & 1);
            int by = y * 2 + (i >> 1);
            int z = neu.yo(bx * 8, by * 8);
            int qo = quelle.yo(bx * 8, by * 8);
            int best = Integer.MAX_VALUE;
            int modus = 0;
            for (int m = 0; m < MODI; m++) {
                nachbarn(neu.y, z, neu.ys, bx > 0, by > ab * 2, m, a.p8);
                int c = satd8(a.d, quelle.y, qo, quelle.ys, a.p8, 0, 8) + (lam * (m == 0 ? 1 : 3) >> 2);
                if (c < best) {
                    best = c;
                    modus = m;
                }
            }
            nachbarn(neu.y, z, neu.ys, bx > 0, by > ab * 2, modus, a.p8);
            modus(s, modus);
            boolean da = umformen(a, quelle.y, qo, quelle.ys, a.p8, 0, 8, qp, 171, a.w[0]) != 0;
            s.bit(cbf(bx, by, ab * 2), da ? 1 : 0);
            rest[o + (i & 1) + (i >> 1) * bs] = da;
            teil(a, s, da, a.w[0], 0, qp, a.p8, 0, 8, neu.y, z, neu.ys);
        }
        int zf = neu.fo(x * 8, y * 8);
        int fo = quelle.fo(x * 8, y * 8);
        int fq = Umformung.farbQp(qp);
        int best = Integer.MAX_VALUE;
        int modus = 0;
        for (int m = 0; m < 4; m++) {
            nachbarn(neu.u, zf, neu.fs, x > 0, y > ab, m, a.p8);
            int c = satd8(a.d, quelle.u, fo, quelle.fs, a.p8, 0, 8);
            nachbarn(neu.v, zf, neu.fs, x > 0, y > ab, m, a.p8);
            c += satd8(a.d, quelle.v, fo, quelle.fs, a.p8, 0, 8) + (lam * (m == 0 ? 1 : 3) >> 2);
            if (c < best) {
                best = c;
                modus = m;
            }
        }
        fmodus(s, modus);
        nachbarn(neu.u, zf, neu.fs, x > 0, y > ab, modus, a.p8);
        boolean da = umformen(a, quelle.u, fo, quelle.fs, a.p8, 0, 8, fq, 171, a.w[0]) != 0;
        s.bit(Strom.K_CBF + 5, da ? 1 : 0);
        teil(a, s, da, a.w[0], 1, fq, a.p8, 0, 8, neu.u, zf, neu.fs);
        nachbarn(neu.v, zf, neu.fs, x > 0, y > ab, modus, a.p8);
        da = umformen(a, quelle.v, fo, quelle.fs, a.p8, 0, 8, fq, 171, a.w[0]) != 0;
        s.bit(Strom.K_CBF + 6, da ? 1 : 0);
        teil(a, s, da, a.w[0], 1, fq, a.p8, 0, 8, neu.v, zf, neu.fs);
    }

    /** Für Tests: das Bild, wie es der Empfänger sieht. */
    void abgr(int[] aus) {
        Farben.zuAbgr(alt, aus);
    }
}
