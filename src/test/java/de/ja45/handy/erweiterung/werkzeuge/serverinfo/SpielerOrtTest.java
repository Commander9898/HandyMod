package de.ja45.handy.erweiterung.werkzeuge.serverinfo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import org.junit.jupiter.api.Test;

class SpielerOrtTest {
    private static final String OBEN = Navigation.OBERWELT;

    @Test
    void genaueKoordinatenWieImSpiel() {
        SpielerOrt o = SpielerOrt.genau(1204.9, 64.0, -387.2, OBEN);
        assertEquals("1204, 64, -388", o.text(OBEN)); // wie F3: immer abgerundet, auch im Minus
        SpielerOrt.Peilung p = o.von(1204.9, -487.2, OBEN);
        assertEquals("100 m S", p.text(false));
        assertEquals("0, -64, -1", SpielerOrt.genau(0.5, -63.5, -0.5, OBEN).text(OBEN));
    }

    @Test
    void himmelsrichtungen() {
        assertEquals("100 m N", SpielerOrt.genau(0, 0, -100, OBEN).von(0, 0, OBEN).text(false));
        assertEquals("100 m O", SpielerOrt.genau(100, 0, 0, OBEN).von(0, 0, OBEN).text(false));
        assertEquals("100 m W", SpielerOrt.genau(-100, 0, 0, OBEN).von(0, 0, OBEN).text(false));
        assertEquals("141 m NO", SpielerOrt.genau(100, 0, -100, OBEN).von(0, 0, OBEN).text(false));
        assertEquals("1,4 km SW", SpielerOrt.genau(-1000, 0, 1000, OBEN).von(0, 0, OBEN).text(false));
    }

    @Test
    void werNebenDirStehtHatKeineRichtung() {
        SpielerOrt.Peilung p = SpielerOrt.genau(0.3, 70, 0.3, OBEN).von(0, 0, OBEN);
        assertTrue(p.beiDir());
        assertEquals("0 m", p.text(false));
    }

    @Test
    void ungefaehrIstDieMitteDesChunks() {
        SpielerOrt o = SpielerOrt.chunk(12, -3, OBEN);
        assertEquals("≈ 200, ?, -40", o.text(OBEN));
        assertEquals("≈ 100 m O", o.von(100, -40, OBEN).text(true));
    }

    @Test
    void nurDieRichtung() {
        SpielerOrt o = SpielerOrt.richtung(270, OBEN);
        assertEquals("Weit weg", o.text(OBEN));
        SpielerOrt.Peilung p = o.von(0, 0, OBEN);
        assertEquals("O", p.text(false));
        assertEquals(-90, p.yaw(), 0.01);
        assertFalse(p.beiDir());
    }

    @Test
    void andereDimensionOhneEntfernung() {
        SpielerOrt o = SpielerOrt.genau(10, 70, 20, Navigation.NETHER);
        assertEquals("Nether: 10, 70, 20", o.text(OBEN));
        assertNull(o.von(0, 0, OBEN));
        assertEquals("Position unbekannt", SpielerOrt.UNBEKANNT.text(OBEN));
        assertNull(SpielerOrt.UNBEKANNT.von(0, 0, OBEN));
    }

    @Test
    void gleicherServerTrotzAndererSchreibweise() {
        assertTrue(SpielerOrt.gleicherServer("play.beispiel.net:25565", "Beispiel.net"));
        assertTrue(SpielerOrt.gleicherServer("beispiel.net.", "beispiel.net"));
        assertFalse(SpielerOrt.gleicherServer("beispiel.net", "beispiel.net:25566"));
        assertFalse(SpielerOrt.gleicherServer("a.beispiel.net", "b.beispiel.net"));
        assertFalse(SpielerOrt.gleicherServer("", ""));
        assertFalse(SpielerOrt.gleicherServer(null, "beispiel.net"));
        assertTrue(SpielerOrt.gleicherServer("einzelspieler:Welt", "einzelspieler:Welt"));
        assertFalse(SpielerOrt.gleicherServer("einzelspieler:Welt", "einzelspieler:Andere"));
    }
}
