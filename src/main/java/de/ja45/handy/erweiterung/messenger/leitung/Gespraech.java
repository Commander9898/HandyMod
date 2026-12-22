package de.ja45.handy.erweiterung.messenger.leitung;

import com.google.gson.JsonObject;
import de.ja45.handy.erweiterung.messenger.film.Dekodierer;
import de.ja45.handy.erweiterung.messenger.film.Kodierer;
import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Bild und Ton eines laufenden Anrufs mit einem oder mehreren anderen: kodiert Kamera und Mikrofon einmal und schickt
 * sie auf dem jeweils besten Weg an jeden; was ankommt, wird zu fertigen Bildern und Tonblöcken.
 *
 * Weiß nichts von Minecraft und vom Messenger-Protokoll (dafür ist {@link Draht} da) und lässt sich so auch ohne Spiel
 * testen.
 */
public final class Gespraech {
    /** Verbindung zum Messenger-Server. */
    public interface Draht {
        void signal(String an, JsonObject d);

        /** Paket an diese Teilnehmer; false = gerade kein Platz (nur bei {@code bild}). */
        boolean binaer(List<String> an, byte[] paket, boolean bild);

        /** Bytes, die noch auf dem Weg zum Server warten. */
        int wartend();
    }

    private final class Partner {
        final String name;
        final Strecke strecke;
        final TonPuffer ton;
        final BildPuffer bilder = new BildPuffer();
        final Dekodierer dekodierer = new Dekodierer();
        final ArrayBlockingQueue<Object[]> schlange = new ArrayBlockingQueue<>(12);
        volatile boolean ueberfordert;
        volatile long ueberfordertBis;
        volatile int wunsch = 5;
        volatile int breite;
        volatile int hoehe;
        double dekMs;
        volatile boolean da = true;

        Partner(String name, boolean direkt) {
            this.name = name;
            ton = new TonPuffer(direkt ? 3 : 5);
            strecke = new Strecke(id, direkt, Stufen.max(modus, true), Stufen.max(modus, false), new Strecke.Server() {
                @Override
                public void signal(JsonObject d) {
                    draht.signal(name, d);
                }

                @Override
                public void senden(byte[] paket) {
                    draht.binaer(List.of(name), paket, false);
                }
            }, new Strecke.Hoerer() {
                @Override
                public void bild(byte[] daten, long zeit) {
                    if (!schlange.offer(new Object[] {daten, zeit})) {
                        // PC kommt nicht hinterher: alles verwerfen und mit kleineren Bildern neu ansetzen
                        schlange.clear();
                        ueberfordertBis = Strecke.jetzt() + 15_000;
                        strecke().bildKaputt();
                    }
                }

                @Override
                public void ton(int nr, byte[] opus) {
                    ton.opus(nr, opus);
                }

                @Override
                public void vollbild() {
                    vollbildNoetig = true;
                }
            });
            Thread t = new Thread(this::dekodieren, "HandyMod-Anruf-Bild");
            t.setDaemon(true);
            t.start();
        }

        Strecke strecke() {
            return strecke;
        }

        private void dekodieren() {
            while (da) {
                try {
                    Object[] o = schlange.poll(200, TimeUnit.MILLISECONDS);
                    if (o == null) {
                        continue;
                    }
                    long t0 = System.nanoTime();
                    if (!dekodierer.bild((byte[]) o[0])) {
                        strecke.bildKaputt();
                        continue;
                    }
                    if (schlange.size() < 3) { // beim Aufholen nur rechnen, nicht zeigen
                        BildPuffer.Bild b = bilder.leeres(dekodierer.breite() * dekodierer.hoehe());
                        b.b = dekodierer.breite();
                        b.h = dekodierer.hoehe();
                        dekodierer.abgr(b.px);
                        bilder.rein(b, (Long) o[1], Strecke.jetzt());
                    }
                    breite = dekodierer.breite();
                    hoehe = dekodierer.hoehe();
                    dekMs = dekMs * 0.9 + (System.nanoTime() - t0) / 1e6 * 0.1;
                    int fps = Math.max(10, bilder.fps());
                    if (dekMs > 1000.0 / fps * 0.85) {
                        ueberfordertBis = Strecke.jetzt() + 10_000;
                    }
                    int w = wunsch;
                    if (Strecke.jetzt() < ueberfordertBis) {
                        w = Math.min(w, Math.max(2, stufeVon(hoehe) - (ueberfordert ? 0 : 1)));
                        ueberfordert = true;
                    } else {
                        ueberfordert = false;
                    }
                    strecke.meinWunsch(w);
                } catch (InterruptedException e) {
                    return;
                } catch (RuntimeException e) {
                    strecke.bildKaputt();
                }
            }
        }

