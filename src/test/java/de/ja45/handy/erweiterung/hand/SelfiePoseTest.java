package de.ja45.handy.erweiterung.hand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.ja45.handy.erweiterung.kamera.SelfiePose;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class SelfiePoseTest {
    private static void zeigtZu(Vector3f schulter, Vector3f ziel) {
        Vector3f soll = new Vector3f(ziel).sub(schulter).normalize();
        Vector3f ist = SelfiePose.armRichtung(SelfiePose.arm(schulter, ziel));
        assertEquals(0, soll.distance(ist), 1e-3, "soll " + soll + " ist " + ist);
    }

    @Test
    void armZeigtGenauZumZiel() {
        Vector3f links = new Vector3f(5, 2, 0);
        zeigtZu(links, new Vector3f(3, 1, -18));
        zeigtZu(links, new Vector3f(-9, -8, -12));
        zeigtZu(new Vector3f(-5, 2, 0), new Vector3f(-14, 6, -5));
        zeigtZu(links, new Vector3f(5, 12, 0));
    }

    @Test
    void armWirdNurGedehntWennNoetig() {
        Vector3f s = new Vector3f(5, 2, 0);
        assertEquals(1f, SelfiePose.arm(s, new Vector3f(5, 2, -6)).dehnung(), 1e-4);
        assertEquals(1.8f, SelfiePose.arm(s, new Vector3f(5, 2, -18)).dehnung(), 1e-4);
        assertTrue(SelfiePose.arm(s, new Vector3f(5, 2, -500)).dehnung() < 3f);
    }

    @Test
    void kopfSchautInDieLinse() {
        Vector3f augen = new Vector3f(0, -4, 0);
        SelfiePose.Drehung g = SelfiePose.kopf(augen, new Vector3f(0, -4, -20));
        assertEquals(0, g.x(), 1e-4);
        assertEquals(0, g.y(), 1e-4);
        // Kamera höher (y negativ) = Kopf nach oben, also negative Neigung
        assertTrue(SelfiePose.kopf(augen, new Vector3f(0, -10, -20)).x() < -0.1f);
        // hinter dem Rücken: Kopf dreht nicht durch
        assertTrue(Math.abs(SelfiePose.kopf(augen, new Vector3f(3, -4, 20)).y()) < 1.5f);
    }

    /** Figur steht 1,35 Blöcke vor der Kamera und schaut hinein: der Kamerapunkt liegt vor dem Gesicht. */
    @Test
    void kameraPunktLiegtVorDemGesicht() {
        // Kamera ohne Drehung schaut nach -z. Die Figur steht dort und schaut nach +z zurück.
        Matrix4f m = new Matrix4f().translate(0, -1.62f, -1.35f).rotateY((float) Math.PI).scale(-1, -1, 1).scale(0.9375f)
                .translate(0, -1.501f, 0);
        // Minecraft dreht um 180° - Blickrichtung; Blick nach +z (0°) = 180° gedreht
        Vector3f linse = SelfiePose.vonKamera(m, new Quaternionf(), 0, 0, 0);
        assertEquals(-1.35f * 16 / 0.9375f, linse.z, 0.05f);
        assertEquals(-3.6f, linse.y, 0.4f);
        // Hand rechts im Bild = linke Seite der Figur (+x im Modell)
        assertTrue(SelfiePose.vonKamera(m, new Quaternionf(), 0.2f, -0.36f, 0.34f).x > 1f);
    }
}
