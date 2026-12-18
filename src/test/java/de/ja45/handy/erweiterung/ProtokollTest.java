package de.ja45.handy.erweiterung;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.familylink.Einladungen;
import de.ja45.handy.erweiterung.networking.Krypto;
import de.ja45.handy.erweiterung.networking.Nachricht;
import de.ja45.handy.erweiterung.networking.Protokoll;
import de.ja45.handy.erweiterung.permissions.Berechtigung;
import de.ja45.handy.erweiterung.permissions.Sperrmaske;
import org.junit.jupiter.api.Test;

class ProtokollTest {
    private final byte[] key = Krypto.ausHex("00112233445566778899aabbccddeeff");

    @Test
    void bauenUndFindenInVerschiedenenChatFormaten() {
        String z = Protokoll.bauen(key, "Anna", "Ben", 1_700_000_000_123L, "p1f");
        assertTrue(z.length() < 100, "passt locker in eine Chatnachricht: " + z.length());
        for (String chat : new String[] {z, "Anna whispers to you: " + z, "[Anna -> me] " + z, "§7[§bAnna§7 → mir] " + z,
                "From Anna: " + z}) {
            Nachricht n = Protokoll.finden(chat).orElseThrow(() -> new AssertionError(chat));
            assertEquals("Anna", n.absender());
            assertEquals(1_700_000_000_123L, n.zeit());
            assertEquals('p', n.typ());
            assertEquals("1f", n.daten());
            assertTrue(Protokoll.pruefen(key, n, "Ben"));
            assertTrue(Protokoll.pruefen(key, n, "BEN"), "Namen sind case-insensitiv");
            assertFalse(Protokoll.pruefen(key, n, "Carl"));
        }
    }

    @Test
    void veraenderteNachrichtFaelltDurch() {
        String z = Protokoll.bauen(key, "Anna", "Ben", 1000, "p0");
        Nachricht n = Protokoll.finden(z.replace(" p0 ", " p1 ")).orElseThrow();
        assertFalse(Protokoll.pruefen(key, n, "Ben"));
        Nachricht m = Protokoll.finden(z).orElseThrow();
        assertFalse(Protokoll.pruefen(Krypto.zufallsBytes(16), m, "Ben"));
    }

    @Test
    void ungueltigeEingabenBeimBauen() {
        assertThrows(IllegalArgumentException.class, () -> Protokoll.bauen(key, "A B", "Ben", 1, "p0"));
        assertThrows(IllegalArgumentException.class, () -> Protokoll.bauen(key, "Anna", "Ben", 1, "P0"));
        assertThrows(IllegalArgumentException.class, () -> Protokoll.bauen(key, "Anna", "Ben", 1, "p" + "x".repeat(80)));
    }

    @Test
    void maskeKodierung() {
        for (int m = 0; m < 64; m++) {
            assertEquals(m, Protokoll.maskeDekodieren(Protokoll.maskeKodieren(m)));
        }
        assertEquals(-1, Protokoll.maskeDekodieren(""));
        assertEquals(-1, Protokoll.maskeDekodieren("!!"));
        assertEquals(-1, Protokoll.maskeDekodieren("zzzzzzz"));
    }

    @Test
    void sperrmaske() {
        int m = Sperrmaske.setzen(0, Berechtigung.BAUEN, false);
        assertTrue(Sperrmaske.gesperrt(m, Berechtigung.BAUEN));
        assertTrue(Sperrmaske.erlaubt(m, Berechtigung.ABBAUEN));
        assertEquals("Bauen", Sperrmaske.beschreiben(m));
        assertEquals("nichts", Sperrmaske.beschreiben(0));
        assertEquals(0, Sperrmaske.setzen(m, Berechtigung.BAUEN, true));
        assertEquals(63, Sperrmaske.bereinigen(0xFFFF));
        assertEquals(6, Berechtigung.values().length);
    }

    @Test
    void codeNormalisierung() {
        assertEquals("ABCDEFGH", Einladungen.normalisieren("abcd-efgh"));
        assertEquals("ABCDEFGH", Einladungen.normalisieren(" ab cd ef gh "));
        assertNull(Einladungen.normalisieren("ABCD-EFG"));
        assertNull(Einladungen.normalisieren("ABCD-EFGO"), "O ist ausgeschlossen");
        assertNull(Einladungen.normalisieren(null));
    }

    @Test
    void einladungenMaxDreiAktiv() {
        Einladungen e = new Einladungen(60_000);
        for (int i = 0; i < 5; i++) {
            e.erstellen(1000);
        }
        assertEquals(Einladungen.MAX_AKTIV, e.gueltige(1000).size());
        assertEquals(0, e.gueltige(61_000).size());
    }
}
