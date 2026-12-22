package de.ja45.handy.erweiterung.messenger.leitung;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.LockSupport;

/**
 * Bild und Ton zwischen dir und einem anderen. Am liebsten auf direktem Weg (UDP durch beide Router hindurch), sonst
 * über den Messenger-Server – gewechselt wird im laufenden Gespräch, ohne dass man etwas merkt.
 *
 * Aufbau eines Pakets: Art (1), Sendezeit in ms (4), Inhalt. Auf dem direkten Weg ist alles verschlüsselt.
 */
public final class Strecke {
    static final int BILD = 1;
    static final int TON = 2;
    static final int BERICHT = 3;
    static final int NACHFORDERN = 4;
    static final int VOLLBILD = 5;
    static final int PING = 6;
    static final int PONG = 7;
    /** So viele Nutzbytes je Paket passen überall durch (auch VPN und Mobilfunk). */
    static final int PAKET = 1130;
    private static final int KOPF = 5;
    private static final int BILDKOPF = KOPF + 2 + 2 + 2 + 1 + 4;

    /** Der Weg über den Messenger-Server. */
    public interface Server {
        /** Verbindungsdaten für die Direktverbindung an die Gegenstelle. */
        void signal(JsonObject d);

        /** Kleine Meldung (Bericht, Vollbild-Bitte) an die Gegenstelle. */
        void senden(byte[] paket);
    }

    public interface Hoerer {
        void bild(byte[] daten, long zeit);

        void ton(int nr, byte[] opus);

        /** Der andere braucht ein Vollbild. */
        void vollbild();
    }

    /** Für Tests: hierüber laufen alle UDP-Pakete (z. B. um Verlust und Verzögerung nachzustellen). */
    public interface Stoerung {
        void senden(DatagramPacket p, Senden echt);

        interface Senden {
            void los(DatagramPacket p);
        }
    }

    public static volatile Stoerung testStoerung;
    /** Für Tests: auch über 127.0.0.1 verbinden, ohne STUN. */
    public static volatile boolean testLokal;
    /** Für Tests: keine Direktverbindung zustande kommen lassen. */
    public static volatile boolean testBlockiert;

    private final Server server;
    private final Hoerer hoerer;
    private final Schluessel schluessel;
    private final DatagramSocket socket;
    private final byte[] stunKennung = new byte[12];
    private final Set<InetSocketAddress> eigene = Collections.synchronizedSet(new LinkedHashSet<>());
    private final Set<InetSocketAddress> fremde = Collections.synchronizedSet(new LinkedHashSet<>());
    private volatile InetSocketAddress ziel;
    private volatile int zielRtt = Integer.MAX_VALUE;
    private volatile long letztesDirekt;
    private volatile boolean laeuft = true;
    private final long beginn = jetzt();
    private long letzterPing;
    private long letzterStun;
    private int stunMal;

    // Senden
    private final Object sendeSchloss = new Object();
    private final ArrayDeque<byte[]> warteschlange = new ArrayDeque<>();
    private int wartendeBytes;
    private final Map<Integer, List<byte[]>> verlauf = new LinkedHashMap<>();
    private volatile Rate rate;
    private final Rate rateDirekt;
    private final Rate rateServer;
    private volatile long gesendetBytes;
    private long gesendetVorher;
    private long gesendetZeit = jetzt();
    private volatile double gesendetKbit;

    // Empfangen
    private final BildEmpfang bilder;
    private long hoechstePaketNr;
    private long pakete;
    private long paketeVorher;
    private long hoechsteVorher;
    private long bytesVorher;
    private volatile long empfangenBytes;
    private long letzterBericht;
    private long letzteSendezeit = -1;
    private long letzteAnkunft;
    private long stauSumme;
    private int stauAnzahl;
    private long basis = Long.MAX_VALUE;
    private long basisNeu = Long.MAX_VALUE;
    private long basisSeit;
    private volatile int rtt = 80;
    /** Höchste Bildstufe, die ich gerade gebrauchen kann bzw. die der andere gebrauchen kann. */
    private volatile int meinWunsch = 5;
    private volatile int seinWunsch = 5;
    private volatile int letzterVerlust;
    /** Mehr Bild als das (kbit/s) verträgt der Server gerade nicht, siehe {@link #serverGrenze}. */
    private volatile int serverGrenze = Integer.MAX_VALUE;

