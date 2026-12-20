package de.ja45.handy.erweiterung.visuals;

import static de.ja45.handy.erweiterung.visuals.Einstellung.auswahl;
import static de.ja45.handy.erweiterung.visuals.Einstellung.farbe;
import static de.ja45.handy.erweiterung.visuals.Einstellung.regler;
import static de.ja45.handy.erweiterung.visuals.Einstellung.schalter;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import de.ja45.handy.erweiterung.visuals.Modul.Kategorie;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Visuals: PvP- und Spaß-Effekte, HUD und Ansicht – alle Module, ihre Einstellungen und Speicherung.
 * Eigene Umsetzung (inspiriert von „Soup Visuals“), alles rein clientseitig und nur bei dir sichtbar.
 */
public final class Visuals {
    /** Platzhalter-Farben: „Themafarbe 1/2“ statt fester Farbe. */
    public static final int FARBE_THEMA = 0x00000001;
    public static final int FARBE_THEMA2 = 0x00000002;

    private static final Map<String, Modul> MODULE = new LinkedHashMap<>();

    static {
        // ---------------- Effekte
        neu(new Modul("jumpcircles", "Jump Circles", "Leuchtender Kreis unter dir, wenn du springst.", Kategorie.EFFEKTE, true, false,
                auswahl("stil", "Stil", 0, "Ring", "Doppelring", "Leuchten", "Welle"),
                regler("radius", "Größe", 0.5, 3, 0.1, 1.4, " Blöcke"),
                regler("dauer", "Dauer", 0.3, 2, 0.1, 0.9, " s"),
                regler("hell", "Helligkeit", 0.2, 1, 0.05, 0.8, ""),
                farbe("farbe", "Farbe", FARBE_THEMA),
                schalter("alle", "Auch bei anderen Spielern", false)));
        neu(new Modul("trails", "Trails", "Leuchtende Spur hinter dir.", Kategorie.EFFEKTE, false, false,
                auswahl("stil", "Stil", 0, "Band", "Linie", "Partikel"),
                regler("laenge", "Länge", 5, 60, 1, 20, " Ticks"),
                regler("hoehe", "Höhe", 0.1, 2, 0.1, 1.2, " Blöcke"),
                farbe("farbe", "Farbe", FARBE_THEMA),
                schalter("freunde", "Auch bei Freunden", false)));
        neu(new Modul("chinahat", "China Hat", "Ein Kegelhut über deinem Kopf (in der Third-Person-Sicht).", Kategorie.EFFEKTE, false, false,
                regler("groesse", "Größe", 0.4, 1.2, 0.05, 0.7, ""),
                regler("hoehe", "Höhe", 0.1, 0.6, 0.05, 0.3, ""),
                farbe("farbe1", "Farbe innen", FARBE_THEMA),
                farbe("farbe2", "Farbe außen", FARBE_THEMA2),
                schalter("drehen", "Drehen", true),
                schalter("freunde", "Auch bei Freunden", false)));
        neu(new Modul("targetrender", "Target Render", "Markiert das Ziel, das du gerade angreifst.", Kategorie.EFFEKTE, true, false,
                auswahl("stil", "Stil", 0, "Ring", "Kristalle", "Seelen"),
                regler("groesse", "Größe", 0.5, 2, 0.05, 1, ""),
                regler("tempo", "Tempo", 0.2, 3, 0.1, 1, ""),
                farbe("farbe", "Farbe", FARBE_THEMA)));
        neu(new Modul("freundziel", "Freunde-Ziel", "Zeigt, wen deine Freunde gerade angreifen.", Kategorie.EFFEKTE, false, false,
                farbe("farbe", "Farbe", 0xFF30D158)));
        neu(new Modul("hitpartikel", "Hit Particles", "Partikel, wenn du triffst.", Kategorie.EFFEKTE, true, false,
                auswahl("art", "Art", 3, "Funken", "Herzen", "Sterne", "Farbe", "Glut", "Seelen"),
                regler("anzahl", "Anzahl", 1, 30, 1, 8, ""),
                regler("groesse", "Größe", 0.5, 3, 0.1, 1, ""),
                farbe("farbe", "Farbe", FARBE_THEMA),
                schalter("nurkrit", "Nur bei kritischen Treffern", false)));
        neu(new Modul("perlen", "Ender-Perlen", "Spur hinter geworfenen Perlen und Flugbahn-Vorschau.", Kategorie.EFFEKTE, true, false,
                schalter("spur", "Spur hinter Perlen", true),
                schalter("flugbahn", "Flugbahn beim Zielen (manche Server verbieten das)", false),
                farbe("farbe", "Farbe", FARBE_THEMA)));
        neu(new Modul("totem", "Totem Pop", "Effekt und Zähler, wenn jemand ein Totem verbraucht.", Kategorie.EFFEKTE, true, false,
                schalter("effekt", "Partikel-Effekt", true),
                schalter("chat", "Meldung im Chat (nur bei dir)", true)));
        neu(new Modul("ambient", "Ambient-Partikel", "Schwebende Partikel um dich herum.", Kategorie.EFFEKTE, false, false,
                auswahl("art", "Art", 0, "Glühwürmchen", "Schnee", "Sterne", "Seelen", "Farbe"),
                regler("menge", "Menge", 1, 20, 1, 6, ""),
                regler("radius", "Radius", 2, 12, 1, 6, " Blöcke"),
                farbe("farbe", "Farbe", FARBE_THEMA)));
        neu(new Modul("killeffekt", "Kill-Effekte", "Effekt, wenn dein Ziel besiegt wird (nur bei dir).", Kategorie.EFFEKTE, true, false,
                auswahl("art", "Art", 0, "Blitz", "Konfetti", "Seelen", "Feuerwerk"),
                schalter("ton", "Mit Ton", true)));
        neu(new Modul("schaden", "Schadenszahlen", "Schwebende Zahlen, wie viel Schaden ein Treffer macht.", Kategorie.EFFEKTE, true, false,
                regler("groesse", "Größe", 0.5, 2, 0.1, 1, ""),
                regler("dauer", "Dauer", 0.5, 3, 0.1, 1.2, " s"),
                farbe("farbe", "Farbe", 0xFFFFFFFF),
                farbe("krit", "Farbe bei Krit", 0xFFFFC107),
                schalter("herzen", "In Herzen statt Lebenspunkten", true)));

        neu(new Modul("dummy", "Trainings-Dummy", "Ein Spieler-Dummy vor dir, nur auf deinem Bildschirm – zum Ausprobieren der Effekte. "
                + "Schläge auf ihn gehen nicht an den Server.", Kategorie.EFFEKTE, false, false,
                schalter("heilen", "Heilt sich nach 3 Sekunden", true),
                schalter("ruestung", "Trägt Diamantrüstung", false)));

        // ---------------- HUD
        neu(new Modul("watermark", "Watermark", "Name, Uhrzeit und FPS oben links.", Kategorie.HUD, true, true,
                schalter("zeit", "Uhrzeit", true), schalter("fps", "FPS", true)));
        neu(new Modul("modulliste", "Modulliste", "Liste der eingeschalteten Visuals.", Kategorie.HUD, false, true,
                auswahl("sort", "Sortierung", 0, "Länge", "Alphabet"), schalter("hintergrund", "Hintergrund", true)));
        neu(new Modul("targethud", "Target HUD", "Leben, Rüstung und Abstand deines Ziels.", Kategorie.HUD, true, true,
                schalter("ruestung", "Rüstung anzeigen", true), schalter("chance", "Siegchance anzeigen", true)));
        neu(new Modul("ruestung", "Rüstung", "Deine Rüstung mit Haltbarkeit.", Kategorie.HUD, false, true,
                auswahl("haltbarkeit", "Haltbarkeit", 0, "Prozent", "Zahl", "Aus"), schalter("waagerecht", "Waagerecht", true)));
        neu(new Modul("traenke", "Tränke", "Aktive Effekte mit Restzeit.", Kategorie.HUD, false, true,
                schalter("vanilla", "Normale Effekt-Anzeige ausblenden", true)));
        neu(new Modul("cooldowns", "Cooldowns", "Abklingzeiten von Perlen, Chorusfrüchten, Schild usw.", Kategorie.HUD, false, true));
        neu(new Modul("keystrokes", "Keystrokes", "WASD, Leertaste und Maustasten mit CPS.", Kategorie.HUD, false, true,
                schalter("cps", "CPS anzeigen", true), schalter("leertaste", "Leertaste", true)));
        neu(new Modul("spielerinfo", "Spieler-Info", "FPS, Ping, Koordinaten, Tempo.", Kategorie.HUD, false, true,
                schalter("fps", "FPS", true), schalter("ping", "Ping", true), schalter("xyz", "Koordinaten", true),
                schalter("tempo", "Tempo", true), schalter("richtung", "Richtung", false)));
        neu(new Modul("inventar", "Inventar-HUD", "Dein Inventar als kleine Übersicht.", Kategorie.HUD, false, true));
        neu(new Modul("combo", "Combo-Zähler", "Treffer in Folge, ohne selbst getroffen zu werden.", Kategorie.HUD, true, true));
        neu(new Modul("hitmarker", "Hit-Marker", "Kurzes Kreuz am Fadenkreuz bei jedem Treffer.", Kategorie.HUD, true, false,
                farbe("farbe", "Farbe", 0xFFFFFFFF), farbe("krit", "Farbe bei Krit", 0xFFFF453A), regler("groesse", "Größe", 2, 10, 1, 5, "")));
        neu(new Modul("lowhp", "Low-HP-Warnung", "Roter Rand, wenn du wenig Herzen hast.", Kategorie.HUD, true, false,
                regler("schwelle", "Ab wie vielen Herzen", 1, 10, 0.5, 4, " Herzen"), schalter("puls", "Pulsieren", true)));
        neu(new Modul("fadenkreuz", "Fadenkreuz", "Eigenes Fadenkreuz.", Kategorie.HUD, false, false,
                auswahl("stil", "Stil", 0, "Kreuz", "Punkt", "Ring", "Ring mit Punkt", "Pfeil"),
                regler("groesse", "Größe", 2, 12, 1, 5, ""), regler("luecke", "Lücke", 0, 6, 1, 2, ""),
                regler("dicke", "Dicke", 1, 3, 1, 1, ""), farbe("farbe", "Farbe", 0xFFFFFFFF),
                schalter("dynamisch", "Zeigt Angriffs-Abklingzeit", true)));
        neu(new Modul("scoreboard", "Scoreboard", "Scoreboard verschieben, verkleinern oder ausblenden.", Kategorie.HUD, false, true,
                schalter("aus", "Ganz ausblenden", false)));
        neu(new Modul("bossleiste", "Bossleisten", "Bossleisten verschieben und verkleinern.", Kategorie.HUD, false, true));
        neu(new Modul("hotbar", "Hotbar-Stil", "Moderne, abgerundete Hotbar.", Kategorie.HUD, false, false,
                auswahl("stil", "Stil", 0, "Modern", "Durchsichtig"), schalter("zahlen", "Slot-Nummern", false)));
        neu(new Modul("tabliste", "Tab-Liste", "Ping als Zahl und Freunde farbig in der Spielerliste.", Kategorie.HUD, true, false,
                schalter("ping", "Ping als Zahl", true), schalter("freunde", "Freunde markieren", true)));

        // ---------------- Hand & Sicht
        neu(new Modul("handposition", "Hand-Position", "Hand und Item verschieben und vergrößern.", Kategorie.HAND, false, false,
                regler("x", "Links/Rechts", -1, 1, 0.05, 0, ""), regler("y", "Höhe", -1, 1, 0.05, 0, ""),
                regler("z", "Abstand", -1, 1, 0.05, 0, ""), regler("groesse", "Größe", 0.3, 1.5, 0.05, 1, "")));
        neu(new Modul("schwung", "Schwung-Animation", "Wie die Hand beim Schlagen schwingt.", Kategorie.HAND, false, false,
                auswahl("stil", "Stil", 0, "Normal", "Weich", "Stich", "Ohne Ausholen"),
                regler("tempo", "Tempo", 0.3, 2, 0.05, 1, "×")));
        neu(new Modul("blockrahmen", "Blockrahmen", "Eigener Rahmen um den Block, auf den du schaust.", Kategorie.HAND, false, false,
                farbe("farbe", "Farbe", FARBE_THEMA), schalter("fuellung", "Füllung", true),
                regler("fuellalpha", "Deckkraft Füllung", 0.05, 0.6, 0.05, 0.2, ""), regler("dicke", "Dicke", 1, 5, 0.5, 2, "")));
        neu(new Modul("hitboxen", "Hitboxen", "Rahmen um Spieler und Mobs in deiner Nähe (wie F3+B).", Kategorie.HAND, false, false,
                farbe("farbe", "Farbe", 0xFFFFFFFF), schalter("nurspieler", "Nur Spieler", true), schalter("blick", "Blickrichtung", true),
                regler("reichweite", "Reichweite", 4, 32, 1, 12, " Blöcke")));
        neu(new Modul("keinfeuer", "Kein Feuer", "Feuer am Bildschirm tiefer und durchsichtiger.", Kategorie.HAND, true, false,
                regler("tiefer", "Tiefer", 0, 0.6, 0.05, 0.35, ""), regler("deckkraft", "Deckkraft", 0.1, 1, 0.05, 0.5, "")));
        neu(new Modul("endkristall", "End-Kristall", "Größe und Drehtempo von End-Kristallen.", Kategorie.HAND, false, false,
                regler("groesse", "Größe", 0.3, 1.5, 0.05, 0.8, ""), regler("tempo", "Drehtempo", 0, 3, 0.1, 1, "×")));

        // ---------------- Welt (nur bei dir)
        neu(new Modul("zeit", "Eigene Zeit", "Nur bei dir: feste Tageszeit.", Kategorie.WELT, false, false,
                regler("stunde", "Uhrzeit", 0, 23.5, 0.5, 12, " Uhr")));
        neu(new Modul("wetter", "Eigenes Wetter", "Nur bei dir: Wetter überschreiben.", Kategorie.WELT, false, false,
                auswahl("art", "Wetter", 0, "Klar", "Regen", "Gewitter")));
        neu(new Modul("himmel", "Himmel & Nebel", "Nur bei dir: Himmel und Nebel einfärben.", Kategorie.WELT, false, false,
                farbe("himmel", "Himmelfarbe", 0xFF7AA7FF), farbe("nebel", "Nebelfarbe", 0xFFB9D3FF),
                regler("staerke", "Stärke", 0.1, 1, 0.05, 0.6, "")));

        // ---------------- Sounds
        neu(new Modul("treffersound", "Treffer-Sound", "Eigener Ton, wenn du triffst.", Kategorie.SOUNDS, false, false,
                auswahl("art", "Ton", 0, "Pling", "Glocke", "Bass", "Amethyst", "Erfahrung", "Knall"),
                regler("laut", "Lautstärke", 0.1, 1, 0.05, 0.6, ""), schalter("zufall", "Zufällige Tonhöhe", true)));
        neu(new Modul("kritsound", "Krit-Sound", "Extra-Ton bei kritischen Treffern.", Kategorie.SOUNDS, false, false,
                auswahl("art", "Ton", 1, "Pling", "Glocke", "Bass", "Amethyst", "Erfahrung", "Knall"),
                regler("laut", "Lautstärke", 0.1, 1, 0.05, 0.7, "")));
    }

