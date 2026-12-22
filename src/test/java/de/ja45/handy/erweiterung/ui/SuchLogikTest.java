package de.ja45.handy.erweiterung.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class SuchLogikTest {
    @Test
    void besteTrefferZuerst() {
        List<String> l = List.of("Farm-Rechner", "Karte", "Rechner", "Kartoffel", "Speisekarte");
        assertEquals(List.of("Karte", "Kartoffel", "Speisekarte"), SuchLogik.finden("kart", l, s -> s, s -> "", 9));
        assertEquals(List.of("Rechner", "Farm-Rechner"), SuchLogik.finden("Rechner", l, s -> s, s -> "", 9));
        assertEquals(List.of("Karte"), SuchLogik.finden("kart", l, s -> s, s -> "", 1));
    }

    @Test
    void umlauteUndBeschreibung() {
        for (String t : List.of("würfel", "wuerfel", "wurfel", " WÜRF ")) {
            assertTrue(SuchLogik.rang(t, "Würfel & Münze") >= 0, t);
        }
        assertEquals(4, SuchLogik.rang("sanduhr", "Uhr", "Wecker und Sanduhr"));
        assertEquals(SuchLogik.NICHTS, SuchLogik.rang("", "Uhr"));
        assertEquals(SuchLogik.NICHTS, SuchLogik.rang("xyz", "Uhr", "Wecker"));
        assertTrue(SuchLogik.rang("neue", "Neue Basis") >= 0, "ue im Namen selbst bleibt findbar");
    }

    @Test
    void rechnungen() {
        assertEquals(0, new BigDecimal("197").compareTo(SuchLogik.rechnung("3*64+5")));
        assertEquals(0, new BigDecimal("2.5").compareTo(SuchLogik.rechnung("10 / 4")));
        assertEquals(0, new BigDecimal("3.75").compareTo(SuchLogik.rechnung("1.25x3")));
        for (String t : List.of("2048", "0.15", "5/0", "3*", "abc", "-5", "12.30", "1-", "x3")) {
            assertNull(SuchLogik.rechnung(t), t);
        }
    }
}
