package de.ja45.handy.erweiterung.messenger.ton;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mischt die Stimmen mehrerer Teilnehmer (Gruppenanruf) zu einem Strom: pro Sprecher ein kleiner Puffer gegen
 * Netz-Schwankungen, alle 60 ms wird von jedem Sprecher ein Block genommen, mit seiner Lautstärke gewichtet und addiert.
 * Reine Logik ohne Ton-Ausgabe – gut testbar.
 */
public final class Mischer {
    /** So viele Blöcke müssen von einem Sprecher da sein, bevor er abgespielt wird (≈120 ms). */
    static final int VORLAUF = 2;
    /** Mehr wird verworfen (sonst wächst die Verzögerung). */
    static final int MAX = 6;

    private final Map<String, ArrayDeque<short[]>> puffer = new HashMap<>();
    private final Map<String, Boolean> laeuft = new HashMap<>();
    private final Map<String, Float> pegel = new HashMap<>();

    /** Ein Block von einem Sprecher (beliebiger Thread). */
    public synchronized void hinzufuegen(String sprecher, short[] block) {
        ArrayDeque<short[]> q = puffer.computeIfAbsent(sprecher, k -> new ArrayDeque<>());
        q.addLast(block);
        while (q.size() > MAX) {
            q.pollFirst();
        }
    }

    /**
     * Nächsten gemischten Block holen; null, wenn gerade niemand spricht.
     * {@code faktor} liefert die Lautstärke je Sprecher (1 = unverändert).
     */
    public synchronized short[] naechster(java.util.function.ToDoubleFunction<String> faktor) {
        int[] summe = null;
        List<String> weg = new ArrayList<>();
        for (Map.Entry<String, ArrayDeque<short[]>> e : puffer.entrySet()) {
            String s = e.getKey();
            ArrayDeque<short[]> q = e.getValue();
            boolean an = laeuft.getOrDefault(s, false);
            if (!an && q.size() >= VORLAUF) {
                an = true;
            }
            if (!an || q.isEmpty()) {
                laeuft.put(s, false);
                pegel.put(s, 0f);
                if (q.isEmpty()) {
                    weg.add(s);
                }
                continue;
            }
            laeuft.put(s, true);
            short[] b = q.pollFirst();
            pegel.put(s, Ton.pegel(b));
            double f = faktor.applyAsDouble(s);
            if (summe == null) {
                summe = new int[b.length];
            }
            for (int i = 0; i < Math.min(b.length, summe.length); i++) {
                summe[i] += (int) Math.round(b[i] * f);
            }
        }
        for (String s : weg) {
            puffer.remove(s);
        }
        if (summe == null) {
            return null;
        }
        short[] o = new short[summe.length];
        for (int i = 0; i < o.length; i++) {
            o[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, summe[i]));
        }
        return o;
    }

    /** Pegel (0..1) des zuletzt gemischten Blocks eines Sprechers – für den grünen Rand beim Sprechen. */
    public synchronized float pegel(String sprecher) {
        return pegel.getOrDefault(sprecher, 0f);
    }

    public synchronized void leeren() {
        puffer.clear();
        laeuft.clear();
        pegel.clear();
    }
}
