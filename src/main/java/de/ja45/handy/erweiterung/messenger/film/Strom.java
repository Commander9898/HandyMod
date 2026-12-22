package de.ja45.handy.erweiterung.messenger.film;

import java.util.Arrays;

/**
 * Schreibt oder liest die Bits eines Bildstreifens mit einem lernenden Range-Coder: Jede Ja/Nein-Entscheidung hat eine
 * Wahrscheinlichkeit, die sich laufend anpasst – Häufiges kostet dann nur einen Bruchteil eines Bits.
 *
 * Schreiben und Lesen benutzen dieselben Methoden ({@code wert} hinein, derselbe Wert heraus); so können beide Seiten
 * nicht auseinanderlaufen.
 */
final class Strom {
    // ------------------------------------------------------------------ Kontexte
    static final int K_SKIP = 0; // 3
    static final int K_ART = 3; // 2
    static final int K_MV = 5; // 2 × 16
    static final int K_CBF = 37; // 3 + 2 × 2
    static final int K_MODUS = 44; // 8
    static final int K_FMODUS = 52; // 4
    static final int K_LETZTER = 56; // 2 × 8
    static final int K_LETZTER_BIT = 72; // 2 × 8
    static final int K_DA = 88; // 2 × 6 × 3
    static final int K_GR1 = 124; // 2 × 4
    static final int K_GR2 = 132; // 2 × 4
    static final int KONTEXTE = 140;

    private static final byte[] KLASSE = new byte[64];

    static {
        for (int i = 0; i < 64; i++) {
            KLASSE[i] = (byte) (i == 0 ? 0 : i <= 2 ? 1 : i <= 5 ? 2 : i <= 9 ? 3 : i <= 20 ? 4 : 5);
        }
    }

    /** Zwei Schätzungen je Kontext: eine schnelle und eine träge; benutzt wird der Mittelwert. */
    final int[] schnell = new int[KONTEXTE];
    final int[] traege = new int[KONTEXTE];

    private boolean schreibt;
    private byte[] puffer = new byte[4096];
    private int pos;
    private int ende;
    private int bereich;
    private long tief;
    private int code;
    private int merk;
    private long merkAnzahl;

    Strom() {
        neu();
    }

    /** Alles Gelernte vergessen (bei jedem Vollbild). */
    void neu() {
        Arrays.fill(schnell, 32768);
        Arrays.fill(traege, 32768);
    }

    void gelerntVon(Strom s) {
        System.arraycopy(s.schnell, 0, schnell, 0, KONTEXTE);
        System.arraycopy(s.traege, 0, traege, 0, KONTEXTE);
    }

    // ------------------------------------------------------------------ Range-Coder

    void schreiben() {
        schreibt = true;
        pos = 0;
        bereich = -1;
        tief = 0;
        merk = 0;
        merkAnzahl = 1;
    }

    /** Liest {@code laenge} Bytes ab {@code von}. */
    void lesen(byte[] daten, int von, int laenge) {
        schreibt = false;
        puffer = daten;
        pos = von;
        ende = von + laenge;
        bereich = -1;
        code = 0;
        for (int i = 0; i < 5; i++) {
            code = code << 8 | naechstes();
        }
    }

    private int naechstes() {
        // Kaputte Daten dürfen nie über das Ende hinaus lesen; das Bild wird dann verworfen
        if (pos >= ende + 8) {
            throw new IllegalStateException("Bilddaten zu kurz");
        }
        int w = pos < ende ? puffer[pos] & 255 : 0;
        pos++;
        return w;
    }

    private void raus() {
        if (tief < 0xFF000000L || tief > 0xFFFFFFFFL) {
            int uebertrag = (int) (tief >>> 32);
            int m = merk;
            do {
                if (pos == puffer.length) {
                    puffer = Arrays.copyOf(puffer, puffer.length * 2);
                }
                puffer[pos++] = (byte) (m + uebertrag);
                m = 0xFF;
            } while (--merkAnzahl != 0);
            merk = (int) (tief >>> 24) & 255;
        }
        merkAnzahl++;
        tief = (tief & 0x00FFFFFFL) << 8;
    }

    /** Fertig geschrieben: die Bytes. */
    byte[] fertig() {
        for (int i = 0; i < 5; i++) {
            raus();
        }
        return Arrays.copyOf(puffer, pos);
    }

    int bytes() {
        return pos + (int) merkAnzahl;
    }

    /** Ein Bit mit Kontext. */
    int bit(int k, int wert) {
        int a = schnell[k];
        int c = traege[k];
        int p = (a + c) >>> 5;
        if (p < 24) {
            p = 24;
        } else if (p > 4072) {
            p = 4072;
        }
        int grenze = (bereich >>> 12) * p;
        if (schreibt ? wert == 0 : (code ^ 0x80000000) < (grenze ^ 0x80000000)) {
            bereich = grenze;
            schnell[k] = a + ((65535 - a) >> 4);
            traege[k] = c + ((65535 - c) >> 7);
            wert = 0;
        } else {
            if (schreibt) {
                tief += grenze & 0xFFFFFFFFL;
            } else {
                code -= grenze;
            }
            bereich -= grenze;
            schnell[k] = a - (a >> 4);
            traege[k] = c - (c >> 7);
            wert = 1;
        }
        while ((bereich & 0xFF000000) == 0) {
            bereich <<= 8;
            if (schreibt) {
                raus();
            } else {
                code = code << 8 | naechstes();
            }
        }
        return wert;
    }

