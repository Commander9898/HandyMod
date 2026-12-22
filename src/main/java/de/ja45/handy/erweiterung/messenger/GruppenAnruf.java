package de.ja45.handy.erweiterung.messenger;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.kamera.AnrufKamera;
import de.ja45.handy.erweiterung.messenger.leitung.BildPuffer;
import de.ja45.handy.erweiterung.messenger.leitung.Gespraech;
import de.ja45.handy.erweiterung.messenger.leitung.TonPuffer;
import de.ja45.handy.erweiterung.messenger.ton.Adpcm;
import de.ja45.handy.erweiterung.messenger.ton.AnrufTon;
import de.ja45.handy.erweiterung.messenger.ton.Mischer;
import de.ja45.handy.erweiterung.messenger.ton.Ton;
import de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.mod.HandyMod;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Gruppenanrufe (wie bei WhatsApp, Snapchat und Discord): Jemand startet den Anruf in einer Gruppe, alle anderen
 * Mitglieder klingeln. Wer später kommt, sieht im Gruppenchat „Anruf läuft · Beitreten“. Sprache und – wer will –
 * Kamera; der Server reicht alles an die anderen Teilnehmer weiter. Bis zu 8 Leute.
 */
public final class GruppenAnruf {
    public enum Zustand { KEINER, KLINGELT, VERBUNDEN }

    /** Ein Teilnehmer laut Server. */
    public record Teilnehmer(String name, UUID uuid, boolean kamera, boolean stumm, int kann) {
    }

    /** Ein laufender Anruf in einer Gruppe (auch wenn man selbst nicht drin ist – für „Beitreten“). */
    public record Laufend(String id, String gruppe, boolean video, long seit, List<Teilnehmer> teilnehmer) {
    }

    private static volatile Zustand zustand = Zustand.KEINER;
    private static volatile String id;
    private static volatile String gruppe;
    private static volatile String gruppenName;
    private static volatile String von;
    private static volatile boolean video;
    private static volatile long seit;
    private static volatile long klingeltSeit;
    private static volatile boolean stumm;
    private static volatile boolean eigeneKamera;
    /** Geht statt der Kamera der ganze Minecraft-Bildschirm raus? */
    private static volatile boolean bildschirm;
    private static volatile String meldung;
    private static volatile float pegelIch;
    private static volatile List<Teilnehmer> teilnehmer = List.of();
    private static boolean selfieVorher;
    private static final Map<String, Laufend> LAUFEND = new ConcurrentHashMap<>();
    private static final Map<String, VideoKanal> KANAELE = new ConcurrentHashMap<>();
    private static final Map<String, Adpcm> DEKODIERER = new ConcurrentHashMap<>();
    private static final Mischer MISCHER = new Mischer();
    private static Ton.Aufnahme aufnahme;
    private static Ton.Wiedergabe wiedergabe;
    private static Adpcm kodierer;
    private static volatile Thread mischen;
    private static int klingelTakt;
    /** Neue Technik (Server ab Protokoll 8); Teilnehmer mit alter Mod bekommen Bild und Ton zusätzlich wie früher. */
    private static volatile Gespraech gespraech;
    private static AnrufTon ton;
    private static final Map<String, AnrufBild> BILDER = new ConcurrentHashMap<>();
    /** Stimmen von Teilnehmern mit alter Mod. */
    private static final Map<String, TonPuffer> ALTE_STIMMEN = new ConcurrentHashMap<>();

    private GruppenAnruf() {
    }

    // ------------------------------------------------------------------ Abfragen

    public static Zustand zustand() {
        return zustand;
    }

    public static boolean aktiv() {
        return zustand != Zustand.KEINER;
    }

    public static String id() {
        return id;
    }

    public static String gruppe() {
        return gruppe;
    }

    public static String gruppenName() {
        return gruppenName;
    }

    public static String von() {
        return von;
    }

    public static boolean video() {
        return video;
    }

