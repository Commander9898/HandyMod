package de.ja45.handy.erweiterung.werkzeuge.uhr;

/** Countdown (ohne Minecraft, Zeit wird übergeben). */
public final class Timer {
    private long dauerMs = 5 * 60_000;
    private long endeMs;
    private long restBeiPause = -1;
    private boolean laeuft;
    private boolean gemeldet = true;

    public long dauer() {
        return dauerMs;
    }

    public void dauer(long ms) {
        if (!laeuft && restBeiPause < 0) {
            dauerMs = Math.max(1000, Math.min(24 * 3600_000L, ms));
        }
    }

    public void start(long jetzt) {
        if (laeuft) {
            return;
        }
        long rest = restBeiPause >= 0 ? restBeiPause : dauerMs;
        endeMs = jetzt + rest;
        restBeiPause = -1;
        laeuft = true;
        gemeldet = false;
    }

    public void pause(long jetzt) {
        if (laeuft) {
            restBeiPause = Math.max(0, endeMs - jetzt);
            laeuft = false;
        }
    }

    public void abbrechen() {
        laeuft = false;
        restBeiPause = -1;
        gemeldet = true;
    }

    public boolean laeuft() {
        return laeuft;
    }

    public boolean pausiert() {
        return !laeuft && restBeiPause >= 0;
    }

    public long rest(long jetzt) {
        if (laeuft) {
            return Math.max(0, endeMs - jetzt);
        }
        return restBeiPause >= 0 ? restBeiPause : dauerMs;
    }

    /** true genau einmal, wenn der Timer abgelaufen ist. */
    public boolean abgelaufen(long jetzt) {
        if (laeuft && jetzt >= endeMs && !gemeldet) {
            gemeldet = true;
            laeuft = false;
            restBeiPause = -1;
            return true;
        }
        return false;
    }

    /** "4:59" bzw. "1:02:03" */
    public static String format(long ms) {
        long s = (ms + 999) / 1000;
        if (s >= 3600) {
            return String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
        }
        return String.format("%d:%02d", s / 60, s % 60);
    }
}
