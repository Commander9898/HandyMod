package de.ja45.handy.erweiterung.messenger;

import com.google.gson.JsonObject;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.kamera.AnrufKamera;
import de.ja45.handy.erweiterung.messenger.leitung.Gespraech;
import de.ja45.handy.erweiterung.messenger.leitung.TonPuffer;
import de.ja45.handy.erweiterung.messenger.ton.Adpcm;
import de.ja45.handy.erweiterung.messenger.ton.AnrufTon;
import de.ja45.handy.erweiterung.messenger.ton.Ton;
import de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.mod.HandyMod;
import java.util.Base64;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Sprach- und Videoanrufe („FaceTime“) 1:1 über den Relay: Klingeln, Annehmen, Stumm, Kamera, Auflegen. */
public final class Anrufe {
    public enum Zustand { KEINER, WAEHLT, KLINGELT, VERBUNDEN }

    private static volatile Zustand zustand = Zustand.KEINER;
    private static volatile String id;
    private static volatile String mit;
    private static volatile long seit;
    private static volatile boolean stumm;
    private static volatile boolean video;
    private static volatile boolean eigeneKamera = true;
    private static volatile boolean gegenueberKamera = true;
    /** Geht statt der Kamera der ganze Minecraft-Bildschirm raus? */
    private static volatile boolean bildschirm;
    /** Protokoll, das die Mod des anderen beherrscht. */
    private static volatile int mitKann = 1;
    private static boolean selfieVorher;
    private static volatile String meldung;
    private static volatile float pegelIch;
    private static volatile float pegelAnderer;
    private static Ton.Aufnahme aufnahme;
    private static Ton.Wiedergabe wiedergabe;
    private static Adpcm kodierer;
    private static Adpcm dekodierer;
    private static int klingelTakt;
    /** Anruf in voller Qualität (beide haben mindestens 0.17); null bei alten Versionen. */
    private static volatile Gespraech gespraech;
    private static AnrufTon ton;
    private static AnrufBild anrufBild;
    private static volatile long bytesGesendet;
    private static volatile long bytesEmpfangen;
    /** Habe ich angerufen (sonst wurde ich angerufen)? */
    private static boolean ausgehend;
    /** Mitteilung „… ruft an“ – verschwindet, wenn der Anruf vorbei ist. */
    private static Mitteilungen.Mitteilung klingelMitteilung;

    private Anrufe() {
    }

    public static Zustand zustand() {
        return zustand;
    }

    public static String mit() {
        return mit;
    }

    static String id() {
        return id;
    }

    public static Gespraech gespraech() {
        return gespraech;
    }

    // ------------------------------------------------------------------ Bild des anderen (neue oder alte Technik)

    /** Textur mit dem aktuellen Bild des anderen oder null. */
    static net.minecraft.resources.Identifier gegenueberTextur() {
        Gespraech g = gespraech;
        if (g == null) {
            return Video.gegenueberTextur();
        }
        if (anrufBild == null) {
            anrufBild = new AnrufBild("gegenueber");
        }
        return anrufBild.textur(g.bilder(mit));
    }

    static int texturBreite() {
        return gespraech == null || anrufBild == null ? Video.texturBreite() : anrufBild.breite();
    }

    static int texturHoehe() {
        return gespraech == null || anrufBild == null ? Video.texturHoehe() : anrufBild.hoehe();
    }

    /** Kamen in den letzten Sekunden Bilder an? */
    public static boolean gegenueberAktiv() {
        Gespraech g = gespraech;
        return g == null ? Video.gegenueberAktiv() : g.bilder(mit) != null && g.bilder(mit).aktiv();
    }

    /** Bilder pro Sekunde, die gerade ankommen. */
    public static int empfangFps() {
        Gespraech g = gespraech;
        return g == null ? Video.empfangFps() : g.bilder(mit) == null ? 0 : g.bilder(mit).fps();
    }

    /** So hoch (in echten Pixeln) ist das Bild des anderen gerade zu sehen. */
    static void gezeigt(int hoehe) {
        Gespraech g = gespraech;
        if (g != null) {
            g.gezeigt(mit, hoehe);
        }
    }

