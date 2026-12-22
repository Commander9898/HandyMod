package de.ja45.handy.erweiterung.messenger.leitung;

import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusException;
import java.util.HashMap;
import java.util.Map;

/**
 * Stimme eines Teilnehmers: gleicht aus, dass Pakete ungleichmäßig ankommen, und überbrückt verlorene. Der Vorrat (und
 * damit die Verzögerung) ist so klein wie möglich und wächst nur, wenn es Lücken gibt.
 */
public final class TonPuffer {
    /** 20 ms bei 48 kHz. */
    public static final int BLOCK = 960;
    private static final int MAX_VORRAT = 12;

    private final Map<Integer, Object> da = new HashMap<>();
    private OpusDecoder dekodierer;
    private int naechste;
    private boolean laeuft;
    private int vorrat;
    private int luecken;
    private int kleinster = 99;
    private int seitPruefung;
    private float pegel;
    private int altNr;

    public TonPuffer(int vorrat) {
        this.vorrat = vorrat;
    }

    /** Opus-Block Nummer {@code nr}. */
    public synchronized void opus(int nr, byte[] d) {
        rein(nr, d);
    }

    /** Fertiger 48-kHz-Block (von jemandem mit alter Mod-Version). */
    public synchronized void pcm(short[] s) {
        rein(altNr++ & 0xFFFF, s);
    }

    private void rein(int nr, Object o) {
        if (laeuft && BildEmpfang.abstand(nr, naechste) < 0) {
            return; // zu spät (oder die Wiederholung zur Sicherheit)
        }
        if (da.size() > 60) {
            da.clear();
            laeuft = false;
        }
        da.putIfAbsent(nr, o);
    }

    /** Nächste 20 ms, oder null bei Stille. */
    public synchronized short[] naechster() {
        if (!laeuft) {
            if (da.size() < vorrat) {
                pegel = 0;
                return null;
            }
            naechste = kleinste();
            laeuft = true;
            luecken = 0;
        }
        kleinster = Math.min(kleinster, da.size());
        if (++seitPruefung >= 150) {
            // 3 Sekunden lang lag immer mehr da als nötig: einen Block überspringen, dann ist man wieder näher dran
            if (kleinster > 1 && (pegel < 0.05f || kleinster > 3)) {
                da.remove(naechste);
                naechste = naechste + 1 & 0xFFFF;
                vorrat = Math.max(2, vorrat - 1);
            }
            seitPruefung = 0;
            kleinster = 99;
        }
        Object o = da.remove(naechste);
        if (o == null) {
            luecken++;
            if (da.isEmpty() && luecken > 3) {
                laeuft = false;
                vorrat = Math.min(MAX_VORRAT, vorrat + 1);
                pegel = 0;
                return null;
            }
            if (!da.isEmpty()) {
                int k = kleinste();
                if (BildEmpfang.abstand(k, naechste) > 10) {
                    naechste = k; // große Lücke (war stumm): nicht alles einzeln überbrücken
                    o = da.remove(k);
                }
            }
        } else {
            luecken = 0;
        }
        naechste = naechste + 1 & 0xFFFF;
        short[] s = o instanceof short[] fertig ? fertig : dekodieren((byte[]) o);
        pegel = pegel(s);
        return s;
    }

    private int kleinste() {
        int k = -1;
        for (int n : da.keySet()) {
            if (k < 0 || BildEmpfang.abstand(n, k) < 0) {
                k = n;
            }
        }
        return k;
    }

    private short[] dekodieren(byte[] d) {
        short[] s = new short[BLOCK];
        try {
            if (dekodierer == null) {
                dekodierer = new OpusDecoder(48000, 1);
            }
            dekodierer.decode(d, 0, d == null ? 0 : d.length, s, 0, BLOCK, false);
        } catch (OpusException | RuntimeException e) {
            return new short[BLOCK];
        }
        return s;
    }

    public static float pegel(short[] s) {
        long summe = 0;
        for (short v : s) {
            summe += (long) v * v;
        }
        return s.length == 0 ? 0 : (float) Math.min(1.0, Math.sqrt(summe / (double) s.length) / 8000.0);
    }

    public synchronized float pegel() {
        return pegel;
    }

    synchronized int vorrat() {
        return vorrat;
    }
}
