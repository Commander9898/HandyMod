package de.ja45.handy.erweiterung.messenger.ton;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Line;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

/**
 * Audio-Einstellungen für Anrufe und Sprachnachrichten: welches Mikrofon, welche Ausgabe,
 * wie laut das eigene Mikrofon überträgt und wie laut jeder einzelne Spieler bei dir ist.
 */
public final class TonEinstellungen {
    public static final int MIN = 0;
    public static final int MAX = 200;

    public static final class Daten {
        /** Name des Mikrofons; leer = Standard des Systems. */
        public String mikrofon = "";
        /** Name der Ausgabe (Lautsprecher/Kopfhörer); leer = Standard. */
        public String ausgabe = "";
        /** Mikrofon-Lautstärke in Prozent (100 = unverändert). */
        public int mikrofonProzent = 100;
        /** Lautstärke einzelner Spieler in Prozent; Schlüssel = Name klein. */
        public Map<String, Integer> spieler = new HashMap<>();

        Daten pruefen() {
            if (mikrofon == null) {
                mikrofon = "";
            }
            if (ausgabe == null) {
                ausgabe = "";
            }
            mikrofonProzent = klemmen(mikrofonProzent);
            if (spieler == null) {
                spieler = new HashMap<>();
            }
            spieler.replaceAll((k, v) -> klemmen(v == null ? 100 : v));
            return this;
        }
    }

    private static JsonDatei<Daten> datei;
    private static Daten daten = new Daten();

    private TonEinstellungen() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("audio.json"), Daten.class, Daten::new);
        Daten d = datei.laden();
        daten = (d == null ? new Daten() : d).pruefen();
    }

    public static Daten daten() {
        return daten;
    }

    public static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    public static int klemmen(int p) {
        return Math.max(MIN, Math.min(MAX, p));
    }

    // ------------------------------------------------------------------ Lautstärken

    public static float mikrofonFaktor() {
        return daten.mikrofonProzent / 100f;
    }

    public static int spielerProzent(String name) {
        if (name == null) {
            return 100;
        }
        return daten.spieler.getOrDefault(name.toLowerCase(Locale.ROOT), 100);
    }

    public static float spielerFaktor(String name) {
        return spielerProzent(name) / 100f;
    }

    public static void spielerSetzen(String name, int prozent) {
        if (name == null) {
            return;
        }
        int p = klemmen(prozent);
        if (p == 100) {
            daten.spieler.remove(name.toLowerCase(Locale.ROOT));
        } else {
            daten.spieler.put(name.toLowerCase(Locale.ROOT), p);
        }
    }

    /** Block mit einem Faktor verstärken/abschwächen (mit Begrenzung statt Übersteuern). */
    public static short[] verstaerken(short[] s, float faktor) {
        if (Math.abs(faktor - 1f) < 0.001f) {
            return s;
        }
        short[] o = new short[s.length];
        for (int i = 0; i < s.length; i++) {
            int v = Math.round(s[i] * faktor);
            o[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, v));
        }
        return o;
    }

    // ------------------------------------------------------------------ Geräte

    /** Alle Mikrofone (Mixer, die aufnehmen können), ohne die „Port“-Einträge. */
    public static List<String> mikrofone() {
        return geraete(TargetDataLine.class);
    }

    /** Alle Ausgaben (Lautsprecher, Kopfhörer …). */
    public static List<String> ausgaben() {
        return geraete(SourceDataLine.class);
    }

    private static List<String> geraete(Class<?> art) {
        List<String> l = new ArrayList<>();
        try {
            for (Mixer.Info i : AudioSystem.getMixerInfo()) {
                if (i.getName().startsWith("Port ")) {
                    continue;
                }
                Mixer m = AudioSystem.getMixer(i);
                if (m.isLineSupported(new Line.Info(art)) && !l.contains(i.getName())) {
                    l.add(i.getName());
                }
            }
        } catch (Exception | LinkageError ignored) {
            // kein Audio-System
        }
        return l;
    }

    /** Mixer zum gespeicherten Namen oder null (= Standard). */
    static Mixer mixer(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        try {
            for (Mixer.Info i : AudioSystem.getMixerInfo()) {
                if (i.getName().equals(name)) {
                    return AudioSystem.getMixer(i);
                }
            }
        } catch (Exception ignored) {
            // nicht da
        }
        return null;
    }

    /** Anzeigename: Windows hängt oft „(Realtek(R) Audio)“ o. Ä. an – das bleibt, damit man Geräte unterscheiden kann. */
    public static String anzeige(String name) {
        return name == null || name.isEmpty() ? "Standard" : name;
    }
}
