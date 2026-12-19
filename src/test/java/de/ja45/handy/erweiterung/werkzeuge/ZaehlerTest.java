package de.ja45.handy.erweiterung.werkzeuge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler;
import org.junit.jupiter.api.Test;

class ZaehlerTest {
    @Test
    void zellenZaehlenUndBenennen() {
        Zaehler.zellen().clear();
        var a = Zaehler.neu();
        var b = Zaehler.neu();
        assertEquals("Zelle 1", a.name);
        assertEquals("Zelle 2", b.name);
        assertEquals(0, a.wert);
        Zaehler.aendern(a, 1);
        Zaehler.aendern(a, 10);
        Zaehler.aendern(b, -1);
        assertEquals(11, a.wert);
        assertEquals(0, b.wert, "nie unter 0");
        Zaehler.umbenennen(a, "  Diamanten  ");
        Zaehler.umbenennen(b, "   ");
        assertEquals("Diamanten", a.name);
        assertEquals("Zelle 2", b.name, "leerer Name ändert nichts");
        assertEquals(11, Zaehler.summe());
        Zaehler.entfernen(a);
        assertEquals("Zelle 2", Zaehler.zellen().get(0).name);
        assertEquals("Zelle 2", Zaehler.neu().name, "neue Zelle heißt nach ihrer Nummer");
    }
}