        void stopp() {
            da = false;
            strecke.stopp();
        }
    }

    private static int stufeVon(int hoehe) {
        for (int i = 0; i < 5; i++) {
            if (Stufen.GROESSE[i][1] >= hoehe) {
                return i + 1;
            }
        }
        return 5;
    }

    private final String id;
    private final Draht draht;
    private volatile int modus;
    private final boolean direktErlaubt;
    private final Map<String, Partner> partner = new ConcurrentHashMap<>();
    /** Verbindungsdaten von jemandem, den der Server uns noch nicht vorgestellt hat. */
    private final Map<String, List<JsonObject>> frueh = new ConcurrentHashMap<>();
    private volatile boolean laeuft = true;

    // Kamera
    private final Object kameraSchloss = new Object();
    private byte[] roh;
    private int rohB;
    private int rohH;
    private long rohZeit;
    private boolean rohNeu;
    private volatile int quelleB = 720;
    private volatile boolean vollbildNoetig = true;
    private volatile Stufen.Wahl wahl = new Stufen.Wahl(2, 30);
    private long wahlHoch;
    private volatile double msJeMio;
    private volatile int spielFps;
    private volatile long bilderGesendet;
    private volatile long bilderVerworfen;
    private volatile long vollbilder;

    // Mikrofon
    private OpusEncoder opus;
    private int tonNr;
    private byte[] tonVorher;
    private final List<byte[]> fuerServer = new ArrayList<>();
    private int fuerServerNr;

    public Gespraech(String id, int modus, boolean direktErlaubt, Draht draht) {
        this.id = id;
        this.modus = modus;
        this.direktErlaubt = direktErlaubt;
        this.draht = draht;
        Thread t = new Thread(this::kameraSchleife, "HandyMod-Anruf-Kamera");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        t.start();
    }