    private static void neu(Modul m) {
        MODULE.put(m.id, m);
    }

    // ------------------------------------------------------------------ Daten

    public static final class HudPos {
        public double x;
        public double y;
        public double skala = 1;

        public HudPos() {
        }

        public HudPos(double x, double y) {
            this.x = x;
            this.y = y;
        }
    }

    public static final class Profil {
        public Map<String, Boolean> an = new HashMap<>();
        public Map<String, Map<String, Object>> werte = new HashMap<>();
        public Map<String, HudPos> hud = new HashMap<>();
        public int thema1;
        public int thema2;
        public boolean regenbogen;
    }

    public static final class Statistik {
        public long treffer;
        public long krits;
        public long kills;
        public int maxCombo;
        public long totems;
        public long spruenge;
        public double schadenGesamt;
    }

    public static final class Daten {
        public int version = 1;
        public Map<String, Boolean> an = new HashMap<>();
        public Map<String, Map<String, Object>> werte = new HashMap<>();
        public Map<String, HudPos> hud = new HashMap<>();
        public List<String> freunde = new ArrayList<>();
        public boolean messengerFreunde = true;
        public int thema1 = 0xFFBF5AF2;
        public int thema2 = 0xFF0A84FF;
        public boolean regenbogen;
        public Map<String, Profil> profile = new LinkedHashMap<>();
        public Statistik statistik = new Statistik();

