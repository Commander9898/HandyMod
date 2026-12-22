package de.ja45.handy.relay;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.function.LongSupplier;

/**
 * Zählt, wie viele Daten der Relay in diesem Monat verschickt hat. Gratis-Server wie Render erlauben nur eine bestimmte
 * Menge; ist sie weg, steht alles still – auch der Chat. Deshalb werden Anrufe, die über den Server laufen, vorher
 * sparsamer: ab der Hälfte kleineres Bild, ab 85 % nur noch Ton. Direkt verbundene Anrufe betrifft das nicht.
 */
final class Datenzaehler {
    static final int NORMAL = 0;
    static final int SPARSAM = 1;
    static final int NUR_TON = 2;
    static final int SPARSAM_AB = 50;
    static final int NUR_TON_AB = 85;
    /** TCP, TLS und Rahmen um jede Nachricht herum (grob, lieber etwas zu viel). */
    private static final int DRUMHERUM = 60;
    private static final long SPEICHERN_AB = 2_000_000;
    private static final long SPEICHERN_ALLE_MS = 60_000;

    private final long grenze;
    private final Path datei;
    private final Sicherung sicherung;
    private final LongSupplier uhr;
    private String monat;
    /** Aus früheren Läufen dieses Monats. */
    private long vorher;
    private long seitStart;
    private long gespeichert;
    private long zuletztGespeichert;
    private boolean geladen;

    /**
     * @param grenze    erlaubte Bytes im Monat, 0 = unbegrenzt
     * @param sicherung Kopie, die einen Neustart ohne Festplatte übersteht, oder null
     */
    Datenzaehler(long grenze, Path datei, Sicherung sicherung, LongSupplier uhr) {
        this.grenze = Math.max(0, grenze);
        this.datei = datei;
        this.sicherung = sicherung;
        this.uhr = uhr;
        this.monat = jetzigerMonat();
        this.geladen = sicherung == null;
        if (Files.exists(datei)) {
            try {
                uebernehmen(Files.readString(datei, StandardCharsets.UTF_8));
            } catch (IOException | RuntimeException e) {
                System.err.println("[Relay] Datenzähler unlesbar: " + e);
            }
        }
        gespeichert = vorher;
    }

    /** {@code HANDY_DATEN_GB} (0 = unbegrenzt); ohne Angabe 5 GB bei Render, sonst unbegrenzt. */
    static long grenzeAusUmgebung(String wert, boolean render) {
        if (wert != null && !wert.isBlank()) {
            try {
                return Math.max(0, (long) (Double.parseDouble(wert.trim().replace(',', '.')) * 1e9));
            } catch (NumberFormatException e) {
                System.err.println("[Relay] HANDY_DATEN_GB ist keine Zahl: " + wert);
            }
        }
        return render ? 5_000_000_000L : 0;
    }

    private String jetzigerMonat() {
        return YearMonth.from(Instant.ofEpochMilli(uhr.getAsLong()).atZone(ZoneOffset.UTC)).toString();
    }

    private void uebernehmen(String json) {
        if (json == null) {
            return;
        }
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        if (monat.equals(o.get("monat").getAsString())) {
            vorher = Math.max(vorher, o.get("bytes").getAsLong());
        }
    }

    private void monatPruefen() {
        String m = jetzigerMonat();
        if (!m.equals(monat)) {
            monat = m;
            vorher = 0;
            seitStart = 0;
            gespeichert = 0;
        }
    }

    /** So viele Bytes gehen gerade raus. */
    synchronized void raus(long bytes) {
        seitStart += bytes + DRUMHERUM;
    }

    synchronized long bytes() {
        monatPruefen();
        return vorher + seitStart;
    }

    /** Verbrauchter Anteil in Prozent (0, wenn es keine Grenze gibt). */
    int prozent() {
        return grenze == 0 ? 0 : (int) Math.min(999, bytes() * 100 / grenze);
    }

    int stufe() {
        int p = prozent();
        return p >= NUR_TON_AB ? NUR_TON : p >= SPARSAM_AB ? SPARSAM : NORMAL;
    }

    boolean begrenzt() {
        return grenze > 0;
    }

    /** Regelmäßig aufrufen (nicht im Netzwerk-Thread): alten Stand holen, neuen sichern. */
    void takt(boolean sofort) {
        if (grenze == 0) {
            return;
        }
        if (!geladen) {
            try {
                String json = sicherung.verbrauchLaden();
                synchronized (this) {
                    monatPruefen();
                    uebernehmen(json);
                    geladen = true;
                }
            } catch (IOException | RuntimeException e) {
                System.err.println("[Relay] Datenzähler nicht erreichbar: " + e.getMessage());
                return; // nie einen guten Stand mit einem unvollständigen überschreiben
            }
        }
        String json;
        long jetzt = uhr.getAsLong();
        synchronized (this) {
            long b = bytes();
            if (b == gespeichert || !sofort && (b - gespeichert < SPEICHERN_AB || jetzt - zuletztGespeichert < SPEICHERN_ALLE_MS)) {
                return;
            }
            JsonObject o = new JsonObject();
            o.addProperty("monat", monat);
            o.addProperty("bytes", b);
            json = o.toString();
            gespeichert = b;
            zuletztGespeichert = jetzt;
        }
        try {
            Files.writeString(datei, json, StandardCharsets.UTF_8);
            if (sicherung != null) {
                sicherung.verbrauchSpeichern(json);
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[Relay] Datenzähler nicht gesichert: " + e.getMessage());
        }
    }
}
