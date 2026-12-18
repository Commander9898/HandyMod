package de.ja45.handy.erweiterung.werkzeuge.uhr;

/** Ein Wecker: Spielzeit (Minecraft-Uhr) oder echte Uhrzeit. Öffentliche Felder für Gson. */
public final class Wecker {
    public boolean spielzeit = true;
    public int stunde = 18;
    public int minute;
    public boolean an = true;
    public String name = "";

    public Wecker() {
    }

    public Wecker(boolean spielzeit, int stunde, int minute, String name) {
        this.spielzeit = spielzeit;
        this.stunde = stunde;
        this.minute = minute;
        this.name = name;
    }

    public String uhrzeit() {
        return String.format("%d:%02d", stunde, minute);
    }

    /** Minecraft-Tick (0..23999) für diese Uhrzeit (6:00 = 0). */
    public int tick() {
        int min = ((stunde - 6 + 24) % 24) * 60 + minute;
        return Math.round(min * 1000f / 60f) % 24000;
    }

    /** Wurde der Weckzeitpunkt zwischen zwei Ticks überschritten (über Mitternacht korrekt)? */
    public static boolean ueberschritten(long vorher, long jetzt, int ziel) {
        if (jetzt <= vorher || jetzt - vorher > 12000) {
            return false; // Zeitsprung (/time set, Schlaf) – nicht klingeln
        }
        long a = vorher % 24000;
        long d = jetzt - vorher;
        long abstand = ((ziel - a) % 24000 + 24000) % 24000;
        return abstand > 0 && abstand <= d;
    }
}
