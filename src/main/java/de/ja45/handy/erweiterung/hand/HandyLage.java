package de.ja45.handy.erweiterung.hand;

/**
 * Lage des Handys in der Hand als echte 3D-Drehung mit Perspektive, plus Bewegung (Nachschwingen beim
 * Umsehen, leichtes Atmen). Reine Rechnung ohne Minecraft, damit sie getestet werden kann.
 *
 * Beim Bedienen dreht es sich flach zum Spieler, damit jede Tippfläche genau stimmt.
 */
public final class HandyLage {
    /** Drehung um die Hochachse: Bildschirm zeigt zur Bildmitte. */
    public static final float GIER = 26f;
    /** Oben nach hinten gekippt. */
    public static final float NEIGUNG = 16f;
    /** Leicht zur Mitte geneigt. */
    public static final float ROLLEN = 7f;

    private float schraeg = 1f;
    private float schwingX;
    private float schwingY;
    private float schwingGier;
    private float letzterYaw = Float.NaN;
    private float letzterPitch;
    private float zeit;

    /** Ein Bild weiter. {@code bedient}: Spieler tippt gerade → flach drehen. */
    public void schritt(float sekunden, boolean bedient, float yaw, float pitch, float breite) {
        float dt = Math.max(0f, Math.min(sekunden, 0.1f));
        zeit += dt;
        float ziel = bedient ? 0f : 1f;
        schraeg += (ziel - schraeg) * (1f - (float) Math.exp(-dt * 11f));
        if (Math.abs(ziel - schraeg) < 0.002f) {
            schraeg = ziel;
        }
        if (Float.isNaN(letzterYaw)) {
            letzterYaw = yaw;
            letzterPitch = pitch;
        }
        float dYaw = wrap(yaw - letzterYaw);
        float dPitch = pitch - letzterPitch;
        letzterYaw = yaw;
        letzterPitch = pitch;
        float grenze = breite * 0.22f;
        schwingX = klemmen(schwingX - dYaw * breite * 0.012f, grenze);
        schwingY = klemmen(schwingY - dPitch * breite * 0.010f, grenze);
        schwingGier = klemmen(schwingGier + dYaw * 0.6f, 14f);
        float rueck = (float) Math.exp(-dt * 7f);
        schwingX *= rueck;
        schwingY *= rueck;
        schwingGier *= rueck;
    }

    public float schraeg() {
        return schraeg;
    }

    /** Projektion eines Punktes; Ergebnis {x, y, tiefe}. */
    public interface Projektion {
        float[] punkt(float lx, float ly, float lz);
    }

    /**
     * Projektion für ein Handy, dessen flache Lage (x, y, b, h) ist. Lokale Koordinaten: Mitte = 0,
     * x nach rechts, y nach unten, z vom Spieler weg.
     */
    public Projektion projektion(float x, float y, float b, float h, boolean links) {
        return projektion(x, y, b, h, links, x + b * 0.5f, y + h * 0.5f);
    }

    /**
     * Wie oben, aber mit dem Blickpunkt (Bildschirmmitte) {@code augeX, augeY}: Weiter entfernte Teile rücken
     * zur Bildmitte – deshalb sieht man von einem links gehaltenen Handy die rechte Gehäusekante.
     */
    public Projektion projektion(float x, float y, float b, float h, boolean links, float augeX, float augeY) {
        float s = links ? 1f : -1f;
        float t = schraeg;
        float gier = (float) Math.toRadians((-s * GIER + schwingGier) * t);
        float neigung = (float) Math.toRadians(-NEIGUNG * t);
        float rollen = (float) Math.toRadians(s * ROLLEN * t);
        float atmen = (float) Math.sin(zeit * 1.6f) * b * 0.008f * t;
        float cx = x + b * 0.5f + schwingX * t;
        float cy = y + h * 0.5f + schwingY * t + atmen;
        float f = h * 2.2f;
        float cg = (float) Math.cos(gier), sg = (float) Math.sin(gier);
        float cn = (float) Math.cos(neigung), sn = (float) Math.sin(neigung);
        float cr = (float) Math.cos(rollen), sr = (float) Math.sin(rollen);
        return (lx, ly, lz) -> {
            // Neigung (x-Achse)
            float y1 = ly * cn - lz * sn;
            float z1 = ly * sn + lz * cn;
            // Gier (y-Achse)
            float x2 = lx * cg + z1 * sg;
            float z2 = -lx * sg + z1 * cg;
            // Rollen (z-Achse)
            float x3 = x2 * cr - y1 * sr;
            float y3 = x2 * sr + y1 * cr;
            float k = f / (f + z2);
            return new float[] {augeX + (cx - augeX + x3) * k, augeY + (cy - augeY + y3) * k, z2};
        };
    }

    private static float klemmen(float v, float g) {
        return Math.max(-g, Math.min(g, v));
    }

    private static float wrap(float g) {
        float r = g % 360f;
        if (r >= 180f) {
            r -= 360f;
        }
        if (r < -180f) {
            r += 360f;
        }
        return r;
    }
}
