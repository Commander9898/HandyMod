package de.ja45.handy.erweiterung.messenger;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Uhrzeit und Datum für Chat und Anrufliste (ohne Minecraft). */
public final class ChatZeit {
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("EEE, d. MMM", Locale.GERMAN);
    private static final DateTimeFormatter TAG_JAHR = DateTimeFormatter.ofPattern("d. MMM yyyy", Locale.GERMAN);
    /** Nach so langer Pause bekommt auch derselbe Absender wieder eine Überschrift mit Uhrzeit. */
    static final long PAUSE_MS = 5 * 60_000L;

    private ChatZeit() {
    }

    static String uhrzeit(long ms) {
        return uhrzeit(ms, ZoneId.systemDefault());
    }

    static String uhrzeit(long ms, ZoneId zone) {
        LocalTime t = Instant.ofEpochMilli(ms).atZone(zone).toLocalTime();
        return String.format("%d:%02d", t.getHour(), t.getMinute());
    }

    /** „Heute“, „Gestern“, „Fr., 18. Dez.“ oder mit Jahr, wenn es ein anderes ist. */
    static String tag(long ms, long jetzt, ZoneId zone) {
        LocalDate d = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate();
        LocalDate h = Instant.ofEpochMilli(jetzt).atZone(zone).toLocalDate();
        if (d.equals(h)) {
            return "Heute";
        }
        if (d.equals(h.minusDays(1))) {
            return "Gestern";
        }
        return d.format(d.getYear() == h.getYear() ? TAG : TAG_JAHR);
    }

    static String tag(long ms) {
        return tag(ms, System.currentTimeMillis(), ZoneId.systemDefault());
    }

    static boolean gleicherTag(long a, long b) {
        ZoneId z = ZoneId.systemDefault();
        return Instant.ofEpochMilli(a).atZone(z).toLocalDate().equals(Instant.ofEpochMilli(b).atZone(z).toLocalDate());
    }

    /** „0:42“ bzw. „1:02:03“ */
    static String dauer(long ms) {
        long s = Math.max(0, ms / 1000);
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }
}
