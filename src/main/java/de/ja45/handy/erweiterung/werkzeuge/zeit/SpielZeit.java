package de.ja45.handy.erweiterung.werkzeuge.zeit;

/**
 * Rechnet die Minecraft-Tageszeit um (ohne Minecraft).
 *
 * Ein Tag hat 24 000 Ticks (20 Minuten). Tick 0 ist 6:00 Uhr morgens, 6 000 ist Mittag,
 * 12 000 Sonnenuntergang (18:00), 18 000 Mitternacht.
 */
public final class SpielZeit {
    public static final int TAG = 24_000;
    public static final int NACHT_BEGINN = 13_000;
    public static final int NACHT_ENDE = 23_000;
    public static final int SCHLAF_AB = 12_542;
    public static final int SCHLAF_BIS = 23_459;
    public static final int MONSTER_AB = 13_188;
    public static final int MONSTER_BIS = 22_812;

    public static final String[] MONDPHASEN = {"Vollmond", "Abnehmender Mond", "Letztes Viertel", "Abnehmende Sichel",
            "Neumond", "Zunehmende Sichel", "Erstes Viertel", "Zunehmender Mond"};

    private final long tageszeit;

    public SpielZeit(long tageszeit) {
        this.tageszeit = Math.max(0, tageszeit);
    }

    /** Tick innerhalb des Tages, 0..23 999. */
    public int tick() {
        return (int) (tageszeit % TAG);
    }

    /** Laufender Tag, beginnend bei 1. */
    public long tag() {
        return tageszeit / TAG + 1;
    }

    public int stunde() {
        return (tick() / 1000 + 6) % 24;
    }

    public int minute() {
        return (tick() % 1000) * 60 / 1000;
    }

    /** "14:30" */
    public String uhrzeit() {
        return String.format("%d:%02d", stunde(), minute());
    }

    public boolean nacht() {
        int t = tick();
        return t >= NACHT_BEGINN && t < NACHT_ENDE;
    }

    /** Morgen, Vormittag, Mittag, Nachmittag, Abend, Nacht */
    public String tageszeitName() {
        int t = tick();
        if (t >= 23_000 || t < 1_000) {
            return "Morgen";
        }
        if (t < 5_000) {
            return "Vormittag";
        }
        if (t < 7_000) {
            return "Mittag";
        }
        if (t < 11_500) {
            return "Nachmittag";
        }
        if (t < NACHT_BEGINN) {
            return "Abend";
        }
        return "Nacht";
    }

    /** Ticks bis zum nächsten Wechsel Tag→Nacht bzw. Nacht→Tag. */
    public int ticksBisWechsel() {
        int t = tick();
        if (nacht()) {
            return NACHT_ENDE - t;
        }
        return t < NACHT_BEGINN ? NACHT_BEGINN - t : TAG - t + NACHT_BEGINN;
    }

    /** Ein Bett funktioniert (ohne Gewitter). */
    public boolean schlafenMoeglich(boolean gewitter) {
        int t = tick();
        return gewitter || (t >= SCHLAF_AB && t <= SCHLAF_BIS);
    }

    /** Monster können im Freien spawnen (bei klarem Himmel). */
    public boolean monsterImFreien(boolean regen) {
        int t = tick();
        return t >= MONSTER_AB && t <= MONSTER_BIS || (regen && t >= 12_969 && t <= 23_031);
    }

    /** Mondphase 0..7 (0 = Vollmond). */
    public int mondphase() {
        return (int) ((tageszeit / TAG) % 8);
    }

    public String mondphaseName() {
        return MONDPHASEN[mondphase()];
    }

    /** Sonnenstand 0..1 über den Tag (0 = Sonnenaufgang um 6:00, 0.5 = Sonnenuntergang). */
    public float sonnenAnteil() {
        int t = (tick() + 0) % TAG;
        return t / (float) TAG;
    }

    /** Ticks als "3 min 20 s" (20 Ticks = 1 Sekunde). */
    public static String dauer(int ticks) {
        int s = ticks / 20;
        if (s < 60) {
            return s + " s";
        }
        return (s / 60) + " min " + (s % 60) + " s";
    }
}
