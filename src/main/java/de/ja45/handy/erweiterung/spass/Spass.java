package de.ja45.handy.erweiterung.spass;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;

/** Gemeinsame Daten der Spaß-Apps (spass.json) und kleine Helfer. */
public final class Spass {
    public static final class Daten {
        public int version = 1;
        // Haustier
        public String tierName = "Axi";
        public double hunger = 80;
        public double laune = 80;
        public long tierZeit;
        public int gefuettert;
        public boolean hungerGemeldet;
        // Keks-Klicker
        public double kekse;
        public double kekseGesamt;
        public int[] gebaeude = new int[5];
        public long keksZeit;
        // Schrittzähler: Datum → Blöcke
        public Map<String, Double> schritte = new LinkedHashMap<>();
        public int ziel = 1000;

        Daten pruefen() {
            if (gebaeude == null || gebaeude.length != 5) {
                int[] g = new int[5];
                if (gebaeude != null) {
                    System.arraycopy(gebaeude, 0, g, 0, Math.min(5, gebaeude.length));
                }
                gebaeude = g;
            }
            if (schritte == null) {
                schritte = new LinkedHashMap<>();
            }
            if (tierName == null || tierName.isBlank()) {
                tierName = "Axi";
            }
            if (ziel <= 0) {
                ziel = 1000;
            }
            return this;
        }
    }

    private static JsonDatei<Daten> datei;
    private static Daten daten = new Daten();
    private static long letztesSpeichern;

    private Spass() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("spass.json"), Daten.class, Daten::new);
        daten = datei.laden().pruefen();
    }

    public static Daten daten() {
        return daten;
    }

    public static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
            letztesSpeichern = System.currentTimeMillis();
        }
    }

    /** Höchstens alle 10 Sekunden speichern (für Dinge, die sich laufend ändern). */
    static void spaeterSpeichern() {
        if (System.currentTimeMillis() - letztesSpeichern > 10_000) {
            speichern();
        }
    }

    static String heute() {
        return LocalDate.now().toString();
    }

    /** Spielt einen Ton nur für dich (wie ein UI-Klick). */
    public static void ton(Object ereignis, float tonhoehe) {
        SoundEvent e = ereignis instanceof Holder<?> h ? (SoundEvent) h.value() : (SoundEvent) ereignis;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, tonhoehe, 1f));
    }

    /** Jeden Client-Tick: Haustier, Keks-Produktion, Schrittzähler. */
    public static void tick() {
        Haustier.tick();
        KeksKlicker.tick();
        Schrittzaehler.tick();
    }
}
