package de.ja45.handy.erweiterung.update;

/** Versionen wie "0.3.4" oder "v0.3.10" vergleichen (ohne Minecraft). */
public final class Version {
    private Version() {
    }

    /** Positiv, wenn a neuer ist als b. */
    public static int vergleichen(String a, String b) {
        int[] x = teile(a);
        int[] y = teile(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int u = i < x.length ? x[i] : 0;
            int v = i < y.length ? y[i] : 0;
            if (u != v) {
                return Integer.compare(u, v);
            }
        }
        return 0;
    }

    public static boolean neuer(String kandidat, String aktuell) {
        return vergleichen(kandidat, aktuell) > 0;
    }

    static int[] teile(String s) {
        String t = s == null ? "" : s.trim();
        if (t.startsWith("v") || t.startsWith("V")) {
            t = t.substring(1);
        }
        int strich = t.indexOf('-');
        if (strich >= 0) {
            t = t.substring(0, strich);
        }
        String[] p = t.split("\\.");
        int[] r = new int[p.length];
        for (int i = 0; i < p.length; i++) {
            try {
                r[i] = Integer.parseInt(p[i].replaceAll("[^0-9]", ""));
            } catch (NumberFormatException e) {
                r[i] = 0;
            }
        }
        return r;
    }
}
