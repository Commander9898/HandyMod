package de.ja45.handy.erweiterung.messenger.leitung;

import java.util.ArrayDeque;

/**
 * Fertige Bilder warten hier auf ihren Moment: Sie werden im selben Takt gezeigt, in dem sie aufgenommen wurden – auch
 * wenn sie ungleichmäßig ankommen. Das macht den Unterschied zwischen „30 Bilder“ und „30 Bilder, aber ruckelig“.
 */
public final class BildPuffer {
    /** Ein Bild: ABGR-Pixel, Größe. */
    public static final class Bild {
        public int[] px = new int[0];
        public int b;
        public int h;
        long zeigen;
    }

    private static final int MAX = 5;

    private final ArrayDeque<Bild> warten = new ArrayDeque<>();
    private final ArrayDeque<Bild> frei = new ArrayDeque<>();
    private double kleinster = Double.MAX_VALUE;
    private double kleinsterNeu = Double.MAX_VALUE;
    private long seit;
    private double schwankung = 10;
    private volatile long zuletzt;
    private final long[] zeiten = new long[128];
    private int zi;

    synchronized Bild leeres(int groesse) {
        Bild b = frei.pollFirst();
        if (b == null) {
            b = new Bild();
        }
        if (b.px.length != groesse) {
            b.px = new int[groesse];
        }
        return b;
    }

    synchronized void rein(Bild b, long aufgenommen, long jetzt) {
        double d = (int) jetzt - (int) aufgenommen;
        if (jetzt - seit > 4000 || d - kleinster > 1500) {
            kleinster = d - kleinster > 1500 ? d : Math.min(kleinsterNeu, d);
            kleinsterNeu = d;
            seit = jetzt;
        }
        kleinster = Math.min(kleinster, d);
        kleinsterNeu = Math.min(kleinsterNeu, d);
        double w = d - kleinster;
        schwankung += (w - schwankung) * (w > schwankung ? 0.15 : 0.02);
        b.zeigen = (int) aufgenommen + (long) (kleinster + Math.min(90, schwankung * 1.3 + 2)) + (jetzt - (int) jetzt);
        warten.addLast(b);
        while (warten.size() > MAX) {
            frei.addLast(warten.pollFirst());
        }
        zuletzt = jetzt;
        zeiten[zi++ & 127] = jetzt;
    }

    /** Das Bild, das jetzt dran ist, oder null, wenn das bisherige stehen bleibt. Danach {@link #zurueck}. */
    public synchronized Bild neues() {
        long jetzt = Strecke.jetzt();
        Bild b = null;
        while (!warten.isEmpty() && (warten.peekFirst().zeigen <= jetzt || warten.peekFirst().zeigen > jetzt + 1000)) {
            if (b != null) {
                frei.addLast(b);
            }
            b = warten.pollFirst();
        }
        return b;
    }

    /** Fertig hochgeladen – der Speicher wird wiederbenutzt. */
    public synchronized void zurueck(Bild b) {
        if (frei.size() < 4) {
            frei.addLast(b);
        }
    }

    public boolean aktiv() {
        return zuletzt != 0 && Strecke.jetzt() - zuletzt < 3000;
    }

    /** Bilder in der letzten Sekunde. */
    public synchronized int fps() {
        long jetzt = Strecke.jetzt();
        int n = 0;
        for (long t : zeiten) {
            if (t != 0 && jetzt - t < 1000) {
                n++;
            }
        }
        return n;
    }

    synchronized void leeren() {
        warten.clear();
        zuletzt = 0;
        kleinster = Double.MAX_VALUE;
        kleinsterNeu = Double.MAX_VALUE;
        java.util.Arrays.fill(zeiten, 0);
    }
}
