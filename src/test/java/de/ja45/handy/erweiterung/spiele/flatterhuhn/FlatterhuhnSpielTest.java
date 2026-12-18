package de.ja45.handy.erweiterung.spiele.flatterhuhn;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

class FlatterhuhnSpielTest {
    @Test
    void wartetBisZumErstenTipp() {
        FlatterhuhnSpiel s = new FlatterhuhnSpiel(new Random(1));
        s.tick(3f);
        assertEquals(FlatterhuhnSpiel.Zustand.BEREIT, s.zustand());
        assertTrue(s.saeulen().isEmpty());
        s.tippen();
        assertEquals(FlatterhuhnSpiel.Zustand.LAEUFT, s.zustand());
        assertTrue(s.vy() < 0, "erster Tipp flattert nach oben");
    }

    @Test
    void ohneTippenFaelltEsZuBoden() {
        FlatterhuhnSpiel s = new FlatterhuhnSpiel(new Random(1));
        s.tippen();
        for (int i = 0; i < 300 && s.zustand() == FlatterhuhnSpiel.Zustand.LAEUFT; i++) {
            s.tick(1 / 60f);
        }
        assertEquals(FlatterhuhnSpiel.Zustand.VORBEI, s.zustand());
        assertEquals(0, s.punkte());
    }

    @Test
    void saeuleTrifftUndLueckeIstFrei() {
        FlatterhuhnSpiel s = new FlatterhuhnSpiel(new Random(1));
        s.tippen();
        s.saeuleHinzufuegen(FlatterhuhnSpiel.HUHN_X - 5, 200);
        s.ySetzen(60); // weit über der Lücke -> in der oberen Säule
        s.tick(1 / 120f);
        assertEquals(FlatterhuhnSpiel.Zustand.VORBEI, s.zustand());

        assertTrue(FlatterhuhnSpiel.kreisInRechteck(10, 10, 5, 12, 0, 10, 20));
        assertFalse(FlatterhuhnSpiel.kreisInRechteck(0, 0, 5, 12, 0, 10, 20));
    }

    /** Ein einfacher Autopilot flattert, wenn das Huhn unter die Lückenmitte fällt. Er muss Punkte holen. */
    @Test
    void autopilotSchafftSaeulenUndRekordWirdGemerkt() {
        FlatterhuhnSpiel s = new FlatterhuhnSpiel(new Random(7));
        s.tippen();
        for (int i = 0; i < 60 * 40 && s.zustand() == FlatterhuhnSpiel.Zustand.LAEUFT; i++) {
            float ziel = FlatterhuhnSpiel.HOEHE * 0.45f;
            for (FlatterhuhnSpiel.Saeule sa : s.saeulen()) {
                if (sa.x + FlatterhuhnSpiel.SAEULE_B >= FlatterhuhnSpiel.HUHN_X - FlatterhuhnSpiel.HUHN_R) {
                    ziel = sa.mitte + 12;
                    break;
                }
            }
            if (s.y() > ziel && s.vy() > 0) {
                s.tippen();
            }
            s.tick(1 / 60f);
        }
        assertTrue(s.punkte() >= 10, "Autopilot holt Punkte: " + s.punkte());
        int p = s.punkte();
        // absichtlich abstürzen
        while (s.zustand() == FlatterhuhnSpiel.Zustand.LAEUFT) {
            s.tick(1 / 60f);
        }
        assertEquals(p, s.rekord());
        assertTrue(s.neuerRekord());
        s.tippen(); // nach dem Ende: neues Spiel
        assertEquals(FlatterhuhnSpiel.Zustand.BEREIT, s.zustand());
        assertEquals(0, s.punkte());
        assertEquals(p, s.rekord());
    }
}
