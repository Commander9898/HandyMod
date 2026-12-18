package de.ja45.handy.erweiterung.spiele.memory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Logik von Memory: Paare aufdecken. Passen zwei Karten nicht, bleiben sie kurz sichtbar und werden
 * wieder umgedreht. Wer zwischendurch eine dritte Karte antippt, dreht sie sofort um.
 */
public final class MemorySpiel {
    public static final long ZEIGEN_MS = 850;

    public enum Stufe {
        LEICHT("Leicht", 4, 4), MITTEL("Mittel", 4, 5), SCHWER("Schwer", 4, 6);

        public final String name;
        public final int spalten;
        public final int zeilen;

        Stufe(String name, int spalten, int zeilen) {
            this.name = name;
            this.spalten = spalten;
            this.zeilen = zeilen;
        }

        public int paare() {
            return spalten * zeilen / 2;
        }
    }

    private final Random zufall;
    private final int motive;
    private Stufe stufe = Stufe.LEICHT;
    private int[] karten = new int[0];
    private boolean[] gefunden = new boolean[0];
    private boolean[] offen = new boolean[0];
    private int erste = -1;
    private int zweite = -1;
    private long zudeckenUm;
    private int zuege;
    private int paareGefunden;
    private long start;
    private long ende;

    /** @param motive Anzahl verschiedener Bilder, die die Oberfläche zeichnen kann (mindestens 12) */
    public MemorySpiel(Random zufall, int motive) {
        if (motive < Stufe.SCHWER.paare()) {
            throw new IllegalArgumentException("Zu wenige Motive");
        }
        this.zufall = zufall;
        this.motive = motive;
    }

    public void neuStarten(Stufe s, long jetzt) {
        stufe = s;
        List<Integer> alle = new ArrayList<>();
        for (int i = 0; i < motive; i++) {
            alle.add(i);
        }
        Collections.shuffle(alle, zufall);
        List<Integer> stapel = new ArrayList<>();
        for (int i = 0; i < s.paare(); i++) {
            stapel.add(alle.get(i));
            stapel.add(alle.get(i));
        }
        Collections.shuffle(stapel, zufall);
        karten = stapel.stream().mapToInt(Integer::intValue).toArray();
        gefunden = new boolean[karten.length];
        offen = new boolean[karten.length];
        erste = -1;
        zweite = -1;
        zuege = 0;
        paareGefunden = 0;
        start = 0;
        ende = 0;
    }

    public Stufe stufe() {
        return stufe;
    }

    public int anzahl() {
        return karten.length;
    }

    public int motiv(int i) {
        return karten[i];
    }

    public boolean sichtbar(int i) {
        return gefunden[i] || offen[i];
    }

    public boolean gefunden(int i) {
        return gefunden[i];
    }

    public int zuege() {
        return zuege;
    }

    public int paareGefunden() {
        return paareGefunden;
    }

    public boolean fertig() {
        return karten.length > 0 && paareGefunden == stufe.paare();
    }

    /** Sekunden seit dem ersten Tipp (bis zum Ende). */
    public long sekunden(long jetzt) {
        if (start == 0) {
            return 0;
        }
        return ((ende > 0 ? ende : jetzt) - start) / 1000;
    }

    /** Muss regelmäßig aufgerufen werden, damit nicht passende Karten wieder zugedeckt werden. */
    public void tick(long jetzt) {
        if (zweite >= 0 && jetzt >= zudeckenUm) {
            zudecken();
        }
    }

    /**
     * Karte antippen.
     *
     * @return true, wenn sich etwas geändert hat
     */
    public boolean tippen(int i, long jetzt) {
        if (i < 0 || i >= karten.length || fertig() || gefunden[i]) {
            return false;
        }
        if (zweite >= 0) {
            zudecken(); // zwei falsche Karten liegen offen: sofort umdrehen
        }
        if (offen[i]) {
            return false;
        }
        if (start == 0) {
            start = jetzt;
        }
        offen[i] = true;
        if (erste < 0) {
            erste = i;
            return true;
        }
        zuege++;
        if (karten[erste] == karten[i]) {
            gefunden[erste] = true;
            gefunden[i] = true;
            offen[erste] = false;
            offen[i] = false;
            erste = -1;
            paareGefunden++;
            if (fertig()) {
                ende = jetzt;
            }
        } else {
            zweite = i;
            zudeckenUm = jetzt + ZEIGEN_MS;
        }
        return true;
    }

    private void zudecken() {
        if (erste >= 0) {
            offen[erste] = false;
        }
        if (zweite >= 0) {
            offen[zweite] = false;
        }
        erste = -1;
        zweite = -1;
    }
}
