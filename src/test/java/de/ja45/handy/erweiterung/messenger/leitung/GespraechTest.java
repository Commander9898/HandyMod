package de.ja45.handy.erweiterung.messenger.leitung;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.net.DatagramPacket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Zwei (oder drei) Gesprächspartner auf einem PC, dazwischen ein nachgestelltes gutes, schlechtes oder gesperrtes Netz. */
class GespraechTest {
    private ScheduledExecutorService netz;

    @BeforeEach
    void vorher() {
        netz = Executors.newScheduledThreadPool(2);
        Strecke.testLokal = true;
        Strecke.testBlockiert = false;
        Strecke.testStoerung = null;
    }

    @AfterEach
    void nachher() {
        netz.shutdownNow();
        Strecke.testLokal = false;
        Strecke.testBlockiert = false;
        Strecke.testStoerung = null;
    }

    /** Der Messenger-Server: reicht alles mit etwas Verzögerung weiter. */
    private final class Server {
        final Map<String, Gespraech> leute = new HashMap<>();
        final ScheduledExecutorService eins = Executors.newSingleThreadScheduledExecutor();
        long bilder;
        long bytes;

        Gespraech anmelden(String ich) {
            Gespraech g = new Gespraech("anruf1", Stufen.AUTO, true, new Gespraech.Draht() {
                @Override
                public void signal(String an, JsonObject d) {
                    eins.schedule(() -> leute.get(an).signal(ich, d), 25, TimeUnit.MILLISECONDS);
                }

                @Override
                public boolean binaer(List<String> an, byte[] p, boolean bild) {
                    if (bild) {
                        bilder++;
                    }
                    bytes += p.length;
                    for (String a : an) {
                        eins.schedule(() -> leute.get(a).binaer(ich, p), 40, TimeUnit.MILLISECONDS);
                    }
                    return true;
                }

                @Override
                public int wartend() {
                    return 0;
                }
            });
            g.spielFps(120);
            leute.put(ich, g);
            return g;
        }
    }

    /** Leitung mit fester Bandbreite, Laufzeit, Schwankung und Verlust (je Richtung). */
    private Strecke.Stoerung leitung(double kbit, int ms, int schwankung, double verlust) {
        Map<Integer, Long> frei = new HashMap<>();
        Random z = new Random(3);
        return (p, echt) -> {
            byte[] d = java.util.Arrays.copyOf(p.getData(), p.getLength());
            var an = p.getSocketAddress();
            int port = p.getPort();
            long nun = System.nanoTime();
            long raus;
            synchronized (frei) {
                long f = Math.max(nun, frei.getOrDefault(port, 0L)) + (long) (d.length * 8 / kbit * 1e6);
                if (f - nun > 250_000_000L || z.nextDouble() < verlust) {
                    return; // Warteschlange im Router voll oder Funkloch
                }
                frei.put(port, f);
                raus = f + ms * 1_000_000L + (schwankung == 0 ? 0 : z.nextInt(schwankung * 1_000_000));
            }
            netz.schedule(() -> echt.los(new DatagramPacket(d, d.length, an)), raus - nun, TimeUnit.NANOSECONDS);
        };
    }

