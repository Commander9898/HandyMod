package de.ja45.handy.erweiterung.messenger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class FlammenTest {
    private static final long STD = 3_600_000L;

    @Test
    void nurBeideZusammenZaehlen() {
        Flammen.Daten d = new Flammen.Daten();
        Flammen.eintragen(d, true, 100);
        assertEquals(0, Flammen.tage(d, 100), "nur ich geschickt");
        Flammen.eintragen(d, false, 100);
        assertEquals(1, Flammen.tage(d, 100));
        Flammen.eintragen(d, true, 101);
        Flammen.eintragen(d, false, 101);
        Flammen.eintragen(d, false, 102);
        Flammen.eintragen(d, true, 102);
        assertEquals(3, Flammen.tage(d, 102));
    }

    @Test
    void heuteNochOffenLaeuftVonGesternWeiter() {
        Flammen.Daten d = new Flammen.Daten();
        for (long t = 10; t <= 14; t++) {
            Flammen.eintragen(d, true, t);
            Flammen.eintragen(d, false, t);
        }
        assertEquals(5, Flammen.tage(d, 15), "heute noch nichts – Flamme steht noch");
        assertFalse(Flammen.laeuftAb(d, 15, 10 * STD));
        assertTrue(Flammen.laeuftAb(d, 15, 3 * STD), "unter 4 Stunden: Sanduhr");
        Flammen.eintragen(d, true, 15);
        assertTrue(Flammen.laeuftAb(d, 15, 3 * STD), "nur ich – noch nicht gerettet");
        Flammen.eintragen(d, false, 15);
        assertFalse(Flammen.laeuftAb(d, 15, 3 * STD));
        assertEquals(6, Flammen.tage(d, 15));
        assertEquals(0, Flammen.tage(d, 17), "ein ganzer Tag ohne Snaps – erloschen");
    }

    @Test
    void lueckeBeginntNeu() {
        Flammen.Daten d = new Flammen.Daten();
        for (long t : new long[] {1, 2, 3, 5, 6}) {
            Flammen.eintragen(d, true, t);
            Flammen.eintragen(d, false, t);
        }
        assertEquals(2, Flammen.tage(d, 6));
    }

    @Test
    void spaeterSnapZaehltFuerSeinenTag() {
        Flammen.Daten d = new Flammen.Daten();
        Flammen.eintragen(d, true, 20);
        Flammen.eintragen(d, true, 21);
        Flammen.eintragen(d, false, 21);
        Flammen.eintragen(d, false, 20); // kam verspätet an
        assertEquals(2, Flammen.tage(d, 21));
    }

    @Test
    void tagWechseltUmMitternachtDeutscherZeit() {
        long vor = LocalDateTime.of(2026, 12, 21, 23, 59).atZone(Flammen.ZONE).toInstant().toEpochMilli();
        long nach = LocalDateTime.of(2026, 12, 22, 0, 1).atZone(Flammen.ZONE).toInstant().toEpochMilli();
        assertEquals(Flammen.tag(vor) + 1, Flammen.tag(nach));
    }
}