    public static boolean stumm() {
        return stumm;
    }

    public static boolean eigeneKamera() {
        return eigeneKamera;
    }

    public static String meldung() {
        return meldung;
    }

    public static float pegelIch() {
        return pegelIch;
    }

    public static float pegel(String name) {
        Gespraech g = gespraech;
        if (g == null || name == null) {
            return MISCHER.pegel(name);
        }
        TonPuffer p = g.kennt(name) ? g.ton(name) : ALTE_STIMMEN.get(name.toLowerCase(Locale.ROOT));
        return p == null ? 0 : p.pegel();
    }

    public static Gespraech gespraech() {
        return gespraech;
    }

    /** Bild eines Teilnehmers: Textur und Größe, oder null, wenn gerade keins kommt. {@code pixel} = gezeigte Höhe. */
    record Bild(net.minecraft.resources.Identifier textur, int b, int h) {
    }

    static Bild bild(String name, int pixel) {
        Gespraech g = gespraech;
        if (g != null && g.kennt(name)) {
            g.gezeigt(name, pixel);
            BildPuffer p = g.bilder(name);
            if (p == null || !p.aktiv()) {
                return null;
            }
            AnrufBild a = BILDER.computeIfAbsent(name.toLowerCase(Locale.ROOT), x -> new AnrufBild("gruppe_" + x));
            var t = a.textur(p);
            return t == null ? null : new Bild(t, a.breite(), a.hoehe());
        }
        VideoKanal v = kanal(name);
        var t = v == null ? null : v.textur();
        return t == null || !v.aktiv() ? null : new Bild(t, v.breite(), v.hoehe());
    }

    private static boolean alteDabei() {
        for (Teilnehmer t : andere()) {
            if (t.kann() < 8) {
                return true;
            }
        }
        return false;
    }

    private static void kameraStellen() {
        AnrufKamera.fuer(zustand == Zustand.VERBUNDEN && (eigeneKamera || bildschirm) ? gespraech : null, bildschirm);
    }

    public static boolean bildschirm() {
        return bildschirm;
    }

    /** Warum man gerade nicht teilen kann, oder null. */
    static String bildschirmHindernis() {
        if (gespraech == null) {
            return "Der Messenger-Server ist dafür zu alt.";
        }
        return gespraech.dabei().isEmpty() ? "Es ist noch niemand dabei, der das sehen kann."
                : gespraech.bildMoeglich() ? null : "Der Server spart Daten: Bild geht gerade nur mit direkter Verbindung.";
    }

    public static void bildschirmTeilen(boolean an) {
        if (an && (zustand != Zustand.VERBUNDEN || bildschirmHindernis() != null)) {
            return;
        }
        bildschirm = an;
        bildStellen();
    }

    public static long dauerMs() {
        return zustand == Zustand.VERBUNDEN ? System.currentTimeMillis() - seit : 0;
    }

    /** Teilnehmer ohne dich. */
    public static List<Teilnehmer> andere() {
        String ich = Relay.ich();
        List<Teilnehmer> l = new ArrayList<>();
        for (Teilnehmer t : teilnehmer) {
            if (ich == null || !t.name().equalsIgnoreCase(ich)) {
                l.add(t);
            }
        }
        return l;
    }

    public static VideoKanal kanal(String name) {
        return name == null ? null : KANAELE.get(name.toLowerCase(Locale.ROOT));
    }

    /** Läuft in dieser Gruppe gerade ein Anruf (von anderen)? */
    public static Laufend laufend(String gruppenId) {
        return gruppenId == null ? null : LAUFEND.get(gruppenId);
    }

    static boolean istId(String rid) {
        return rid != null && rid.equals(id) && zustand == Zustand.VERBUNDEN;
    }

    // ------------------------------------------------------------------ Bedienung

