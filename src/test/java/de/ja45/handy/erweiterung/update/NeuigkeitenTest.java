package de.ja45.handy.erweiterung.update;

import static org.junit.jupiter.api.Assertions.*;

import java.io.FileInputStream;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class NeuigkeitenTest {
    @Test
    void nurNachEinemUpdate() {
        assertTrue(Neuigkeiten.zeigen(null, true, "0.15.0"), "von einer Version vor 0.15 aktualisiert");
        assertFalse(Neuigkeiten.zeigen(null, false, "0.15.0"), "ganz neu installiert");
        assertFalse(Neuigkeiten.zeigen("0.15.0", true, "0.15.0"));
        assertTrue(Neuigkeiten.zeigen("0.15.0", true, "0.16.0"));
        assertFalse(Neuigkeiten.zeigen("0.16.0", true, "0.15.0"), "ältere Version eingelegt");
    }

    @Test
    void ausgabeFindenAuchBeiFehlerbehebung() {
        assertEquals("0.15.0", Neuigkeiten.ausgabe("0.15.3").version());
        assertNull(Neuigkeiten.ausgabe("0.99.0"));
    }

    /** Wer eine neue Version veröffentlicht, soll die Neuigkeiten nicht vergessen. */
    @Test
    void neuesteVersionHatNeuigkeiten() throws Exception {
        Properties p = new Properties();
        try (FileInputStream ein = new FileInputStream("gradle.properties")) {
            p.load(ein);
        }
        String v = p.getProperty("handymod_neue_version").trim();
        if (Version.neuer(v, "0.14.99")) {
            assertNotNull(Neuigkeiten.ausgabe(v), "Neuigkeiten.ALLE braucht einen Eintrag für " + v);
        }
    }
}
