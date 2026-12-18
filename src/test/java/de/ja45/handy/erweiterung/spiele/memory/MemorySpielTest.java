package de.ja45.handy.erweiterung.spiele.memory;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MemorySpielTest {
    @Test
    void jedesMotivGenauZweimal() {
        for (MemorySpiel.Stufe st : MemorySpiel.Stufe.values()) {
            MemorySpiel m = new MemorySpiel(new Random(1), 16);
            m.neuStarten(st, 0);
            assertEquals(st.spalten * st.zeilen, m.anzahl());
            Map<Integer, Integer> n = new HashMap<>();
            for (int i = 0; i < m.anzahl(); i++) {
                n.merge(m.motiv(i), 1, Integer::sum);
            }
            assertTrue(n.values().stream().allMatch(v -> v == 2));
        }
    }

    @Test
    void falschesPaarWirdWiederZugedecktRichtigesBleibt() {
        MemorySpiel m = new MemorySpiel(new Random(2), 16);
        m.neuStarten(MemorySpiel.Stufe.LEICHT, 0);
        int a = 0;
        int falsch = -1;
        int richtig = -1;
        for (int i = 1; i < m.anzahl(); i++) {
            if (m.motiv(i) == m.motiv(a)) {
                richtig = i;
            } else if (falsch < 0) {
                falsch = i;
            }
        }
        assertTrue(m.tippen(a, 1000));
        assertTrue(m.tippen(falsch, 1100));
        assertTrue(m.sichtbar(a) && m.sichtbar(falsch));
        m.tick(1100 + MemorySpiel.ZEIGEN_MS);
        assertFalse(m.sichtbar(a) || m.sichtbar(falsch));
        assertEquals(1, m.zuege());

        m.tippen(a, 3000);
        m.tippen(richtig, 3100);
        assertTrue(m.gefunden(a) && m.gefunden(richtig));
        m.tick(9999);
        assertTrue(m.sichtbar(a));
        assertFalse(m.tippen(a, 4000), "gefundene Karten sind fest");
        assertEquals(2, m.zuege());
        assertEquals(1, m.paareGefunden());
    }

    @Test
    void dritterTippDecktSofortZu() {
        MemorySpiel m = new MemorySpiel(new Random(3), 16);
        m.neuStarten(MemorySpiel.Stufe.LEICHT, 0);
        int a = 0;
        int b = -1;
        for (int i = 1; i < m.anzahl() && b < 0; i++) {
            if (m.motiv(i) != m.motiv(a)) {
                b = i;
            }
        }
        m.tippen(a, 0);
        m.tippen(b, 10);
        int c = -1;
        for (int i = 1; i < m.anzahl() && c < 0; i++) {
            if (i != b) {
                c = i;
            }
        }
        m.tippen(c, 20);
        assertFalse(m.sichtbar(a));
        assertFalse(m.sichtbar(b));
        assertTrue(m.sichtbar(c));
    }

    @Test
    void ganzesSpielLoesen() {
        MemorySpiel m = new MemorySpiel(new Random(4), 16);
        m.neuStarten(MemorySpiel.Stufe.SCHWER, 0);
        long t = 1000;
        for (int i = 0; i < m.anzahl(); i++) {
            if (m.gefunden(i)) {
                continue;
            }
            for (int j = i + 1; j < m.anzahl(); j++) {
                if (m.motiv(j) == m.motiv(i)) {
                    m.tippen(i, t);
                    m.tippen(j, t + 500);
                    t += 1000;
                    break;
                }
            }
        }
        assertTrue(m.fertig());
        assertEquals(MemorySpiel.Stufe.SCHWER.paare(), m.zuege());
        assertEquals(11, m.sekunden(999999));
    }
}
