package de.ja45.handy.erweiterung.werkzeuge.fuchs;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class FuchsZaehlerTest {
    @Test
    void bereichGeordnetUndBegrenzt() {
        FuchsZaehler.Daten d = FuchsZaehler.daten();
        d.hoeheBegrenzt = false;
        assertArrayEquals(new int[] {-64, 319}, FuchsZaehler.bereich(-64, 319), "ohne Begrenzung: ganze Höhe");
        d.hoeheBegrenzt = true;
        d.von = 80;
        d.bis = 40;
        assertArrayEquals(new int[] {40, 80}, FuchsZaehler.bereich(-64, 319), "vertauschte Grenzen werden geordnet");
        d.von = -200;
        d.bis = 999;
        assertArrayEquals(new int[] {-64, 319}, FuchsZaehler.bereich(-64, 319), "auf die Welt begrenzt");
        assertTrue(FuchsZaehler.imBereich(40, 40, 80));
        assertTrue(FuchsZaehler.imBereich(80, 40, 80));
        assertFalse(FuchsZaehler.imBereich(81, 40, 80));
        assertFalse(FuchsZaehler.imBereich(39, 40, 80));
    }

    @Test
    void reglerWert() {
        assertEquals(-64, FuchsZaehlerSeite.wertAus(0, 10, 100, -64, 319));
        assertEquals(319, FuchsZaehlerSeite.wertAus(500, 10, 100, -64, 319));
        assertEquals(128, FuchsZaehlerSeite.wertAus(60, 10, 100, -64, 320));
    }

    @Test
    void speichertEinstellungen() throws Exception {
        Path ordner = Files.createTempDirectory("fuchs");
        FuchsZaehler.initialisieren(ordner);
        FuchsZaehler.daten().hoeheBegrenzt = true;
        FuchsZaehler.daten().ueberHotbar = false;
        FuchsZaehler.setzenVon(12);
        FuchsZaehler.setzenBis(34);
        FuchsZaehler.initialisieren(ordner);
        assertTrue(FuchsZaehler.daten().hoeheBegrenzt);
        assertFalse(FuchsZaehler.daten().ueberHotbar);
        assertEquals(12, FuchsZaehler.daten().von);
        assertEquals(34, FuchsZaehler.daten().bis);
    }
}
