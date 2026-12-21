package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.mod.ui.Zeichner;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Flammen (Snapstreaks) wie bei Snapchat: Schickt ihr euch an einem Tag <b>beide</b> mindestens einen Snap (Foto, kein
 * Text), zählt der Tag. Mehrere Tage am Stück ergeben eine Flamme mit Zahl, ab {@value #AB} Tagen wird sie angezeigt.
 * Fehlt heute noch ein Snap und der Tag endet in weniger als vier Stunden, erscheint die Sanduhr ⌛.
 * Ein Tag läuft bis Mitternacht deutscher Zeit – für alle Spieler gleich, damit beide dieselbe Zahl sehen.
 * Gruppen haben keine Flammen.
 */
public final class Flammen {
    /** Ab so vielen Tagen wird die Flamme gezeigt (wie bei Snapchat). */
    public static final int AB = 3;
    static final long WARNEN_MS = 4 * 3_600_000L;
    static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    /** So viele Einzeltage pro Seite werden gemerkt (für spät ankommende Snaps). */
    private static final int MERKEN = 14;

    /** Uhr (für Tests austauschbar). */
    static LongSupplier uhr = System::currentTimeMillis;
    private static long letztePruefung;

    /** Pro Freund in messenger.json. */
    public static final class Daten {
        /** Tage (Epoch-Tage, deutsche Zeit), an denen ich einen Snap geschickt habe – nur die letzten. */
        public List<Long> ich = new ArrayList<>();
        /** Tage, an denen der Freund mir einen Snap geschickt hat – nur die letzten. */
        public List<Long> er = new ArrayList<>();
        /** Alle Tage, an denen wir uns beide Snaps geschickt haben. */
        public List<Long> beide = new ArrayList<>();
        /** Tag, für den schon gewarnt wurde. */
        public long gewarnt = -1;
    }

    private Flammen() {
    }

    static long tag(long ms) {
        return Instant.ofEpochMilli(ms).atZone(ZONE).toLocalDate().toEpochDay();
    }

    static long heute() {
        return tag(uhr.getAsLong());
    }

    /** Millisekunden bis Mitternacht (deutsche Zeit). */
    static long restHeute() {
        long jetzt = uhr.getAsLong();
        ZonedDateTime morgen = Instant.ofEpochMilli(jetzt).atZone(ZONE).toLocalDate().plusDays(1).atStartOfDay(ZONE);
        return morgen.toInstant().toEpochMilli() - jetzt;
    }

    private static String k(String freund) {
        return freund.toLowerCase(Locale.ROOT);
    }

    private static Map<String, Daten> alle() {
        MessengerDaten d = Relay.daten();
        if (d.flammen == null) {
            d.flammen = new HashMap<>();
        }
        return d.flammen;
    }

    private static Daten daten(String freund) {
        return alle().computeIfAbsent(k(freund), x -> new Daten());
    }

    /** Ein Snap mit einem Freund (nicht in Gruppen) wurde geschickt ({@code vonMir}) oder empfangen. */
    static void snap(String freund, boolean vonMir, long zeit) {
        if (freund == null || freund.startsWith("#")) {
            return;
        }
        eintragen(daten(freund), vonMir, tag(zeit));
    }

    static void eintragen(Daten d, boolean vonMir, long t) {
        List<Long> eigen = vonMir ? d.ich : d.er;
        List<Long> andere = vonMir ? d.er : d.ich;
        if (!eigen.contains(t)) {
            eigen.add(t);
            Collections.sort(eigen);
            while (eigen.size() > MERKEN) {
                eigen.remove(0);
            }
        }
        if (andere.contains(t) && !d.beide.contains(t)) {
            d.beide.add(t);
            Collections.sort(d.beide);
        }
    }

    /** Länge der Flamme in Tagen (0 = keine). Heute zählt mit, sobald beide geschickt haben; sonst läuft sie ab gestern. */
    public static int tage(String freund) {
        Daten d = alle().get(k(freund));
        return d == null ? 0 : tage(d, heute());
    }

    static int tage(Daten d, long heute) {
        long t = d.beide.contains(heute) ? heute : heute - 1;
        int n = 0;
        while (d.beide.contains(t - n)) {
            n++;
        }
        return n;
    }

    /** true, wenn die Flamme heute noch Snaps braucht und der Tag bald endet. */
    public static boolean laeuftAb(String freund) {
        Daten d = alle().get(k(freund));
        return d != null && laeuftAb(d, heute(), restHeute());
    }

    static boolean laeuftAb(Daten d, long heute, long rest) {
        return tage(d, heute) > 0 && !d.beide.contains(heute) && rest < WARNEN_MS;
    }

    /** Wer heute noch einen Snap schicken muss, damit die Flamme weiterläuft: „du“, „Name“, „ihr beide“ oder null. */
    public static String fehlt(String freund) {
        Daten d = alle().get(k(freund));
        if (d == null || tage(d, heute()) == 0 || d.beide.contains(heute())) {
            return null;
        }
        boolean ich = d.ich.contains(heute());
        boolean er = d.er.contains(heute());
        return !ich && !er ? "ihr beide" : !ich ? "du" : freund;
    }

    /** Einmal: Flammen aus dem bisherigen Verlauf aufbauen (für Snaps von vor diesem Update). */
    static void aufbauen(MessengerDaten d) {
        if (d.flammenAufgebaut) {
            return;
        }
        if (d.flammen == null) {
            d.flammen = new HashMap<>();
        }
        for (MessengerDaten.Chat c : d.chats.values()) {
            if (c.gruppe != null || c.name == null || c.name.startsWith("#")) {
                continue;
            }
            Daten f = d.flammen.computeIfAbsent(k(c.name), x -> new Daten());
            for (MessengerDaten.Nachricht n : c.nachrichten) {
                if (n.bild != null) {
                    eintragen(f, n.vonMir, tag(n.zeit));
                }
            }
        }
        d.flammenAufgebaut = true;
    }

    /** Alle paar Sekunden: rechtzeitig warnen, wenn eine Flamme bald erlischt (einmal pro Tag und Freund). */
    public static void tick() {
        long jetzt = uhr.getAsLong();
        if (Math.abs(jetzt - letztePruefung) < 10_000) {
            return;
        }
        letztePruefung = jetzt;
        long heute = heute();
        long rest = restHeute();
        boolean geaendert = false;
        for (Map.Entry<String, Daten> e : alle().entrySet()) {
            Daten d = e.getValue();
            if (d.gewarnt != heute && laeuftAb(d, heute, rest)) {
                d.gewarnt = heute;
                geaendert = true;
                String name = anzeigeName(e.getKey());
                int n = tage(d, heute);
                long std = Math.max(1, rest / 3_600_000L);
                Mitteilungen.hinzufuegen("Messenger", "app_messenger", "⌛ Flamme mit " + name,
                        "Eure Flamme (" + n + " Tage) erlischt in " + (rest < 3_600_000L ? "unter 1 Std." : "ca. " + std + " Std.")
                                + " – schick einen Snap!",
                        () -> HandyIntegration.oeffnen(MessengerSeite.kameraFuer(name)));
            }
        }
        if (geaendert) {
            Relay.speichern();
        }
    }

    private static String anzeigeName(String klein) {
        for (Freund f : Relay.freunde()) {
            if (k(f.name()).equals(klein)) {
                return f.name();
            }
        }
        MessengerDaten.Chat c = Relay.daten().chats.get(klein);
        return c != null && c.name != null ? c.name : klein;
    }

    // ------------------------------------------------------------------ Zeichnen

    private static final String[] FLAMME = {
            "...a...",
            "..aa...",
            "..aab..",
            ".aabba.",
            ".abbba.",
            "abbcbba",
            "abcccba",
            "abcccba",
            ".bcccb.",
    };
    private static final String[] SANDUHR = {
            "aaaaa",
            ".b.b.",
            "..c..",
            "..c..",
            ".ccc.",
            "aaaaa",
    };

    private static void pixel(Zeichner z, String[] bild, int x, int y, int[] farben) {
        for (int r = 0; r < bild.length; r++) {
            String zeile = bild[r];
            for (int s = 0; s < zeile.length(); s++) {
                char c = zeile.charAt(s);
                if (c != '.') {
                    z.rechteck(x + s, y + r, 1, 1, farben[c - 'a']);
                }
            }
        }
    }

    /** Kleine Flamme (7×9). */
    public static void flamme(Zeichner z, int x, int y) {
        pixel(z, FLAMME, x, y, new int[] {0xFFE8361B, 0xFFFF8A1F, 0xFFFFD23F});
    }

    /** Kleine Sanduhr (5×6). */
    public static void sanduhr(Zeichner z, int x, int y) {
        pixel(z, SANDUHR, x, y, new int[] {0xFF8B5A2B, 0xFFFFD23F, 0xFFE0A030});
    }

    /**
     * Zeichnet „5 🔥“ (und ⌛ wenn sie bald erlischt) ab Position x, Textzeile y. Gibt die Breite zurück (0 = nichts).
     */
    public static int anzeigen(Zeichner z, String freund, int x, int y, int textFarbe) {
        int n = tage(freund);
        if (n < AB) {
            return 0;
        }
        String zahl = String.valueOf(n);
        z.text(zahl, x, y, textFarbe);
        int w = z.font.width(zahl) + 1;
        flamme(z, x + w, y - 1);
        w += 8;
        if (laeuftAb(freund)) {
            sanduhr(z, x + w + 1, y);
            w += 7;
        }
        return w;
    }

    // ------------------------------------------------------------------ Für Tests

    /** Für Tests: Flamme von {@code tage} Tagen bis einschließlich {@code bis} (0 = heute, 1 = gestern) setzen. */
    public static void testSetzen(String freund, int tage, int bis) {
        Daten d = new Daten();
        long h = heute();
        for (int i = 0; i < tage; i++) {
            long t = h - bis - i;
            d.beide.add(t);
            d.ich.add(t);
            d.er.add(t);
        }
        Collections.sort(d.beide);
        Collections.sort(d.ich);
        Collections.sort(d.er);
        alle().put(k(freund), d);
    }

    /** Für Tests: andere Uhr ({@code null} = echte Zeit). */
    public static void testUhr(Long ms) {
        uhr = ms == null ? System::currentTimeMillis : () -> ms;
        letztePruefung = 0;
    }

    public static void testPruefen() {
        letztePruefung = 0;
        tick();
    }
}
