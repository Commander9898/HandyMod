package de.ja45.handy.erweiterung.browser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Zerlegt einen MP4-Strom, wie ihn Webseiten stückweise an ihren Player geben: vorne ein Kopf (moov), danach beliebig viele
 * Stücke (moof + mdat). Liefert den Kopf mit seinen Spuren und zu jedem Stück, von wann bis wann es geht. Bilddaten werden
 * sofort weitergegeben, auch wenn ein Stück erst halb da ist.
 */
final class Mp4Stuecke {
    /**
     * Eine Spur aus dem Kopf.
     *
     * @param verschiebung um so viel (in {@code takt}) früher zeigt der Player alles, laut Schnittliste
     */
    record Spur(int nummer, boolean bild, String codec, long takt, long standardDauer, long standardGroesse, long verschiebung, int breite,
            int hoehe) {
    }

    /** Was ein Stück für eine Spur bringt (Zeiten in Sekunden, in der Reihenfolge des Stroms). */
    record Teil(int spur, double von, double bis) {
    }

    interface Ziel {
        /** @param bytes ftyp + moov, so wie ffmpeg den Anfang braucht */
        void kopf(byte[] bytes, List<Spur> spuren) throws IOException;

        /** Beginn eines Stücks. */
        void stueck(byte[] moof, List<Teil> teile) throws IOException;

        /** Bilddaten des laufenden Stücks. Wie weit es damit da ist, sagt {@link Mp4Stuecke#stand}. */
        void daten(byte[] b, int ab, int anzahl) throws IOException;
    }

    interface Stand {
        /** Von {@code ab} bis {@code da} (Anzeigezeit in Sekunden) ist diese Spur vollständig angekommen. */
        void spur(int nummer, double ab, double da);
    }

    /**
     * Wann von einer Spur wie viel da ist: Sind {@code stelle[i]} Bytes seit Beginn des Stücks gelesen, reicht die Spur bis
     * {@code bis[i]}. Beides steigt.
     */
    private record Verlauf(int spur, double von, long[] stelle, double[] bis) {
        double bis(long gelesen) {
            int i = Arrays.binarySearch(stelle, gelesen);
            if (i < 0) {
                i = -i - 2;
            } else {
                while (i + 1 < stelle.length && stelle[i + 1] == gelesen) {
                    i++;
                }
            }
            return i < 0 ? Double.NaN : bis[i];
        }
    }

    /** Größer sind Verwaltungsteile nie; schützt vor kaputten Längenangaben. */
    private static final int MAX_KASTEN = 32 << 20;
    /** So viele Bilder hat ein Stück nie. */
    private static final int MAX_BILDER = 1 << 20;

    private final Ziel ziel;
    private byte[] puffer = new byte[4096];
    private int gefuellt;
    /** So viele Bytes des laufenden mdat fehlen noch. */
    private long daten;
    /** Das laufende Stück: seine Spuren, wie viel davon gelesen ist und ob noch etwas fehlt. */
    private List<Verlauf> verlauf = List.of();
    private long gelesen;
    private boolean unterwegs;
    private byte[] ftyp = new byte[0];
    private Map<Integer, Spur> spuren = Map.of();

    Mp4Stuecke(Ziel ziel) {
        this.ziel = ziel;
    }

    /** Die nächsten Bytes gehören zu einem neuen Stück; ein angefangenes wird vergessen. */
    void zuruecksetzen() {
        gefuellt = 0;
        daten = 0;
        unterwegs = false;
        verlauf = List.of();
    }

    /** Meldet jede Spur des laufenden Stücks, von der schon mindestens ein Bild ganz da ist. */
    void stand(Stand ziel) {
        for (Verlauf v : verlauf) {
            double da = v.bis(unterwegs ? gelesen : Long.MAX_VALUE);
            if (!Double.isNaN(da)) {
                ziel.spur(v.spur, v.von, da);
            }
        }
    }

    /** Ist gerade kein Stück angefangen? */
    boolean amEnde() {
        return !unterwegs && gefuellt == 0;
    }