    /** Anruf in der Gruppe starten – oder dem laufenden beitreten. */
    public static void starten(String gruppenId, boolean mitVideo) {
        if (aktiv() || Anrufe.zustand() != Anrufe.Zustand.KEINER) {
            meldung = "Es läuft schon ein Anruf.";
            return;
        }
        if (!Relay.angemeldet()) {
            meldung = "Nicht mit dem Messenger-Server verbunden.";
            return;
        }
        if (!Relay.serverGruppenanruf()) {
            meldung = "Der Messenger-Server kann noch keine Gruppenanrufe – bitte den Relay aktualisieren.";
            return;
        }
        Relay.Gruppe g = Relay.gruppe(gruppenId);
        Laufend l = LAUFEND.get(gruppenId);
        if (l != null && !l.teilnehmer().isEmpty()) {
            beitreten(gruppenId);
            return;
        }
        String neueId = "g" + UUID.randomUUID().toString().replace("-", "").substring(0, 19);
        beitretenIntern(neueId, gruppenId, g == null ? "Gruppe" : g.name(), mitVideo, mitVideo);
        von = Relay.ich();
        meldung = "Klingelt bei der Gruppe …";
        JsonObject o = Relay.obj("gruppenanruf_start");
        o.addProperty("gruppe", gruppenId);
        o.addProperty("id", neueId);
        if (mitVideo) {
            o.addProperty("video", true);
        }
        Relay.senden(o);
    }

    /** Annehmen, wenn es klingelt. */
    public static void annehmen() {
        if (zustand != Zustand.KLINGELT) {
            return;
        }
        String rid = id;
        if (klingelMitteilung != null) {
            Mitteilungen.entfernen(klingelMitteilung);
            klingelMitteilung = null;
        }
        beitretenIntern(rid, gruppe, gruppenName, video, video);
        JsonObject o = Relay.obj("gruppenanruf_beitreten");
        o.addProperty("id", rid);
        Relay.senden(o);
    }

    /** Einem laufenden Anruf aus dem Gruppenchat beitreten. */
    public static void beitreten(String gruppenId) {
        Laufend l = LAUFEND.get(gruppenId);
        if (l == null || aktiv() || Anrufe.zustand() != Anrufe.Zustand.KEINER) {
            return;
        }
        Relay.Gruppe g = Relay.gruppe(gruppenId);
        beitretenIntern(l.id(), gruppenId, g == null ? "Gruppe" : g.name(), l.video(), l.video());
        JsonObject o = Relay.obj("gruppenanruf_beitreten");
        o.addProperty("id", l.id());
        Relay.senden(o);
    }

    public static void ablehnen() {
        if (zustand != Zustand.KLINGELT) {
            return;
        }
        JsonObject o = Relay.obj("gruppenanruf_ablehnen");
        o.addProperty("id", id);
        Relay.senden(o);
        beenden("Abgelehnt");
    }

    public static void verlassen() {
        if (zustand == Zustand.KLINGELT) {
            ablehnen();
            return;
        }
        if (zustand != Zustand.VERBUNDEN) {
            return;
        }
        JsonObject o = Relay.obj("gruppenanruf_verlassen");
        o.addProperty("id", id);
        Relay.senden(o);
        beenden("Anruf verlassen");
    }

    public static void stummUmschalten() {
        stumm = !stumm;
        if (zustand == Zustand.VERBUNDEN) {
            JsonObject o = Relay.obj("gruppenanruf_stumm");
            o.addProperty("id", id);
            o.addProperty("an", stumm);
            Relay.senden(o);
        }
    }

    public static void kameraUmschalten() {
        eigeneKamera = bildschirm || !eigeneKamera; // während der Bildschirm läuft, heißt der Knopf „zurück zur Kamera“
        bildschirm = false;
        if (eigeneKamera) {
            Video.zuruecksetzen();
        }
        bildStellen();
    }

    private static void bildStellen() {
        kameraStellen();
        if (zustand == Zustand.VERBUNDEN) {
            JsonObject o = Relay.obj("video_status");
            o.addProperty("id", id);
            o.addProperty("an", eigeneKamera || bildschirm);
            Relay.senden(o);
        }
    }