    // Fürs Protokoll
    private final Set<Integer> stunPorts = Collections.synchronizedSet(new LinkedHashSet<>());
    private volatile int pings;
    private volatile int pongs;
    /** Kommen Bild und Ton des anderen gerade über den Server? */
    private volatile boolean kamUeberServer = true;

    public Strecke(String anruf, boolean direktErlaubt, int maxDirekt, int maxServer, Server server, Hoerer hoerer) {
        this.server = server;
        this.hoerer = hoerer;
        rateDirekt = new Rate(Math.min(maxDirekt, 1800), 120, maxDirekt, 70);
        rateServer = new Rate(Math.min(maxServer, 600), 100, maxServer, 180);
        rate = rateServer;
        bilder = new BildEmpfang(new BildEmpfang.Ziel() {
            @Override
            public void bild(byte[] daten, long zeit) {
                hoerer.bild(daten, zeit);
            }

            @Override
            public void nachfordern(int nr, int[] fehlt) {
                ByteBuffer b = paket(NACHFORDERN, 2 + fehlt.length * 2).putShort((short) nr);
                for (int f : fehlt) {
                    b.putShort((short) f);
                }
                klein(b.array());
            }

            @Override
            public void vollbildBitte() {
                klein(paket(VOLLBILD, 0).array());
            }
        });
        Schluessel s = null;
        DatagramSocket so = null;
        if (direktErlaubt) {
            try {
                s = new Schluessel(anruf);
                so = new DatagramSocket();
                so.setSoTimeout(5);
                so.setReceiveBufferSize(1 << 20);
                so.setSendBufferSize(1 << 20);
            } catch (IOException | GeneralSecurityException | RuntimeException e) {
                s = null;
                if (so != null) {
                    so.close();
                    so = null;
                }
            }
        }
        schluessel = s;
        socket = so;
        new SecureRandom().nextBytes(stunKennung);
    }

    static long jetzt() {
        return System.nanoTime() / 1_000_000;
    }

    static ByteBuffer paket(int art, int laenge) {
        return ByteBuffer.allocate(KOPF + laenge).put((byte) art).putInt((int) jetzt());
    }

    // ------------------------------------------------------------------ Leben

    public void start() {
        if (socket != null) {
            eigeneAdressen();
            JsonObject d = new JsonObject();
            d.addProperty("schluessel", Base64.getEncoder().encodeToString(schluessel.oeffentlich()));
            d.add("wege", wege(eigene));
            server.signal(d);
            Thread s = new Thread(this::sendeSchleife, "HandyMod-Anruf-Senden");
            s.setDaemon(true);
            s.start();
        }
        Thread t = new Thread(this::schleife, "HandyMod-Anruf-Empfang");
        t.setDaemon(true);
        t.start();
    }

    public void stopp() {
        laeuft = false;
        synchronized (sendeSchloss) {
            sendeSchloss.notifyAll();
        }
        if (socket != null) {
            socket.close();
        }
    }

    private static JsonArray wege(Iterable<InetSocketAddress> l) {
        JsonArray a = new JsonArray();
        for (InetSocketAddress w : l) {
            a.add(w.getAddress().getHostAddress().replaceAll("%.*", "") + " " + w.getPort());
        }
        return a;
    }

