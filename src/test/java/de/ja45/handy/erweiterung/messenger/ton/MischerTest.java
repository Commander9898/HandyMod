package de.ja45.handy.erweiterung.messenger.ton;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class MischerTest {
    private static short[] block(int wert) {
        short[] s = new short[960];
        Arrays.fill(s, (short) wert);
        return s;
    }

    @Test
    void wartetAufVorlaufDannMischt() {
        Mischer m = new Mischer();
        m.hinzufuegen("A", block(1000));
        assertNull(m.naechster(n -> 1), "erst ab 2 Blöcken Puffer");
        m.hinzufuegen("A", block(1000));
        m.hinzufuegen("B", block(500));
        m.hinzufuegen("B", block(500));
        short[] o = m.naechster(n -> 1);
        assertEquals(1500, o[0], "beide addiert");
        assertTrue(m.pegel("A") > 0);
    }

    @Test
    void lautstaerkeProSprecherUndBegrenzung() {
        Mischer m = new Mischer();
        for (int i = 0; i < 2; i++) {
            m.hinzufuegen("A", block(30000));
            m.hinzufuegen("B", block(30000));
        }
        short[] o = m.naechster(n -> n.equals("B") ? 0 : 1);
        assertEquals(30000, o[0], "B auf 0 %");
        m.hinzufuegen("A", block(30000));
        m.hinzufuegen("B", block(30000));
        short[] voll = m.naechster(n -> 1);
        assertEquals(Short.MAX_VALUE, voll[0], "übersteuert nicht, wird begrenzt");
    }

    @Test
    void zuVielPufferWirdVerworfen() {
        Mischer m = new Mischer();
        for (int i = 0; i < 20; i++) {
            m.hinzufuegen("A", block(i));
        }
        short[] o = m.naechster(n -> 1);
        assertEquals(20 - Mischer.MAX, o[0], "die ältesten fliegen raus");
    }

    @Test
    void tonEinstellungen() {
        assertEquals(200, TonEinstellungen.klemmen(999));
        assertEquals(0, TonEinstellungen.klemmen(-5));
        short[] s = {1000, -1000, 20000};
        assertArrayEquals(new short[] {2000, -2000, Short.MAX_VALUE}, TonEinstellungen.verstaerken(s, 2f));
        TonEinstellungen.spielerSetzen("Max", 50);
        assertEquals(0.5f, TonEinstellungen.spielerFaktor("MAX"), 1e-6);
        TonEinstellungen.spielerSetzen("max", 100);
        assertTrue(TonEinstellungen.daten().spieler.isEmpty(), "100 % wird nicht gespeichert");
    }
}
