package de.ja45.handy.erweiterung.werkzeuge.uhr;

import java.util.ArrayList;
import java.util.List;

/** Stoppuhr mit Runden (ohne Minecraft, Zeit wird übergeben). */
public final class Stoppuhr {
    private long gestartet;
    private long angehaeuft;
    private boolean laeuft;
    private final List<Long> runden = new ArrayList<>();

    public void startStopp(long jetzt) {
        if (laeuft) {
            angehaeuft += jetzt - gestartet;
            laeuft = false;
        } else {
            gestartet = jetzt;
            laeuft = true;
        }
    }

    public void runde(long jetzt) {
        if (laeuft) {
            long gesamt = ms(jetzt);
            long vorher = runden.stream().mapToLong(Long::longValue).sum();
            runden.add(0, gesamt - vorher);
        }
    }

    public void zuruecksetzen() {
        laeuft = false;
        angehaeuft = 0;
        runden.clear();
    }

    public long ms(long jetzt) {
        return angehaeuft + (laeuft ? jetzt - gestartet : 0);
    }

    public boolean laeuft() {
        return laeuft;
    }

    public List<Long> runden() {
        return runden;
    }

    /** "01:23,45" */
    public static String format(long ms) {
        long min = ms / 60000;
        long s = (ms / 1000) % 60;
        long hs = (ms / 10) % 100;
        return String.format("%02d:%02d,%02d", min, s, hs);
    }
}
