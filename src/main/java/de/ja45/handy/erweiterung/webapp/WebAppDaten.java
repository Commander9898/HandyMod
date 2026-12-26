package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;

/** Was sich die YouTube-, die Twitch- und die Discord-App merken: Platz und Größe des Videos, Lautstärke, Schalter. */
public final class WebAppDaten {
    static final float QUER_MIN = 0.22f;
    static final float QUER_MAX = 0.98f;
    static final float MINI_MIN = 0.12f;
    static final float MINI_MAX = 0.6f;

    /** Handy im Querformat: Breite und Mitte als Anteil des Minecraft-Fensters. */
    public float querBreite = 0.46f;
    public float querX = 0.5f;
    public float querY = 0.42f;
    /** Kleines Fenster, ebenso. Negativ heißt: noch nie verschoben, der Platz wird passend zum Handy gewählt. */
    public float miniBreite = 0.26f;
    public float miniX = -1;
    public float miniY = -1;
    /** Lautstärke der Videos, 0 bis 1. */
    public float laut = 1;
    /** Minecraft leiser stellen, solange ein Video mit Ton läuft. */
    public boolean leiser = true;
    /** Video klein weiterlaufen lassen, wenn man die App verlässt oder das Handy wegsteckt. */
    public boolean klein = true;
    /** Wie oft die Hinweise zur Bedienung schon zu sehen waren. */
    public int hinweisQuer;
    public int hinweisKlein;

    // Nur Discord
    /** Wie das Handy liegt: Auto (Vollbild quer), immer hochkant oder immer quer. */
    public Ausrichtung ausrichtung = Ausrichtung.AUTO;
    /** Bleibt verbunden, wenn man die App verlässt (Mitteilungen, Sprachkanal). */
    public boolean hintergrund = true;
    public boolean mitteilungen = true;
    /** Minecraft leiser, solange man einen Stream anschaut. Von Haus aus aus: Im Sprachkanal spielt man ja weiter. */
    public boolean leiserChat;
    /** Hat man Discord Mikrofon und Kamera erlaubt? null = noch nie gefragt. */
    public Boolean mikrofon;
    public Boolean kamera;
    public int hinweisChat;

    public enum Ausrichtung { AUTO, HOCHKANT, QUER }

    private static JsonDatei<WebAppDaten> datei;
    private static WebAppDaten daten = new WebAppDaten();

    static void laden(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("videos.json"), WebAppDaten.class, WebAppDaten::new);
        daten = datei.laden();
        daten.pruefen();
    }

    public static WebAppDaten get() {
        return daten;
    }

    static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    /** Unsinnige Werte aus einer von Hand geänderten Datei geradebiegen. */
    void pruefen() {
        querBreite = gueltig(querBreite, QUER_MIN, QUER_MAX, 0.46f);
        querX = gueltig(querX, 0, 1, 0.5f);
        querY = gueltig(querY, 0, 1, 0.42f);
        miniBreite = gueltig(miniBreite, MINI_MIN, MINI_MAX, 0.26f);
        miniX = gueltig(miniX, -1, 1, -1);
        miniY = gueltig(miniY, -1, 1, -1);
        laut = gueltig(laut, 0, 1, 1);
        ausrichtung = ausrichtung == null ? Ausrichtung.AUTO : ausrichtung;
    }

    static float gueltig(float v, float min, float max, float sonst) {
        return Float.isFinite(v) ? Math.max(min, Math.min(max, v)) : sonst;
    }
}