    public static long dauerMs() {
        return zustand == Zustand.VERBUNDEN ? System.currentTimeMillis() - seit : 0;
    }

    public static boolean stumm() {
        return stumm;
    }

    /** Ist es ein Videoanruf? */
    public static boolean video() {
        return video;
    }

    /** Schicke ich gerade Bild? */
    public static boolean eigeneKamera() {
        return eigeneKamera;
    }

    /** Hat der andere seine Kamera an? */
    public static boolean gegenueberKamera() {
        return gegenueberKamera;
    }

    public static void kameraUmschalten() {
        if (!video) {
            if (!dazuschalten()) {
                return;
            }
            eigeneKamera = false;
        }
        eigeneKamera = bildschirm || !eigeneKamera; // während der Bildschirm läuft, heißt der Knopf „zurück zur Kamera“
        bildschirm = false;
        bildStellen();
    }

    private static void bildStellen() {
        kameraStellen();
        if (zustand == Zustand.VERBUNDEN && video) {
            JsonObject o = Relay.obj("video_status");
            o.addProperty("id", id);
            o.addProperty("an", eigeneKamera || bildschirm);
            Relay.senden(o);
        }
    }

    private static void kameraStellen() {
        AnrufKamera.fuer(zustand == Zustand.VERBUNDEN && video && (eigeneKamera || bildschirm) ? gespraech : null, bildschirm);
    }

    // ------------------------------------------------------------------ Bildschirm teilen

    public static boolean bildschirm() {
        return bildschirm;
    }

    /** Warum man gerade nicht teilen kann, oder null. */
    static String bildschirmHindernis() {
        if (gespraech == null) {
            return Relay.serverAnrufe() ? mit + " braucht dafür HandyMod 0.17 oder neuer." : "Der Messenger-Server ist dafür zu alt.";
        }
        if (!video && !dazuschaltenMoeglich()) {
            return mit + " braucht dafür HandyMod 0.18 oder neuer.";
        }
        return gespraech.bildMoeglich() ? null : "Der Server spart Daten: Bild geht gerade nur mit direkter Verbindung.";
    }

    public static void bildschirmTeilen(boolean an) {
        if (an && (zustand != Zustand.VERBUNDEN || bildschirmHindernis() != null)) {
            return;
        }
        if (an && !video) {
            dazuschalten();
            eigeneKamera = false;
        }
        bildschirm = an;
        bildStellen();
    }

    /** Lässt sich in diesem Sprachanruf Bild dazuschalten? */
    static boolean dazuschaltenMoeglich() {
        return gespraech != null && mitKann >= 9 && Relay.serverDazuschalten();
    }

    /** Aus dem Sprachanruf wird ein Videoanruf, erst einmal mit beiden Kameras aus. */
    private static boolean dazuschalten() {
        if (video) {
            return true;
        }
        if (!dazuschaltenMoeglich()) {
            return false;
        }
        video = true;
        videoStart();
        eigeneKamera = false;
        gegenueberKamera = false;
        return true;
    }

    /** Teilt der andere gerade seinen Bildschirm (Querformat)? */
    static boolean gegenueberBildschirm() {
        Gespraech g = gespraech;
        return g != null && video && gegenueberKamera && g.zeigtQuer(mit);
    }

    /** Front- und Rückkamera wechseln. */
    public static void kameraDrehen() {
        de.ja45.handy.erweiterung.kamera.KameraLive.umschalten();
    }

    /** Jedes Bild, solange der Videoanruf zu sehen ist (eigenes Bild schicken). */
    public static void videoTick() {
        if (gespraech != null) {
            return; // macht AnrufKamera, auch wenn das Handy zu ist
        }
        if (zustand != Zustand.VERBUNDEN || !video || !eigeneKamera) {
            if (video && zustand != Zustand.KEINER) {
                de.ja45.handy.erweiterung.kamera.KameraLive.sichtbar(Video.VERHAELTNIS); // Vorschau beim Wählen
            }
            return;
        }
        final String anrufId = id;
        Video.aufnehmen(jpeg -> {
            if (zustand != Zustand.VERBUNDEN || !anrufId.equals(id) || !eigeneKamera) {
                return true;
            }
            JsonObject o = Relay.obj("video");
            o.addProperty("id", anrufId);
            o.addProperty("d", jpeg);
            if (!Relay.sendenVideo(o)) {
                return false;
            }
            bytesGesendet += jpeg.length() * 3L / 4;
            return true;
        });
    }

