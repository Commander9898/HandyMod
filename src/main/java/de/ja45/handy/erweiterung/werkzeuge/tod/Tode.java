package de.ja45.handy.erweiterung.werkzeuge.tod;

import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.storage.JsonDatei;
import de.ja45.handy.erweiterung.werkzeuge.karte.Karte;
import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import de.ja45.handy.erweiterung.werkzeuge.karte.Wegpunkt;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;

/**
 * Merkt sich, wo du gestorben bist. Liegengebliebene Items verschwinden nach 5 Minuten (6000 Ticks) – aber nur,
 * solange der Bereich geladen ist. Deshalb läuft der Countdown nur, wenn der Ort in deiner Nähe geladen ist.
 */
public final class Tode {
    public static final int DESPAWN_TICKS = 6000;
    private static final int MAX = 20;

    public static final class Tod {
        public int x;
        public int y;
        public int z;
        public String dimension;
        public String welt;
        public long zeit;
        public int restTicks = DESPAWN_TICKS;
        public int level;
    }

    public static final class Daten {
        public int version = 1;
        public List<Tod> tode = new ArrayList<>();

        Daten pruefen() {
            if (tode == null) {
                tode = new ArrayList<>();
            }
            tode.removeIf(t -> t == null || t.dimension == null || t.welt == null);
            return this;
        }
    }

    private static JsonDatei<Daten> datei;
    private static Daten daten = new Daten();
    private static boolean warTot;
    private static int speicherTakt;

    private Tode() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("tode.json"), Daten.class, Daten::new);
        daten = datei.laden().pruefen();
    }

    public static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    /** Alle Tode in dieser Welt, neuester zuerst. */
    public static List<Tod> tode() {
        String w = Karte.welt();
        List<Tod> l = new ArrayList<>();
        for (Tod t : daten.tode) {
            if (t.welt.equals(w)) {
                l.add(t);
            }
        }
        return l;
    }

    public static void entfernen(Tod t) {
        daten.tode.remove(t);
        speichern();
    }

    private static boolean installiert() {
        var inst = ErweiterungsApps.installationen();
        return inst != null && inst.installiert("tod");
    }

    /** Jeden Client-Tick. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            warTot = false;
            return;
        }
        boolean tot = p.isDeadOrDying();
        if (tot && !warTot && installiert()) {
            merken(p);
        }
        warTot = tot;
        // Countdown nur, solange der Ort geladen ist
        String dim = Karte.dimension();
        String w = Karte.welt();
        boolean geaendert = false;
        for (Tod t : daten.tode) {
            if (t.restTicks > 0 && t.welt.equals(w) && t.dimension.equals(dim) && mc.level.hasChunkAt(new BlockPos(t.x, t.y, t.z))) {
                t.restTicks--;
                geaendert = true;
            }
        }
        if (geaendert && ++speicherTakt % 200 == 0) {
            speichern();
        }
    }

    static void merken(LocalPlayer p) {
        Tod t = new Tod();
        t.x = p.getBlockX();
        t.y = p.getBlockY();
        t.z = p.getBlockZ();
        t.dimension = Karte.dimension();
        t.welt = Karte.welt();
        t.zeit = System.currentTimeMillis();
        t.level = p.experienceLevel;
        daten.tode.add(0, t);
        while (daten.tode.size() > MAX) {
            daten.tode.remove(daten.tode.size() - 1);
        }
        speichern();
        Mitteilungen.hinzufuegen("Todes-App", "app_tod", "Gestorben bei " + t.x + " / " + t.y + " / " + t.z,
                Navigation.dimensionName(t.dimension) + " · Items verschwinden nach 5 Min. geladener Zeit", () -> HandyIntegration.oeffnen(new TodSeite()));
    }

    /** Als Wegpunkt auf der Karte anlegen und als Ziel setzen (Navigation im Widget/Karte). */
    public static void alsZiel(Tod t) {
        // Mit Datum: Zwei Tode um 14:30 an verschiedenen Tagen sind nicht derselbe Ort
        String name = "Tod " + new java.text.SimpleDateFormat("dd.MM. HH:mm").format(new java.util.Date(t.zeit));
        Wegpunkt vorhanden = null;
        for (Wegpunkt w : Karte.wegpunkte()) {
            if (w.name.startsWith("Tod ") && w.x == t.x && w.y == t.y && w.z == t.z && w.dimension.equals(t.dimension)) {
                vorhanden = w;
            }
        }
        for (int i = 2; vorhanden == null && !Karte.nameFrei(name); i++) {
            name = name.replaceAll(" \\(\\d+\\)$", "") + " (" + i + ")"; // zweimal in derselben Minute gestorben
        }
        if (vorhanden == null) {
            vorhanden = new Wegpunkt(name, t.x, t.y, t.z, t.dimension, 0, System.currentTimeMillis());
            Karte.wegpunkte().add(vorhanden);
        }
        Karte.zielSetzen(vorhanden);
    }

    /** Für Tests. */
    public static void testMerken() {
        merken(Minecraft.getInstance().player);
    }
}
