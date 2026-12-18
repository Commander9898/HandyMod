package de.ja45.handy.erweiterung.spiele.minesweeper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

class MinesweeperSpielTest {
    @Test
    void ersterKlickIstImmerSicherUndOeffnetFlaeche() {
        for (int seed = 0; seed < 50; seed++) {
            MinesweeperSpiel m = new MinesweeperSpiel(new Random(seed));
            m.neuStarten(MinesweeperSpiel.Stufe.SCHWER);
            m.aufdecken(5, 5, 1000);
            assertNotEquals(MinesweeperSpiel.Zustand.VERLOREN, m.zustand());
            assertEquals(0, m.zahl(5, 5), "Nachbarn sind minenfrei -> leere Fläche");
            int minen = 0;
            for (int z = 0; z < 14; z++) {
                for (int s = 0; s < 10; s++) {
                    if (m.mine(z, s)) {
                        minen++;
                    }
                }
            }
            assertEquals(32, minen);
        }
    }

    @Test
    void zahlenFahnenAkkordUndVerlieren() {
        MinesweeperSpiel m = new MinesweeperSpiel(new Random(1));
        m.minenSetzen(0, 2); // Zeile 0: Spalte 0 und 2
        assertEquals(2, m.zahl(0, 1));
        assertEquals(1, m.zahl(1, 0));
        assertTrue(m.fahneUmschalten(0, 0));
        assertFalse(m.aufdecken(0, 0, 5), "Fahne schützt");
        m.aufdecken(1, 1, 5);
        assertTrue(m.offen(1, 1));
        assertEquals(2, m.zahl(1, 1));
        assertFalse(m.aufdecken(1, 1, 6), "Akkord nur mit passenden Fahnen");
        m.fahneUmschalten(0, 2);
        assertTrue(m.aufdecken(1, 1, 7), "Akkord deckt die übrigen Nachbarn auf");
        assertTrue(m.offen(0, 1));
        assertEquals(MinesweeperSpiel.Zustand.GEWONNEN, m.zustand(), "Rest war eine leere Fläche");
    }

    @Test
    void mineAufdeckenVerliert() {
        MinesweeperSpiel m = new MinesweeperSpiel(new Random(3));
        m.minenSetzen(0, 2);
        m.aufdecken(0, 2, 8);
        assertEquals(MinesweeperSpiel.Zustand.VERLOREN, m.zustand());
        assertEquals(2, m.ausloeser());
        assertFalse(m.aufdecken(5, 5, 9), "nach dem Ende passiert nichts mehr");
    }

    @Test
    void gewinnenWennAlleSicherenFelderOffen() {
        MinesweeperSpiel m = new MinesweeperSpiel(new Random(2));
        m.minenSetzen(63);
        m.aufdecken(0, 0, 10);
        assertEquals(MinesweeperSpiel.Zustand.GEWONNEN, m.zustand());
        assertTrue(m.fahne(7, 7), "Minen werden beim Gewinn markiert");
        assertEquals(9, m.restMinen(), "Stufe hat 10 Minen, hier liegt nur 1 (markiert)");
    }

    @Test
    void zufallsSpieleEndenSauber() {
        for (int seed = 0; seed < 30; seed++) {
            Random r = new Random(seed);
            MinesweeperSpiel m = new MinesweeperSpiel(r);
            m.neuStarten(MinesweeperSpiel.Stufe.MITTEL);
            int schritte = 0;
            while (!m.vorbei() && schritte++ < 500) {
                m.aufdecken(r.nextInt(12), r.nextInt(10), schritte);
            }
            assertTrue(m.vorbei());
        }
    }
}
