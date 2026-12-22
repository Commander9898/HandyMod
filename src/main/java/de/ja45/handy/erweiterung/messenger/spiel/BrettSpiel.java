package de.ja45.handy.erweiterung.messenger.spiel;

import java.util.ArrayList;
import java.util.List;

/**
 * Regeln für Brettspiele zu zweit (ohne Minecraft): Vier gewinnt (7×6, Steine fallen nach unten) und Tic-Tac-Toe (3×3).
 * Ein Spiel ist nur die Liste der Züge – beide Handys rechnen daraus dasselbe Brett aus. Spieler 1 fängt an.
 */
public final class BrettSpiel {
    public enum Art {
        VIER("vier", "Vier gewinnt", 7, 6, 4), TTT("ttt", "Tic-Tac-Toe", 3, 3, 3);

        public final String id;
        public final String name;
        public final int spalten;
        public final int zeilen;
        final int reihe;

        Art(String id, String name, int spalten, int zeilen, int reihe) {
            this.id = id;
            this.name = name;
            this.spalten = spalten;
            this.zeilen = zeilen;
            this.reihe = reihe;
        }

        public static Art von(String id) {
            for (Art a : values()) {
                if (a.id.equals(id)) {
                    return a;
                }
            }
            return null;
        }
    }

    public static final int UNENTSCHIEDEN = 3;

    private final Art art;
    /** 0 = leer, 1/2 = Spieler; Zeile 0 ist oben. */
    private final int[] feld;
    private final List<Integer> zuege = new ArrayList<>();
    private int sieger;
    private int[] linie = new int[0];
    private int letztes = -1;

    public BrettSpiel(Art art) {
        this.art = art;
        this.feld = new int[art.spalten * art.zeilen];
    }

    /** Spielt einen Zugverlauf nach; {@code null}, wenn ein Zug darin nicht erlaubt ist. */
    public static BrettSpiel aus(Art art, List<Integer> zuege) {
        if (art == null || zuege == null) {
            return null;
        }
        BrettSpiel b = new BrettSpiel(art);
        for (Integer z : zuege) {
            if (z == null || !b.ziehen(z)) {
                return null;
            }
        }
        return b;
    }

    public Art art() {
        return art;
    }

    public List<Integer> zuege() {
        return List.copyOf(zuege);
    }

    public int feld(int zeile, int spalte) {
        return feld[zeile * art.spalten + spalte];
    }

    /** Wer ist dran (1 oder 2)? */
    public int amZug() {
        return zuege.size() % 2 + 1;
    }

    /** 0 = läuft noch, 1/2 = Sieger, 3 = unentschieden. */
    public int sieger() {
        return sieger;
    }

    public boolean vorbei() {
        return sieger != 0;
    }

    /** Felder (Index) der gewinnenden Reihe. */
    public int[] linie() {
        return linie.clone();
    }

    /** Feld (Index) des letzten Zugs oder -1. */
    public int letztes() {
        return letztes;
    }

    /** Wo landet ein Stein? {@code zug}: Spalte (Vier gewinnt) oder Feld (Tic-Tac-Toe). -1 = nicht erlaubt. */
    public int ziel(int zug) {
        if (vorbei() || zug < 0) {
            return -1;
        }
        if (art == Art.TTT) {
            return zug < feld.length && feld[zug] == 0 ? zug : -1;
        }
        if (zug >= art.spalten) {
            return -1;
        }
        for (int z = art.zeilen - 1; z >= 0; z--) {
            if (feld[z * art.spalten + zug] == 0) {
                return z * art.spalten + zug;
            }
        }
        return -1;
    }

    public boolean ziehen(int zug) {
        int k = ziel(zug);
        if (k < 0) {
            return false;
        }
        int wer = amZug();
        feld[k] = wer;
        letztes = k;
        zuege.add(zug);
        pruefen(k, wer);
        return true;
    }

    private void pruefen(int k, int wer) {
        int z0 = k / art.spalten;
        int s0 = k % art.spalten;
        for (int[] r : new int[][] {{0, 1}, {1, 0}, {1, 1}, {1, -1}}) {
            List<Integer> l = new ArrayList<>();
            int z = z0;
            int s = s0;
            while (drin(z - r[0], s - r[1]) && feld(z - r[0], s - r[1]) == wer) {
                z -= r[0];
                s -= r[1];
            }
            while (drin(z, s) && feld(z, s) == wer) {
                l.add(z * art.spalten + s);
                z += r[0];
                s += r[1];
            }
            if (l.size() >= art.reihe) {
                sieger = wer;
                linie = l.stream().mapToInt(Integer::intValue).toArray();
                return;
            }
        }
        if (zuege.size() == feld.length) {
            sieger = UNENTSCHIEDEN;
        }
    }

    private boolean drin(int z, int s) {
        return z >= 0 && s >= 0 && z < art.zeilen && s < art.spalten;
    }

    /**
     * Darf der empfangene Verlauf den eigenen ersetzen? Ja, wenn er genau um den einen Zug des Gegners länger ist.
     *
     * @param ichBin eigene Spielernummer
     */
    public static boolean neuerZug(Art art, List<Integer> eigener, List<Integer> empfangen, int ichBin) {
        if (empfangen == null || empfangen.size() != eigener.size() + 1 || !empfangen.subList(0, eigener.size()).equals(eigener)) {
            return false;
        }
        boolean gegnerDran = eigener.size() % 2 + 1 != ichBin;
        return gegnerDran && aus(art, empfangen) != null;
    }
}
