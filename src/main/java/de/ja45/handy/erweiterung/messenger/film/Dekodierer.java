package de.ja45.handy.erweiterung.messenger.film;

import java.util.Arrays;

/** Setzt empfangene Videobilder zusammen. */
public final class Dekodierer extends Film {
    private final Arbeit[] arbeit = new Arbeit[MAX_STREIFEN];
    private boolean bereit;
    private int naechste;

    public Dekodierer() {
        for (int i = 0; i < arbeit.length; i++) {
            arbeit[i] = new Arbeit();
        }
    }

    public int breite() {
        return b;
    }

    public int hoehe() {
        return h;
    }

    /** Ist {@code d} ein Vollbild (lässt sich ohne Vorgänger zusammensetzen)? */
    public static boolean vollbild(byte[] d) {
        return d.length > Kodierer.KOPF && (d[0] & 1) != 0;
    }

    /**
     * Ein Bild zusammensetzen. Liefert false, wenn es nicht geht (kaputt oder ein Vorgänger fehlt) – dann hilft erst das
     * nächste Vollbild.
     */
    public boolean bild(byte[] d) {
        if (d.length < Kodierer.KOPF + 3 || (d[0] >> 4 & 15) != Kodierer.FASSUNG) {
            return false;
        }
        boolean voll = (d[0] & 1) != 0;
        int n = (d[0] >> 1 & 7) + 1;
        int qp = d[1];
        int breite = (d[2] & 255) * 16;
        int hoehe = (d[3] & 255) * 16;
        int nr = (d[4] & 255) << 8 | d[5] & 255;
        if (qp < 0 || qp > 51 || breite == 0 || hoehe == 0 || breite > 1280 || hoehe > 1280 || breite * hoehe > 1280 * 736 || n > hoehe / 16) {
            return false;
        }
        if (!voll && (!bereit || nr != naechste || breite != b || hoehe != h)) {
            bereit = bereit && nr == naechste;
            return false;
        }
        groesse(breite, hoehe);
        int[] von = new int[n];
        int[] laenge = new int[n];
        int o = Kodierer.KOPF + n * 3;
        for (int i = 0; i < n; i++) {
            int k = Kodierer.KOPF + i * 3;
            if (k + 3 > d.length) {
                return false;
            }
            laenge[i] = (d[k] & 255) << 16 | (d[k + 1] & 255) << 8 | d[k + 2] & 255;
            von[i] = o;
            o += laenge[i];
        }
        if (o != d.length) {
            bereit = false;
            return false;
        }
        try {
            Parallel.tun(n, i -> {
                Strom s = stroeme[i];
                if (voll) {
                    s.neu();
                }
                s.lesen(d, von[i], laenge[i]);
                for (int y = streifenVon(i, n); y < streifenVon(i + 1, n); y++) {
                    for (int x = 0; x < mb; x++) {
                        block(arbeit[i], s, x, y, streifenVon(i, n), voll, qp);
                    }
                }
            });
        } catch (IllegalStateException | IndexOutOfBoundsException e) {
            bereit = false;
            return false;
        }
        glaetten(qp);
        neu.vorlage();
        tauschen();
        naechste = nr + 1 & 0xFFFF;
        bereit = true;
        return true;
    }

