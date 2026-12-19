package de.ja45.handy.erweiterung.werkzeuge.zaehler;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Die Zellen der Zähler-App: jede hat einen Namen und eine Zahl (startet bei 0). */
public final class Zaehler {
    public static final class Zelle {
        public String name = "";
        public int wert;

        public Zelle() {
        }

        public Zelle(String name) {
            this.name = name;
        }
    }

    public static final class Daten {
        public List<Zelle> zellen = new ArrayList<>();
    }

    private static JsonDatei<Daten> datei;
    private static Daten daten = new Daten();

    private Zaehler() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("zaehler.json"), Daten.class, Daten::new);
        daten = datei.laden();
        if (daten.zellen == null) {
            daten.zellen = new ArrayList<>();
        }
    }

    public static List<Zelle> zellen() {
        return daten.zellen;
    }

    public static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    /** Neue Zelle unten anhängen; Name „Zelle N“ (N = ihre Nummer). */
    public static Zelle neu() {
        Zelle z = new Zelle("Zelle " + (daten.zellen.size() + 1));
        daten.zellen.add(z);
        speichern();
        return z;
    }

    /** Zahl ändern; nie unter 0. */
    public static void aendern(Zelle z, int um) {
        long neu = (long) z.wert + um;
        z.wert = (int) Math.max(0, Math.min(Integer.MAX_VALUE, neu));
        speichern();
    }

    public static void umbenennen(Zelle z, String name) {
        String n = name == null ? "" : name.strip();
        if (!n.isEmpty()) {
            z.name = n;
            speichern();
        }
    }

    public static void entfernen(Zelle z) {
        daten.zellen.remove(z);
        speichern();
    }

    public static long summe() {
        long s = 0;
        for (Zelle z : daten.zellen) {
            s += z.wert;
        }
        return s;
    }
}
