package de.ja45.handy.erweiterung.spiele.zwei048;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Logik von 2048 (ohne Minecraft): Alle Steine rutschen in eine Richtung, zwei gleiche werden zu einem doppelten. */
public final class Spiel2048 {
    public static final int N = 4;

    public enum Richtung { HOCH, RUNTER, LINKS, RECHTS }

    /** Für die Animation: Stein rutscht von → nach (Feld); {@code verschmilzt}: verschwindet dort in einem anderen. */
    public record Bewegung(int von, int nach, int wert, boolean verschmilzt) {
    }

    /** zweitausend.json */
    public static final class Daten {
        public int[] felder;
        public int punkte;
        public int rekord;
        public boolean geschafft;
    }

    private final Random zufall;
    private int[] felder = new int[N * N];
    private int punkte;
    private int rekord;
    /** 2048 erreicht (danach darf man weiterspielen). */
    private boolean geschafft;
    private boolean geradeGeschafft;
    private int neuesFeld = -1;
    private List<Bewegung> bewegungen = List.of();

    public Spiel2048(Random zufall) {
        this.zufall = zufall;
        neuStarten();
    }

    public void laden(Daten d) {
        rekord = Math.max(0, d.rekord);
        if (d.felder == null || d.felder.length != N * N) {
            return;
        }
        int steine = 0;
        for (int f : d.felder) {
            if (f != 0 && (f < 2 || Integer.bitCount(f) != 1)) {
                return; // kaputte Datei: neues Spiel behalten
            }
            steine += f != 0 ? 1 : 0;
        }
        if (steine == 0) {
            return;
        }
        felder = d.felder.clone();
        punkte = Math.max(0, d.punkte);
        geschafft = d.geschafft;
        neuesFeld = -1;
    }

    public Daten speichern() {
        Daten d = new Daten();
        d.felder = felder.clone();
        d.punkte = punkte;
        d.rekord = rekord;
        d.geschafft = geschafft;
        return d;
    }

    public void neuStarten() {
        felder = new int[N * N];
        punkte = 0;
        geschafft = false;
        geradeGeschafft = false;
        bewegungen = List.of();
        neuerStein();
        neuerStein();
        neuesFeld = -1;
    }

    public int feld(int i) {
        return felder[i];
    }

    public int punkte() {
        return punkte;
    }

    public int rekord() {
        return rekord;
    }

    public int neuesFeld() {
        return neuesFeld;
    }

    public List<Bewegung> bewegungen() {
        return bewegungen;
    }

    /** true genau nach dem Zug, der 2048 gebracht hat (bis zum nächsten Zug). */
    public boolean geradeGeschafft() {
        return geradeGeschafft;
    }

    /** Kein freies Feld und keine zwei gleichen nebeneinander. */
    public boolean vorbei() {
        for (int i = 0; i < N * N; i++) {
            if (felder[i] == 0) {
                return false;
            }
            if (i % N < N - 1 && felder[i] == felder[i + 1] || i / N < N - 1 && felder[i] == felder[i + N]) {
                return false;
            }
        }
        return true;
    }

    /** Feld Nr. {@code k} der Reihe {@code r}, gezählt von der Seite, zu der alles rutscht. */
    private static int index(Richtung ri, int r, int k) {
        return switch (ri) {
            case LINKS -> r * N + k;
            case RECHTS -> r * N + (N - 1 - k);
            case HOCH -> k * N + r;
            case RUNTER -> (N - 1 - k) * N + r;
        };
    }

    /** Einen Zug machen. Liefert false, wenn sich nichts bewegt hat (dann kommt auch kein neuer Stein). */
    public boolean ziehen(Richtung ri) {
        int[] neu = new int[N * N];
        List<Bewegung> bew = new ArrayList<>();
        int dazu = 0;
        boolean geaendert = false;
        boolean ziel = false;
        for (int r = 0; r < N; r++) {
            int platz = 0;
            int letzter = 0; // Wert am Platz davor, der noch verschmelzen darf
            for (int k = 0; k < N; k++) {
                int von = index(ri, r, k);
                int w = felder[von];
                if (w == 0) {
                    continue;
                }
                if (letzter == w) {
                    int nach = index(ri, r, platz - 1);
                    neu[nach] = 2 * w;
                    dazu += 2 * w;
                    ziel |= 2 * w == 2048;
                    letzter = 0; // jeder Stein verschmilzt höchstens einmal pro Zug
                    bew.add(new Bewegung(von, nach, w, true));
                    geaendert = true;
                } else {
                    int nach = index(ri, r, platz++);
                    neu[nach] = w;
                    letzter = w;
                    bew.add(new Bewegung(von, nach, w, false));
                    geaendert |= von != nach;
                }
            }
        }
        if (!geaendert) {
            return false;
        }
        felder = neu;
        punkte += dazu;
        rekord = Math.max(rekord, punkte);
        geradeGeschafft = ziel && !geschafft;
        geschafft |= ziel;
        bewegungen = List.copyOf(bew);
        neuerStein();
        return true;
    }

    private void neuerStein() {
        List<Integer> frei = new ArrayList<>();
        for (int i = 0; i < N * N; i++) {
            if (felder[i] == 0) {
                frei.add(i);
            }
        }
        if (frei.isEmpty()) {
            neuesFeld = -1;
            return;
        }
        neuesFeld = frei.get(zufall.nextInt(frei.size()));
        felder[neuesFeld] = zufall.nextInt(10) == 0 ? 4 : 2;
    }

    /** Nur für Tests. */
    void setzen(int... f) {
        felder = f.clone();
    }
}
