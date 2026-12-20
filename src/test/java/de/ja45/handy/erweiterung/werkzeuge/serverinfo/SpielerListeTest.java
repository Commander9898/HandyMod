package de.ja45.handy.erweiterung.werkzeuge.serverinfo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SpielerListeTest {
    private static SpielerListe.Spieler s(String n, boolean ich) {
        return new SpielerListe.Spieler(n, UUID.randomUUID(), 50, "", ich);
    }

    @Test
    void duZuerstDannAlphabetisch() {
        List<SpielerListe.Spieler> l = SpielerListe.sortiert(List.of(s("zoe", false), s("Ben", false), s("Max", true), s("anna", false)), "");
        assertEquals(List.of("Max", "anna", "Ben", "zoe"), l.stream().map(SpielerListe.Spieler::name).toList());
    }

    @Test
    void filterOhneGrossKlein() {
        List<SpielerListe.Spieler> l = SpielerListe.sortiert(List.of(s("Steve_1", false), s("Alex", false), s("steveXL", false)), " STEVE ");
        assertEquals(List.of("Steve_1", "steveXL"), l.stream().map(SpielerListe.Spieler::name).toList());
        assertEquals(0, SpielerListe.sortiert(List.of(s("Alex", false)), "zz").size());
    }
}