    private void eigeneAdressen() {
        int port = socket.getLocalPort();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback() && !testLokal) {
                    continue;
                }
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    boolean v6 = a instanceof Inet6Address;
                    if (a.isLinkLocalAddress() || a.isMulticastAddress() || a.isAnyLocalAddress() || v6 && testLokal
                            || v6 && (a.getAddress()[0] & 0xFE) == 0xFC || eigene.size() >= 8) {
                        continue;
                    }
                    eigene.add(new InetSocketAddress(a, port));
                }
            }
        } catch (IOException | RuntimeException e) {
            // dann eben nur die Adresse vom STUN-Server
        }
    }

    /** Verbindungsdaten der Gegenstelle (über den Messenger-Server gekommen). */
    public void signal(JsonObject d) {
        if (socket == null) {
            return;
        }
        try {
            if (d.has("schluessel") && !schluessel.bereit()) {
                String k = d.get("schluessel").getAsString();
                if (k.length() < 200) {
                    schluessel.gegenueber(Base64.getDecoder().decode(k));
                }
            }
            if (d.has("wege")) {
                for (JsonElement e : d.getAsJsonArray("wege")) {
                    String[] t = e.getAsString().split(" ");
                    // Nur echte Zahlen-Adressen, nie Namen nachschlagen
                    if (t.length != 2 || !t[0].matches("[0-9a-fA-F:.]{3,45}") || !t[0].matches(".*[.:].*") || fremde.size() >= 16) {
                        continue;
                    }
                    InetAddress a = InetAddress.getByName(t[0]);
                    int port = Integer.parseInt(t[1]);
                    if (port < 1024 || port > 65535 || a.isMulticastAddress() || a.isAnyLocalAddress() || a.isLoopbackAddress() && !testLokal) {
                        continue;
                    }
                    fremde.add(new InetSocketAddress(a, port));
                }
            }
            letzterPing = 0;
        } catch (GeneralSecurityException | IOException | RuntimeException e) {
            // unbrauchbare Angaben: es bleibt beim Server
        }
    }

    // ------------------------------------------------------------------ Auskunft

    /** Läuft das Gespräch gerade direkt (nicht über den Server)? */
    public boolean direkt() {
        return ziel != null;
    }

    public int rtt() {
        return rtt;
    }

    /** Erlaubte Datenrate fürs Video in kbit/s. */
    public int kbit() {
        Rate r = rate;
        return r == rateServer ? Math.min(r.kbit(), serverGrenze) : r.kbit();
    }

    /** Der Server muss Daten sparen: höchstens so viel Bild (kbit/s) über ihn schicken. */
    public void serverGrenze(int kbit) {
        serverGrenze = kbit;
    }

    /** Wie es um die Direktverbindung steht, ohne Adressen zu verraten. */
    public String diagnose() {
        if (socket == null) {
            return "Direktverbindung aus (Einstellung, kein Freund oder kein Netzwerkzugriff)";
        }
        int v4 = 0;
        int v6 = 0;
        synchronized (eigene) {
            for (InetSocketAddress a : eigene) {
                if (a.getAddress() instanceof Inet6Address) {
                    v6++;
                } else {
                    v4++;
                }
            }
        }
        String stand = "Wege: eigene " + v4 + "×IPv4 " + v6 + "×IPv6, vom anderen " + fremde.size() + "; STUN "
                + (stunPorts.isEmpty() ? "keine Antwort" : stunPorts.size() == 1 ? "ok" : "ok, Router wechselt den Port")
                + "; Schlüssel " + (schluessel.bereit() ? "ja" : "nein") + "; Pings rein " + pings + ", Antworten " + pongs;
        if (direkt()) {
            return stand;
        }
        String grund = pongs > 0 ? "der direkte Weg ist abgebrochen"
                : !schluessel.bereit() || fremde.isEmpty() ? "der andere hat keine Direktverbindung angeboten"
                : pings > 0 ? "der andere hört mich nicht (sein Router oder seine Firewall)"
                : stunPorts.isEmpty() && v6 == 0 ? "die eigene Adresse ist unbekannt (Firewall?)"
                : "es kommt nichts vom anderen an (Router oder Firewall)";
        return stand + "; nicht direkt, weil: " + grund;
    }

    public int wunsch() {
        return seinWunsch;
    }

    public void meinWunsch(int stufe) {
        meinWunsch = stufe;
    }

    /** Verlorene Pakete zuletzt, in Prozent (was der andere meldet). */
    public int verlust() {
        return letzterVerlust;
    }

    /** Staut es sich vor der Leitung? Dann lieber ein Kamerabild auslassen, als alles zu verzögern. */
    public boolean stau() {
        if (!direkt()) {
            return false;
        }
        synchronized (sendeSchloss) {
            return wartendeBytes * 8L > rate.kbit() * 90L + 60_000;
        }
    }

    public void rueckstau() {
        rate.rueckstau(jetzt());
    }

    public long empfangen() {
        return empfangenBytes;
    }

    public long gesendet() {
        return gesendetBytes;
    }

    /** Was über den Server ging, zählt für die Rate mit. */
    public void serverGesendet(int bytes) {
        gesendetBytes += bytes;
    }

    // ------------------------------------------------------------------ Senden

    /** Ein ganzes Bild in einem Paket (für den Server-Weg). */
    public static byte[] bildPaket(byte[] daten, int nr, boolean voll, long zeit) {
        return paket(BILD, BILDKOPF - KOPF + daten.length).putShort((short) nr).putShort((short) 0).putShort((short) 1)
                .put((byte) (voll ? 1 : 0)).putInt((int) zeit).put(daten).array();
    }

    /** Ein Bild auf dem direkten Weg, in Pakete zerlegt. */
    public void bild(byte[] daten, int nr, boolean voll, long zeit) {
        int n = (daten.length + PAKET - 1) / PAKET;
        List<byte[]> l = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            int o = i * PAKET;
            int len = Math.min(PAKET, daten.length - o);
            l.add(ByteBuffer.allocate(BILDKOPF + len).put((byte) BILD).putInt(0).putShort((short) nr).putShort((short) i).putShort((short) n)
                    .put((byte) (voll ? 1 : 0)).putInt((int) zeit).put(daten, o, len).array());
        }
        synchronized (sendeSchloss) {
            verlauf.put(nr, l);
            if (verlauf.size() > 90) {
                verlauf.remove(verlauf.keySet().iterator().next());
            }
            for (byte[] p : l) {
                warteschlange.addLast(p);
                wartendeBytes += p.length;
            }
            sendeSchloss.notifyAll();
        }
    }

    /** Tonblöcke mit den Nummern {@code nr}, {@code nr}+1 … */
    public static byte[] tonPaket(int nr, List<byte[]> bloecke) {
        int l = 3;
        for (byte[] b : bloecke) {
            l += 2 + b.length;
        }
        ByteBuffer p = paket(TON, l).putShort((short) nr).put((byte) bloecke.size());
        for (byte[] b : bloecke) {
            p.putShort((short) b.length).put(b);
        }
        return p.array();
    }

    /** Ton direkt schicken (überholt wartende Bilder). */
    public void ton(byte[] paket) {
        InetSocketAddress z = ziel;
        if (z != null) {
            roh(paket, z);
        }
    }

    private void klein(byte[] p) {
        InetSocketAddress z = ziel;
        if (z != null) {
            roh(p, z);
        } else {
            server.senden(p);
        }
    }

    private void roh(byte[] klar, InetSocketAddress an) {
        if (!schluessel.bereit() || socket.isClosed()) {
            return;
        }
        try {
            byte[] d = schluessel.zu(klar, klar[0] == PING || klar[0] == PONG);
            gesendetBytes += d.length;
            DatagramPacket p = new DatagramPacket(d, d.length, an);
            Stoerung s = testStoerung;
            if (s != null) {
                s.senden(p, x -> {
                    try {
                        socket.send(x);
                    } catch (IOException e) {
                        // zu
                    }
                });
            } else {
                socket.send(p);
            }
        } catch (IOException | GeneralSecurityException | RuntimeException e) {
            // dieses Paket ist weg; der Rest regelt das Nachfordern
        }
    }

    /** Verschickt Bildpakete gleichmäßig statt in einem Schwall (der sonst im Router verloren geht). */
    private void sendeSchleife() {
        long frei = System.nanoTime();
        while (laeuft) {
            byte[] p;
            synchronized (sendeSchloss) {
                while (laeuft && warteschlange.isEmpty()) {
                    try {
                        sendeSchloss.wait(200);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                p = warteschlange.pollFirst();
                if (p == null) {
                    continue;
                }
                wartendeBytes -= p.length;
            }
            InetSocketAddress z = ziel;
            if (z == null) {
                continue;
            }
            byte[] kopie = p.clone();
            ByteBuffer.wrap(kopie, 1, 4).putInt((int) jetzt());
            roh(kopie, z);
            double kbit = Math.max(3000, rate.kbit() * 2.5);
            long nun = System.nanoTime();
            frei = Math.max(frei, nun - 1_500_000) + (long) (p.length * 8 / kbit * 1_000_000);
            while (frei - nun > 700_000) {
                LockSupport.parkNanos(frei - nun);
                nun = System.nanoTime();
            }
        }
    }

    // ------------------------------------------------------------------ Empfangen

    private void schleife() {
        byte[] puffer = new byte[2048];
        DatagramPacket p = new DatagramPacket(puffer, puffer.length);
        while (laeuft) {
            try {
                if (socket == null) {
                    Thread.sleep(10);
                } else {
                    try {
                        p.setLength(puffer.length);
                        socket.receive(p);
                        udp(puffer, p.getLength(), (InetSocketAddress) p.getSocketAddress());
                    } catch (SocketTimeoutException e) {
                        // nichts da
                    } catch (IOException e) {
                        if (!laeuft || socket.isClosed()) {
                            return;
                        }
                        Thread.sleep(5); // Windows meldet so „Gegenstelle nicht erreichbar“
                    }
                }
                takt();
            } catch (InterruptedException e) {
                return;
            } catch (RuntimeException e) {
                // ein kaputtes Paket darf das Gespräch nicht beenden
            }
        }
    }

    private void udp(byte[] d, int laenge, InetSocketAddress von) {
        InetSocketAddress ich = Stun.antwort(d, laenge, stunKennung);
        if (ich != null) {
            stunPorts.add(ich.getPort());
            if (eigene.add(ich)) {
                JsonObject o = new JsonObject();
                o.add("wege", wege(List.of(ich)));
                server.signal(o);
            }
            return;
        }
        if (testBlockiert) {
            return;
        }
        byte[] klar = schluessel.auf(d, laenge);
        if (klar == null || klar.length < KOPF) {
            return;
        }
        int art = klar[0];
        ByteBuffer b = ByteBuffer.wrap(klar, 1, klar.length - 1);
        long zeit = b.getInt();
        if (art == PING) {
            pings++;
            fremde.add(von); // so sieht mein Router den anderen – oft die einzige Adresse, die klappt
            roh(paket(PONG, 4).putInt((int) zeit).array(), von);
            if (ziel == null) {
                letzterPing = 0;
            }
            return;
        }
        long nun = jetzt();
        if (art == PONG) {
            int r = (int) jetzt() - b.getInt();
            if (r < 0 || r > 3000) {
                return;
            }
            pongs++;
            letztesDirekt = nun; // nur ein Pong beweist, dass auch mein Weg hin funktioniert
            InetSocketAddress z = ziel;
            if (z == null || !z.equals(von) && r < zielRtt - 8) {
                if (z == null) {
                    synchronized (sendeSchloss) {
                        warteschlange.clear();
                        wartendeBytes = 0;
                        verlauf.clear();
                    }
                    rate = rateDirekt;
                    ziel = von;
                    hoerer.vollbild(); // beim Wechsel kann ein Bild verloren gehen
                } else {
                    ziel = von;
                }
                zielRtt = r;
            } else if (z.equals(von)) {
                zielRtt = r;
                rtt = (rtt * 3 + r) / 4;
                bilder.rtt(rtt);
            }
            return;
        }
        long nr = Schluessel.nummer(d);
        hoechstePaketNr = Math.max(hoechstePaketNr, nr);
        pakete++;
        empfangenBytes += laenge;
        inhalt(art, zeit, b, nun, false);
    }

    /** Ein Paket, das über den Messenger-Server kam. */
    public void vomServer(byte[] d) {
        if (d.length < KOPF || !laeuft) {
            return;
        }
        ByteBuffer b = ByteBuffer.wrap(d, 1, d.length - 1);
        long zeit = b.getInt();
        empfangenBytes += d.length;
        try {
            inhalt(d[0], zeit, b, jetzt(), true);
        } catch (RuntimeException e) {
            // kaputtes Paket
        }
    }

    private void inhalt(int art, long zeit, ByteBuffer b, long nun, boolean ueberServer) {
        if (art == BILD || art == TON) {
            if (ueberServer != kamUeberServer) {
                kamUeberServer = ueberServer; // anderer Weg, andere Laufzeit
                basis = Long.MAX_VALUE;
                basisNeu = Long.MAX_VALUE;
                stauSumme = 0;
                stauAnzahl = 0;
            }
            verzoegerung(zeit, nun);
        }
        switch (art) {
            case BILD -> {
                int nr = b.getShort() & 0xFFFF;
                int teil = b.getShort() & 0xFFFF;
                int teile = b.getShort() & 0xFFFF;
                boolean voll = b.get() == 1;
                long z = b.getInt();
                byte[] daten = new byte[b.remaining()];
                b.get(daten);
                bilder.teil(nr, teil, teile, voll, z, daten, nun, ueberServer);
            }
            case TON -> {
                int nr = b.getShort() & 0xFFFF;
                int n = b.get();
                for (int i = 0; i < n && i < 8; i++) {
                    byte[] o = new byte[b.getShort() & 0x7FF];
                    b.get(o);
                    hoerer.ton(nr + i & 0xFFFF, o);
                }
            }
            case BERICHT -> {
                int verlust = b.get() & 255;
                int stau = b.getShort() & 0xFFFF;
                int ankunft = b.getInt();
                int echo = b.getInt();
                int liegen = b.getShort() & 0xFFFF;
                seinWunsch = Math.max(1, Math.min(5, b.get()));
                letzterVerlust = verlust * 100 / 255;
                if (echo != 0) {
                    int r = (int) nun - echo - liegen;
                    if (r >= 0 && r < 5000) {
                        rtt = (rtt * 3 + r) / 4;
                        bilder.rtt(rtt);
                    }
                }
                double s = Math.max(20, nun - gesendetZeit);
                if (s >= 90) {
                    gesendetKbit = (gesendetBytes - gesendetVorher) * 8 / s;
                    gesendetVorher = gesendetBytes;
                    gesendetZeit = nun;
                }
                rate.bericht(nun, verlust / 255.0, stau, ankunft, gesendetKbit);
            }
            case NACHFORDERN -> {
                int nr = b.getShort() & 0xFFFF;
                synchronized (sendeSchloss) {
                    List<byte[]> l = verlauf.get(nr);
                    if (l == null) {
                        return;
                    }
                    List<byte[]> nochmal = new ArrayList<>();
                    if (!b.hasRemaining()) {
                        nochmal.addAll(l);
                    }
                    while (b.remaining() >= 2) {
                        int i = b.getShort() & 0xFFFF;
                        if (i < l.size()) {
                            nochmal.add(l.get(i));
                        }
                    }
                    for (int i = nochmal.size() - 1; i >= 0; i--) {
                        warteschlange.addFirst(nochmal.get(i));
                        wartendeBytes += nochmal.get(i).length;
                    }
                    sendeSchloss.notifyAll();
                }
            }
            case VOLLBILD -> hoerer.vollbild();
            default -> {
            }
        }
    }

    /** Merkt sich, um wie viel später Pakete kommen als im besten Fall – daran sieht man einen Stau, bevor etwas verloren geht. */
    private void verzoegerung(long sendezeit, long nun) {
        long d = (int) nun - (int) sendezeit;
        if (nun - basisSeit > 8000) {
            basisSeit = nun;
            basis = Math.min(basisNeu, d);
            basisNeu = d;
        }
        basis = Math.min(basis, d);
        basisNeu = Math.min(basisNeu, d);
        stauSumme += d - basis;
        stauAnzahl++;
        letzteSendezeit = sendezeit;
        letzteAnkunft = nun;
    }

    /** Meldet das Anzeigen: dieses Bild ging nicht. */
    public void bildKaputt() {
        bilder.kaputt(jetzt());
    }

    // ------------------------------------------------------------------ Regelmäßiges

    private void takt() {
        long nun = jetzt();
        bilder.takt(nun, !kamUeberServer);
        if (nun - letzterBericht >= 100) {
            bericht(nun);
        }
        if (socket == null) {
            return;
        }
        if (!testLokal && stunMal < 6 && nun - letzterStun > 200L << Math.min(3, stunMal) && eigene.size() < 12) {
            letzterStun = nun;
            stunMal++;
            Thread t = new Thread(this::stunFragen, "HandyMod-STUN"); // Namen nachschlagen kann dauern
            t.setDaemon(true);
            t.start();
        }
        boolean da = ziel != null;
        if (da && nun - letztesDirekt > 3000) {
            // Direkter Weg ist weg (z. B. WLAN gewechselt): zurück auf den Server, weiter anklopfen
            ziel = null;
            zielRtt = Integer.MAX_VALUE;
            rate = rateServer;
            synchronized (sendeSchloss) {
                warteschlange.clear();
                wartendeBytes = 0;
            }
            hoerer.vollbild();
            da = false;
        }
        long pause = da ? 700 : nun - beginn < 12_000 ? 120 : 1500;
        if (schluessel.bereit() && nun - letzterPing > pause) {
            letzterPing = nun;
            if (da) {
                roh(paket(PING, 0).array(), ziel);
            }
            if (!da || nun - beginn < 4000) {
                List<InetSocketAddress> l;
                synchronized (fremde) {
                    l = new ArrayList<>(fremde);
                }
                for (InetSocketAddress a : l) {
                    if (!a.equals(ziel)) {
                        roh(paket(PING, 0).array(), a);
                    }
                }
            }
        }
    }

    private void stunFragen() {
        byte[] a = Stun.anfrage(stunKennung);
        for (String s : Stun.SERVER) {
            try {
                String[] t = s.split(":");
                for (InetAddress i : InetAddress.getAllByName(t[0])) {
                    if (i instanceof Inet4Address) {
                        socket.send(new DatagramPacket(a, a.length, i, Integer.parseInt(t[1])));
                        break;
                    }
                }
            } catch (IOException | RuntimeException e) {
                // nicht erreichbar: der andere STUN-Server oder der Messenger-Server reicht
            }
        }
    }

    private void bericht(long nun) {
        long dt = Math.max(1, nun - letzterBericht);
        letzterBericht = nun;
        if (letzteSendezeit < 0) {
            return; // es kam noch nichts
        }
        long erwartet = hoechstePaketNr - hoechsteVorher;
        long da = pakete - paketeVorher;
        int verlust = erwartet > 0 ? (int) Math.max(0, Math.min(255, (erwartet - da) * 255 / erwartet)) : 0;
        if (erwartet < 8 && verlust > 25) {
            verlust = 25; // ein einzelnes verlorenes Paket sagt noch nichts
        }
        hoechsteVorher = hoechstePaketNr;
        paketeVorher = pakete;
        int kbit = (int) ((empfangenBytes - bytesVorher) * 8 / dt);
        bytesVorher = empfangenBytes;
        int stau = stauAnzahl == 0 ? 0 : (int) Math.min(5000, stauSumme / stauAnzahl);
        boolean neues = stauAnzahl > 0;
        stauSumme = 0;
        stauAnzahl = 0;
        if (!neues && nun - letzteAnkunft > 1000 && !direkt()) {
            return; // Kamera und Mikrofon des anderen sind aus: den Server nicht mit Berichten belasten
        }
        if (!direkt() && berichtPause++ % 3 != 0) {
            return;
        }
        klein(paket(BERICHT, 14).put((byte) verlust).putShort((short) stau).putInt(kbit).putInt((int) letzteSendezeit)
                .putShort((short) Math.min(60000, nun - letzteAnkunft)).put((byte) meinWunsch).array());
    }

    private int berichtPause;
}
