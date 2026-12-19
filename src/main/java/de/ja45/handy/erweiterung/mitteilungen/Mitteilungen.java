package de.ja45.handy.erweiterung.mitteilungen;

import java.util.ArrayList;
import java.util.List;

/** Alle Mitteilungen dieser Sitzung (neueste zuerst), wie in der iPhone-Mitteilungszentrale. */
public final class Mitteilungen {
    /** Eine Mitteilung. {@code symbol}: Icon-Name (z. B. "app_familylink"), {@code aktion}: öffnet die App. */
    public record Mitteilung(String app, String symbol, String titel, String text, long zeit, Runnable aktion) {
    }

    private static final int MAX = 60;
    private static final List<Mitteilung> LISTE = new ArrayList<>();
    private static int ungelesen;
    private static boolean nichtStoeren;
    /** Die zuletzt eingetroffene Mitteilung für das Banner oben (wie beim iPhone), {@code null} = keins. */
    private static Mitteilung banner;

    private Mitteilungen() {
    }

    public static synchronized void hinzufuegen(String app, String symbol, String titel, String text, Runnable aktion) {
        Mitteilung m = new Mitteilung(app, symbol, titel, text, System.currentTimeMillis(), aktion);
        LISTE.add(0, m);
        banner = m;
        while (LISTE.size() > MAX) {
            LISTE.remove(LISTE.size() - 1);
        }
        ungelesen++;
        HudPopups.neu(m);
    }

    public static synchronized List<Mitteilung> alle() {
        return List.copyOf(LISTE);
    }

    /** Banner, solange es frisch ist (4,5 s) und „Nicht stören“ aus ist. */
    public static synchronized Mitteilung banner() {
        if (banner != null && (nichtStoeren || System.currentTimeMillis() - banner.zeit() > BANNER_MS || !LISTE.contains(banner))) {
            banner = null;
        }
        return banner;
    }

    public static synchronized void bannerWeg() {
        banner = null;
    }

    public static final long BANNER_MS = 4500;

    public static synchronized void entfernen(Mitteilung m) {
        LISTE.remove(m);
    }

    public static synchronized void alleLoeschen() {
        LISTE.clear();
        ungelesen = 0;
        banner = null;
    }

    public static synchronized int ungelesen() {
        return ungelesen;
    }

    public static synchronized void gelesen() {
        ungelesen = 0;
    }

    public static boolean nichtStoeren() {
        return nichtStoeren;
    }

    public static void nichtStoerenUmschalten() {
        nichtStoeren = !nichtStoeren;
    }

    /** „jetzt“, „vor 5 Min.“, „vor 2 Std.“ */
    public static String vor(long zeit) {
        long s = (System.currentTimeMillis() - zeit) / 1000;
        if (s < 60) {
            return "jetzt";
        }
        if (s < 3600) {
            return "vor " + s / 60 + " Min.";
        }
        return "vor " + s / 3600 + " Std.";
    }
}