    void dazu(byte[] b) throws IOException {
        int p = 0;
        while (p < b.length) {
            if (daten > 0) {
                int n = (int) Math.min(daten, b.length - p);
                daten -= n;
                gelesen += n;
                unterwegs = daten > 0;
                ziel.daten(b, p, n);
                p += n;
                continue;
            }
            // Kopf des nächsten Kastens, dann (außer bei mdat) der ganze Kasten
            int brauche = gefuellt < 8 ? 8 : kastenLaenge();
            int n = Math.min(brauche - gefuellt, b.length - p);
            if (gefuellt + n > puffer.length) {
                puffer = Arrays.copyOf(puffer, Math.max(puffer.length * 2, gefuellt + n));
            }
            System.arraycopy(b, p, puffer, gefuellt, n);
            gefuellt += n;
            p += n;
            if (gefuellt >= 8 && gefuellt == kastenLaenge()) {
                fertig();
            }
        }
    }

    /** Wie viele Bytes erst zusammenkommen müssen: bei mdat nur der Kopf, sonst alles. */
    private int kastenLaenge() throws IOException {
        long g = u32(puffer, 0);
        boolean mdat = typ(puffer, 4).equals("mdat");
        if (g == 1) {
            if (mdat || gefuellt < 16) {
                return 16;
            }
            g = u64(puffer, 8);
        } else if (mdat) {
            return 8;
        }
        if (g < 8 || g > MAX_KASTEN) {
            throw new IOException("Kein MP4-Strom (Kasten " + typ(puffer, 4) + ", " + g + " Bytes)");
        }
        return (int) g;
    }

    private void fertig() throws IOException {
        byte[] k = Arrays.copyOf(puffer, gefuellt);
        gefuellt = 0;
        gelesen += k.length;
        switch (typ(k, 4)) {
            case "mdat" -> {
                long g = u32(k, 0);
                long inhalt = g == 1 ? u64(k, 8) - 16 : g - 8;
                if (inhalt < 0) {
                    throw new IOException("Kein MP4-Strom (mdat ohne Länge)");
                }
                daten = inhalt;
                unterwegs = inhalt > 0;
                ziel.daten(k, 0, k.length);
            }
            case "ftyp" -> ftyp = k;
            case "moov" -> {
                List<Spur> l = spuren(k);
                Map<Integer, Spur> m = new HashMap<>();
                l.forEach(s -> m.put(s.nummer(), s));
                spuren = m;
                byte[] ganz = Arrays.copyOf(ftyp, ftyp.length + k.length);
                System.arraycopy(k, 0, ganz, ftyp.length, k.length);
                ziel.kopf(ganz, l);
            }
            case "moof" -> {
                List<Teil> teile = teile(k);
                gelesen = k.length;
                unterwegs = true;
                ziel.stueck(k, teile);
            }
            default -> {
                // styp, sidx, emsg, prft, free … braucht ffmpeg nicht
            }
        }
    }

    // ------------------------------------------------------------------ Inhalt lesen

    private interface Kasten {
        void lies(String typ, int von, int bis);
    }

    /** Ruft {@code k} für jeden Kasten zwischen {@code von} und {@code bis} auf (Inhalt ohne Kopf). */
    private static void jeder(byte[] d, int von, int bis, Kasten k) {
        int p = von;
        while (p + 8 <= bis) {
            long g = u32(d, p);
            int kopf = 8;
            if (g == 1 && p + 16 <= bis) {
                g = u64(d, p + 8);
                kopf = 16;
            } else if (g == 0) {
                g = bis - p;
            }
            if (g < kopf || p + g > bis) {
                return;
            }
            k.lies(typ(d, p + 4), p + kopf, (int) (p + g));
            p += (int) g;
        }
    }

