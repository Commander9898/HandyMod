package de.ja45.handy.erweiterung.visuals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VisualsTest {
    @Test
    void einstellungenWerdenGeprueft() {
        Einstellung r = Einstellung.regler("r", "R", 0.5, 3, 0.1, 1.4, "");
        assertEquals(3.0, (double) r.pruefen(99.0), 1e-9, "über Maximum → geklemmt");
        assertEquals(0.5, (double) r.pruefen(-5), 1e-9);
        assertEquals(1.4, (double) r.pruefen("Quatsch"), 1e-9, "falscher Typ → Standard");
        assertEquals(1.2, (double) r.pruefen(1.234), 1e-9, "auf Schrittweite gerundet");
        Einstellung a = Einstellung.auswahl("a", "A", 1, "x", "y", "z");
        assertEquals(2, a.pruefen(2.0));
        assertEquals(1, a.pruefen(7), "ungültiger Index → Standard");
        Einstellung s = Einstellung.schalter("s", "S", true);
        assertEquals(true, s.pruefen(null));
        assertEquals(false, s.pruefen(false));
        Einstellung f = Einstellung.farbe("f", "F", 0xFFFFFFFF);
        assertEquals(0xFF112233, f.pruefen((double) 0xFF112233L), "Farbe aus JSON (double) → int");
    }

    @Test
    void moduleSindEindeutigUndDurchsuchbar() {
        Set<String> ids = new HashSet<>();
        for (Modul m : Visuals.module().values()) {
            assertTrue(ids.add(m.id), "doppelte ID " + m.id);
            Set<String> eids = new HashSet<>();
            for (Einstellung e : m.einstellungen) {
                assertTrue(eids.add(e.id), "doppelte Einstellung " + m.id + "." + e.id);
                assertEquals(e.pruefen(e.standard), e.pruefen(null), "Standard gültig: " + m.id + "." + e.id);
            }
        }
        assertTrue(Visuals.module().size() >= 35);
        assertTrue(Visuals.suchen("jump").stream().anyMatch(m -> m.id.equals("jumpcircles")));
        assertTrue(Visuals.suchen("Haltbarkeit").stream().anyMatch(m -> m.id.equals("ruestung")), "findet auch Einstellungsnamen");
        assertTrue(Visuals.suchen("   ").isEmpty());
        for (Modul.Kategorie k : Modul.Kategorie.values()) {
            assertFalse(Visuals.inKategorie(k).isEmpty(), "Kategorie leer: " + k);
        }
    }

    @Test
    void uhrzeitInTicks() {
        assertEquals(0, Visuals.tickFuerStunde(6));
        assertEquals(6000, Visuals.tickFuerStunde(12));
        assertEquals(18000, Visuals.tickFuerStunde(0));
        assertEquals(13500, Visuals.tickFuerStunde(19.5));
    }

    @Test
    void farbenMischen() {
        assertEquals(0xFF808080, Visuals.mischen(0xFF000000, 0xFFFFFFFF, 0.5f));
        assertEquals(0x80FF0000, Visuals.alpha(0xFFFF0000, 0.5f), "Alpha halbiert");
    }

    @Test
    void speichernProfileUndFreunde() throws Exception {
        Path ordner = Files.createTempDirectory("visuals");
        Visuals.initialisieren(ordner);
        Visuals.daten().messengerFreunde = false;
        Modul jc = Visuals.modul("jumpcircles");
        Visuals.setzen(jc, "radius", 2.5);
        Visuals.setzenAn("trails", true);
        Visuals.hud("watermark").x = 0.5;
        Visuals.profilSpeichern("PvP");
        Visuals.setzen(jc, "radius", 0.7);
        Visuals.setzenAn("trails", false);
        Visuals.hud("watermark").x = 0.1;
        Visuals.profilLaden("PvP");
        assertEquals(2.5, jc.zahl("radius"), 1e-9);
        assertTrue(Visuals.an("trails"));
        assertEquals(0.5, Visuals.hud("watermark").x, 1e-9);
        Visuals.freundHinzufuegen("Steve_1");
        Visuals.freundHinzufuegen("steve_1");
        Visuals.freundHinzufuegen("ungültig name!");
        assertEquals(1, Visuals.daten().freunde.size(), "keine Doppelten, nur gültige Namen");
        assertTrue(Visuals.istFreund("STEVE_1"));
        Visuals.speichern();
        // neu laden
        Visuals.initialisieren(ordner);
        assertEquals(2.5, Visuals.modul("jumpcircles").zahl("radius"), 1e-9, "Werte überleben Neustart");
        assertTrue(Visuals.daten().profile.containsKey("PvP"));
        Visuals.zuruecksetzen(jc);
        assertEquals(1.4, jc.zahl("radius"), 1e-9);
        Visuals.profilLoeschen("PvP");
        assertFalse(Visuals.daten().profile.containsKey("PvP"));
    }
}