    private void block(Arbeit a, Strom s, int x, int y, int ab, boolean voll, int qp) {
        int m = y * mb + x;
        int bs = mb * 2;
        int o = y * 2 * bs + x * 2;
        int g;
        if (voll) {
            g = NEU;
        } else {
            int nah = (x > 0 && art[m - 1] == SKIP ? 1 : 0) + (y > ab && art[m - mb] == SKIP ? 1 : 0);
            if (s.bit(Strom.K_SKIP + nah, 0) == 1) {
                g = SKIP;
            } else if (s.bit(Strom.K_ART, 0) == 0) {
                g = GANZ;
            } else {
                g = s.bit(Strom.K_ART + 1, 0) == 0 ? VIERTEL : NEU;
            }
        }
        art[m] = (byte) g;
        if (g == NEU) {
            mv(o, bs, 0, 0);
            neuAufbauen(a, s, x, y, ab, qp, o, bs);
            return;
        }
        if (g == VIERTEL) {
            for (int i = 0; i < 4; i++) {
                int bx = x * 2 + (i & 1);
                int by = y * 2 + (i >> 1);
                vorhersage(a, bx, by, 1, ab * 2, i != 3);
                int p = by * bs + bx;
                mvx[p] = (short) klemmX(a.vx + s.bewegung(0, 0), bx * 8, 8);
                mvy[p] = (short) klemmY(a.vy + s.bewegung(1, 0), by * 8, 8);
            }
        } else {
            vorhersage(a, x * 2, y * 2, 2, ab * 2, true);
            int vx = a.vx;
            int vy = a.vy;
            if (g == GANZ) {
                vx += s.bewegung(0, 0);
                vy += s.bewegung(1, 0);
            }
            mv(o, bs, klemmX(vx, x * 16, 16), klemmY(vy, y * 16, 16));
        }
        holeBlock(a, x, y, g == VIERTEL);
        int zy = neu.yo(x * 16, y * 16);
        int zf = neu.fo(x * 8, y * 8);
        if (g == SKIP) {
            rest(o, bs, false);
            kopieren(a.py, 0, 16, neu.y, zy, neu.ys, 16);
            kopieren(a.pu, 0, 8, neu.u, zf, neu.fs, 8);
            kopieren(a.pv, 0, 8, neu.v, zf, neu.fs, 8);
            return;
        }
        for (int i = 0; i < 4; i++) {
            int po = (i & 1) * 8 + (i >> 1) * 128;
            int z = zy + (i & 1) * 8 + (i >> 1) * 8 * neu.ys;
            boolean da = s.bit(cbf(x * 2 + (i & 1), y * 2 + (i >> 1), ab * 2), 0) == 1;
            rest[o + (i & 1) + (i >> 1) * bs] = da;
            teil(a, s, da, 0, qp, a.py, po, 16, neu.y, z, neu.ys);
        }
        int fq = Umformung.farbQp(qp);
        teil(a, s, s.bit(Strom.K_CBF + 3, 0) == 1, 1, fq, a.pu, 0, 8, neu.u, zf, neu.fs);
        teil(a, s, s.bit(Strom.K_CBF + 4, 0) == 1, 1, fq, a.pv, 0, 8, neu.v, zf, neu.fs);
    }

    private void neuAufbauen(Arbeit a, Strom s, int x, int y, int ab, int qp, int o, int bs) {
        for (int i = 0; i < 4; i++) {
            int bx = x * 2 + (i & 1);
            int by = y * 2 + (i >> 1);
            int modus = modus(s, 0);
            int z = neu.yo(bx * 8, by * 8);
            nachbarn(neu.y, z, neu.ys, bx > 0, by > ab * 2, modus, a.p8);
            boolean da = s.bit(cbf(bx, by, ab * 2), 0) == 1;
            rest[o + (i & 1) + (i >> 1) * bs] = da;
            teil(a, s, da, 0, qp, a.p8, 0, 8, neu.y, z, neu.ys);
        }
        int modus = fmodus(s, 0);
        int fq = Umformung.farbQp(qp);
        int zf = neu.fo(x * 8, y * 8);
        nachbarn(neu.u, zf, neu.fs, x > 0, y > ab, modus, a.p8);
        teil(a, s, s.bit(Strom.K_CBF + 5, 0) == 1, 1, fq, a.p8, 0, 8, neu.u, zf, neu.fs);
        nachbarn(neu.v, zf, neu.fs, x > 0, y > ab, modus, a.p8);
        teil(a, s, s.bit(Strom.K_CBF + 6, 0) == 1, 1, fq, a.p8, 0, 8, neu.v, zf, neu.fs);
    }

    private static void teil(Arbeit a, Strom s, boolean da, int f, int qp, byte[] p, int po, int ps, byte[] z, int o, int zs) {
        if (!da) {
            kopieren(p, po, ps, z, o, zs, 8);
            return;
        }
        int[] w = a.w[0];
        Arrays.fill(w, 0);
        s.werte(w, Umformung.ZICKZACK, f);
        Umformung.verfeinern(w, a.koeff, qp);
        Umformung.zurueck(a.koeff, a.tmp);
        addieren(p, po, ps, a.koeff, z, o, zs);
    }

    /** Fertiges Bild als ABGR (so will es {@code NativeImage}), Zeilen dicht gepackt. */
    public void abgr(int[] aus) {
        Farben.zuAbgr(alt, aus);
    }
}
