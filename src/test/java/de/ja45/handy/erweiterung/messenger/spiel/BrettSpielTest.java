package de.ja45.handy.erweiterung.messenger.spiel;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.messenger.spiel.BrettSpiel.Art;
import java.util.List;
import org.junit.jupiter.api.Test;

class BrettSpielTest {
    @Test
    void vierGewinntInAlleRichtungen() {
        assertEquals(1, BrettSpiel.aus(Art.VIER, List.of(0, 0, 1, 1, 2, 2, 3)).sieger(), "waagerecht");
        assertEquals(2, BrettSpiel.aus(Art.VIER, List.of(0, 1, 0, 1, 0, 1, 2, 1)).sieger(), "senkrecht");
        assertEquals(1, BrettSpiel.aus(Art.VIER, List.of(0, 1, 1, 2, 2, 3, 2, 3, 3, 6, 3)).sieger(), "schräg");
        BrettSpiel b = BrettSpiel.aus(Art.VIER, List.of(0, 0, 1, 1, 2, 2, 3));
        assertEquals(4, b.linie().length);
        assertFalse(b.ziehen(5), "nach dem Ende kein Zug mehr");
    }

    @Test
    void volleSpalteUndFalscheZuege() {
        BrettSpiel b = BrettSpiel.aus(Art.VIER, List.of(3, 3, 3, 3, 3, 3));
        assertNotNull(b);
        assertFalse(b.ziehen(3));
        assertFalse(b.ziehen(7));
        assertFalse(b.ziehen(-1));
        assertNull(BrettSpiel.aus(Art.TTT, List.of(0, 0)));
        assertNull(BrettSpiel.aus(null, List.of()));
    }

    @Test
    void ticTacToeUnentschieden() {
        BrettSpiel b = BrettSpiel.aus(Art.TTT, List.of(0, 1, 2, 4, 3, 5, 7, 6, 8));
        assertEquals(BrettSpiel.UNENTSCHIEDEN, b.sieger());
        assertEquals(1, BrettSpiel.aus(Art.TTT, List.of(0, 1, 4, 2, 8)).sieger());
    }

    @Test
    void nurDerGegnerDarfGenauEinenZugAnhaengen() {
        List<Integer> stand = List.of(3);
        assertTrue(BrettSpiel.neuerZug(Art.VIER, stand, List.of(3, 4), 1));
        assertFalse(BrettSpiel.neuerZug(Art.VIER, stand, List.of(3, 4), 2), "ich bin selbst dran");
        assertFalse(BrettSpiel.neuerZug(Art.VIER, stand, List.of(3, 4, 4), 1), "zwei Züge auf einmal");
        assertFalse(BrettSpiel.neuerZug(Art.VIER, stand, List.of(2, 4), 1), "Vergangenheit geändert");
        assertFalse(BrettSpiel.neuerZug(Art.VIER, stand, List.of(3, 9), 1), "Zug nicht erlaubt");
    }
}
