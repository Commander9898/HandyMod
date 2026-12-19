package de.ja45.handy.erweiterung.messenger;

import com.google.gson.JsonObject;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.ton.Adpcm;
import de.ja45.handy.erweiterung.messenger.ton.Ton;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.mod.HandyMod;
import java.util.Base64;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Sprachanrufe 1:1 über den Relay: Klingeln, Annehmen, Stumm, Auflegen. */
public final class Anrufe {
    public enum Zustand { KEINER, WAEHLT, KLINGELT, VERBUNDEN }

    private static volatile Zustand zustand = Zustand.KEINER;
    private static volatile String id;
    private static volatile String mit;
    private static volatile long seit;
    private static volatile boolean stumm;
    private static volatile String meldung;
    private static volatile float pegelIch;
    private static volatile float pegelAnderer;
    private static Ton.Aufnahme aufnahme;
    private static Ton.Wiedergabe wiedergabe;
    private static Adpcm kodierer;
    private static Adpcm dekodierer;
    private static int klingelTakt;
    private static volatile long bytesGesendet;
    private static volatile long bytesEmpfangen;

    private Anrufe() {
    }

    public static Zustand zustand() {
        return zustand;
    }

    public static String mit() {
        return mit;
    }

    public static long dauerMs() {
        return zustand == Zustand.VERBUNDEN ? System.currentTimeMillis() - seit : 0;
    }

    public static boolean stumm() {
        return stumm;
    }

    public static String meldung() {
        return meldung;
    }

    public static float pegelIch() {
        return pegelIch;
    }

    public static float pegelAnderer() {
        return pegelAnderer;
    }

    public static long bytesEmpfangen() {
        return bytesEmpfangen;
    }

    public static long bytesGesendet() {
        return bytesGesendet;
    }

    // ------------------------------------------------------------------ Bedienung

    public static void anrufen(String name) {
        if (zustand != Zustand.KEINER || !Relay.angemeldet()) {
            meldung = !Relay.angemeldet() ? "Nicht mit dem Messenger-Server verbunden." : "Es läuft schon ein Anruf.";
            return;
        }
        if (!Relay.serverAktuell()) {
            meldung = "Der Messenger-Server ist zu alt für Anrufe – bitte aktualisieren.";
            return;
        }
        id = UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        mit = name;
        zustand = Zustand.WAEHLT;
        meldung = "Ruft an …";
        JsonObject o = Relay.obj("anruf");
        o.addProperty("an", name);
        o.addProperty("id", id);
        Relay.senden(o);
    }

    public static void annehmen() {
        if (zustand != Zustand.KLINGELT) {
            return;
        }
        JsonObject o = Relay.obj("anruf_annehmen");
        o.addProperty("id", id);
        Relay.senden(o);
    }

    public static void ablehnen() {
        if (zustand == Zustand.KEINER) {
            return;
        }
        JsonObject o = Relay.obj(zustand == Zustand.KLINGELT ? "anruf_ablehnen" : "anruf_ende");
        o.addProperty("id", id);
        Relay.senden(o);
        beenden(zustand == Zustand.KLINGELT ? "Abgelehnt" : "Aufgelegt");
    }

    public static void auflegen() {
        ablehnen();
    }

    public static void stummUmschalten() {
        stumm = !stumm;
    }

    // ------------------------------------------------------------------ Vom Relay (Spiel-Thread)