    private static byte[] bild(int i, int W, int H) {
        byte[] d = new byte[W * H * 4];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int a = (x + i * 3) / 8;
                int b = (y + i) / 8;
                int h = (a * 7919 ^ b * 104729) & 63;
                int o = (y * W + x) * 4;
                boolean kopf = x > W / 3 && x < W * 2 / 3 && y > H / 3 && y < H * 3 / 5;
                d[o] = (byte) (kopf ? 200 : 80 + h);
                d[o + 1] = (byte) (kopf ? 150 : 120 + h);
                d[o + 2] = (byte) (kopf ? 110 : 50 + h);
            }
        }
        return d;
    }

    /** Bildschirm teilen: mitten im Gespräch ins Querformat und zurück. */
    @Test
    void bildschirmImQuerformat() throws Exception {
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        a.dazu("Bo", true);
        b.dazu("Alex", true);
        filmen(a, b, "Alex", 2);
        assertFalse(b.zeigtQuer("Alex"));
        a.quer(true);
        Ergebnis e = filmen(a, b, "Alex", 4);
        System.out.println("quer: " + e + " " + a.wahlB() + "x" + a.wahlH());
        assertTrue(a.wahlB() > a.wahlH());
        assertTrue(b.zeigtQuer("Alex"));
        assertTrue(e.hoehe >= 288 && e.hoehe <= 720, "Höhe " + e.hoehe);
        assertTrue(e.gezeigt > 40, "nur " + e.gezeigt + " Bilder");
        a.quer(false);
        filmen(a, b, "Alex", 1);
        assertFalse(b.zeigtQuer("Alex"));
        a.stopp();
        b.stopp();
        String t = a.protokoll().text();
        assertTrue(t.contains("Bildschirm teilen an") && t.contains("jetzt direkt verbunden"), t);
        assertFalse(t.contains("Bo") || t.contains("127.0.0.1") || t.matches("(?s).*\\d+\\.\\d+\\.\\d+\\.\\d+.*"), "Name oder Adresse im Protokoll:\n" + t);
    }

    /** Datenbremse des Servers: erst kleines Bild, dann keins mehr – direkt geht es immer. */
    @Test
    void datenbremseDesServers() throws Exception {
        Strecke.testBlockiert = true;
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        a.serverStufe(1);
        a.dazu("Bo", true);
        b.dazu("Alex", true);
        filmen(a, b, "Alex", 2);
        long vorher = s.bytes;
        Ergebnis e = filmen(a, b, "Alex", 4);
        long kbit = (s.bytes - vorher) * 8 / 4000;
        System.out.println("sparsam: " + e + " " + kbit + " kbit/s " + a.wahl());
        assertTrue(kbit < 330, kbit + " kbit/s über den Server");
        assertTrue(e.gezeigt > 30, "nur " + e.gezeigt + " Bilder");
        assertTrue(a.bildMoeglich());
        a.serverStufe(2);
        assertFalse(a.bildMoeglich());
        assertEquals(0, a.kameraFps());
        Thread.sleep(200);
        long bilder = s.bilder;
        a.kamerabild(bild(0, 288, 512), 288, 512, Strecke.jetzt());
        Thread.sleep(300);
        assertEquals(bilder, s.bilder, "trotz Bremse ein Bild über den Server");
        Strecke.testBlockiert = false;
        e = filmen(a, b, "Alex", 5);
        assertTrue(a.direkt("Bo"));
        assertTrue(e.gezeigt > 15, "direkt nur " + e.gezeigt + " Bilder");
        a.stopp();
        b.stopp();
    }

    /** Handy beim anderen zu: nur noch das kleinste Bild, beim Öffnen gleich wieder groß. */
    @Test
    void niemandSchautHin() throws Exception {
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        a.dazu("Bo", true);
        b.dazu("Alex", true);
        b.gezeigt("Alex", 1280);
        Ergebnis e = filmen(a, b, "Alex", 2.5);
        assertTrue(e.hoehe >= 512, "Höhe " + e.hoehe);
        e = filmen(a, b, "Alex", 2.5);
        assertEquals(256, e.hoehe);
        b.gezeigt("Alex", 1280);
        b.gezeigt("Alex", 200); // zusätzlich klein zu sehen: das große zählt
        e = filmen(a, b, "Alex", 1.5);
        assertTrue(e.hoehe >= 512, "nach dem Öffnen nur " + e.hoehe);
        a.stopp();
        b.stopp();
    }

    @Test
    void langesProtokollBehaeltAnfangUndEnde() {
        Protokoll p = new Protokoll();
        for (int i = 0; i < 1000; i++) {
            p.zeile("Zeile " + i);
        }
        String t = p.text();
        assertTrue(t.contains("Zeile 0\n") && t.contains("Zeile 999\n") && t.contains("Zeilen weggelassen"));
        assertTrue(t.lines().count() < 270);
    }

    private record Ergebnis(int gezeigt, int fpsAmEnde, int hoehe, int laengstePause) {
    }

    /** {@code von} filmt {@code sek} Sekunden lang, {@code an} schaut zu. */
    private static Ergebnis filmen(Gespraech von, Gespraech an, String name, double sek) throws InterruptedException {
        Map<Integer, byte[][]> vorrat = new HashMap<>();
        von.quelle(720);
        int gezeigt = 0;
        int hoehe = 0;
        long letztes = Strecke.jetzt();
        int pause = 0;
        long ende = Strecke.jetzt() + (long) (sek * 1000);
        long naechstes = Strecke.jetzt();
        int i = 0;
        while (Strecke.jetzt() < ende) {
            long nun = Strecke.jetzt();
            if (nun >= naechstes) {
                naechstes += 1000 / Math.max(5, Math.min(30, von.kameraFps()));
                int k = i++ % 46;
                int wb = von.wahlB();
                int wh = von.wahlH();
                byte[][] v = vorrat.computeIfAbsent(wb * 10_000 + wh, x -> new byte[24][]);
                int n = k < 24 ? k : 46 - k;
                if (v[n] == null) {
                    v[n] = bild(n, wb, wh);
                }
                von.kamerabild(v[n].clone(), wb, wh, nun);
            }
            BildPuffer p = an.bilder(name);
            BildPuffer.Bild b = p == null ? null : p.neues();
            if (b != null) {
                gezeigt++;
                hoehe = b.h;
                if (gezeigt > 1) {
                    pause = Math.max(pause, (int) (nun - letztes));
                }
                letztes = nun;
                p.zurueck(b);
            }
            Thread.sleep(2);
        }
        return new Ergebnis(gezeigt, an.bilder(name).fps(), hoehe, pause);
    }

    @Test
    void verbindetSichDirektUndZeigtFluessigesVideo() throws Exception {
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        a.dazu("Bo", true);
        b.dazu("Alex", true);
        Ergebnis e = filmen(a, b, "Alex", 6);
        System.out.println("gut: " + e + " kbit " + a.kbit("Bo") + " rtt " + a.rtt("Bo") + " " + a.wahl() + " voll " + a.vollbilder() + " verworfen " + a.bilderVerworfen() + " ms/MP " + Math.round(a.msJeMio()));
        assertTrue(a.direkt("Bo"), "keine Direktverbindung");
        assertTrue(b.direkt("Alex"));
        assertTrue(e.gezeigt > 45, "nur " + e.gezeigt + " Bilder");
        assertTrue(e.hoehe >= 512, "nur " + e.hoehe + " Zeilen");
        a.stopp();
        b.stopp();
    }

    @Test
    void verlustUndSchwankungWerdenAusgeglichen() throws Exception {
        Strecke.testStoerung = leitung(6000, 20, 12, 0.03);
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        a.dazu("Bo", true);
        b.dazu("Alex", true);
        filmen(a, b, "Alex", 2);
        Ergebnis e = filmen(a, b, "Alex", 6);
        System.out.println("Verlust 3 %: " + e + " kbit " + a.kbit("Bo") + " rtt " + a.rtt("Bo") + " verlust " + a.verlust("Bo") + " " + a.wahl() + " voll " + a.vollbilder() + " verworfen " + a.bilderVerworfen() + " ms/MP " + Math.round(a.msJeMio()));
        assertTrue(a.direkt("Bo"));
        assertTrue(e.gezeigt > 45, "nur " + e.gezeigt + " Bilder");
        assertTrue(e.laengstePause < 900, "Bild stand " + e.laengstePause + " ms");
        a.stopp();
        b.stopp();
    }

    @Test
    void schmaleLeitungWirdNichtUeberfahren() throws Exception {
        Strecke.testStoerung = leitung(700, 25, 5, 0);
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        a.dazu("Bo", true);
        b.dazu("Alex", true);
        filmen(a, b, "Alex", 4);
        Ergebnis e = filmen(a, b, "Alex", 7);
        System.out.println("700 kbit/s: " + e + " kbit " + a.kbit("Bo") + " rtt " + a.rtt("Bo") + " " + a.wahl() + " voll " + a.vollbilder() + " verworfen " + a.bilderVerworfen() + " ms/MP " + Math.round(a.msJeMio()));
        assertTrue(a.kbit("Bo") < 900, "Rate " + a.kbit("Bo"));
        assertTrue(e.gezeigt > 45, "nur " + e.gezeigt + " Bilder");
        a.stopp();
        b.stopp();
    }

    @Test
    void ohneDirektenWegGehtEsUeberDenServer() throws Exception {
        Strecke.testBlockiert = true;
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        a.dazu("Bo", true);
        b.dazu("Alex", true);
        Ergebnis e = filmen(a, b, "Alex", 5);
        System.out.println("Server: " + e + " kbit " + a.kbit("Bo") + " " + a.wahl() + " " + s.bytes * 8 / 5000 + " kbit/s");
        assertFalse(a.direkt("Bo"));
        assertTrue(s.bilder > 30);
        assertTrue(e.gezeigt > 40, "nur " + e.gezeigt + " Bilder");
        assertTrue(s.bytes * 8 / 5000 < 1200, "zu viel über den Server");
        a.stopp();
        b.stopp();
    }

    @Test
    void faelltDerDirekteWegAusUebernimmtDerServer() throws Exception {
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        a.dazu("Bo", true);
        b.dazu("Alex", true);
        filmen(a, b, "Alex", 2);
        assertTrue(a.direkt("Bo"));
        Strecke.testBlockiert = true;
        filmen(a, b, "Alex", 4);
        assertFalse(a.direkt("Bo"));
        Ergebnis e = filmen(a, b, "Alex", 3);
        assertTrue(e.gezeigt > 20, "nach dem Ausfall nur " + e.gezeigt + " Bilder");
        Strecke.testBlockiert = false;
        filmen(a, b, "Alex", 3);
        assertTrue(a.direkt("Bo"), "kommt nicht zurück auf den direkten Weg");
        a.stopp();
        b.stopp();
    }

    @Test
    void nurEineRichtungFaelltAus() throws Exception {
        java.util.concurrent.atomic.AtomicInteger gesperrt = new java.util.concurrent.atomic.AtomicInteger(-1);
        Map<Integer, Integer> ziele = new java.util.concurrent.ConcurrentHashMap<>();
        Strecke.testStoerung = (p, echt) -> {
            ziele.merge(p.getPort(), 1, Integer::sum);
            if (p.getPort() != gesperrt.get()) {
                echt.los(p);
            }
        };
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        a.dazu("Bo", true);
        b.dazu("Alex", true);
        filmen(a, b, "Alex", 2);
        assertTrue(a.direkt("Bo"));
        // Alex filmt, also gehen die meisten Pakete an Bo: genau diese Richtung sperren
        gesperrt.set(ziele.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey());
        filmen(a, b, "Alex", 4.5);
        assertFalse(a.direkt("Bo"), "Alex merkt nicht, dass nichts mehr ankommt");
        Ergebnis e = filmen(a, b, "Alex", 2.5);
        assertTrue(e.gezeigt > 15, "nur " + e.gezeigt + " Bilder");
        a.stopp();
        b.stopp();
    }

    @Test
    void werDirektAusschaltetVerraetKeineAdresse() throws Exception {
        Server s = new Server();
        int[] signale = new int[1];
        Gespraech a = new Gespraech("x", Stufen.AUTO, false, new Gespraech.Draht() {
            @Override
            public void signal(String an, JsonObject d) {
                signale[0]++;
            }

            @Override
            public boolean binaer(List<String> an, byte[] p, boolean bild) {
                return true;
            }

            @Override
            public int wartend() {
                return 0;
            }
        });
        a.dazu("Bo", true);
        Thread.sleep(600);
        assertEquals(0, signale[0]);
        a.stopp();
    }

    @Test
    void tonKommtTrotzVerlustVollstaendigAn() throws Exception {
        Strecke.testStoerung = leitung(4000, 15, 10, 0.05);
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        a.dazu("Bo", true);
        b.dazu("Alex", true);
        Thread.sleep(900);
        assertTrue(a.direkt("Bo"));
        int da = 0;
        double kraft = 0;
        long naechster = System.nanoTime();
        for (int i = 0; i < 250; i++) {
            short[] ton = new short[960];
            for (int k = 0; k < 960; k++) {
                ton[k] = (short) (8000 * Math.sin((i * 960 + k) * 2 * Math.PI * 440 / 48000));
            }
            a.mikrofon(ton);
            short[] o = b.ton("Alex").naechster();
            if (o != null) {
                da++;
                kraft += TonPuffer.pegel(o);
            }
            naechster += 20_000_000;
            long w = naechster - System.nanoTime();
            if (w > 0) {
                Thread.sleep(w / 1_000_000);
            }
        }
        System.out.println("Ton: " + da + " Blöcke, Pegel " + kraft / da + ", Vorrat " + b.ton("Alex").vorrat());
        assertTrue(da > 225, "nur " + da + " von 250 Blöcken");
        assertTrue(kraft / da > 0.55, "zu leise: " + kraft / da);
        a.stopp();
        b.stopp();
    }

    @Test
    void dreiLeuteGemischt() throws Exception {
        Server s = new Server();
        Gespraech a = s.anmelden("Alex");
        Gespraech b = s.anmelden("Bo");
        Gespraech c = s.anmelden("Cy");
        a.dazu("Bo", true);
        a.dazu("Cy", false); // kein Freund: über den Server
        b.dazu("Alex", true);
        b.dazu("Cy", false);
        c.dazu("Alex", false);
        c.dazu("Bo", false);
        Ergebnis e = filmen(a, b, "Alex", 4);
        assertTrue(a.direkt("Bo"));
        assertFalse(a.direkt("Cy"));
        assertTrue(e.gezeigt > 20, "Bo sah " + e.gezeigt);
        assertNotNull(c.bilder("Alex").neues(), "Cy sieht nichts");
        a.weg("Bo");
        assertNull(a.bilder("Bo"));
        a.stopp();
        b.stopp();
        c.stopp();
    }
}
