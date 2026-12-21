package de.ja45.handy.erweiterung.messenger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MessengerKopieTest {
    private static MessengerDaten.KopieFreund f(String u, String n) {
        return new MessengerDaten.KopieFreund(u, n, null);
    }

    private static MessengerDaten.KopieGruppe g(String id) {
        MessengerDaten.KopieGruppe g = new MessengerDaten.KopieGruppe();
        g.id = id;
        g.name = "G" + id;
        return g;
    }

    @Test
    void waehrendWiederherstellungBleibtAlles() {
        var kopie = List.of(f("a", "Anna"), f("b", "Ben"));
        var l = MessengerKopie.freunde(List.of(), List.of(), kopie, true);
        assertEquals(List.of("Anna", "Ben"), l.stream().map(x -> x.name).toList());
    }

    @Test
    void sonstNurWasDerServerKenntOderWartet() {
        var kopie = List.of(f("a", "Anna"), f("b", "Ben"), f("c", "Cem"));
        var l = MessengerKopie.freunde(List.of(f("a", "Anna")), List.of("B"), kopie, false);
        assertEquals(List.of("Anna", "Ben"), l.stream().map(x -> x.name).toList(), "Cem wurde entfernt, Ben wartet");
    }

    @Test
    void gruppenNurWaehrendWiederherstellungErgaenzt() {
        assertEquals(2, MessengerKopie.gruppen(List.of(g("1")), List.of(g("1"), g("2")), true).size());
        assertEquals(1, MessengerKopie.gruppen(List.of(g("1")), List.of(g("1"), g("2")), false).size());
    }

    @Test
    void wannWiederherstellen() {
        MessengerDaten d = new MessengerDaten().pruefen();
        d.server = "wss://x";
        d.kopieServer = "wss://x";
        d.instanz = "alt";
        d.kopieFreunde.add(f("a", "Anna"));
        assertTrue(MessengerKopie.wiederherstellen("neu", d), "Server hat neue Daten");
        assertFalse(MessengerKopie.wiederherstellen("alt", d), "gleiche Daten");
        assertFalse(MessengerKopie.wiederherstellen(null, d), "alter Server ohne Instanz");
        d.kopieServer = "wss://anderer";
        assertFalse(MessengerKopie.wiederherstellen("neu", d), "Kopie gehört zu einem anderen Server");
    }
}
