package de.ja45.handy.erweiterung.spass;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import org.junit.jupiter.api.Test;

class MobRadarTest {
    /** Das Radar muss in dieselbe Richtung zeigen wie der Kompass-Pfeil der Karte. */
    @Test
    void radarUndKompassStimmenUeberein() {
        for (int yaw = -180; yaw < 180; yaw += 30) {
            for (double[] v : new double[][] {{5, 0}, {0, 5}, {-5, 0}, {0, -5}, {3, 4}, {-7, 2}}) {
                double[] l = MobRadar.lage(v[0], v[1], Math.toRadians(yaw));
                double winkel = Math.toDegrees(Math.atan2(l[0], l[1])); // 0 = vorne, positiv = rechts
                float soll = Navigation.relativ(yaw, 0, 0, v[0], v[1]);
                assertEquals(0, Navigation.wrap((float) winkel - soll), 0.01, "yaw " + yaw + ", " + v[0] + "/" + v[1]);
            }
        }
    }

    @Test
    void suedenIstLinksWennManNachWestenSchaut() {
        double[] l = MobRadar.lage(0, 5, Math.toRadians(90));
        assertTrue(l[0] < -4.9);
        assertEquals(0, l[1], 0.001);
    }
}