    /** {@code n} Bits ohne Kontext (alle gleich wahrscheinlich), höchstes zuerst. */
    int roh(int wert, int n) {
        int r = 0;
        for (int i = n - 1; i >= 0; i--) {
            bereich >>>= 1;
            int bit;
            if (schreibt) {
                bit = wert >> i & 1;
                if (bit != 0) {
                    tief += bereich & 0xFFFFFFFFL;
                }
            } else {
                bit = (code ^ 0x80000000) >= (bereich ^ 0x80000000) ? 1 : 0;
                if (bit != 0) {
                    code -= bereich;
                }
            }
            r = r << 1 | bit;
            while ((bereich & 0xFF000000) == 0) {
                bereich <<= 8;
                if (schreibt) {
                    raus();
                } else {
                    code = code << 8 | naechstes();
                }
            }
        }
        return r;
    }

    // ------------------------------------------------------------------ Bausteine

    /** Unterschied einer Bewegungs-Komponente zur Vorhersage ({@code achse} 0 = x, 1 = y). */
    int bewegung(int achse, int wert) {
        int k = K_MV + achse * 16;
        if (bit(k, wert == 0 ? 0 : 1) == 0) {
            return 0;
        }
        int m = Math.abs(wert);
        int stellen = schreibt ? 31 - Integer.numberOfLeadingZeros(m) : 0;
        int n = 0;
        while (n < 12 && bit(k + 1 + n, n < stellen ? 1 : 0) == 1) {
            n++;
        }
        m = 1 << n | roh(m & (1 << n) - 1, n);
        return roh(wert < 0 ? 1 : 0, 1) == 1 ? -m : m;
    }

    /**
     * Die 64 Werte eines Blocks in Zickzack-Reihenfolge, vom letzten Wert ungleich 0 rückwärts. {@code f} = 1 für
     * Farbflächen. Beim Lesen muss {@code w} vorher leer sein.
     */
    void werte(int[] w, int[] zickzack, int f) {
        int letzter = 0;
        if (schreibt) {
            letzter = 63;
            while (letzter > 0 && w[zickzack[letzter]] == 0) {
                letzter--;
            }
        }
        int k = K_LETZTER + f * 8;
        int stellen = 31 - Integer.numberOfLeadingZeros(letzter + 1);
        int n = 0;
        while (n < 6 && bit(k + n, n < stellen ? 1 : 0) == 1) {
            n++;
        }
        if (n > 0) {
            int rest = letzter + 1 - (1 << n);
            int oben = bit(K_LETZTER_BIT + f * 8 + n, rest >> n - 1 & 1);
            rest = oben << n - 1 | roh(rest & (1 << n - 1) - 1, n - 1);
            letzter = rest + (1 << n) - 1;
        } else {
            letzter = 0;
        }
        if (letzter > 63) {
            throw new IllegalStateException("Block kaputt");
        }
        int nah = 0; // wie groß waren die letzten Werte?
        int grosse = 0;
        int da = K_DA + f * 18;
        int gr1 = K_GR1 + f * 4;
        int gr2 = K_GR2 + f * 4;
        for (int i = letzter; i >= 0; i--) {
            int o = zickzack[i];
            int x = w[o];
            if (i != letzter && bit(da + KLASSE[i] * 3 + Math.min(2, nah), x == 0 ? 0 : 1) == 0) {
                nah >>= 1;
                continue;
            }
            int m = Math.abs(x);
            int s = Math.min(3, grosse);
            if (bit(gr1 + s, m > 1 ? 1 : 0) == 0) {
                m = 1;
            } else if (bit(gr2 + s, m > 2 ? 1 : 0) == 0) {
                m = 2;
                grosse++;
            } else {
                m = 3 + rest(m - 3, grosse >= 3 ? 1 : 0);
                grosse++;
            }
            nah = (nah + 1 >> 1) + (m > 2 ? 2 : 1);
            w[o] = roh(x < 0 ? 1 : 0, 1) == 1 ? -m : m;
        }
    }

    /** Exp-Golomb für die seltenen großen Werte. */
    private int rest(int wert, int k) {
        int n = 0;
        int x = wert + (1 << k);
        int stellen = schreibt ? 31 - Integer.numberOfLeadingZeros(x) - k : 0;
        while (n < 14 && roh(n < stellen ? 1 : 0, 1) == 1) {
            n++;
        }
        int bits = n + k;
        return (1 << bits | roh(x & (1 << bits) - 1, bits)) - (1 << k);
    }
}