    static List<Spur> spuren(byte[] moov) {
        List<Spur> l = new ArrayList<>();
        Map<Integer, long[]> standard = new HashMap<>();
        jeder(moov, 0, moov.length, (t0, a0, e0) -> jeder(moov, a0, e0, (t1, a1, e1) -> {
            if (t1.equals("mvex")) {
                jeder(moov, a1, e1, (t2, a2, e2) -> {
                    if (t2.equals("trex") && e2 - a2 >= 20) {
                        standard.put((int) u32(moov, a2 + 4), new long[] {u32(moov, a2 + 12), u32(moov, a2 + 16)});
                    }
                });
            } else if (t1.equals("trak")) {
                Spur s = spur(moov, a1, e1);
                if (s != null) {
                    l.add(s);
                }
            }
        }));
        l.replaceAll(s -> {
            long[] w = standard.getOrDefault(s.nummer(), new long[2]);
            return new Spur(s.nummer(), s.bild(), s.codec(), s.takt(), w[0], w[1], s.verschiebung(), s.breite(), s.hoehe());
        });
        return l;
    }

    private static Spur spur(byte[] d, int von, int bis) {
        int[] nummer = {0};
        long[] takt = {0};
        long[] schnitt = {0};
        String[] art = {"", ""};
        int[] mass = {0, 0};
        Kasten[] k = new Kasten[1];
        k[0] = (t, a, e) -> {
            switch (t) {
                case "mdia", "minf", "stbl", "edts" -> jeder(d, a, e, k[0]);
                case "elst" -> {
                    boolean lang = d[a] == 1;
                    int i = a + 8 + (lang ? 8 : 4);
                    if (u32(d, a + 4) == 1 && i + 8 <= e) { // ein einziger Schnitt: alles beginnt etwas früher
                        schnitt[0] = Math.max(0, lang ? u64(d, i) : (int) u32(d, i));
                    }
                }
                case "tkhd" -> {
                    int i = a + (d[a] == 1 ? 20 : 12);
                    if (i + 4 <= e) {
                        nummer[0] = (int) u32(d, i);
                    }
                }
                case "mdhd" -> {
                    int i = a + (d[a] == 1 ? 20 : 12);
                    if (i + 4 <= e) {
                        takt[0] = u32(d, i);
                    }
                }
                case "hdlr" -> {
                    if (a + 12 <= e) {
                        art[0] = typ(d, a + 8);
                    }
                }
                case "stsd" -> {
                    if (a + 16 <= e) {
                        art[1] = typ(d, a + 12);
                        if (a + 44 <= e) {
                            mass[0] = u16(d, a + 40);
                            mass[1] = u16(d, a + 42);
                        }
                    }
                }
                default -> {
                    // unwichtig
                }
            }
        };
        jeder(d, von, bis, k[0]);
        boolean bild = art[0].equals("vide");
        if (nummer[0] == 0 || takt[0] == 0 || !bild && !art[0].equals("soun")) {
            return null;
        }
        return new Spur(nummer[0], bild, art[1], takt[0], 0, 0, schnitt[0], bild ? mass[0] : 0, bild ? mass[1] : 0);
    }