    private static void beitretenIntern(String rid, String gruppenId, String name, boolean istVideo, boolean kamera) {
        id = rid;
        gruppe = gruppenId;
        gruppenName = name;
        video = istVideo;
        eigeneKamera = kamera;
        bildschirm = false;
        stumm = false;
        meldung = null;
        teilnehmer = List.of();
        zustand = Zustand.VERBUNDEN;
        seit = System.currentTimeMillis();
        if (video || kamera) {
            selfieVorher = de.ja45.handy.erweiterung.kamera.KameraLive.selfie();
            de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(true);
        }
        Video.zuruecksetzen();
        if (Relay.serverAnrufe()) {
            gespraechStarten();
        } else {
            tonStarten();
        }
    }

    private static void gespraechStarten() {
        MessengerDaten d = Relay.daten();
        DEKODIERER.clear();
        ALTE_STIMMEN.clear();
        kodierer = new Adpcm();
        Gespraech g = new Gespraech(id, d.videoQualitaet, d.anrufDirekt, Relay.draht(id));
        gespraech = g;
        g.serverStufe(Relay.datenStufe());
        AnrufProtokoll.beginnen(g, true);
        final String rid = id;
        final short[] alt = new short[TonPuffer.BLOCK * 3];
        final int[] n = new int[1];
        ton = new AnrufTon(block -> {
            if (gespraech != g) {
                return;
            }
            pegelIch = stumm ? 0 : TonPuffer.pegel(block);
            g.mikrofon(stumm ? null : block);
            if (stumm || !alteDabei()) {
                n[0] = 0;
                return;
            }
            // Für alte Mods: drei Blöcke zu einem mit 16 kHz
            System.arraycopy(block, 0, alt, n[0] * TonPuffer.BLOCK, TonPuffer.BLOCK);
            if (++n[0] == 3) {
                n[0] = 0;
                short[] s = AnrufTon.runter(alt);
                JsonObject o = Relay.obj("audio");
                o.addProperty("id", rid);
                o.addProperty("d", Base64.getEncoder().encodeToString(kodierer.kodieren(s, s.length)));
                Relay.sendenSofort(o);
            }
        }, () -> mischen(g));
        kameraStellen();
    }

    /** Die nächsten 20 ms aller Stimmen zusammen; null, wenn niemand spricht. */
    private static short[] mischen(Gespraech g) {
        if (gespraech != g) {
            return null;
        }
        int[] summe = null;
        for (Teilnehmer t : andere()) {
            TonPuffer p = g.kennt(t.name()) ? g.ton(t.name()) : ALTE_STIMMEN.get(t.name().toLowerCase(Locale.ROOT));
            short[] s = p == null ? null : p.naechster();
            if (s == null) {
                continue;
            }
            float f = TonEinstellungen.spielerFaktor(t.name());
            if (summe == null) {
                summe = new int[s.length];
            }
            for (int i = 0; i < s.length; i++) {
                summe[i] += Math.round(s[i] * f);
            }
        }
        if (summe == null) {
            return null;
        }
        short[] aus = new short[summe.length];
        for (int i = 0; i < aus.length; i++) {
            aus[i] = (short) Math.max(-32768, Math.min(32767, summe[i]));
        }
        return aus;
    }

