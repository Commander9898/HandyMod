package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.messenger.ton.Adpcm;
import de.ja45.handy.erweiterung.messenger.ton.Ton;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Sprachnachrichten aufnehmen (bis 90 s) und abspielen. Gespeichert als IMA-ADPCM, 16 kHz, Mono. */
public final class Sprachnachrichten {
    public static final long MAX_MS = 90_000;

    private static Ton.Aufnahme aufnahme;
    private static ByteArrayOutputStream puffer;
    private static Adpcm kodierer;
    private static long aufnahmeStart;
    private static volatile float pegel;
    private static String aufnahmeFuer;

    private static Ton.Wiedergabe wiedergabe;
    private static String spieltId;
    private static long spieltStart;
    private static long spieltDauer;

    private Sprachnachrichten() {
    }

    // ------------------------------------------------------------------ Aufnahme

    public static boolean nimmtAuf(String chat) {
        return aufnahme != null && chat.equals(aufnahmeFuer);
    }

    public static long aufnahmeDauer() {
        return aufnahme == null ? 0 : System.currentTimeMillis() - aufnahmeStart;
    }

    public static float pegel() {
        return pegel;
    }

    public static String fehler() {
        return aufnahme == null ? null : aufnahme.fehler();
    }

    public static void starten(String chat) {
        abbrechen();
        if (Anrufe.zustand() == Anrufe.Zustand.VERBUNDEN || GruppenAnruf.zustand() == GruppenAnruf.Zustand.VERBUNDEN) {
            return; // Mikrofon gehört gerade dem Anruf
        }
        puffer = new ByteArrayOutputStream();
        kodierer = new Adpcm();
        aufnahmeStart = System.currentTimeMillis();
        aufnahmeFuer = chat;
        final ByteArrayOutputStream ziel = puffer;
        final Adpcm k = kodierer;
        aufnahme = Ton.aufnehmen(block -> {
            pegel = Ton.pegel(block);
            synchronized (ziel) {
                if (ziel.size() < MAX_MS * Ton.RATE / 2000) {
                    ziel.writeBytes(k.kodieren(block, block.length));
                }
            }
        });
    }

    public static void abbrechen() {
        if (aufnahme != null) {
            aufnahme.stopp();
        }
        aufnahme = null;
        aufnahmeFuer = null;
        pegel = 0;
    }

    /** Aufnahme beenden und an den Chat schicken (mind. 0,5 s). */
    public static void senden() {
        if (aufnahme == null) {
            return;
        }
        String an = aufnahmeFuer;
        aufnahme.stopp();
        aufnahme = null;
        aufnahmeFuer = null;
        byte[] daten;
        synchronized (puffer) {
            daten = puffer.toByteArray();
        }
        long dauer = daten.length * 2000L / Ton.RATE;
        if (dauer >= 500) {
            Relay.sprachnachricht(an, daten, dauer);
        }
    }

    private static volatile long gesehen;

    /** Jedes Bild, solange die Aufnahme im Chat zu sehen ist. */
    static void sichtbar() {
        gesehen = System.currentTimeMillis();
    }

    /**
     * Jeden Client-Tick: Ist der Chat nicht mehr zu sehen (Handy zu, Startbildschirm, andere App), wird die Aufnahme
     * verworfen – sonst bliebe das Mikrofon unbemerkt an.
     */
    public static void tick() {
        if (aufnahme != null && System.currentTimeMillis() - Math.max(gesehen, aufnahmeStart) > 1500) {
            abbrechen();
        }
    }

    /** Läuft gerade irgendeine Aufnahme? */
    public static boolean nimmtAuf() {
        return aufnahme != null;
    }

    /** Für Tests: fertige Daten direkt schicken. */
    public static void testSenden(String an, byte[] adpcm) {
        Relay.sprachnachricht(an, adpcm, adpcm.length * 2000L / Ton.RATE);
    }

    // ------------------------------------------------------------------ Abspielen

    public static boolean spielt(String id) {
        return wiedergabe != null && wiedergabe.laeuft() && id.equals(spieltId)
                && System.currentTimeMillis() - spieltStart < spieltDauer + 1500;
    }

    public static float fortschritt(String id) {
        if (!spielt(id) || spieltDauer <= 0) {
            return 0;
        }
        return Math.min(1f, (System.currentTimeMillis() - spieltStart) / (float) spieltDauer);
    }

    public static void abspielen(String id, Path datei) {
        abspielen(id, datei, null);
    }

    /** Abspielen mit der Lautstärke, die für den Sprecher eingestellt ist. */
    public static void abspielen(String id, Path datei, String sprecher) {
        float faktor = de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.spielerFaktor(sprecher);
        if (spielt(id)) {
            wiedergabe.stopp();
            spieltId = null;
            return;
        }
        if (wiedergabe != null) {
            wiedergabe.stopp();
        }
        try {
            byte[] d = Files.readAllBytes(datei);
            Adpcm dek = new Adpcm();
            Ton.Wiedergabe w = Ton.abspielen(false);
            int blockBytes = Ton.BLOCK / 2;
            for (int i = 0; i < d.length; i += blockBytes) {
                byte[] teil = java.util.Arrays.copyOfRange(d, i, Math.min(d.length, i + blockBytes));
                w.einreihenWartend(de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.verstaerken(dek.dekodieren(teil), faktor));
            }
            w.fertig();
            wiedergabe = w;
            spieltId = id;
            spieltStart = System.currentTimeMillis();
            spieltDauer = d.length * 2000L / Ton.RATE;
        } catch (Exception e) {
            spieltId = null;
        }
    }
}
