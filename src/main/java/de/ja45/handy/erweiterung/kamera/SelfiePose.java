package de.ja45.handy.erweiterung.kamera;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Rechnung für Selfies: wohin zeigt der Arm, der das Handy hält, und wohin schaut der Kopf. Ohne Minecraft-Klassen,
 * damit sie getestet werden kann.
 *
 * Modellraum wie bei Minecraft-Spielermodellen: 16 Einheiten = 1 Block, y zeigt nach unten, das Gesicht nach -z.
 */
public final class SelfiePose {
    /** Länge des Arms vom Schultergelenk bis zu den Fingern (Modell-Einheiten). */
    static final float ARM = 10f;
    static final float MAX_DEHNUNG = 2.6f;
    /** Weiter kann sich der Kopf nicht zur Seite drehen. */
    static final float MAX_KOPF = (float) Math.toRadians(80);

    private SelfiePose() {
    }

    /** Drehung eines Körperteils (Bogenmaß) und Dehnung in die Länge. */
    public record Drehung(float x, float y, float dehnung) {
    }

    /**
     * Punkt relativ zur Kamera ({@code rechts}, {@code oben}, {@code vor} in Blöcken) im Modellraum.
     *
     * @param modellZuWelt Matrix des Modells beim Zeichnen (Weltachsen, Kamera = Ursprung)
     * @param kamera       Drehung der Kamera
     */
    public static Vector3f vonKamera(Matrix4f modellZuWelt, Quaternionf kamera, float rechts, float oben, float vor) {
        Vector3f welt = new Vector3f(rechts, oben, -vor).rotate(kamera);
        return new Matrix4f(modellZuWelt).invert().transformPosition(welt).mul(16f);
    }

    /** Arm vom Schultergelenk zum Ziel; reicht er nicht, wird er gedehnt (von vorn sieht man das nicht). */
    public static Drehung arm(Vector3f schulter, Vector3f ziel) {
        Vector3f d = new Vector3f(ziel).sub(schulter);
        float laenge = d.length();
        if (laenge < 1e-3f) {
            return new Drehung(0, 0, 1);
        }
        d.div(laenge);
        // Der Arm hängt ohne Drehung nach unten (+y). Erst um x nach vorn heben, dann um y zur Seite.
        float x = (float) -Math.acos(Math.max(-1f, Math.min(1f, d.y)));
        float y = Math.abs(d.x) + Math.abs(d.z) < 1e-4f ? 0f : (float) Math.atan2(-d.x, -d.z);
        return new Drehung(x, y, Math.max(1f, Math.min(MAX_DEHNUNG, laenge / ARM)));
    }

    /** Kopf so drehen, dass er zum Ziel (der Kamera) schaut. */
    public static Drehung kopf(Vector3f augen, Vector3f ziel) {
        Vector3f d = new Vector3f(ziel).sub(augen);
        if (d.lengthSquared() < 1e-4f) {
            return new Drehung(0, 0, 1);
        }
        d.normalize();
        float x = (float) Math.asin(Math.max(-1f, Math.min(1f, d.y)));
        float y = (float) Math.atan2(-d.x, -d.z);
        return new Drehung(x, Math.max(-MAX_KOPF, Math.min(MAX_KOPF, y)), 1);
    }

    /** Richtung, in die ein so gedrehter Arm zeigt (für Tests und das Handy in der Hand). */
    public static Vector3f armRichtung(Drehung d) {
        return new Vector3f(0, 1, 0).rotateX(d.x()).rotateY(d.y());
    }
}