    /** Welche Spuren von wann bis wann in einem Stück stecken. Merkt sich dabei, welche Bytes für welche Zeit da sein müssen. */
    private List<Teil> teile(byte[] moof) {
        List<Teil> teile = new ArrayList<>();
        List<Verlauf> alle = new ArrayList<>();
        long[] datenEnde = {0}; // wo die Daten der vorigen Spur aufhören
        jeder(moof, 0, moof.length, (t0, a0, e0) -> jeder(moof, a0, e0, (t1, a1, e1) -> {
            if (!t1.equals("traf")) {
                return;
            }
            Spur[] spur = {null};
            // Beginn, Standarddauer, Summe, Standardgröße, Bezugspunkt, Stelle
            long[] w = {-1, 0, 0, 0, 0, datenEnde[0] == 0 ? moof.length + 8L : datenEnde[0]};
            Reihe reihe = new Reihe();
            jeder(moof, a1, e1, (t2, a, e) -> {
                switch (t2) {
                    case "tfhd" -> {
                        long flaggen = u32(moof, a) & 0xFFFFFF;
                        spur[0] = spuren.get((int) u32(moof, a + 4));
                        w[4] = (flaggen & 0x20001) != 0 ? 0 : datenEnde[0]; // meist ab dem moof gezählt
                        int p = a + 8 + ((flaggen & 1) != 0 ? 8 : 0) + ((flaggen & 2) != 0 ? 4 : 0);
                        w[1] = spur[0] == null ? 0 : spur[0].standardDauer();
                        w[3] = spur[0] == null ? 0 : spur[0].standardGroesse();
                        if ((flaggen & 8) != 0 && p + 4 <= e) {
                            w[1] = u32(moof, p);
                            p += 4;
                        }
                        if ((flaggen & 0x10) != 0 && p + 4 <= e) {
                            w[3] = u32(moof, p);
                        }
                    }
                    case "tfdt" -> w[0] = moof[a] == 1 ? u64(moof, a + 4) : u32(moof, a + 4);
                    case "trun" -> {
                        long flaggen = u32(moof, a) & 0xFFFFFF;
                        long anzahl = Math.min(u32(moof, a + 4), MAX_BILDER);
                        int p = a + 8;
                        if ((flaggen & 1) != 0) {
                            w[5] = w[4] + (int) u32(moof, p);
                            p += 4;
                        }
                        p += (flaggen & 4) != 0 ? 4 : 0;
                        int schritt = Long.bitCount(flaggen & 0xF00) * 4;
                        for (long i = 0; i < anzahl && p + schritt <= e; i++) {
                            long dauer = w[1];
                            long groesse = w[3];
                            long anzeige = 0;
                            if ((flaggen & 0x100) != 0) {
                                dauer = u32(moof, p);
                                p += 4;
                            }
                            if ((flaggen & 0x200) != 0) {
                                groesse = u32(moof, p);
                                p += 4;
                            }
                            p += (flaggen & 0x400) != 0 ? 4 : 0;
                            if ((flaggen & 0x800) != 0) {
                                anzeige = (int) u32(moof, p);
                                p += 4;
                            }
                            w[5] += groesse;
                            reihe.dazu(w[5], w[2] + anzeige, w[2] + anzeige + dauer);
                            w[2] += dauer;
                        }
                    }
                    default -> {
                        // unwichtig
                    }
                }
            });
            datenEnde[0] = w[5];
            if (spur[0] == null || w[0] < 0) {
                return;
            }
            double takt = spur[0].takt();
            teile.add(new Teil(spur[0].nummer(), w[0] / takt, (w[0] + w[2]) / takt));
            if (reihe.n > 0) {
                alle.add(reihe.fertig(spur[0].nummer(), w[0] - spur[0].verschiebung(), takt));
            }
        }));
        verlauf = alle;
        return teile;
    }

    /** Sammelt die Bilder einer Spur in der Reihenfolge, in der sie im Strom stehen. */
    private static final class Reihe {
        private long[] stelle = new long[128];
        private long[] bis = new long[128];
        private long von = Long.MAX_VALUE;
        private int n;

        void dazu(long ende, long anfangszeit, long endzeit) {
            if (n == stelle.length) {
                stelle = Arrays.copyOf(stelle, n * 2);
                bis = Arrays.copyOf(bis, n * 2);
            }
            // Bilder stehen nicht immer in der Reihenfolge, in der sie zu sehen sind: Es zählt das späteste bisher
            stelle[n] = n == 0 ? ende : Math.max(stelle[n - 1], ende);
            bis[n] = n == 0 ? endzeit : Math.max(bis[n - 1], endzeit);
            von = Math.min(von, anfangszeit);
            n++;
        }

        Verlauf fertig(int spur, long beginn, double takt) {
            double[] b = new double[n];
            for (int i = 0; i < n; i++) {
                b[i] = (beginn + bis[i]) / takt;
            }
            return new Verlauf(spur, (beginn + von) / takt, Arrays.copyOf(stelle, n), b);
        }
    }

    private static int u16(byte[] d, int i) {
        return (d[i] & 0xFF) << 8 | d[i + 1] & 0xFF;
    }

    static long u32(byte[] d, int i) {
        return (d[i] & 0xFFL) << 24 | (d[i + 1] & 0xFFL) << 16 | (d[i + 2] & 0xFFL) << 8 | d[i + 3] & 0xFFL;
    }

    private static long u64(byte[] d, int i) {
        return u32(d, i) << 32 | u32(d, i + 4);
    }

    private static String typ(byte[] d, int i) {
        return new String(d, i, 4, StandardCharsets.ISO_8859_1);
    }
}