    /** Netzwerk-Thread: ein Videobild vom anderen. */
    static void videoEmpfangen(String rid, String d) {
        if (rid == null || !rid.equals(id) || zustand != Zustand.VERBUNDEN || !video || d == null || d.length() > 200_000) {
            return;
        }
        bytesEmpfangen += d.length() * 3L / 4;
        Video.empfangen(d);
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
        return gespraech != null ? gespraech.bytesEmpfangen() : bytesEmpfangen;
    }

    public static long bytesGesendet() {
        return gespraech != null ? gespraech.bytesGesendet() : bytesGesendet;
    }

    // ------------------------------------------------------------------ Bedienung

    public static void anrufen(String name) {
        anrufen(name, false);
    }

    /** Ruft an; {@code mitVideo} = FaceTime-Videoanruf. */
    public static void anrufen(String name, boolean mitVideo) {
        if (zustand != Zustand.KEINER || GruppenAnruf.aktiv() || !Relay.angemeldet()) {
            meldung = !Relay.angemeldet() ? "Nicht mit dem Messenger-Server verbunden." : "Es läuft schon ein Anruf.";
            return;
        }
        if (!Relay.serverAktuell()) {
            meldung = "Der Messenger-Server ist zu alt für Anrufe – bitte aktualisieren.";
            return;
        }
        if (mitVideo && !Relay.serverVideo()) {
            meldung = "Der Messenger-Server kann noch keine Videoanrufe – bitte den Relay aktualisieren.";
            return;
        }
        id = UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        mit = name;
        ausgehend = true;
        video = mitVideo;
        videoStart();
        zustand = Zustand.WAEHLT;
        meldung = "Ruft an …";
        JsonObject o = Relay.obj("anruf");
        o.addProperty("an", name);
        o.addProperty("id", id);
        if (mitVideo) {
            o.addProperty("video", true);
        }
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
        abgelehnt = zustand == Zustand.KLINGELT;
        beenden(zustand == Zustand.KLINGELT ? "Abgelehnt" : "Aufgelegt");
    }

