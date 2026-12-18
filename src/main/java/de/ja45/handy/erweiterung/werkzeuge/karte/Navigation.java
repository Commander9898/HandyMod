package de.ja45.handy.erweiterung.werkzeuge.karte;

import java.util.Locale;

/**
 * Rechenhilfen für Karte und Wegpunkte (ohne Minecraft).
 *
 * Minecraft-Richtung (Yaw): 0° = Süden (+Z), 90° = Westen (−X), 180° = Norden (−Z), 270°/−90° = Osten (+X).
 */
public final class Navigation {
    public static final String OBERWELT = "minecraft:overworld";
    public static final String NETHER = "minecraft:the_nether";
    public static final String END = "minecraft:the_end";

    /** Wegpunkt-Farben. */
    public static final int[] FARBEN = {0xFFFF453A, 0xFFFF9F0A, 0xFFFFD60A, 0xFF30D158, 0xFF64D2FF, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFFFFFF};

    private static final String[] RICHTUNGEN = {"S", "SW", "W", "NW", "N", "NO", "O", "SO"};

    private Navigation() {
    }

    /** Horizontale Entfernung in Blöcken. */
    public static double entfernung(double vonX, double vonZ, double nachX, double nachZ) {
        double dx = nachX - vonX;
        double dz = nachZ - vonZ;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Yaw, in den man schauen muss, um zum Ziel zu blicken (−180..180). */
    public static float yawZu(double vonX, double vonZ, double nachX, double nachZ) {
        double dx = nachX - vonX;
        double dz = nachZ - vonZ;
        return wrap((float) Math.toDegrees(Math.atan2(-dx, dz)));
    }

    /** Winkel des Ziels relativ zur Blickrichtung: 0 = geradeaus, positiv = rechts. */
    public static float relativ(float spielerYaw, double vonX, double vonZ, double nachX, double nachZ) {
        return wrap(yawZu(vonX, vonZ, nachX, nachZ) - spielerYaw);
    }

    public static float wrap(float grad) {
        float g = grad % 360f;
        if (g >= 180f) {
            g -= 360f;
        }
        if (g < -180f) {
            g += 360f;
        }
        return g;
    }

    /** Himmelsrichtung für einen Yaw, z. B. "N" oder "SO". */
    public static String himmelsrichtung(float yaw) {
        float g = ((yaw % 360f) + 360f) % 360f;
        int i = Math.round(g / 45f) % 8;
        return RICHTUNGEN[i];
    }

    /** Oberwelt → Nether (÷8, abgerundet). */
    public static int zuNether(int oberwelt) {
        return Math.floorDiv(oberwelt, 8);
    }

    /** Nether → Oberwelt (×8). */
    public static int zuOberwelt(int nether) {
        return nether * 8;
    }

    /** Lesbare Entfernung: "42 m" oder "1,3 km". */
    public static String entfernungText(double meter) {
        if (meter < 1000) {
            return Math.round(meter) + " m";
        }
        return String.format(Locale.GERMANY, "%.1f km", meter / 1000);
    }

    public static String dimensionName(String dim) {
        if (dim == null) {
            return "?";
        }
        return switch (dim) {
            case OBERWELT -> "Oberwelt";
            case NETHER -> "Nether";
            case END -> "End";
            default -> dim.contains(":") ? dim.substring(dim.indexOf(':') + 1) : dim;
        };
    }

    /** Liegt der Wegpunkt in einer anderen Dimension, die man umrechnen kann (Oberwelt ↔ Nether)? */
    public static boolean umrechenbar(String a, String b) {
        return (OBERWELT.equals(a) && NETHER.equals(b)) || (NETHER.equals(a) && OBERWELT.equals(b));
    }

    /** Position eines Wegpunkts umgerechnet in die Dimension {@code ziel} (nur X/Z). */
    public static int[] inDimension(Wegpunkt w, String ziel) {
        if (w.dimension.equals(ziel)) {
            return new int[] {w.x, w.z};
        }
        if (OBERWELT.equals(w.dimension) && NETHER.equals(ziel)) {
            return new int[] {zuNether(w.x), zuNether(w.z)};
        }
        if (NETHER.equals(w.dimension) && OBERWELT.equals(ziel)) {
            return new int[] {zuOberwelt(w.x), zuOberwelt(w.z)};
        }
        return null;
    }
}