    static void nachricht(String t, JsonObject o) {
        String rid = Relay.str(o, "id");
        switch (t) {
            case "anruf" -> {
                if (zustand != Zustand.KEINER) {
                    JsonObject b = Relay.obj("anruf_ablehnen");
                    b.addProperty("id", rid);
                    Relay.senden(b);
                    return;
                }
                id = rid;
                mit = Relay.str(o, "von");
                zustand = Zustand.KLINGELT;
                meldung = "Eingehender Anruf";
                klingelTakt = 0;
                Mitteilungen.hinzufuegen("Messenger", "app_messenger", mit + " ruft an", "Tippe, um den Anruf anzunehmen.",
                        () -> HandyIntegration.oeffnen(new AnrufSeite()));
                if (HandyMod.anzeige() != null && HandyMod.anzeige().offen()) {
                    HandyIntegration.oeffnen(new AnrufSeite());
                }
            }
            case "anruf_klingelt" -> {
                if (rid != null && rid.equals(id)) {
                    meldung = "Klingelt bei " + mit + " …";
                }
            }
            case "anruf_verbunden" -> {
                if (rid != null && rid.equals(id)) {
                    verbinden();
                }
            }
            case "anruf_ende" -> {
                if (rid != null && rid.equals(id)) {
                    String g = Relay.str(o, "grund");
                    beenden(switch (g == null ? "" : g) {
                        case "offline" -> mit + " ist nicht online.";
                        case "besetzt" -> mit + " telefoniert gerade.";
                        case "keine_antwort" -> "Keine Antwort.";
                        case "abgelehnt" -> "Abgelehnt.";
                        case "verbindung" -> "Verbindung abgebrochen.";
                        default -> "Aufgelegt.";
                    });
                }
            }
            default -> {
            }
        }
    }

    private static void verbinden() {
        zustand = Zustand.VERBUNDEN;
        seit = System.currentTimeMillis();
        meldung = null;
        stumm = false;
        kodierer = new Adpcm();
        dekodierer = new Adpcm();
        bytesEmpfangen = 0;
        bytesGesendet = 0;
        wiedergabe = Ton.abspielen(true);
        final String anrufId = id;
        aufnahme = Ton.aufnehmen(block -> {
            if (zustand != Zustand.VERBUNDEN || !anrufId.equals(id)) {
                return;
            }
            pegelIch = stumm ? 0 : Ton.pegel(block);
            if (stumm) {
                return;
            }
            byte[] k;
            synchronized (Anrufe.class) {
                k = kodierer.kodieren(block, block.length);
            }
            JsonObject o = Relay.obj("audio");
            o.addProperty("id", anrufId);
            o.addProperty("d", Base64.getEncoder().encodeToString(k));
            bytesGesendet += k.length;
            Relay.sendenSofort(o);
        });
    }

    /** Netzwerk-Thread: ein Audioblock vom anderen. */
    static void audioEmpfangen(String rid, String d) {
        if (rid == null || !rid.equals(id) || zustand != Zustand.VERBUNDEN || d == null || wiedergabe == null) {
            return;
        }
        try {
            byte[] k = Base64.getDecoder().decode(d);
            bytesEmpfangen += k.length;
            short[] s;
            synchronized (Anrufe.class) {
                s = dekodierer.dekodieren(k);
            }
            pegelAnderer = Ton.pegel(s);
            wiedergabe.einreihen(s);
        } catch (IllegalArgumentException ignored) {
            // kaputter Block
        }
    }

    private static void beenden(String grund) {
        zustand = Zustand.KEINER;
        meldung = grund;
        if (aufnahme != null) {
            aufnahme.stopp();
            aufnahme = null;
        }
        if (wiedergabe != null) {
            wiedergabe.stopp();
            wiedergabe = null;
        }
        pegelIch = 0;
        pegelAnderer = 0;
    }

    /** Jeden Client-Tick: Klingelton, Verbindungsverlust. */
    public static void tick() {
        if (zustand != Zustand.KEINER && !Relay.angemeldet()) {
            beenden("Verbindung zum Server verloren.");
            return;
        }
        if (zustand == Zustand.KLINGELT || zustand == Zustand.WAEHLT) {
            if (klingelTakt++ % 40 == 0 && !Mitteilungen.nichtStoeren()) {
                var ton = zustand == Zustand.KLINGELT ? SoundEvents.NOTE_BLOCK_CHIME.value() : SoundEvents.NOTE_BLOCK_BIT.value();
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ton, zustand == Zustand.KLINGELT ? 1.2f : 0.7f, 0.8f));
            }
        }
    }

    /** Mikrofonfehler (z. B. kein Gerät) für die Anzeige. */
    public static String tonFehler() {
        if (aufnahme != null && aufnahme.fehler() != null) {
            return aufnahme.fehler();
        }
        if (wiedergabe != null && wiedergabe.fehler() != null) {
            return wiedergabe.fehler();
        }
        return null;
    }
}
