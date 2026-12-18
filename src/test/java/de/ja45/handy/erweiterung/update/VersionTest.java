package de.ja45.handy.erweiterung.update;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class VersionTest {
    @Test
    void vergleicht() {
        assertTrue(Version.neuer("v0.3.5", "0.3.4"));
        assertTrue(Version.neuer("0.3.10", "0.3.9"), "zweistellig");
        assertTrue(Version.neuer("1.0", "0.9.9"));
        assertFalse(Version.neuer("v0.3.4", "0.3.4"));
        assertFalse(Version.neuer("0.3.3", "0.3.4"));
        assertFalse(Version.neuer("0.3.4-beta", "0.3.4"));
        assertEquals(0, Version.vergleichen("0.3", "0.3.0"));
    }
}
