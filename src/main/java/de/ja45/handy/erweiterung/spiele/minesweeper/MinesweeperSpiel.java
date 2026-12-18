package de.ja45.handy.erweiterung.spiele.minesweeper;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/**
 * Logik von Minesweeper. Die Minen werden erst beim ersten Aufdecken verteilt – das erste Feld und seine
 * Nachbarn sind immer sicher. Tippt man auf eine aufgedeckte Zahl, deren Fahnen stimmen, werden alle
 * übrigen Nachbarn auf einmal aufgedeckt.
 */
public final class MinesweeperSpiel {
    public enum Stufe {
        LEICHT("Leicht", 8, 8, 10), MITTEL("Mittel", 10, 12, 20), SCHWER("Schwer", 10, 14, 32);

        public final String name;
        public final int spalten;
        public final int zeilen;
        public final int minen;

        Stufe(String name, int spalten, int zeilen, int minen) {
            this.name = name;
            this.spalten = spalten;
            this.zeilen = zeilen;
            this.minen = minen;
        }
    }

    public enum Zustand { BEREIT, LAEUFT, GEWONNEN, VERLOREN }

    private final Random zufall;
    private Stufe stufe = Stufe.LEICHT;
    private boolean[] mine;
    private boolean[] offen;
    private boolean[] fahne;
    private int[] zahl;
    private Zustand zustand = Zustand.BEREIT;
    private int ausloeser = -1;
    private long start;
    private long ende;

    public MinesweeperSpiel(Random zufall) {
        this.zufall = zufall;
        neuStarten(Stufe.LEICHT);
    }

    public void neuStarten(Stufe s) {
        stufe = s;
        int n = s.spalten * s.zeilen;
        mine = new boolean[n];
        offen = new boolean[n];
        fahne = new boolean[n];
        zahl = new int[n];
        zustand = Zustand.BEREIT;
        ausloeser = -1;
        start = 0;
        ende = 0;
    }

    public Stufe stufe() {
        return stufe;
    }

    public Zustand zustand() {
        return zustand;
    }

    public boolean offen(int z, int s) {
        return offen[i(z, s)];
    }

    public boolean fahne(int z, int s) {
        return fahne[i(z, s)];
    }

    public boolean mine(int z, int s) {
        return mine[i(z, s)];
    }

    public int zahl(int z, int s) {
        return zahl[i(z, s)];
    }

    /** Das Feld, dessen Mine das Spiel beendet hat (oder -1). */
    public int ausloeser() {
        return ausloeser;
    }

    public int fahnen() {
        int n = 0;
        for (boolean f : fahne) {
            if (f) {
                n++;
            }
        }
        return n;
    }

    public int restMinen() {
        return stufe.minen - fahnen();
    }

    public long sekunden(long jetzt) {
        if (start == 0) {
            return 0;
        }
        return Math.min(999, ((ende > 0 ? ende : jetzt) - start) / 1000);
    }

    public boolean vorbei() {
        return zustand == Zustand.GEWONNEN || zustand == Zustand.VERLOREN;
    }

    /** Fahne setzen oder entfernen. */
    public boolean fahneUmschalten(int z, int s) {
        if (vorbei() || !gueltig(z, s) || offen[i(z, s)]) {
            return false;
        }
        fahne[i(z, s)] = !fahne[i(z, s)];
        return true;
    }

    /**
     * Feld aufdecken. Auf einer aufgedeckten Zahl: Nachbarn aufdecken, wenn die Fahnen stimmen.
     *
     * @return true, wenn sich etwas geändert hat
     */
    public boolean aufdecken(int z, int s, long jetzt) {
        if (vorbei() || !gueltig(z, s) || fahne[i(z, s)]) {
            return false;
        }
        if (zustand == Zustand.BEREIT) {
            minenVerteilen(z, s);
            zustand = Zustand.LAEUFT;
            start = jetzt;
        }
        if (offen[i(z, s)]) {
            return akkord(z, s, jetzt);
        }
        oeffnen(z, s, jetzt);
        pruefen(jetzt);
        return true;
    }

