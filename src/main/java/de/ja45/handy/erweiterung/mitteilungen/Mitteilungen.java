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

    public static synchronized Mitteilung hinzufuegen(String app, String symbol, String titel, String text, Runnable aktion) {
        Mitteilung m = new Mitteilung(app, symbol, titel == null ? "" : titel, text == null ? "" : text, System.currentTimeMillis(), aktion);
        LISTE.add(0, m);
        while (LISTE.size() > MAX) {
            LISTE.remove(LISTE.size() - 1);
        }
        merken(app);
        if (stumm(app)) {
            return m; // stumm: steht nur in der Mitteilungszentrale – kein Banner, kein Pop-up, kein Ton, kein roter Punkt
        }
        banner = m;
        ungelesen++;
        HudPopups.neu(m);
        return m;
    }

    public static synchronized List<Mitteilung> alle() {
        return List.copyOf(LISTE);
    }

    /** Banner, solange es frisch ist (4,5 s) und „Nicht stören“ aus ist. */
    public static synchronized Mitteilung banner() {
        if (banner != null && (nichtStoeren() || System.currentTimeMillis() - banner.zeit() > BANNER_MS || !LISTE.contains(banner))) {
            banner = null;
        }
        return banner;
    }

    public static synchronized void bannerWeg() {
        banner = null;
    }

    public static final long BANNER_MS = 4500;

    public static synchronized void entfernen(Mitteilung m) {
        if (LISTE.remove(m)) {
            ungelesen = Math.min(ungelesen, LISTE.size()); // sonst bleibt der rote Punkt, obwohl nichts mehr da ist
        }
        HudPopups.entfernen(m);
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

    /** „Nicht stören“ – derselbe Schalter wie in den Handy-Einstellungen unter „Töne“, bleibt also auch nach einem Neustart. */
    public static boolean nichtStoeren() {
        var e = de.ja45.handy.mod.HandyMod.einstellungen();
        return e == null ? nichtStoeren : e.nichtStoeren;
    }

    public static void nichtStoerenUmschalten() {
        var e = de.ja45.handy.mod.HandyMod.einstellungen();
        if (e == null) {
            nichtStoeren = !nichtStoeren;
            return;
        }
        e.nichtStoeren = !e.nichtStoeren;
        e.speichern();
    }

    // ------------------------------------------------------------------ Apps stumm

    /** mitteilungen.json: welche Apps es gibt und welche stumm sind. */
    public static final class Daten {
        public java.util.TreeSet<String> stumm = new java.util.TreeSet<>();
        public java.util.TreeSet<String> gesehen = new java.util.TreeSet<>();
    }

    private static de.ja45.handy.erweiterung.storage.JsonDatei<Daten> datei;
    private static Daten daten = new Daten();
    /** Apps, die Mitteilungen schicken können, auch wenn noch keine kam. */
    private static final List<String> BEKANNT = List.of("Messenger", "Pixelgram", "Family Link", "Uhr", "Karte", "Todes-App", "Haustier",
            "Schrittzähler", "Update");

    public static synchronized void initialisieren(java.nio.file.Path ordner) {
        datei = new de.ja45.handy.erweiterung.storage.JsonDatei<>(ordner.resolve("mitteilungen.json"), Daten.class, Daten::new);
        daten = datei.laden();
        if (daten.stumm == null) {
            daten.stumm = new java.util.TreeSet<>();
        }
        if (daten.gesehen == null) {
            daten.gesehen = new java.util.TreeSet<>();
        }
    }

    private static void merken(String app) {
        if (!BEKANNT.contains(app) && daten.gesehen.add(app)) {
            speichern();
        }
    }

    private static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    public static synchronized boolean stumm(String app) {
        return daten.stumm.contains(app);
    }

    public static synchronized void stummUmschalten(String app) {
        if (!daten.stumm.remove(app)) {
            daten.stumm.add(app);
        }
        speichern();
    }

    /** Alle Apps für die Einstellungen. */
    public static synchronized List<String> apps() {
        List<String> l = new ArrayList<>(BEKANNT);
        for (String a : daten.gesehen) {
            if (!l.contains(a)) {
                l.add(a);
            }
        }
        return l;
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
        if (s < 48 * 3600) {
            return "vor " + s / 3600 + " Std.";
        }
        return "vor " + s / 86400 + " Tagen";
    }
}