    private static void tonStarten() {
        MISCHER.leeren();
        DEKODIERER.clear();
        kodierer = new Adpcm();
        wiedergabe = Ton.abspielen(true);
        final String rid = id;
        aufnahme = Ton.aufnehmen(block -> {
            if (zustand != Zustand.VERBUNDEN || !rid.equals(id)) {
                return;
            }
            pegelIch = stumm ? 0 : Ton.pegel(block);
            if (stumm) {
                return;
            }
            byte[] k;
            synchronized (GruppenAnruf.class) {
                k = kodierer.kodieren(block, block.length);
            }
            JsonObject o = Relay.obj("audio");
            o.addProperty("id", rid);
            o.addProperty("d", Base64.getEncoder().encodeToString(k));
            Relay.sendenSofort(o);
        });
        Thread t = new Thread(() -> {
            long naechster = System.nanoTime();
            while (zustand == Zustand.VERBUNDEN && rid.equals(id)) {
                short[] m = MISCHER.naechster(TonEinstellungen::spielerFaktor);
                Ton.Wiedergabe w = wiedergabe;
                if (m != null && w != null) {
                    w.einreihen(m);
                }
                naechster += 60_000_000L;
                long warte = naechster - System.nanoTime();
                if (warte > 0) {
                    try {
                        Thread.sleep(warte / 1_000_000, (int) (warte % 1_000_000));
                    } catch (InterruptedException e) {
                        return;
                    }
                } else if (warte < -500_000_000L) {
                    naechster = System.nanoTime();
                }
            }
        }, "HandyMod-Gruppenanruf-Mischer");
        t.setDaemon(true);
        mischen = t;
        t.start();
    }

    /** Mitteilung „… startet einen Gruppenanruf“ – verschwindet, wenn es nicht mehr klingelt. */
    private static Mitteilungen.Mitteilung klingelMitteilung;

    private static void eintragen(boolean abgelehnt) {
        if (klingelMitteilung != null) {
            Mitteilungen.entfernen(klingelMitteilung);
            klingelMitteilung = null;
        }
        if (gruppe == null || zustand == Zustand.KEINER) {
            return;
        }
        long dauer = dauerMs();
        boolean verpasst = zustand == Zustand.KLINGELT && !abgelehnt;
        boolean vonMir = von != null && von.equalsIgnoreCase(Relay.ich());
        Relay.anrufEintragen("#" + gruppe, verpasst ? "verpasst" : vonMir ? "aus" : "ein", video, dauer, System.currentTimeMillis() - dauer);
        if (verpasst) {
            Mitteilungen.hinzufuegen("Messenger", "app_messenger", gruppenName, "Verpasster Gruppenanruf",
                    () -> HandyIntegration.oeffnen(new AnrufListeSeite()));
        }
    }

    private static void beenden(String grund) {
        eintragen("Abgelehnt".equals(grund));
        boolean warVideo = video || eigeneKamera;
        zustand = Zustand.KEINER;
        meldung = grund;
        bildschirm = false;
        if (aufnahme != null) {
            aufnahme.stopp();
            aufnahme = null;
        }
        if (wiedergabe != null) {
            wiedergabe.stopp();
            wiedergabe = null;
        }
        if (gespraech != null) {
            AnrufKamera.fuer(null, false);
            gespraech.stopp();
            gespraech = null;
        }
        if (ton != null) {
            ton.stopp();
            ton = null;
        }
        ALTE_STIMMEN.clear();
        MISCHER.leeren();
        DEKODIERER.clear();
        pegelIch = 0;
        teilnehmer = List.of();
        Video.stufeGrenze(-1);
        if (warVideo) {
            de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(selfieVorher);
        }
        Video.zuruecksetzen();
        Minecraft.getInstance().execute(() -> {
            for (VideoKanal k : KANAELE.values()) {
                k.schliessen();
            }
            KANAELE.clear();
            BILDER.values().forEach(AnrufBild::schliessen);
            BILDER.clear();
        });
    }

    /** Jedes Bild, solange der Gruppenanruf zu sehen ist: eigenes Kamerabild schicken. */
    public static void videoTick() {
        if (zustand != Zustand.VERBUNDEN || !eigeneKamera || bildschirm || gespraech != null && !alteDabei()) {
            return;
        }
        // Mehr Leute = kleinere Bilder, damit es für alle flüssig bleibt
        int andere = andere().size();
        Video.stufeGrenze(andere >= 3 || gespraech != null ? 0 : andere == 2 ? 1 : -1);
        final String rid = id;
        Video.aufnehmen(jpeg -> {
            if (zustand != Zustand.VERBUNDEN || !rid.equals(id) || !eigeneKamera) {
                return true;
            }
            JsonObject o = Relay.obj("video");
            o.addProperty("id", rid);
            o.addProperty("d", jpeg);
            return Relay.sendenVideo(o);
        });
    }

