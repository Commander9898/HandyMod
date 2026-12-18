package de.ja45.handy.erweiterung.spiele.blockblast;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BlockBlastSpielTest {
    private static Form f(String id) {
        return Form.nachId(id);
    }

    @Test
    void formenSindEindeutigUndVollstaendig() {
        Set<String> ids = new HashSet<>();
        for (Form f : Form.ALLE) {
            assertTrue(ids.add(f.id()), "doppelt: " + f.id());
            assertTrue(f.breite() >= 1 && f.breite() <= 5 && f.hoehe() >= 1 && f.hoehe() <= 5);
            for (int[] c : f.zellen()) {
                assertTrue(c[0] >= 0 && c[1] >= 0 && c[0] < f.hoehe() && c[1] < f.breite());
            }
        }
        assertEquals(2, ids.stream().filter(i -> i.startsWith("linie3")).count(), "waagrecht + senkrecht");
        assertEquals(4, ids.stream().filter(i -> i.startsWith("l4")).count(), "L in 4 Drehungen");
        assertEquals(1, ids.stream().filter(i -> i.startsWith("quadrat2")).count());
        assertEquals(9, f("quadrat3").anzahl());
    }

    @Test
    void setzenPruefenUndPunkte() {
        BlockBlastSpiel s = new BlockBlastSpiel(new Random(1));
        s.angebotSetzen(0, new BlockBlastSpiel.Teil(f("quadrat2"), 3));
        assertNull(s.setzen(0, 7, 7), "ragt über den Rand");
        BlockBlastSpiel.Zug z = s.setzen(0, 0, 0);
        assertNotNull(z);
        assertEquals(4, z.punkte(), "1 Punkt pro Block");
        assertEquals(3, s.feld(1, 1));
        assertNull(s.teil(0));
        assertNull(s.setzen(0, 2, 2), "Teil schon benutzt");
        s.angebotSetzen(1, new BlockBlastSpiel.Teil(f("punkt"), 1));
        assertNull(s.setzen(1, 0, 0), "Feld belegt");
    }

    @Test
    void zeileUndSpalteGleichzeitigLeerenMitCombo() {
        BlockBlastSpiel s = new BlockBlastSpiel(new Random(2));
        for (int i = 0; i < 8; i++) {
            if (i != 3) {
                s.feldSetzen(3, i, 2);
                s.feldSetzen(i, 3, 2);
            }
        }
        s.feldSetzen(0, 0, 5); // bleibt stehen
        s.angebotSetzen(0, new BlockBlastSpiel.Teil(f("punkt"), 1));
        s.angebotSetzen(1, new BlockBlastSpiel.Teil(f("punkt"), 1));
        s.angebotSetzen(2, new BlockBlastSpiel.Teil(f("punkt"), 1));
        assertEquals(2, s.wuerdeLeeren(f("punkt"), 3, 3).stream().mapToInt(java.util.List::size).sum());
        BlockBlastSpiel.Zug z = s.setzen(0, 3, 3);
        assertEquals(java.util.List.of(3), z.zeilen());
        assertEquals(java.util.List.of(3), z.spalten());
        assertEquals(1, z.combo());
        assertEquals(1 + 10 * 2 * 2 * 1, z.punkte());
        assertEquals(1, s.belegteFelder(), "nur 0/0 bleibt");
        assertEquals(15, java.util.Arrays.stream(z.geleerteFarben()).filter(v -> v != 0).count());
    }

    @Test
    void feldLeerBonusUndComboVerfaellt() {
        BlockBlastSpiel s = new BlockBlastSpiel(new Random(3));
        for (int i = 0; i < 7; i++) {
            s.feldSetzen(0, i, 4);
        }
        s.angebotSetzen(0, new BlockBlastSpiel.Teil(f("punkt"), 1));
        s.angebotSetzen(1, new BlockBlastSpiel.Teil(f("punkt"), 1));
        s.angebotSetzen(2, new BlockBlastSpiel.Teil(f("punkt"), 1));
        BlockBlastSpiel.Zug z = s.setzen(0, 0, 7);
        assertTrue(z.feldLeer());
        assertEquals(1 + 10 + BlockBlastSpiel.BONUS_LEER, z.punkte());
        assertEquals(1, s.combo());
        s.setzen(1, 5, 5);
        s.setzen(2, 6, 6); // neue Runde
        assertEquals(1, s.combo(), "erst nach 3 Zügen ohne Leeren weg");
        for (int i = 0; i < 3; i++) {
            if (s.teil(i) != null) {
                boolean gesetzt = false;
                for (int r = 0; r < 8 && !gesetzt; r++) {
                    for (int c = 0; c < 8 && !gesetzt; c++) {
                        BlockBlastSpiel.Zug zz = s.setzen(i, r, c);
                        gesetzt = zz != null;
                    }
                }
                break;
            }
        }
        assertEquals(0, s.combo());
    }

    @Test
    void neueRundeNachDreiTeilenUndSpielende() {
        BlockBlastSpiel s = new BlockBlastSpiel(new Random(4));
        // Feld fast voll (Schachbrett-Lücken), große Teile passen nicht
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if ((r + c) % 2 == 0) {
                    s.feldSetzen(r, c, 6);
                }
            }
        }
        s.angebotSetzen(0, new BlockBlastSpiel.Teil(f("quadrat3"), 1));
        s.angebotSetzen(1, new BlockBlastSpiel.Teil(f("linie5"), 1));
        s.angebotSetzen(2, new BlockBlastSpiel.Teil(f("punkt"), 1));
        assertTrue(s.setzbar(2));
        assertFalse(s.setzbar(0));
        BlockBlastSpiel.Zug z = s.setzen(2, 0, 1);
        assertNotNull(z);
        assertTrue(z.vorbei(), "Quadrat und Linie passen nirgends mehr");
        assertTrue(s.vorbei());
        assertEquals(1, s.rekord());
        assertTrue(s.neuerRekord());
        assertNull(s.setzen(0, 0, 0));
        s.neuStarten();
        assertFalse(s.vorbei());
        assertEquals(0, s.punkte());
        assertEquals(0, s.belegteFelder());
        assertEquals(1, s.rekord(), "Rekord bleibt");
    }

    @Test
    void zufallsSpielLaeuftBisZumEndeOhneFehler() {
        for (int seed = 0; seed < 25; seed++) {
            Random r = new Random(seed);
            BlockBlastSpiel s = new BlockBlastSpiel(r);
            int zuege = 0;
            while (!s.vorbei() && zuege < 2000) {
                boolean gesetzt = false;
                for (int i = 0; i < 3 && !gesetzt; i++) {
                    if (!s.setzbar(i)) {
                        continue;
                    }
                    for (int k = 0; k < 64 && !gesetzt; k++) {
                        gesetzt = s.setzen(i, k / 8, k % 8) != null;
                    }
                }
                assertTrue(gesetzt || s.vorbei(), "Spiel hängt bei Seed " + seed);
                zuege++;
            }
            assertTrue(s.vorbei(), "endet irgendwann");
            assertTrue(s.punkte() > 0);
        }
    }

    @Test
    void speichernUndLadenUeberNeustart() {
        BlockBlastSpiel a = new BlockBlastSpiel(new Random(5));
        a.angebotSetzen(0, new BlockBlastSpiel.Teil(f("l4"), 2));
        a.setzen(0, 2, 2);
        BlockBlastDaten d = a.speichern(new BlockBlastDaten());
        BlockBlastSpiel b = new BlockBlastSpiel(new Random(99));
        b.laden(d);
        assertEquals(a.punkte(), b.punkte());
        for (int k = 0; k < 64; k++) {
            assertEquals(a.feld(k / 8, k % 8), b.feld(k / 8, k % 8));
        }
        for (int i = 0; i < 3; i++) {
            assertEquals(a.teil(i) == null, b.teil(i) == null);
            if (a.teil(i) != null) {
                assertEquals(a.teil(i).form().id(), b.teil(i).form().id());
            }
        }
        BlockBlastDaten kaputt = new BlockBlastDaten();
        kaputt.feld = new int[3];
        kaputt.rekord = 77;
        BlockBlastSpiel c = new BlockBlastSpiel(new Random(1));
        c.laden(kaputt);
        assertEquals(77, c.rekord());
        assertEquals(0, c.belegteFelder(), "kaputte Daten = neues Spiel");
    }
}
