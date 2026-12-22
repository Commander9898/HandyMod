package de.ja45.handy.erweiterung.werkzeuge.karte;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/** Wegpunkte speichern und die aktuelle Welt bzw. den Server bestimmen. */
public final class Karte {
    public static final String APP_ID = "karte";

    private static JsonDatei<WegpunktDaten> datei;
    private static WegpunktDaten daten = new WegpunktDaten();

    private Karte() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("wegpunkte.json"), WegpunktDaten.class, WegpunktDaten::new);
        daten = datei.laden().pruefen();
    }

    public static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    /** Schlüssel der aktuellen Welt: Serveradresse oder Name der Einzelspielerwelt. */
    public static String welt() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) {
            return "Einzelspieler: " + mc.getSingleplayerServer().getWorldData().getLevelName();
        }
        ServerData s = mc.getCurrentServer();
        if (s != null && s.ip != null) {
            return "Server: " + s.ip.toLowerCase(java.util.Locale.ROOT);
        }
        return "Unbekannt";
    }

    public static String dimension() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? Navigation.OBERWELT : mc.level.dimension().identifier().toString();
    }

    public static List<Wegpunkt> wegpunkte() {
        return daten.fuer(welt());
    }

    public static Wegpunkt hinzufuegen(String name, int x, int y, int z, int farbe) {
        Wegpunkt w = new Wegpunkt(name, x, y, z, dimension(), farbe, System.currentTimeMillis());
        wegpunkte().add(w);
        speichern();
        return w;
    }

    /**
     * Ort aus einem Chat als Wegpunkt merken und als Ziel setzen. Gibt es schon einen mit diesem Namen, wandert er
     * an die neue Stelle. Die Karte-App wird dafür installiert, falls sie fehlt – sonst sähe man kein Ziel.
     */
    public static Wegpunkt zielAusChat(String name, int x, int y, int z, String dimension) {
        var inst = de.ja45.handy.erweiterung.integration.ErweiterungsApps.installationen();
        if (inst != null) {
            inst.sofortInstallieren(APP_ID);
        }
        wegpunkte().removeIf(w -> w.name.equalsIgnoreCase(name));
        Wegpunkt w = new Wegpunkt(name, x, y, z, dimension == null ? Navigation.OBERWELT : dimension, 3, System.currentTimeMillis());
        wegpunkte().add(w);
        zielSetzen(w);
        return w;
    }

    public static void entfernen(Wegpunkt w) {
        wegpunkte().remove(w);
        if (w.name.equals(daten.ziele.get(welt()))) {
            daten.ziele.remove(welt());
        }
        speichern();
    }

    public static Optional<Wegpunkt> ziel() {
        String n = daten.ziele.get(welt());
        if (n == null) {
            return Optional.empty();
        }
        return wegpunkte().stream().filter(w -> w.name.equals(n)).findFirst();
    }

    public static void zielSetzen(Wegpunkt w) {
        if (w == null) {
            daten.ziele.remove(welt());
        } else {
            daten.ziele.put(welt(), w.name);
        }
        speichern();
    }

    public static int zielAnzeige() {
        return Math.max(0, Math.min(2, daten.zielAnzeige));
    }

    public static void zielAnzeigeWechseln() {
        daten.zielAnzeige = (zielAnzeige() + 1) % 3;
        speichern();
    }

    /** Freier Name wie "Wegpunkt 3". */
    public static String neuerName() {
        int i = wegpunkte().size() + 1;
        while (true) {
            String n = "Wegpunkt " + i;
            if (wegpunkte().stream().noneMatch(w -> w.name.equalsIgnoreCase(n))) {
                return n;
            }
            i++;
        }
    }

    public static boolean nameFrei(String name) {
        return wegpunkte().stream().noneMatch(w -> w.name.equalsIgnoreCase(name));
    }
}
