package de.ja45.handy.erweiterung.messenger;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FilterFarbeTest {
    @Test
    void normalerSucherIstNieGetoent() {
        for (long ms = 0; ms < 8000; ms += 137) {
            assertEquals(0xFFFFFFFF, Filter.NORMAL.sucherFarbe(ms), "bei " + ms + " ms");
        }
    }

    @Test
    void eigeneFilterBekommenDieZeitImRotkanal() {
        assertEquals(127, (Filter.UNTERWASSER.sucherFarbe(2000) >> 16) & 0xFF);
    }
}