        Daten pruefen() {
            if (an == null) {
                an = new HashMap<>();
            }
            if (werte == null) {
                werte = new HashMap<>();
            }
            if (hud == null) {
                hud = new HashMap<>();
            }
            if (freunde == null) {
                freunde = new ArrayList<>();
            }
            if (profile == null) {
                profile = new LinkedHashMap<>();
            }
            if (statistik == null) {
                statistik = new Statistik();
            }
            return this;
        }
    }

    private static JsonDatei<Daten> datei;
    private static Daten daten = new Daten();
    private static long speichernAb;

    private Visuals() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("visuals.json"), Daten.class, Daten::new);
        daten = datei.laden().pruefen();
    }

    public static Daten daten() {
        return daten;
    }

    /** Speichert gesammelt (höchstens alle 2 Sekunden), damit Regler nicht bei jeder Bewegung schreiben. */
    public static void spaeterSpeichern() {
        if (speichernAb == 0) {
            speichernAb = System.currentTimeMillis() + 1500;
        }
    }

    public static void speichern() {
        speichernAb = 0;
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    public static void tick() {
        if (speichernAb != 0 && System.currentTimeMillis() >= speichernAb) {
            speichern();
        }
    }

    // ------------------------------------------------------------------ Module

    public static Map<String, Modul> module() {
        return MODULE;
    }

    public static Modul modul(String id) {
        return MODULE.get(id);
    }

    public static List<Modul> inKategorie(Kategorie k) {
        List<Modul> l = new ArrayList<>();
        for (Modul m : MODULE.values()) {
            if (m.kategorie == k) {
                l.add(m);
            }
        }
        return l;
    }

    /** Suche über Modulnamen, Beschreibungen und Einstellungsnamen. */
    public static List<Modul> suchen(String text) {
        String t = text == null ? "" : text.strip().toLowerCase(Locale.GERMAN);
        List<Modul> l = new ArrayList<>();
        if (t.isEmpty()) {
            return l;
        }
        for (Modul m : MODULE.values()) {
            boolean treffer = m.name.toLowerCase(Locale.GERMAN).contains(t) || m.beschreibung.toLowerCase(Locale.GERMAN).contains(t);
            for (Einstellung e : m.einstellungen) {
                treffer |= e.name.toLowerCase(Locale.GERMAN).contains(t);
            }
            if (treffer) {
                l.add(m);
            }
        }
        return l;
    }

    public static boolean an(String id) {
        Modul m = MODULE.get(id);
        if (m == null) {
            return false;
        }
        Boolean b = daten.an.get(id);
        return b == null ? m.standardAn : b;
    }

    public static void setzenAn(String id, boolean an) {
        daten.an.put(id, an);
        speichern();
    }

    public static Object wert(Modul m, String eid) {
        Einstellung e = m.einstellung(eid);
        if (e == null) {
            return null;
        }
        Map<String, Object> w = daten.werte.get(m.id);
        return e.pruefen(w == null ? null : w.get(eid));
    }

    public static void setzen(Modul m, String eid, Object v) {
        Einstellung e = m.einstellung(eid);
        if (e == null) {
            return;
        }
        daten.werte.computeIfAbsent(m.id, k -> new HashMap<>()).put(eid, e.pruefen(v));
        spaeterSpeichern();
    }

    /** Alle Einstellungen eines Moduls auf Standard. */
    public static void zuruecksetzen(Modul m) {
        daten.werte.remove(m.id);
        daten.an.remove(m.id);
        speichern();
    }

    public static int anzahlAn() {
        int n = 0;
        for (Modul m : MODULE.values()) {
            if (m.an()) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ Farben

    /** Themafarbe an Stelle t (0..1) im Verlauf Farbe 1 → Farbe 2 → Farbe 1, oder Regenbogen. */
    public static int thema(float t) {
        if (daten.regenbogen) {
            float h = ((System.currentTimeMillis() % 6000) / 6000f + t) % 1f;
            return 0xFF000000 | java.awt.Color.HSBtoRGB(h, 0.65f, 1f) & 0xFFFFFF;
        }
        float p = (float) ((Math.sin((System.currentTimeMillis() / 1000.0 + t * 2) * Math.PI) + 1) / 2);
        return mischen(daten.thema1, daten.thema2, p);
    }

    public static int mischen(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int aa = a >>> 24;
        int ar = (a >> 16) & 255;
        int ag = (a >> 8) & 255;
        int ab = a & 255;
        int ba = b >>> 24;
        int br = (b >> 16) & 255;
        int bg = (b >> 8) & 255;
        int bb = b & 255;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8)
                | Math.round(ab + (bb - ab) * t);
    }

    public static int alpha(int farbe, float a) {
        return (Math.max(0, Math.min(255, Math.round(((farbe >>> 24) & 255) * a))) << 24) | (farbe & 0xFFFFFF);
    }

    /** Minecraft-Tageszeit (Ticks) für eine Uhrzeit: 6 Uhr = 0, 12 Uhr = 6000, 18 Uhr = 12000. */
    public static long tickFuerStunde(double stunde) {
        double t = ((stunde - 6 + 24) % 24) * 1000;
        return Math.round(t);
    }

    // ------------------------------------------------------------------ HUD-Positionen

    /** Standardplätze (Bruchteil der Bildschirmbreite/-höhe, linke obere Ecke). */
    private static final Map<String, double[]> HUD_STANDARD = Map.ofEntries(
            Map.entry("watermark", new double[] {0.005, 0.01}),
            Map.entry("modulliste", new double[] {0.84, 0.01}),
            Map.entry("targethud", new double[] {0.55, 0.55}),
            Map.entry("ruestung", new double[] {0.66, 0.76}),
            Map.entry("traenke", new double[] {0.005, 0.32}),
            Map.entry("cooldowns", new double[] {0.005, 0.5}),
            Map.entry("keystrokes", new double[] {0.005, 0.62}),
            Map.entry("spielerinfo", new double[] {0.005, 0.12}),
            Map.entry("inventar", new double[] {0.72, 0.62}),
            Map.entry("combo", new double[] {0.47, 0.62}),
            Map.entry("scoreboard", new double[] {0, 0}),
            Map.entry("bossleiste", new double[] {0, 0}));

    public static HudPos hud(String id) {
        HudPos p = daten.hud.get(id);
        if (p == null) {
            double[] s = HUD_STANDARD.getOrDefault(id, new double[] {0.4, 0.4});
            p = new HudPos(s[0], s[1]);
            daten.hud.put(id, p);
        }
        p.x = Math.max(-0.2, Math.min(1, p.x));
        p.y = Math.max(-0.2, Math.min(1, p.y));
        p.skala = Math.max(0.4, Math.min(2.5, p.skala <= 0 ? 1 : p.skala));
        return p;
    }

    public static void hudZuruecksetzen() {
        daten.hud.clear();
        speichern();
    }

    // ------------------------------------------------------------------ Freunde

    public static List<String> freunde() {
        List<String> l = new ArrayList<>(daten.freunde);
        if (daten.messengerFreunde) {
            try {
                for (var f : de.ja45.handy.erweiterung.messenger.Relay.freunde()) {
                    if (f.name() != null && l.stream().noneMatch(n -> n.equalsIgnoreCase(f.name()))) {
                        l.add(f.name());
                    }
                }
            } catch (RuntimeException ignored) {
                // Messenger nicht da
            }
        }
        return l;
    }

    public static boolean istFreund(String name) {
        if (name == null) {
            return false;
        }
        for (String f : freunde()) {
            if (f.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    public static boolean istFreundEntity(net.minecraft.world.entity.Entity e) {
        return e instanceof net.minecraft.world.entity.player.Player p && istFreund(p.getGameProfile().name());
    }

    public static void freundHinzufuegen(String name) {
        String n = name == null ? "" : name.strip();
        if (!n.matches("[A-Za-z0-9_]{2,16}") || daten.freunde.stream().anyMatch(x -> x.equalsIgnoreCase(n))) {
            return;
        }
        daten.freunde.add(n);
        speichern();
    }

    public static void freundEntfernen(String name) {
        daten.freunde.removeIf(x -> x.equalsIgnoreCase(name));
        speichern();
    }

    // ------------------------------------------------------------------ Profile

    public static void profilSpeichern(String name) {
        String n = name == null ? "" : name.strip();
        if (n.isEmpty()) {
            return;
        }
        Profil p = new Profil();
        p.an.putAll(daten.an);
        for (var e : daten.werte.entrySet()) {
            p.werte.put(e.getKey(), new HashMap<>(e.getValue()));
        }
        for (var e : daten.hud.entrySet()) {
            HudPos h = new HudPos(e.getValue().x, e.getValue().y);
            h.skala = e.getValue().skala;
            p.hud.put(e.getKey(), h);
        }
        p.thema1 = daten.thema1;
        p.thema2 = daten.thema2;
        p.regenbogen = daten.regenbogen;
        daten.profile.put(n, p);
        speichern();
    }

    public static void profilLaden(String name) {
        Profil p = daten.profile.get(name);
        if (p == null) {
            return;
        }
        daten.an = new HashMap<>(p.an);
        daten.werte = new HashMap<>();
        for (var e : p.werte.entrySet()) {
            daten.werte.put(e.getKey(), new HashMap<>(e.getValue()));
        }
        daten.hud = new HashMap<>();
        for (var e : p.hud.entrySet()) {
            HudPos h = new HudPos(e.getValue().x, e.getValue().y);
            h.skala = e.getValue().skala;
            daten.hud.put(e.getKey(), h);
        }
        daten.thema1 = p.thema1;
        daten.thema2 = p.thema2;
        daten.regenbogen = p.regenbogen;
        speichern();
    }

    public static void profilLoeschen(String name) {
        daten.profile.remove(name);
        speichern();
    }

    /** Für Tests: alles zurück auf Standard. */
    public static void allesZuruecksetzen() {
        daten.an.clear();
        daten.werte.clear();
        daten.hud.clear();
        speichern();
    }
}
