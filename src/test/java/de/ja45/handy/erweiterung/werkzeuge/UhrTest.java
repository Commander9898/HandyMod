package de.ja45.handy.erweiterung.werkzeuge;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.werkzeuge.uhr.Stoppuhr;
import de.ja45.handy.erweiterung.werkzeuge.uhr.Timer;
import de.ja45.handy.erweiterung.werkzeuge.uhr.Wecker;
import org.junit.jupiter.api.Test;

class UhrTest {
    @Test
    void weckerSpielzeit() {
        assertEquals(0, new Wecker(true, 6, 0, "").tick());
        assertEquals(12000, new Wecker(true, 18, 0, "").tick());
        assertEquals(18000, new Wecker(true, 0, 0, "").tick());
        assertEquals(500, new Wecker(true, 6, 30, "").tick());
        assertTrue(Wecker.ueberschritten(11990, 12010, 12000));
        assertFalse(Wecker.ueberschritten(12000, 12010, 12000), "nicht doppelt");
        assertTrue(Wecker.ueberschritten(23990, 24010, 0), "über Mitternacht (6:00)");
        assertTrue(Wecker.ueberschritten(3L * 24000 + 11999, 3L * 24000 + 12001, 12000), "späterer Tag");
        assertFalse(Wecker.ueberschritten(1000, 13000 + 5000, 12000), "Zeitsprung durch Schlafen");
        assertFalse(Wecker.ueberschritten(5000, 4000, 12000), "Zeit zurückgesetzt");
    }

    @Test
    void timer() {
        Timer t = new Timer();
        t.dauer(60_000);
        t.start(1000);
        assertEquals(30_000, t.rest(31_000));
        t.pause(31_000);
        assertEquals(30_000, t.rest(90_000), "pausiert");
        t.start(100_000);
        assertFalse(t.abgelaufen(129_000));
        assertTrue(t.abgelaufen(130_000));
        assertFalse(t.abgelaufen(131_000), "nur einmal");
        assertEquals("4:59", Timer.format(298_100));
        assertEquals("1:00:00", Timer.format(3_600_000));
    }

    @Test
    void stoppuhr() {
        Stoppuhr s = new Stoppuhr();
        s.startStopp(0);
        s.runde(10_000);
        s.runde(25_000);
        s.startStopp(30_000);
        assertEquals(30_000, s.ms(99_999));
        assertEquals(15_000, s.runden().get(0));
        assertEquals(10_000, s.runden().get(1));
        assertEquals("00:30,00", Stoppuhr.format(30_000));
        s.zuruecksetzen();
        assertEquals(0, s.ms(5));
    }
}
