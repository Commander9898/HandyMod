package de.ja45.handy.erweiterung.werkzeuge.serverinfo;

import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import java.util.Locale;

/**
 * Wo ein Spieler ist, soweit dein Spiel es weiß (ohne Minecraft, damit es sich testen lässt).
 *
 * @param y        nur bei {@link Art#GENAU}
 * @param dim      Dimension, in der die Koordinaten gelten
 * @param richtung nur bei {@link Art#RICHTUNG}: Yaw, in dem er von dir aus liegt
 */
public record SpielerOrt(Art art, double x, double y, double z, String dim, float richtung) {
    public enum Art {
        /** Auf den Block genau. */
        GENAU,
        /** Nur der Chunk ist bekannt; x und z sind seine Mitte. */
        UNGEFAEHR,
        /** Sehr weit weg, nur die Richtung ist bekannt. */
        RICHTUNG,
        /** Der Server verrät nichts. */
        UNBEKANNT
    }

    public static final SpielerOrt UNBEKANNT = new SpielerOrt(Art.UNBEKANNT, 0, 0, 0, "", 0);

    public static SpielerOrt genau(double x, double y, double z, String dim) {
        return new SpielerOrt(Art.GENAU, x, y, z, dim, 0);
    }

    public static SpielerOrt chunk(int chunkX, int chunkZ, String dim) {
        return new SpielerOrt(Art.UNGEFAEHR, chunkX * 16 + 8, 0, chunkZ * 16 + 8, dim, 0);
    }

    public static SpielerOrt richtung(float yaw, String dim) {
        return new SpielerOrt(Art.RICHTUNG, 0, 0, 0, dim, Navigation.wrap(yaw));
    }

    /** Von dir aus gesehen: Entfernung (oder -1) und Yaw. Null, wenn sich dazu nichts sagen lässt. */
    public Peilung von(double meinX, double meinZ, String meineDim) {
        if (art == Art.RICHTUNG) {
            return new Peilung(-1, richtung);
        }
        if (art == Art.UNBEKANNT || !dim.equals(meineDim)) {
            return null;
        }
        return new Peilung(Navigation.entfernung(meinX, meinZ, x, z), Navigation.yawZu(meinX, meinZ, x, z));
    }

    /** „1204, 64, -388“, „≈ 1208, ?, -392“ oder in Worten. */
    public String text(String meineDim) {
        String wo = dim.equals(meineDim) ? "" : Navigation.dimensionName(dim) + ": ";
        return switch (art) {
            case GENAU -> wo + block(x) + ", " + block(y) + ", " + block(z);
            case UNGEFAEHR -> wo + "≈ " + block(x) + ", ?, " + block(z);
            case RICHTUNG -> "Weit weg";
            case UNBEKANNT -> "Position unbekannt";
        };
    }

    private static long block(double d) {
        return (long) Math.floor(d);
    }

    /** @param meter -1, wenn nur die Richtung bekannt ist */
    public record Peilung(double meter, float yaw) {
        /** „143 m NO“, „≈ 210 m NO“ oder „NO“. Wer bei dir steht, liegt in keiner Richtung. */
        public String text(boolean ungefaehr) {
            if (meter < 0) {
                return Navigation.himmelsrichtung(yaw);
            }
            String m = (ungefaehr ? "≈ " : "") + Navigation.entfernungText(meter);
            return beiDir() ? m : m + " " + Navigation.himmelsrichtung(yaw);
        }

        public boolean beiDir() {
            return meter >= 0 && meter < 1;
        }
    }

    /** Dieselbe Adresse? „play.beispiel.net:25565“ und „beispiel.net“ führen auf denselben Server. */
    public static boolean gleicherServer(String a, String b) {
        String x = kern(a);
        return !x.isEmpty() && x.equals(kern(b));
    }

    private static String kern(String adresse) {
        if (adresse == null || adresse.startsWith("einzelspieler:")) {
            return adresse == null ? "" : adresse;
        }
        String s = adresse.strip().toLowerCase(Locale.ROOT);
        int port = s.lastIndexOf(':');
        String p = "";
        if (port > 0 && s.indexOf(':') == port) {
            p = s.substring(port);
            s = s.substring(0, port);
        }
        if (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.startsWith("play.") || s.startsWith("mc.") || s.startsWith("www.")) {
            s = s.substring(s.indexOf('.') + 1);
        }
        return p.equals(":25565") ? s : s + p;
    }
}
