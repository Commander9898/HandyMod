package de.ja45.handy.erweiterung.werkzeuge;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.werkzeuge.farm.FarmRechnung;
import org.junit.jupiter.api.Test;

class FarmRechnungTest {
    @Test
    void randomTickZuckerrohr() {
        // 4096/3 Ticks = 68,27 s pro Random Tick, 16 Stück pro Rohr → 1092 s → 3,3 pro Stunde
        assertEquals(68.27, FarmRechnung.sekundenProRandomTick(3), 0.01);
        assertEquals(3.296, FarmRechnung.proStunde(FarmRechnung.Pflanze.ZUCKERROHR, 1, 3), 0.01);
        assertEquals(329.6, FarmRechnung.proStunde(FarmRechnung.Pflanze.ZUCKERROHR, 100, 3), 0.5);
        // doppelte Random-Tick-Rate → doppelter Ertrag
        assertEquals(2 * FarmRechnung.proStunde(FarmRechnung.Pflanze.BAMBUS, 10, 3), FarmRechnung.proStunde(FarmRechnung.Pflanze.BAMBUS, 10, 6), 1e-9);
        assertEquals(0, FarmRechnung.proStunde(FarmRechnung.Pflanze.KAKTUS, 10, 0));
    }

    @Test
    void eigeneUndGemessen() {
        assertEquals(240, FarmRechnung.proStunde(4, 60), 1e-9);
        assertEquals(300, FarmRechnung.gemessenProStunde(5, 60_000), 1e-9);
        assertEquals(0, FarmRechnung.gemessenProStunde(5, 0));
    }
}