    private static boolean abgelehnt;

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
                if (zustand != Zustand.KEINER || GruppenAnruf.aktiv()) {
                    JsonObject b = Relay.obj("anruf_ablehnen");
                    b.addProperty("id", rid);
                    Relay.senden(b);
                    return;
                }
                id = rid;
                mit = Relay.str(o, "von");
                ausgehend = false;
                video = o.has("video") && o.get("video").getAsBoolean();
                videoStart();
                zustand = Zustand.KLINGELT;
                meldung = "Eingehender Anruf";
                klingelTakt = 0;
                klingelMitteilung = Mitteilungen.hinzufuegen("Messenger", "app_messenger", mit + (video ? " – FaceTime-Video" : " ruft an"),
                        "Tippe, um den Anruf anzunehmen.",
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
                if (rid != null && rid.equals(id) && zustand != Zustand.VERBUNDEN) {
                    verbinden(o.has("kann") ? o.get("kann").getAsInt() : 1);
                }
            }
            case "video_status" -> {
                if (rid != null && rid.equals(id) && o.has("an")) {
                    if (o.get("an").getAsBoolean()) {
                        dazuschalten();
                    }
                    gegenueberKamera = o.get("an").getAsBoolean();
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

    private static void verbinden(int kann) {
        mitKann = kann;
        zustand = Zustand.VERBUNDEN;
        seit = System.currentTimeMillis();
        meldung = null;
        stumm = false;
        kodierer = new Adpcm();
        dekodierer = new Adpcm();
        bytesEmpfangen = 0;
        bytesGesendet = 0;
        if (kann >= 8 && Relay.serverAnrufe()) {
            gespraechStarten();
            return;
        }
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

    /** Neue Technik: eigener Video-Codec, Opus-Ton, möglichst direkte Verbindung. */
    private static void gespraechStarten() {
        MessengerDaten d = Relay.daten();
        Gespraech g = new Gespraech(id, d.videoQualitaet, d.anrufDirekt, Relay.draht(id));
        gespraech = g;
        g.serverStufe(Relay.datenStufe());
        AnrufProtokoll.beginnen(g, false);
        g.dazu(mit, true); // anrufen kann man nur Freunde
        final String name = mit;
        ton = new AnrufTon(block -> {
            if (gespraech != g) {
                return;
            }
            pegelIch = stumm ? 0 : TonPuffer.pegel(block);
            g.mikrofon(stumm ? null : block);
        }, () -> {
            TonPuffer p = gespraech == g ? g.ton(name) : null;
            short[] s = p == null ? null : p.naechster();
            pegelAnderer = s == null ? 0 : TonPuffer.pegel(s);
            return s == null ? null : TonEinstellungen.verstaerken(s, TonEinstellungen.spielerFaktor(name));
        });
        kameraStellen();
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
            s = de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.verstaerken(s,
                    de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.spielerFaktor(mit));
            pegelAnderer = Ton.pegel(s);
            wiedergabe.einreihen(s);
        } catch (IllegalArgumentException ignored) {
            // kaputter Block
        }
    }

    /** Videoanruf vorbereiten: Selfie-Kamera an, Bilder zurücksetzen. */
    private static void videoStart() {
        eigeneKamera = true;
        gegenueberKamera = true;
        bildschirm = false;
        Video.zuruecksetzen();
        if (video) {
            selfieVorher = de.ja45.handy.erweiterung.kamera.KameraLive.selfie();
            de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(true);
        }
    }

    /** Ein Freund hat angerufen, während ich offline war oder telefoniert habe. */
    static void verpasst(String von, boolean mitVideo, long zeit) {
        if (von == null) {
            return;
        }
        Relay.anrufEintragen(von, "verpasst", mitVideo, 0, zeit);
        verpasstMelden(von, mitVideo);
    }

    private static void verpasstMelden(String von, boolean mitVideo) {
        Mitteilungen.hinzufuegen("Messenger", "app_messenger", von, mitVideo ? "Verpasster Videoanruf" : "Verpasster Anruf",
                () -> HandyIntegration.oeffnen(new AnrufListeSeite()));
    }

    /** Anruf in Chat und Anrufliste festhalten. */
    private static void eintragen() {
        if (klingelMitteilung != null) {
            Mitteilungen.entfernen(klingelMitteilung);
            klingelMitteilung = null;
        }
        if (zustand == Zustand.KEINER || mit == null) {
            return;
        }
        boolean verbunden = zustand == Zustand.VERBUNDEN;
        long dauer = dauerMs();
        boolean verpasst = !ausgehend && !verbunden && !abgelehnt;
        Relay.anrufEintragen(mit, verpasst ? "verpasst" : ausgehend ? (verbunden ? "aus" : "keine_antwort") : "ein", video, dauer,
                System.currentTimeMillis() - dauer);
        if (verpasst) {
            verpasstMelden(mit, video);
        }
        abgelehnt = false;
    }

    private static void beenden(String grund) {
        eintragen();
        zustand = Zustand.KEINER;
        meldung = grund;
        bildschirm = false;
        if (gespraech != null) {
            AnrufKamera.fuer(null, false);
            gespraech.stopp();
            gespraech = null;
        }
        if (ton != null) {
            ton.stopp();
            ton = null;
        }
        if (anrufBild != null) {
            AnrufBild alt = anrufBild;
            anrufBild = null;
            Minecraft.getInstance().execute(alt::schliessen);
        }
        if (video) {
            de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(selfieVorher);
            Video.zuruecksetzen();
        }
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
        if (ton != null) {
            return ton.fehler();
        }
        if (aufnahme != null && aufnahme.fehler() != null) {
            return aufnahme.fehler();
        }
        if (wiedergabe != null && wiedergabe.fehler() != null) {
            return wiedergabe.fehler();
        }
        return null;
    }
}
