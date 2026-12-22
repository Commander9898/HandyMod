package de.ja45.handy.erweiterung.spiele.snake;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.spiele.snake.SnakeSpiel.Richtung;
import de.ja45.handy.erweiterung.spiele.snake.SnakeSpiel.Zustand;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SnakeSpielTest {
    private final SnakeSpiel s = new SnakeSpiel(new Random(1));

    private static int feld(int spalte, int zeile) {
        return zeile * SnakeSpiel.SPALTEN + spalte;
    }

    @Test
    void startetErstBeimLenkenUndLaeuftDannWeiter() {
        s.apfelSetzen(0);
        int kopf = s.schlange().get(0);
        s.tick(100_000);
        assertEquals(Zustand.BEREIT, s.zustand());
        assertEquals(kopf, s.schlange().get(0));
        s.lenken(Richtung.RECHTS, 1000);
        s.tick(1000 + s.schrittMs() - 1);
        assertEquals(kopf, s.schlange().get(0));
        s.tick(1000 + s.schrittMs());
        assertEquals(kopf + 1, s.schlange().get(0));
        assertEquals(3, s.schlange().size());
    }

    @Test
    void apfelMachtLaengerUndSchneller() {
        long vorher = s.schrittMs();
        s.apfelSetzen(s.schlange().get(0) + 1);
        s.lenken(Richtung.RECHTS, 0);
        s.schritt();
        assertEquals(4, s.schlange().size());
        assertEquals(1, s.punkte());
        assertTrue(s.schrittMs() < vorher);
        assertFalse(s.schlange().contains(s.apfel()), "Apfel liegt nie auf der Schlange");
    }

    @Test
    void umdrehenGehtNichtAberSchnellerHakenSchon() {
        s.apfelSetzen(0);
        s.lenken(Richtung.LINKS, 0);
        s.schritt();
        assertEquals(Zustand.LAEUFT, s.zustand());
        assertEquals(Richtung.RECHTS, s.richtung());
        // hoch und sofort links: beides nacheinander, nicht nur das letzte
        s.lenken(Richtung.HOCH, 0);
        s.lenken(Richtung.LINKS, 0);
        s.schritt();
        assertEquals(Richtung.HOCH, s.richtung());
        s.schritt();
        assertEquals(Richtung.LINKS, s.richtung());
        assertEquals(Zustand.LAEUFT, s.zustand());
    }

    @Test
    void wandBeendet() {
        s.apfelSetzen(0);
        s.lenken(Richtung.RECHTS, 0);
        for (int i = 0; i < SnakeSpiel.SPALTEN; i++) {
            s.schritt();
        }
        assertEquals(Zustand.VORBEI, s.zustand());
        s.lenken(Richtung.HOCH, 0);
        assertEquals(Zustand.VORBEI, s.zustand());
        s.neuStarten();
        assertEquals(Zustand.BEREIT, s.zustand());
        assertEquals(0, s.punkte());
    }

    @Test
    void eigenerKoerperBeendetAberSchwanzfeldIstFrei() {
        // auf Länge 5 fressen, dann im engsten Kreis: 5 lang beißt sich, 4 lang nicht
        s.lenken(Richtung.RECHTS, 0);
        s.apfelSetzen(s.schlange().get(0) + 1);
        s.schritt();
        s.apfelSetzen(0);
        for (Richtung r : List.of(Richtung.HOCH, Richtung.LINKS, Richtung.RUNTER, Richtung.RECHTS)) {
            s.lenken(r, 0);
            s.schritt();
        }
        assertEquals(Zustand.LAEUFT, s.zustand(), "4 lang: der Schwanz rückt rechtzeitig weg");
        s.neuStarten();
        s.lenken(Richtung.RECHTS, 0);
        for (int i = 0; i < 2; i++) {
            s.apfelSetzen(s.schlange().get(0) + 1);
            s.schritt();
        }
        s.apfelSetzen(0);
        for (Richtung r : List.of(Richtung.HOCH, Richtung.LINKS, Richtung.RUNTER)) {
            s.lenken(r, 0);
            s.schritt();
        }
        assertEquals(Zustand.VORBEI, s.zustand());
    }

    @Test
    void pauseHaeltAnUndRueckkehrSpringtNicht() {
        s.apfelSetzen(0);
        s.lenken(Richtung.RECHTS, 0);
        s.pause();
        int kopf = s.schlange().get(0);
        s.tick(50_000);
        assertEquals(kopf, s.schlange().get(0));
        s.lenken(Richtung.HOCH, 60_000);
        s.tick(60_001);
        assertEquals(kopf, s.schlange().get(0));
        assertTrue(s.schlange().get(0) != feld(0, 0));
    }
}