    private boolean akkord(int z, int s, long jetzt) {
        int k = i(z, s);
        if (zahl[k] == 0) {
            return false;
        }
        int fahnenRund = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int ds = -1; ds <= 1; ds++) {
                if (gueltig(z + dz, s + ds) && fahne[i(z + dz, s + ds)]) {
                    fahnenRund++;
                }
            }
        }
        if (fahnenRund != zahl[k]) {
            return false;
        }
        boolean etwas = false;
        for (int dz = -1; dz <= 1; dz++) {
            for (int ds = -1; ds <= 1; ds++) {
                int nz = z + dz;
                int ns = s + ds;
                if (gueltig(nz, ns) && !offen[i(nz, ns)] && !fahne[i(nz, ns)]) {
                    oeffnen(nz, ns, jetzt);
                    etwas = true;
                }
            }
        }
        pruefen(jetzt);
        return etwas;
    }

    private void oeffnen(int z, int s, long jetzt) {
        int k = i(z, s);
        if (mine[k]) {
            offen[k] = true;
            ausloeser = k;
            zustand = Zustand.VERLOREN;
            ende = jetzt;
            return;
        }
        Deque<Integer> warte = new ArrayDeque<>();
        warte.add(k);
        while (!warte.isEmpty()) {
            int c = warte.poll();
            if (offen[c] || fahne[c]) {
                continue;
            }
            offen[c] = true;
            if (zahl[c] == 0) {
                int cz = c / stufe.spalten;
                int cs = c % stufe.spalten;
                for (int dz = -1; dz <= 1; dz++) {
                    for (int ds = -1; ds <= 1; ds++) {
                        if (gueltig(cz + dz, cs + ds) && !offen[i(cz + dz, cs + ds)]) {
                            warte.add(i(cz + dz, cs + ds));
                        }
                    }
                }
            }
        }
    }

    private void pruefen(long jetzt) {
        if (zustand != Zustand.LAEUFT) {
            return;
        }
        for (int k = 0; k < mine.length; k++) {
            if (!mine[k] && !offen[k]) {
                return;
            }
        }
        zustand = Zustand.GEWONNEN;
        ende = jetzt;
        for (int k = 0; k < mine.length; k++) {
            if (mine[k]) {
                fahne[k] = true;
            }
        }
    }

    private void minenVerteilen(int sicherZ, int sicherS) {
        int n = mine.length;
        int gesetzt = 0;
        int frei = 0;
        for (int k = 0; k < n; k++) {
            if (Math.abs(k / stufe.spalten - sicherZ) > 1 || Math.abs(k % stufe.spalten - sicherS) > 1) {
                frei++;
            }
        }
        int ziel = Math.min(stufe.minen, frei);
        while (gesetzt < ziel) {
            int k = zufall.nextInt(n);
            int z = k / stufe.spalten;
            int s = k % stufe.spalten;
            if (mine[k] || (Math.abs(z - sicherZ) <= 1 && Math.abs(s - sicherS) <= 1)) {
                continue;
            }
            mine[k] = true;
            gesetzt++;
        }
        zahlenBerechnen();
    }

    private void zahlenBerechnen() {
        for (int z = 0; z < stufe.zeilen; z++) {
            for (int s = 0; s < stufe.spalten; s++) {
                int n = 0;
                for (int dz = -1; dz <= 1; dz++) {
                    for (int ds = -1; ds <= 1; ds++) {
                        if ((dz != 0 || ds != 0) && gueltig(z + dz, s + ds) && mine[i(z + dz, s + ds)]) {
                            n++;
                        }
                    }
                }
                zahl[i(z, s)] = n;
            }
        }
    }

    private boolean gueltig(int z, int s) {
        return z >= 0 && s >= 0 && z < stufe.zeilen && s < stufe.spalten;
    }

    private int i(int z, int s) {
        return z * stufe.spalten + s;
    }

    /** Nur für Tests: feste Minen setzen (Spiel startet sofort). */
    void minenSetzen(int... felder) {
        java.util.Arrays.fill(mine, false);
        for (int k : felder) {
            mine[k] = true;
        }
        zahlenBerechnen();
        zustand = Zustand.LAEUFT;
        start = 1;
    }
}
