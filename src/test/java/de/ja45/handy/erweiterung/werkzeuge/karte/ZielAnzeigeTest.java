package de.ja45.handy.erweiterung.werkzeuge.karte;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ZielAnzeigeTest {
    @Test
    void ohneOderMitEinerBossleisteWieBisher() {
        assertEquals(24, ZielAnzeige.obenY(360, 0));
        assertEquals(24, ZielAnzeige.obenY(360, 1));
    }

    @Test
    void unterZweiUndDreiLeisten() {
        assertEquals(43, ZielAnzeige.obenY(360, 2)); // zweite Leiste endet bei 31 + 5
        assertEquals(62, ZielAnzeige.obenY(360, 3));
    }

    @Test
    void nichtTieferAlsMinecraftLeistenZeichnet() {
        // Bei 240 Einheiten Höhe zeichnet Minecraft höchstens bis 80: Leisten bei 12, 31, 50, 69
        assertEquals(5 + 19 * 4, ZielAnzeige.obenY(240, 9));
    }
}
