package de.ja45.handy.erweiterung.spiele.blockblast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Eine Spielfigur aus Blöcken, z. B. ein L oder ein 3×3-Quadrat.
 *
 * @param id     stabile Kennung (wird gespeichert)
 * @param zellen belegte Felder als {zeile, spalte}, beginnend bei 0
 * @param breite Anzahl Spalten
 * @param hoehe  Anzahl Zeilen
 * @param gewicht Häufigkeit beim Ziehen (höher = öfter)
 */
public record Form(String id, int[][] zellen, int breite, int hoehe, int gewicht) {

    public int anzahl() {
        return zellen.length;
    }

    public boolean belegt(int zeile, int spalte) {
        for (int[] z : zellen) {
            if (z[0] == zeile && z[1] == spalte) {
                return true;
            }
        }
        return false;
    }

    /** Alle Formen des Spiels, in fester Reihenfolge. */
    public static final List<Form> ALLE;
    private static final Map<String, Form> NACH_ID;

    static {
        List<Form> l = new ArrayList<>();
        // Linien und Rechtecke
        dazu(l, "punkt", 6, false, "#");
        dazu(l, "linie2", 8, true, "##");
        dazu(l, "linie3", 8, true, "###");
        dazu(l, "linie4", 6, true, "####");
        dazu(l, "linie5", 4, true, "#####");
        dazu(l, "quadrat2", 8, false, "##", "##");
        dazu(l, "quadrat3", 3, false, "###", "###", "###");
        dazu(l, "rechteck23", 4, true, "###", "###");
        // Kleine Ecke (3 Blöcke), alle Drehungen
        dazu(l, "ecke2", 6, true, "##", "#.");
        // L und J (4 Blöcke), alle Drehungen und Spiegelungen
        dazu(l, "l4", 3, true, "#.", "#.", "##");
        dazu(l, "j4", 3, true, ".#", ".#", "##");
        // T, S, Z
        dazu(l, "t", 3, true, "###", ".#.");
        dazu(l, "s", 2, true, ".##", "##.");
        dazu(l, "z", 2, true, "##.", ".##");
        // Große Ecke (5 Blöcke)
        dazu(l, "ecke3", 3, true, "###", "#..", "#..");
        // Diagonalen
        dazu(l, "diagonale2", 2, true, "#.", ".#");
        ALLE = Collections.unmodifiableList(l);
        Map<String, Form> m = new LinkedHashMap<>();
        for (Form f : l) {
            m.put(f.id(), f);
        }
        NACH_ID = Collections.unmodifiableMap(m);
    }

    public static Form nachId(String id) {
        return NACH_ID.get(id);
    }

    /** Legt eine Form an; mit drehen=true zusätzlich alle verschiedenen Drehungen (id + "_d1" …). */
    private static void dazu(List<Form> l, String id, int gewicht, boolean drehen, String... muster) {
        int[][] z = ausMuster(muster);
        List<String> gesehen = new ArrayList<>();
        int n = drehen ? 4 : 1;
        for (int i = 0; i < n; i++) {
            String schluessel = schluessel(z);
            if (!gesehen.contains(schluessel)) {
                gesehen.add(schluessel);
                int b = 0;
                int h = 0;
                for (int[] c : z) {
                    h = Math.max(h, c[0] + 1);
                    b = Math.max(b, c[1] + 1);
                }
                String fid = i == 0 ? id : id + "_d" + i;
                l.add(new Form(fid, z, b, h, gewicht));
            }
            z = drehen(z);
        }
    }

    private static int[][] ausMuster(String... muster) {
        List<int[]> z = new ArrayList<>();
        for (int r = 0; r < muster.length; r++) {
            for (int c = 0; c < muster[r].length(); c++) {
                if (muster[r].charAt(c) == '#') {
                    z.add(new int[] {r, c});
                }
            }
        }
        return z.toArray(new int[0][]);
    }

    /** 90° im Uhrzeigersinn, danach an 0/0 ausgerichtet. */
    private static int[][] drehen(int[][] z) {
        int h = 0;
        for (int[] c : z) {
            h = Math.max(h, c[0] + 1);
        }
        int[][] r = new int[z.length][];
        for (int i = 0; i < z.length; i++) {
            r[i] = new int[] {z[i][1], h - 1 - z[i][0]};
        }
        return normalisieren(r);
    }

    private static int[][] normalisieren(int[][] z) {
        int minR = Integer.MAX_VALUE;
        int minC = Integer.MAX_VALUE;
        for (int[] c : z) {
            minR = Math.min(minR, c[0]);
            minC = Math.min(minC, c[1]);
        }
        int[][] r = new int[z.length][];
        for (int i = 0; i < z.length; i++) {
            r[i] = new int[] {z[i][0] - minR, z[i][1] - minC};
        }
        Arrays.sort(r, (a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
        return r;
    }

    private static String schluessel(int[][] z) {
        int[][] n = normalisieren(z);
        StringBuilder sb = new StringBuilder();
        for (int[] c : n) {
            sb.append(c[0]).append(',').append(c[1]).append(';');
        }
        return sb.toString();
    }
}
