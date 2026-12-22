package de.ja45.handy.erweiterung.spiele.zwei048;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.spiele.zwei048.Spiel2048.Richtung;
import java.util.Random;
import org.junit.jupiter.api.Test;

class Spiel2048Test {
    private final Spiel2048 s = new Spiel2048(new Random(3));

    /** Das Feld ohne den zufälligen neuen Stein. */
    private int[] ohneNeuen() {
        int[] f = new int[16];
        for (int i = 0; i < 16; i++) {
            f[i] = i == s.neuesFeld() ? 0 : s.feld(i);
        }
        return f;
    }

    @Test
    void jederSteinVerschmilztNurEinmal() {
        s.setzen(2, 2, 4, 8, 2, 2, 2, 2, 4, 0, 0, 4, 0, 0, 0, 0);
        assertTrue(s.ziehen(Richtung.LINKS));
        assertArrayEquals(new int[] {4, 4, 8, 0, 4, 4, 0, 0, 8, 0, 0, 0, 0, 0, 0, 0}, ohneNeuen());
        assertEquals(4 + 4 + 4 + 8, s.punkte());
        assertEquals(20, s.rekord());
    }

    @Test
    void alleRichtungen() {
        int[] start = {2, 0, 0, 0, 2, 0, 0, 0, 4, 0, 0, 0, 0, 0, 0, 0};
        s.setzen(start);
        assertTrue(s.ziehen(Richtung.HOCH));
        assertArrayEquals(new int[] {4, 0, 0, 0, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, ohneNeuen());
        s.setzen(start);
        assertTrue(s.ziehen(Richtung.RUNTER));
        assertArrayEquals(new int[] {0, 0, 0, 0, 0, 0, 0, 0, 4, 0, 0, 0, 4, 0, 0, 0}, ohneNeuen());
        s.setzen(start);
        assertTrue(s.ziehen(Richtung.RECHTS));
        assertArrayEquals(new int[] {0, 0, 0, 2, 0, 0, 0, 2, 0, 0, 0, 4, 0, 0, 0, 0}, ohneNeuen());
        s.setzen(start);
        assertFalse(s.ziehen(Richtung.LINKS), "nichts bewegt sich: kein Zug, kein neuer Stein");
    }

    @Test
    void ende() {
        s.setzen(2, 4, 2, 4, 4, 2, 4, 2, 2, 4, 2, 4, 4, 2, 4, 2);
        assertTrue(s.vorbei());
        for (Richtung r : Richtung.values()) {
            assertFalse(s.ziehen(r));
        }
        s.setzen(2, 4, 2, 4, 4, 2, 4, 2, 2, 4, 2, 4, 4, 2, 4, 4);
        assertFalse(s.vorbei());
    }

    @Test
    void geschafftNurEinmalGemeldet() {
        s.setzen(1024, 1024, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        s.ziehen(Richtung.LINKS);
        assertTrue(s.geradeGeschafft());
        s.ziehen(Richtung.RUNTER);
        assertFalse(s.geradeGeschafft());
    }

    @Test
    void speichernUndKaputteDatei() {
        s.setzen(2, 4, 8, 16, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        Spiel2048 t = new Spiel2048(new Random(1));
        t.laden(s.speichern());
        for (int i = 0; i < 16; i++) {
            assertEquals(s.feld(i), t.feld(i));
        }
        Spiel2048.Daten kaputt = new Spiel2048.Daten();
        kaputt.felder = new int[] {3, 0, 0};
        kaputt.rekord = 500;
        t.laden(kaputt);
        assertEquals(500, t.rekord());
        assertEquals(16, t.feld(3), "kaputtes Feld wird ignoriert");
        kaputt.felder = new int[16];
        kaputt.felder[0] = 6;
        t.laden(kaputt);
        assertEquals(2, t.feld(0));
    }
}