    private static String k(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------ Teilnehmer

    /** Jemand ist dabei. {@code direkt}: darf er sich direkt mit dir verbinden (er sieht dann deine IP-Adresse)? */
    public void dazu(String name, boolean direkt) {
        if (!laeuft || partner.containsKey(k(name))) {
            return;
        }
        Partner p = new Partner(name, direkt && direktErlaubt);
        partner.put(k(name), p);
        p.strecke.start();
        vollbildNoetig = true;
        List<JsonObject> l = frueh.remove(k(name));
        if (l != null) {
            l.forEach(p.strecke::signal);
        }
    }

    public void weg(String name) {
        Partner p = partner.remove(k(name));
        if (p != null) {
            p.stopp();
        }
    }

    public Collection<String> dabei() {
        List<String> l = new ArrayList<>();
        partner.values().forEach(p -> l.add(p.name));
        return l;
    }

    public void stopp() {
        laeuft = false;
        synchronized (kameraSchloss) {
            kameraSchloss.notifyAll();
        }
        partner.values().forEach(Partner::stopp);
        partner.clear();
    }

    // ------------------------------------------------------------------ Vom Server

    public void signal(String von, JsonObject d) {
        Partner p = partner.get(k(von));
        if (p != null) {
            p.strecke.signal(d);
        } else if (frueh.size() < 16) {
            List<JsonObject> l = frueh.computeIfAbsent(k(von), x -> new ArrayList<>());
            if (l.size() < 8) {
                l.add(d);
            }
        }
    }

    public void binaer(String von, byte[] paket) {
        Partner p = partner.get(k(von));
        if (p != null) {
            p.strecke.vomServer(paket);
        }
    }

    /** Ton von jemandem mit alter Mod-Version (48 kHz, schon entpackt). */
    public void alterTon(TonPuffer ziel, short[] s) {
        for (int i = 0; i + TonPuffer.BLOCK <= s.length; i += TonPuffer.BLOCK) {
            ziel.pcm(Arrays.copyOfRange(s, i, i + TonPuffer.BLOCK));
        }
    }

    // ------------------------------------------------------------------ Kamera

    /** Wie viele Kamerabilder pro Sekunde gerade gebraucht werden. */
    public int kameraFps() {
        return partner.isEmpty() ? 0 : wahl.fps();
    }

    public Stufen.Wahl wahl() {
        return wahl;
    }

    public void spielFps(int fps) {
        spielFps = fps;
    }

    public void modus(int m) {
        modus = m;
    }

    /**
     * Neues Kamerabild (RGBA, unterste Zeile zuerst). Das Feld gehört ab jetzt dem Gespräch; zurück kommt eines, das
     * wiederbenutzt werden darf (oder null).
     */
    public byte[] kamerabild(byte[] rgba, int b, int h, long zeit) {
        synchronized (kameraSchloss) {
            byte[] alt = rohNeu ? roh : null;
            if (rohNeu) {
                bilderVerworfen++;
            }
            roh = rgba;
            rohB = b;
            rohH = h;
            rohZeit = zeit;
            rohNeu = true;
            if (!passend(b, h)) {
                quelleB = b;
            }
            kameraSchloss.notifyAll();
            return alt;
        }
    }

    /** Echte Breite der Kamera in Pixeln, wenn die Bilder schon auf {@link #wahl()} verkleinert ankommen. */
    public void quelle(int breite) {
        quelleB = breite;
    }

    private static boolean passend(int b, int h) {
        for (int[] g : Stufen.GROESSE) {
            if (g[0] == b && g[1] == h) {
                return true;
            }
        }
        return false;
    }

    private void kameraSchleife() {
        Kodierer kod = new Kodierer();
        int nr = 0;
        while (laeuft) {
            byte[] q;
            int b;
            int h;
            long zeit;
            synchronized (kameraSchloss) {
                while (laeuft && !rohNeu) {
                    try {
                        kameraSchloss.wait(500);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                if (!laeuft) {
                    return;
                }
                q = roh;
                b = rohB;
                h = rohH;
                zeit = rohZeit;
                rohNeu = false;
            }
            try {
                List<Partner> direkte = new ArrayList<>();
                List<Partner> andere = new ArrayList<>();
                int kbit = Integer.MAX_VALUE;
                int wunsch = 1;
                boolean stau = false;
                for (Partner p : partner.values()) {
                    if (p.strecke.direkt()) {
                        direkte.add(p);
                        stau |= p.strecke.stau();
                    } else {
                        andere.add(p);
                    }
                    kbit = Math.min(kbit, p.strecke.kbit());
                    wunsch = Math.max(wunsch, p.strecke.wunsch());
                }
                if (direkte.isEmpty() && andere.isEmpty()) {
                    continue;
                }
                if (!andere.isEmpty() && draht.wartend() > Math.max(12_000, kbit * 25)) {
                    stau = true;
                    andere.forEach(p -> p.strecke.rueckstau());
                }
                if (stau) {
                    bilderVerworfen++;
                    continue;
                }
                Stufen.Wahl w = waehlen(kbit, wunsch);
                boolean voll = vollbildNoetig;
                vollbildNoetig = false;
                long t0 = System.nanoTime();
                boolean schon = passend(b, h); // neue Größe gilt dann ab der nächsten Aufnahme
                int zb = schon ? b : w.breite();
                int zh = schon ? h : w.hoehe();
                byte[] d = kod.bild(q, b, h, zb, zh, voll, (int) (kbit * 1000L * 0.92 / w.fps()));
                double ms = (System.nanoTime() - t0) / 1e6 / (zb * zh / 1e6);
                msJeMio = msJeMio == 0 ? ms * 0.5 : msJeMio * 0.95 + ms * 0.05;
                boolean istVoll = Dekodierer.vollbild(d);
                if (istVoll) {
                    vollbilder++;
                }
                for (Partner p : direkte) {
                    p.strecke.bild(d, nr, istVoll, zeit);
                }
                if (!andere.isEmpty()) {
                    List<String> an = new ArrayList<>();
                    andere.forEach(p -> an.add(p.name));
                    if (draht.binaer(an, Strecke.bildPaket(d, nr, istVoll, zeit), true)) {
                        andere.forEach(p -> p.strecke.serverGesendet(d.length));
                    } else {
                        vollbildNoetig = true;
                    }
                }
                nr = nr + 1 & 0xFFFF;
                bilderGesendet++;
            } catch (RuntimeException e) {
                vollbildNoetig = true;
            }
        }
    }

    private Stufen.Wahl waehlen(int kbit, int wunsch) {
        long jetzt = Strecke.jetzt();
        Stufen.Wahl alt = wahl;
        Stufen.Wahl neu = Stufen.waehlen(modus, kbit, msJeMio, quelleB, wunsch, spielFps, alt);
        if (neu.stufe() > alt.stufe() || neu.stufe() == alt.stufe() && neu.fps() > alt.fps()) {
            // Größer erst, wenn es zwei Sekunden lang gereicht hat (jeder Wechsel kostet ein Vollbild)
            if (wahlHoch == 0) {
                wahlHoch = jetzt;
            }
            if (jetzt - wahlHoch < (bilderGesendet < 60 ? 500 : 2000)) {
                return alt;
            }
        }
        wahlHoch = 0;
        wahl = neu;
        return neu;
    }

    // ------------------------------------------------------------------ Mikrofon

    /** 20 ms vom Mikrofon (48 kHz); null = stumm. */
    public synchronized void mikrofon(short[] s) {
        if (s == null || partner.isEmpty()) {
            tonVorher = null;
            fuerServer.clear();
            return;
        }
        byte[] d;
        try {
            if (opus == null) {
                opus = new OpusEncoder(48000, 1, OpusApplication.OPUS_APPLICATION_VOIP);
                opus.setBitrate(40_000);
                opus.setComplexity(6);
                opus.setUseVBR(true);
            }
            byte[] puffer = new byte[1275];
            int n = opus.encode(s, 0, TonPuffer.BLOCK, puffer, 0, puffer.length);
            d = Arrays.copyOf(puffer, n);
        } catch (OpusException | RuntimeException e) {
            return;
        }
        byte[] direktPaket = null;
        List<String> an = new ArrayList<>();
        for (Partner p : partner.values()) {
            if (p.strecke.direkt()) {
                if (direktPaket == null) {
                    // Der vorige Block fährt zur Sicherheit nochmal mit: ein verlorenes Paket hört man so nicht
                    direktPaket = tonVorher == null ? Strecke.tonPaket(tonNr, List.of(d)) : Strecke.tonPaket(tonNr - 1 & 0xFFFF, List.of(tonVorher, d));
                }
                p.strecke.ton(direktPaket);
            } else {
                an.add(p.name);
            }
        }
        if (fuerServer.isEmpty()) {
            fuerServerNr = tonNr;
        }
        fuerServer.add(d);
        if (fuerServer.size() >= 3) {
            if (!an.isEmpty()) {
                draht.binaer(an, Strecke.tonPaket(fuerServerNr, fuerServer), false);
            }
            fuerServer.clear();
        }
        tonVorher = d;
        tonNr = tonNr + 1 & 0xFFFF;
    }

    /** Ton dieses Teilnehmers (zum Mischen) oder null. */
    public TonPuffer ton(String name) {
        Partner p = partner.get(k(name));
        return p == null ? null : p.ton;
    }

    // ------------------------------------------------------------------ Auskunft

    public BildPuffer bilder(String name) {
        Partner p = partner.get(k(name));
        return p == null ? null : p.bilder;
    }

    /** So hoch (in echten Bildschirmpixeln) wird das Bild dieses Teilnehmers gerade gezeigt. */
    public void gezeigt(String name, int hoehe) {
        Partner p = partner.get(k(name));
        if (p != null) {
            p.wunsch = Stufen.fuerHoehe(hoehe);
        }
    }

    public boolean kennt(String name) {
        return partner.containsKey(k(name));
    }

    public boolean direkt(String name) {
        Partner p = partner.get(k(name));
        return p != null && p.strecke.direkt();
    }

    public int rtt(String name) {
        Partner p = partner.get(k(name));
        return p == null ? 0 : p.strecke.rtt();
    }

    public int kbit(String name) {
        Partner p = partner.get(k(name));
        return p == null ? 0 : p.strecke.kbit();
    }

    public int verlust(String name) {
        Partner p = partner.get(k(name));
        return p == null ? 0 : p.strecke.verlust();
    }

    /** Höhe des zuletzt empfangenen Bildes. */
    public int bildHoehe(String name) {
        Partner p = partner.get(k(name));
        return p == null ? 0 : p.hoehe;
    }

    public long bilderGesendet() {
        return bilderGesendet;
    }

    /** Wie oft ein ganzes Bild nötig war (Start, Größenwechsel, Verlust). */
    public long vollbilder() {
        return vollbilder;
    }

    /** Rechenzeit fürs Kodieren je Million Pixel in ms. */
    public double msJeMio() {
        return msJeMio;
    }

    public long bilderVerworfen() {
        return bilderVerworfen;
    }

    public long bytesEmpfangen() {
        long s = 0;
        for (Partner p : partner.values()) {
            s += p.strecke.empfangen();
        }
        return s;
    }

    public long bytesGesendet() {
        long s = 0;
        for (Partner p : partner.values()) {
            s += p.strecke.gesendet();
        }
        return s;
    }
}
