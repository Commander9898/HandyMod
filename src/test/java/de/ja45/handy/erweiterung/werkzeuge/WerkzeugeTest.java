package de.ja45.handy.erweiterung.werkzeuge;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import de.ja45.handy.erweiterung.werkzeuge.karte.Wegpunkt;
import de.ja45.handy.erweiterung.werkzeuge.rechner.Rechner;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.Bedarf;
import de.ja45.handy.erweiterung.werkzeuge.zeit.SpielZeit;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class WerkzeugeTest {
    // ---------------------------------------------------------------- Navigation

    @Test
    void richtungenWieInMinecraft() {
        assertEquals(0f, Navigation.yawZu(0, 0, 0, 10), 0.01, "Süden = +Z = 0°");
        assertEquals(90f, Navigation.yawZu(0, 0, -10, 0), 0.01, "Westen = −X = 90°");
        assertEquals(-90f, Navigation.yawZu(0, 0, 10, 0), 0.01, "Osten = +X = −90°");
        assertEquals(180f, Math.abs(Navigation.yawZu(0, 0, 0, -10)), 0.01, "Norden");
        assertEquals("S", Navigation.himmelsrichtung(0));
        assertEquals("N", Navigation.himmelsrichtung(180));
        assertEquals("N", Navigation.himmelsrichtung(-180));
        assertEquals("O", Navigation.himmelsrichtung(-90));
        assertEquals("SW", Navigation.himmelsrichtung(45));
        assertEquals(0f, Navigation.relativ(90, 0, 0, -10, 0), 0.01, "schaut nach Westen, Ziel im Westen = geradeaus");
        assertEquals(-90f, Navigation.relativ(0, 0, 0, 10, 0), 0.01, "schaut nach Süden, Ziel im Osten = links");
        assertEquals(5, Navigation.entfernung(0, 0, 3, 4), 1e-9);
    }

    @Test
    void netherUmrechnung() {
        assertEquals(12, Navigation.zuNether(100));
        assertEquals(-13, Navigation.zuNether(-100), "abrunden wie Minecraft");
        assertEquals(800, Navigation.zuOberwelt(100));
        Wegpunkt w = new Wegpunkt("Basis", 800, 64, -160, Navigation.OBERWELT, 0, 0);
        assertArrayEquals(new int[] {100, -20}, Navigation.inDimension(w, Navigation.NETHER));
        assertNull(Navigation.inDimension(w, Navigation.END));
        assertEquals("1,3 km", Navigation.entfernungText(1250));
        assertEquals("42 m", Navigation.entfernungText(41.6));
        assertEquals("Nether", Navigation.dimensionName(Navigation.NETHER));
    }

    // ---------------------------------------------------------------- Spielzeit

    @Test
    void uhrzeitUndTageszeit() {
        assertEquals("6:00", new SpielZeit(0).uhrzeit());
        assertEquals("12:00", new SpielZeit(6000).uhrzeit());
        assertEquals("18:00", new SpielZeit(12000).uhrzeit());
        assertEquals("0:00", new SpielZeit(18000).uhrzeit());
        assertEquals("14:30", new SpielZeit(8500).uhrzeit());
        assertEquals(3, new SpielZeit(2 * 24000 + 100).tag());
        assertFalse(new SpielZeit(6000).nacht());
        assertTrue(new SpielZeit(18000).nacht());
        assertEquals("Mittag", new SpielZeit(6000).tageszeitName());
        assertEquals("Nacht", new SpielZeit(15000).tageszeitName());
        assertEquals(7000, new SpielZeit(6000).ticksBisWechsel(), "bis 13 000");
        assertEquals(5000, new SpielZeit(18000).ticksBisWechsel(), "bis 23 000");
        assertEquals("5 min 50 s", SpielZeit.dauer(7000));
    }

    @Test
    void schlafenMonsterMond() {
        assertFalse(new SpielZeit(6000).schlafenMoeglich(false));
        assertTrue(new SpielZeit(6000).schlafenMoeglich(true), "bei Gewitter immer");
        assertTrue(new SpielZeit(13000).schlafenMoeglich(false));
        assertTrue(new SpielZeit(15000).monsterImFreien(false));
        assertFalse(new SpielZeit(3000).monsterImFreien(false));
        assertEquals("Vollmond", new SpielZeit(100).mondphaseName());
        assertEquals("Neumond", new SpielZeit(4L * 24000 + 18000).mondphaseName());
        assertEquals(0, new SpielZeit(8L * 24000).mondphase());
    }

    // ---------------------------------------------------------------- Rechner

    @Test
    void rechnenMitPunktVorStrichKlammernProzent() {
        assertEquals(new BigDecimal("14"), Rechner.berechnen("2+3×4"));
        assertEquals(new BigDecimal("20"), Rechner.berechnen("(2+3)×4"));
        assertEquals(0, new BigDecimal("2.5").compareTo(Rechner.berechnen("5÷2")));
        assertEquals(0, new BigDecimal("0.5").compareTo(Rechner.berechnen("50%")));
        assertEquals(0, new BigDecimal("-6").compareTo(Rechner.berechnen("−2×3")));
        assertEquals(0, new BigDecimal("10").compareTo(Rechner.berechnen("2(3+2)")), "2(…) = 2×(…)");
        assertEquals(0, new BigDecimal("5").compareTo(Rechner.berechnen("(2+3")), "offene Klammer wird geschlossen");
        assertNull(Rechner.berechnen("2+"));
        assertThrows(ArithmeticException.class, () -> Rechner.berechnen("1÷0"));
    }

    @Test
    void tastenWieAmHandy() {
        Rechner r = new Rechner();
        r.eingeben("12+3*4");
        assertEquals("12+3×4", r.ausdruck());
        assertEquals("24", r.vorschau());
        assertEquals("24", r.gleich());
        assertEquals("12+3×4 =", r.letzterAusdruck());
        r.eingeben("+1");
        assertEquals("25", r.gleich(), "mit dem Ergebnis weiterrechnen");
        r.taste('7');
        assertEquals("7", r.ausdruck(), "neue Zahl nach = beginnt neu");
        r.eingeben("+-");
        assertEquals("7−", r.ausdruck(), "Operator wird ersetzt");
        r.eingeben("2,5,5");
        assertEquals("7−2,55", r.ausdruck(), "nur ein Komma pro Zahl");
        r.zurueck();
        assertEquals("7−2,5", r.ausdruck());
        r.vorzeichen();
        assertEquals("7−−2,5", r.ausdruck());
        assertEquals("9,5", r.gleich());
        r.allesLoeschen();
        r.eingeben("1/0");
        assertEquals("Fehler", r.gleich());
        r.eingeben("1234567×1000");
        assertEquals("1.234.567.000", r.gleich());
        assertEquals("1.234.567.000", r.anzeige());
        r.eingeben("÷1000");
        assertEquals("1.234.567", r.gleich(), "mit großem Ergebnis weiterrechnen");
    }

    @Test
    void minecraftMengen() {
        assertEquals("15 Stacks + 40", Rechner.stacks(new BigDecimal("1000")));
        assertEquals("1 Stack", Rechner.stacks(new BigDecimal("64")));
        assertEquals("40", Rechner.stacks(new BigDecimal("40")));
        assertNull(Rechner.stacks(new BigDecimal("2.5")));
        assertNull(Rechner.stacks(new BigDecimal("-3")));
        assertNotNull(Rechner.kisten(new BigDecimal("3456")));
        assertNull(Rechner.kisten(new BigDecimal("100")));
    }

    // ---------------------------------------------------------------- Rezepte

    @Test
    void zutatenBedarf() {
        // Fackel: 1 Kohle + 1 Stock = 4 Fackeln
        long v = Bedarf.vorgaenge(64, 4);
        assertEquals(16, v);
        List<Bedarf.Posten> p = Bedarf.zutaten(List.of("kohle", "stock"), v);
        assertEquals(2, p.size());
        assertEquals(16, p.get(0).anzahl());
        // Truhe: 8 Bretter, 1 Truhe pro Vorgang
        List<Bedarf.Posten> t = Bedarf.zutaten(java.util.Collections.nCopies(8, "bretter"), Bedarf.vorgaenge(10, 1));
        assertEquals(80, t.get(0).anzahl());
        assertEquals("1 Stack + 16", Bedarf.menge(80));
        assertEquals(0, Bedarf.vorgaenge(0, 4));
        assertEquals(1, Bedarf.vorgaenge(1, 4));
    }
}
