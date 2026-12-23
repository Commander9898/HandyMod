package de.ja45.handy.erweiterung.browser;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Liest aus den ersten Bytes einer MP4-Datei, ob sie sich im Vorbeigehen umwandeln lässt (Inhaltsverzeichnis „moov“ vor
 * den Bilddaten), wie lang sie ist und welche Codecs drinstecken. So muss niemand warten, bis die ganze Datei da ist.
 */
record Mp4Kopf(Art art, double dauer, List<String> codecs) {
    enum Art {
        /** Noch nicht genug gelesen. */
        UNKLAR,
        /** Inhaltsverzeichnis steht vorne: durchreichen geht. */
        VORNE,
        /** Bilddaten zuerst: Die ganze Datei wird gebraucht. */
        HINTEN,
        /** Kein MP4 (z. B. WebM) oder kaputt. */
        FREMD
    }

    /** Diese Codecs spielt freies Chromium selbst ab. */
    private static final Set<String> FREI = Set.of("av01", "vp08", "vp09", "Opus", "fLaC", ".mp3");
    private static final Set<String> BEHAELTER = Set.of("moov", "trak", "mdia", "minf", "stbl");

    private static final Mp4Kopf UNKLAR = new Mp4Kopf(Art.UNKLAR, 0, List.of());
    private static final Mp4Kopf HINTEN = new Mp4Kopf(Art.HINTEN, 0, List.of());
    private static final Mp4Kopf FREMD = new Mp4Kopf(Art.FREMD, 0, List.of());

    boolean umwandeln() {
        return codecs.stream().anyMatch(c -> !FREI.contains(c));
    }

    /** @param n so viele Bytes von {@code d} sind gültig */
    static Mp4Kopf lesen(byte[] d, int n) {
        long p = 0;
        while (true) {
            if (p + 8 > n) {
                return UNKLAR;
            }
            int i = (int) p;
            String typ = typ(d, i + 4);
            long groesse = u32(d, i);
            int kopf = 8;
            if (groesse == 1) {
                if (p + 16 > n) {
                    return UNKLAR;
                }
                groesse = u32(d, i + 8) << 32 | u32(d, i + 12);
                kopf = 16;
            }
            if (p == 0 && !typ.equals("ftyp") && !typ.equals("styp") && !typ.equals("moov") && !typ.equals("free") && !typ.equals("skip")) {
                return FREMD;
            }
            if (typ.equals("mdat")) {
                return HINTEN;
            }
            if (groesse < kopf) {
                return FREMD;
            }
            if (typ.equals("moov")) {
                if (p + groesse > n) {
                    return UNKLAR;
                }
                double[] dauer = {0};
                List<String> codecs = new ArrayList<>();
                kinder(d, i + kopf, (int) (p + groesse), dauer, codecs, 0);
                return codecs.isEmpty() ? FREMD : new Mp4Kopf(Art.VORNE, dauer[0], List.copyOf(codecs));
            }
            p += groesse;
        }
    }

    private static void kinder(byte[] d, int von, int bis, double[] dauer, List<String> codecs, int tiefe) {
        int p = von;
        while (p + 8 <= bis && tiefe < 8) {
            long groesse = u32(d, p);
            String typ = typ(d, p + 4);
            if (groesse < 8 || p + groesse > bis) {
                return;
            }
            int ende = (int) (p + groesse);
            if (BEHAELTER.contains(typ)) {
                kinder(d, p + 8, ende, dauer, codecs, tiefe + 1);
            } else if (typ.equals("mvhd") && groesse >= 28) {
                boolean lang = d[p + 8] == 1 && groesse >= 40;
                long basis = u32(d, p + (lang ? 28 : 20));
                long laenge = lang ? u32(d, p + 32) << 32 | u32(d, p + 36) : u32(d, p + 24);
                if (basis > 0 && laenge > 0 && laenge != 0xFFFFFFFFL) {
                    dauer[0] = laenge / (double) basis;
                }
            } else if (typ.equals("stsd") && groesse >= 24) {
                codecs.add(typ(d, p + 20));
            }
            p = ende;
        }
    }

    private static long u32(byte[] d, int i) {
        return (d[i] & 0xFFL) << 24 | (d[i + 1] & 0xFFL) << 16 | (d[i + 2] & 0xFFL) << 8 | d[i + 3] & 0xFFL;
    }

    private static String typ(byte[] d, int i) {
        return new String(d, i, 4, StandardCharsets.ISO_8859_1);
    }
}
