package de.ja45.handy.erweiterung.addons;

import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonEinstellung;
import de.ja45.handy.erweiterung.api.AddonKategorie;
import de.ja45.handy.erweiterung.api.AddonModul;
import de.ja45.handy.erweiterung.api.AddonWahl;
import de.ja45.handy.erweiterung.ui.SuchLogik;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** Logik der Addon-Seiten ohne Minecraft (per JUnit getestet). */
public final class AddonLogik {
    private static final int[] FARBEN = {0xFF0A84FF, 0xFFFF9F0A, 0xFF30D158, 0xFFFF375F, 0xFFBF5AF2, 0xFF64D2FF, 0xFF5E5CE6, 0xFFAC8E68};

    private AddonLogik() {
    }

    public static boolean gesperrt(AddonApp app) {
        String s = app.sperre();
        return s != null && !s.isBlank();
    }

    public static List<AddonModul> module(AddonApp app) {
        List<AddonModul> l = new ArrayList<>();
        for (AddonKategorie k : app.kategorien()) {
            l.addAll(k.module());
        }
        return l;
    }

    /** Eingeschaltete Module, nach Namen sortiert (wie {@link #favoriten}). */
    public static List<AddonModul> aktive(AddonApp app) {
        return gefiltert(app, AddonModul::an);
    }

    public static List<AddonModul> favoriten(AddonApp app) {
        return gefiltert(app, m -> m.hatFavorit() && m.favorit());
    }

    private static List<AddonModul> gefiltert(AddonApp app, Predicate<AddonModul> wenn) {
        List<AddonModul> l = new ArrayList<>();
        for (AddonModul m : module(app)) {
            if (wenn.test(m)) {
                l.add(m);
            }
        }
        l.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return l;
    }

    public static AddonModul modul(AddonApp app, String id) {
        for (AddonModul m : module(app)) {
            if (m.id().equals(id)) {
                return m;
            }
        }
        return null;
    }

    /** Module nach Name („killaura“ findet auch „Kill Aura“), ID oder Suchwörtern, auf Wunsch auch nach der Beschreibung. */
    public static List<AddonModul> suchen(AddonApp app, String text, boolean auchBeschreibung, int hoechstens) {
        return SuchLogik.finden(text, module(app), AddonModul::name,
                m -> ohneLuecken(m.name()) + " " + m.id() + " " + m.suchworte() + (auchBeschreibung ? " " + m.beschreibung() : ""), hoechstens);
    }

    static String ohneLuecken(String s) {
        return s.replaceAll("[\\s_-]", "");
    }

    /** Einträge einer Auswahlliste nach Name oder ID, auf Wunsch nur die ausgewählten. */
    public static List<AddonWahl> filtern(List<AddonWahl> alle, String text, Set<String> gewaehlt, boolean nurGewaehlte) {
        String t = SuchLogik.einfach(text);
        List<AddonWahl> aus = new ArrayList<>();
        for (AddonWahl w : alle) {
            if ((!nurGewaehlte || gewaehlt.contains(w.id()))
                    && (t.isEmpty() || SuchLogik.einfach(w.name()).contains(t) || w.id().toLowerCase(Locale.ROOT).contains(t))) {
                aus.add(w);
            }
        }
        if (nurGewaehlte && t.isEmpty()) {
            // Ausgewähltes, das nicht in der Liste steht (z. B. Blöcke aus einer entfernten Mod), sonst wird man es nie los
            Set<String> fehlt = new LinkedHashSet<>(gewaehlt);
            alle.forEach(w -> fehlt.remove(w.id()));
            fehlt.forEach(id -> aus.add(new AddonWahl(id, id, "")));
        }
        return aus;
    }

    /** Neue Auswahl nach einem Tipp auf {@code id}. */
    public static Set<String> getippt(Set<String> gewaehlt, String id, boolean einzeln) {
        if (einzeln) {
            return Set.of(id);
        }
        Set<String> neu = new LinkedHashSet<>(gewaehlt);
        if (!neu.remove(id)) {
            neu.add(id);
        }
        return neu;
    }

    /** Reglerstellung t (0 bis 1) in einen gerundeten Wert innerhalb der Grenzen umrechnen. */
    public static Object reglerWert(AddonEinstellung e, double t) {
        t = Math.max(0, Math.min(1, t));
        double v = e.reglerMin() + t * (e.reglerMax() - e.reglerMin());
        if (e.art() == AddonEinstellung.Art.ZAHL) {
            return (int) Math.round(Math.max(e.min(), Math.min(e.max(), v)));
        }
        double f = Math.pow(10, stellen(e));
        return Math.max(e.min(), Math.min(e.max(), Math.round(v * f) / f));
    }

    private static int stellen(AddonEinstellung e) {
        return Math.max(0, Math.min(6, e.nachkomma()));
    }

    /** Zahl zur Anzeige: „12“ oder „2,5“, ohne überflüssige Nullen. */
    public static String zahlText(AddonEinstellung e, Object wert) {
        if (!(wert instanceof Number n)) {
            return String.valueOf(wert);
        }
        if (e.art() == AddonEinstellung.Art.ZAHL) {
            return String.valueOf(n.longValue());
        }
        String s = String.format(Locale.GERMAN, "%." + stellen(e) + "f", n.doubleValue());
        return s.contains(",") ? s.replaceAll(",?0+$", "") : s;
    }

    /** Symbolfarbe: die gewünschte oder eine feste je Name. */
    public static int farbe(int wunsch, String name) {
        return wunsch != 0 ? wunsch : FARBEN[Math.floorMod(name.hashCode(), FARBEN.length)];
    }

    public static String zeichen(String wunsch, String name) {
        return wunsch != null && !wunsch.isEmpty() ? wunsch : name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
    }
}