    // ------------------------------------------------------------------ Vom Server

    /** Netzwerk-Thread: Stimme eines Teilnehmers. */
    static void audioEmpfangen(String sprecher, String d) {
        if (sprecher == null || d == null || zustand != Zustand.VERBUNDEN || gespraech != null && gespraech.kennt(sprecher)) {
            return; // Wer neue Technik hat, schickt das nur für die mit alter Mod
        }
        try {
            byte[] k = Base64.getDecoder().decode(d);
            Adpcm dek = DEKODIERER.computeIfAbsent(sprecher.toLowerCase(Locale.ROOT), x -> new Adpcm());
            short[] s;
            synchronized (dek) {
                s = dek.dekodieren(k);
            }
            Gespraech g = gespraech;
            if (g != null) {
                TonPuffer p = ALTE_STIMMEN.computeIfAbsent(sprecher.toLowerCase(Locale.ROOT), x -> new TonPuffer(6));
                g.alterTon(p, AnrufTon.hoch(s));
                return;
            }
            MISCHER.hinzufuegen(sprecher, s);
        } catch (IllegalArgumentException ignored) {
            // kaputter Block
        }
    }

    /** Netzwerk-Thread: Kamerabild eines Teilnehmers. */
    static void videoEmpfangen(String sprecher, String d) {
        if (sprecher == null || d == null || zustand != Zustand.VERBUNDEN || d.length() > 200_000
                || gespraech != null && gespraech.kennt(sprecher)) {
            return;
        }
        KANAELE.computeIfAbsent(sprecher.toLowerCase(Locale.ROOT), x -> new VideoKanal(sprecher)).empfangen(d);
    }

