package de.ja45.handy.erweiterung.spiele.snake;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/** Logik von Snake (ohne Minecraft): Schlange lenken, Äpfel fressen, nicht gegen die Wand oder sich selbst. */
public final class SnakeSpiel {
    public static final int SPALTEN = 14;
    public static final int ZEILEN = 16;
    static final long LANGSAM_MS = 190;
    static final long SCHNELL_MS = 80;

    public enum Zustand { BEREIT, LAEUFT, PAUSE, VORBEI, GEWONNEN }

    public enum Richtung {
        HOCH(0, -1), RUNTER(0, 1), LINKS(-1, 0), RECHTS(1, 0);

        final int dx;
        final int dy;

        Richtung(int dx, int dy) {
            this.dx = dx;
            this.dy = dy;
        }

        boolean gegenteil(Richtung r) {
            return dx == -r.dx && dy == -r.dy;
        }
    }

    private final Random zufall;
    /** Kopf vorn, Schwanz hinten; Feld = zeile * SPALTEN + spalte. */
    private final Deque<Integer> schlange = new ArrayDeque<>();
    /** Bis zu zwei Richtungen vormerken, damit schnelle Haken (hoch, dann links) nicht verloren gehen. */
    private final Deque<Richtung> vorgemerkt = new ArrayDeque<>();
    private Richtung richtung = Richtung.RECHTS;
    private Zustand zustand = Zustand.BEREIT;
    private int apfel;
    private int punkte;
    private long naechster;

    public SnakeSpiel(Random zufall) {
        this.zufall = zufall;
        neuStarten();
    }

    public void neuStarten() {
        schlange.clear();
        vorgemerkt.clear();
        richtung = Richtung.RECHTS;
        int mitte = ZEILEN / 2 * SPALTEN + 4;
        schlange.add(mitte);
        schlange.add(mitte - 1);
        schlange.add(mitte - 2);
        punkte = 0;
        zustand = Zustand.BEREIT;
        apfelLegen();
    }

    public Zustand zustand() {
        return zustand;
    }

    public int punkte() {
        return punkte;
    }

    public int apfel() {
        return apfel;
    }

    /** Felder der Schlange, Kopf zuerst. */
    public List<Integer> schlange() {
        return new ArrayList<>(schlange);
    }

    public Richtung richtung() {
        return richtung;
    }

    public boolean vorbei() {
        return zustand == Zustand.VORBEI || zustand == Zustand.GEWONNEN;
    }

    /** Zeit pro Schritt: wird mit jedem Apfel kürzer. */
    public long schrittMs() {
        return Math.max(SCHNELL_MS, LANGSAM_MS - punkte * 4L);
    }

    /** Lenken; der erste Druck startet das Spiel, in der Pause geht es weiter. */
    public void lenken(Richtung r, long jetzt) {
        if (vorbei()) {
            return;
        }
        if (zustand != Zustand.LAEUFT) {
            zustand = Zustand.LAEUFT;
            naechster = jetzt + schrittMs();
        }
        Richtung letzte = vorgemerkt.isEmpty() ? richtung : vorgemerkt.peekLast();
        if (r != letzte && !r.gegenteil(letzte) && vorgemerkt.size() < 2) {
            vorgemerkt.add(r);
        }
    }

    public void pause() {
        if (zustand == Zustand.LAEUFT) {
            zustand = Zustand.PAUSE;
        }
    }

    /** Regelmäßig aufrufen; macht so viele Schritte, wie Zeit vergangen ist (höchstens drei). */
    public void tick(long jetzt) {
        for (int i = 0; i < 3 && zustand == Zustand.LAEUFT && jetzt >= naechster; i++) {
            schritt();
            naechster += schrittMs();
        }
        if (zustand == Zustand.LAEUFT && jetzt > naechster + 1000) {
            naechster = jetzt + schrittMs(); // Handy war kurz weg
        }
    }

    void schritt() {
        if (!vorgemerkt.isEmpty()) {
            richtung = vorgemerkt.poll();
        }
        int kopf = schlange.peekFirst();
        int s = kopf % SPALTEN + richtung.dx;
        int z = kopf / SPALTEN + richtung.dy;
        if (s < 0 || z < 0 || s >= SPALTEN || z >= ZEILEN) {
            zustand = Zustand.VORBEI;
            return;
        }
        int neu = z * SPALTEN + s;
        boolean frisst = neu == apfel;
        if (!frisst) {
            schlange.pollLast(); // der Schwanz rückt weg, bevor der Kopf dort ankommt
        }
        if (schlange.contains(neu)) {
            zustand = Zustand.VORBEI;
            return;
        }
        schlange.addFirst(neu);
        if (frisst) {
            punkte++;
            if (schlange.size() == SPALTEN * ZEILEN) {
                zustand = Zustand.GEWONNEN;
            } else {
                apfelLegen();
            }
        }
    }

    private void apfelLegen() {
        List<Integer> frei = new ArrayList<>();
        for (int i = 0; i < SPALTEN * ZEILEN; i++) {
            if (!schlange.contains(i)) {
                frei.add(i);
            }
        }
        apfel = frei.isEmpty() ? -1 : frei.get(zufall.nextInt(frei.size()));
    }

    /** Nur für Tests. */
    void apfelSetzen(int feld) {
        apfel = feld;
    }
}