    /** Spiel-Thread: Nachrichten zum Gruppenanruf. */
    static void nachricht(String t, JsonObject o) {
        String rid = Relay.str(o, "id");
        switch (t) {
            case "gruppenanruf" -> {
                if (aktiv() || Anrufe.zustand() != Anrufe.Zustand.KEINER) {
                    return; // schon im Anruf: nicht stören (man sieht ihn im Gruppenchat)
                }
                id = rid;
                gruppe = Relay.str(o, "gruppe");
                gruppenName = Relay.str(o, "name");
                von = Relay.str(o, "von");
                video = o.has("video") && o.get("video").getAsBoolean();
                zustand = Zustand.KLINGELT;
                klingeltSeit = System.currentTimeMillis();
                klingelTakt = 0;
                meldung = null;
                final String g = gruppe;
                klingelMitteilung = Mitteilungen.hinzufuegen("Messenger", "app_messenger", gruppenName,
                        von + (video ? " startet einen Gruppen-Videoanruf" : " startet einen Gruppenanruf"),
                        () -> HandyIntegration.oeffnen(new GruppenAnrufSeite()));
                if (HandyMod.anzeige() != null && HandyMod.anzeige().offen()) {
                    HandyIntegration.oeffnen(new GruppenAnrufSeite());
                }
                if (g != null && !LAUFEND.containsKey(g)) {
                    LAUFEND.put(g, new Laufend(rid, g, video, System.currentTimeMillis(), List.of()));
                }
            }
            case "gruppenanruf_stand" -> {
                String g = Relay.str(o, "gruppe");
                List<Teilnehmer> l = new ArrayList<>();
                if (o.has("teilnehmer")) {
                    for (JsonElement e : o.getAsJsonArray("teilnehmer")) {
                        JsonObject p = e.getAsJsonObject();
                        l.add(new Teilnehmer(Relay.str(p, "name"), MessengerKopie.uuid(Relay.str(p, "uuid")),
                                p.has("kamera") && p.get("kamera").getAsBoolean(), p.has("stumm") && p.get("stumm").getAsBoolean(),
                                p.has("kann") ? p.get("kann").getAsInt() : 1));
                    }
                }
                long s = o.has("seit") ? o.get("seit").getAsLong() : System.currentTimeMillis();
                if (g != null) {
                    if (l.isEmpty()) {
                        LAUFEND.remove(g);
                    } else {
                        LAUFEND.put(g, new Laufend(rid, g, o.has("video") && o.get("video").getAsBoolean(), s,
                                Collections.unmodifiableList(l)));
                    }
                }
                if (rid != null && rid.equals(id) && zustand == Zustand.VERBUNDEN) {
                    teilnehmer = Collections.unmodifiableList(l);
                    if (l.size() > 1) {
                        meldung = null;
                    }
                    abgleichen();
                    // Wer weg ist: Video freigeben
                    for (String k : new ArrayList<>(KANAELE.keySet())) {
                        if (l.stream().noneMatch(x -> x.name().equalsIgnoreCase(k))) {
                            VideoKanal v = KANAELE.remove(k);
                            if (v != null) {
                                v.schliessen();
                            }
                            DEKODIERER.remove(k);
                        }
                    }
                }
            }
            case "gruppenanruf_ende" -> {
                String grund = Relay.str(o, "grund");
                if ("vorbei".equals(grund)) {
                    LAUFEND.values().removeIf(l -> l.id().equals(rid));
                }
                if (rid != null && rid.equals(id) && aktiv() && !"verlassen".equals(grund)) {
                    beenden(switch (grund == null ? "" : grund) {
                        case "voll" -> "Der Anruf ist voll (höchstens 8).";
                        case "besetzt" -> "Du bist schon in einem Anruf.";
                        case "vorbei" -> zustand == Zustand.KLINGELT ? "Verpasster Gruppenanruf" : "Anruf beendet.";
                        default -> "Anruf beendet.";
                    });
                }
            }
            default -> {
            }
        }
    }

    /** Wer kam dazu, wer ist weg? Direkt verbinden dürfen sich nur Freunde, alle anderen laufen über den Server. */
    private static void abgleichen() {
        Gespraech g = gespraech;
        if (g == null) {
            return;
        }
        List<Teilnehmer> da = andere();
        for (Teilnehmer t : da) {
            if (t.kann() >= 8) {
                g.dazu(t.name(), Relay.freund(t.name()) != null);
            }
        }
        for (String n : g.dabei()) {
            if (da.stream().noneMatch(t -> t.name().equalsIgnoreCase(n) && t.kann() >= 8)) {
                g.weg(n);
                AnrufBild b = BILDER.remove(n.toLowerCase(Locale.ROOT));
                if (b != null) {
                    b.schliessen();
                }
            }
        }
        ALTE_STIMMEN.keySet().removeIf(n -> da.stream().noneMatch(t -> t.name().equalsIgnoreCase(n)));
    }

    /** Jeden Client-Tick: Klingeln, Zeitlimit fürs Klingeln, Verbindung. */
    public static void tick() {
        if (zustand != Zustand.KEINER && !Relay.angemeldet()) {
            beenden("Verbindung zum Server verloren.");
            return;
        }
        if (zustand == Zustand.KLINGELT) {
            if (System.currentTimeMillis() - klingeltSeit > 45_000) {
                eintragen(false);
                zustand = Zustand.KEINER;
                meldung = "Verpasster Gruppenanruf";
                return;
            }
            if (klingelTakt++ % 40 == 0 && !Mitteilungen.nichtStoeren()) {
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.35f, 0.8f));
            }
        }
    }

    /** Mikrofon-/Lautsprecherfehler für die Anzeige. */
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
