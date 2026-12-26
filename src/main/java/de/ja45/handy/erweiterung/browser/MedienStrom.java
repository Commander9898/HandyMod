package de.ja45.handy.erweiterung.browser;

import de.ja45.handy.erweiterung.HandyErweiterung;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Live-Umwandlung für Seiten, die ihr Video stückweise an den Player geben (Media Source), zum Beispiel Twitch und viele
 * Livestreams bei YouTube. Das eingebaute Chromium kann kein H.264/AAC. Ein Skript in der Seite reicht die Stücke
 * deshalb hierher, ffmpeg macht daraus sofort WebM (VP8 + Opus) mit denselben Zeiten, und das Skript gibt dem Player das.
 * <p>
 * Ein {@code MedienStrom} gehört zu einem Puffer der Seite. Solange die Stücke zusammenpassen, läuft eine {@link Sitzung},
 * also ein ffmpeg. Bei neuer Auflösung oder nach dem Spulen beginnt die nächste.
 */
final class MedienStrom implements Mp4Stuecke.Ziel {
    /**
     * Fehlen von einem Stück noch mehr Sekunden, gilt es noch nicht als angehängt. Viele Player schauen danach in den Puffer
     * und laden alles noch einmal, was sie dort nicht finden. Ein kleiner Rest bleibt immer in ffmpeg stecken, bis mehr kommt.
     */
    private static final double RUECKSTAND = 1;
    /** Kommt so lange nichts mehr heraus, obwohl ffmpeg alles hat, braucht es erst das nächste Stück. */
    private static final long STILLSTAND_NS = 400_000_000L;
    /** Eine größere Lücke zwischen zwei Stücken heißt: gespult. */
    private static final double SPRUNG = 0.7;
    /** Kleinere Lücken sind keine: Rundung, ein Bild mehr oder weniger. */
    private static final double NAHT = 0.06;
    /** Nach einem Sprung wird höchstens noch so viel vom alten Material fertig umgewandelt. */
    private static final double REST = 2.5;
    /** So lange bleibt ein Strom ohne Leser und ohne neue Stücke bestehen. */
    private static final long UNBENUTZT_MS = 10 * 60_000;
    private static final int FEHLVERSUCHE = 3;
    private static final byte[] ENDE = new byte[0];
    private static final Map<String, MedienStrom> ALLE = new ConcurrentHashMap<>();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> ALLE.values().forEach(MedienStrom::schliessen), "HandyMod-Streams-beenden"));
    }

    private final String id;
    private final Mp4Stuecke zerleger = new Mp4Stuecke(this);
    private final List<Sitzung> sitzungen = new ArrayList<>();
    /** Davon weiß die Seite noch nichts. */
    private final List<Sitzung> neue = new ArrayList<>();
    private final List<Wartend> wartende = new ArrayList<>();
    /** Was das Stück enthält, das die Seite gerade anhängt. */
    private List<Bereich> bereiche = new ArrayList<>();
    private byte[] kopf;
    private List<Mp4Stuecke.Spur> spuren = List.of();
    private Sitzung aktuell;
    /** Je Spur: wann das nächste Stück beginnen müsste. */
    private final Map<Integer, Double> erwartet = new HashMap<>();
    private double versatz;
    private int nummern;
    private int fehlschlaege;
    private volatile long benutzt = System.currentTimeMillis();
    private volatile boolean zu;

    /** Diese Zeit (ohne Versatz) hat die Seite angehängt. */
    private record Bereich(Sitzung sitzung, double von, double bis) {
    }

    private record Wartend(CompletableFuture<String> antwort, List<Bereich> bereiche) {
    }

    private MedienStrom(String id) {
        this.id = id;
    }

    static MedienStrom holen(String id) {
        long jetzt = System.currentTimeMillis();
        ALLE.values().removeIf(m -> {
            boolean alt = jetzt - m.benutzt > UNBENUTZT_MS && !m.wirdGelesen();
            if (alt) {
                m.schliessen();
            }
            return alt;
        });
        return ALLE.computeIfAbsent(id, MedienStrom::new);
    }

    static MedienStrom vorhanden(String id) {
        return ALLE.get(id);
    }

    /** Wie viele ffmpeg gerade für Live-Umwandlungen laufen (für Tests). */
    static int laufend() {
        int n = 0;
        for (MedienStrom m : ALLE.values()) {
            synchronized (m) {
                n += (int) m.sitzungen.stream().filter(s -> !s.zu).count();
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ von der Seite

    /**
     * Ein Stück der Seite.
     *
     * @param versatz   um so viele Sekunden verschiebt der Player die Zeiten ({@code timestampOffset})
     * @param neuBeginn das letzte Stück wurde abgebrochen, hier fängt ein neues an
     * @param verwerfen was noch nicht umgewandelt ist, will die Seite nicht mehr
     * @return kommt, sobald das Stück als angehängt gilt; der Text nennt neue Sitzungen ({@code s}) und was dazugekommen ist
     * ({@code b}: Sitzung, von, bis)
     */
    CompletableFuture<String> anhaengen(byte[] daten, double versatz, boolean neuBeginn, boolean verwerfen) {
        CompletableFuture<String> f = new CompletableFuture<>();
        List<Runnable> danach = new ArrayList<>();
        synchronized (this) {
            benutzt = System.currentTimeMillis();
            if (verwerfen) {
                for (Sitzung s : List.copyOf(sitzungen)) {
                    s.abbrechen(danach);
                }
                aktuell = null;
            }
            if (neuBeginn) {
                zerleger.zuruecksetzen();
            }
            if (versatz != this.versatz) {
                this.versatz = versatz;
                abschliessen();
            }
            bereiche = new ArrayList<>();
            try {
                zerleger.dazu(daten);
                wartende.add(new Wartend(f, bereiche));
            } catch (IOException e) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Stream {}: {}", kurz(), e.getMessage());
                zerleger.zuruecksetzen();
                danach.add(() -> f.completeExceptionally(e));
            }
        }
        danach.forEach(Runnable::run);
        freigeben(false);
        if (!f.isDone()) {
            stillstandPruefen(f);
        }
        return f;
    }

    /** Die Seite hat alles geschickt: den Rest noch umwandeln. */
    CompletableFuture<String> schluss() {
        synchronized (this) {
            abschliessen();
            return CompletableFuture.completedFuture(antwort(List.of()));
        }
    }

    /**
     * Der Player ist am Ende dessen, was er hat, und neue Stücke bleiben aus: Was ffmpeg noch zurückhält, soll auch noch kommen.
     * Das nächste Stück beginnt danach eine neue Sitzung.
     */
    CompletableFuture<String> rest() {
        synchronized (this) {
            if (aktuell != null && zerleger.amEnde() && aktuell.steht()) {
                HandyErweiterung.LOG.debug("[HandyErweiterung] Stream {}: Rest von {}-{} s", kurz(), aktuell.ausgangBis, aktuell.eingangBis);
                abschliessen();
            }
            return CompletableFuture.completedFuture(antwort(List.of()));
        }
    }

    /** Der Player ist weg. */
    void schliessen() {
        List<Runnable> danach = new ArrayList<>();
        synchronized (this) {
            zu = true;
            for (Sitzung s : List.copyOf(sitzungen)) {
                s.abbrechen(danach);
            }
            wartende.forEach(w -> danach.add(() -> w.antwort.complete("{\"s\":[],\"b\":[]}")));
            wartende.clear();
        }
        ALLE.remove(id, this);
        danach.forEach(Runnable::run);
    }

    synchronized Sitzung sitzung(int nummer) {
        for (Sitzung s : sitzungen) {
            if (s.nummer == nummer) {
                return s;
            }
        }
        return null;
    }

    private synchronized boolean wirdGelesen() {
        return sitzungen.stream().anyMatch(s -> s.gelesen && !s.zu);
    }

    private String kurz() {
        return id.length() > 6 ? id.substring(0, 6) : id;
    }

    // ------------------------------------------------------------------ Stücke (immer unter dem Schloss)

    @Override
    public void kopf(byte[] bytes, List<Mp4Stuecke.Spur> l) throws IOException {
        if (l.isEmpty()) {
            throw new IOException("Stream ohne Bild und Ton");
        }
        for (Mp4Stuecke.Spur s : l) {
            if (s.codec().equals("encv") || s.codec().equals("enca")) {
                throw new IOException("Stream ist kopiergeschützt");
            }
        }
        if (!Arrays.equals(bytes, kopf)) {
            kopf = bytes;
            spuren = l;
            abschliessen(); // andere Auflösung oder anderer Ton
        }
    }

    @Override
    public void stueck(byte[] moof, List<Mp4Stuecke.Teil> teile) throws IOException {
        if (kopf == null) {
            throw new IOException("Stück ohne Kopf");
        }
        // Manche Streams bringen Bild und Ton in getrennten Stücken, deshalb zählt jede Spur für sich
        for (Mp4Stuecke.Teil t : teile) {
            Double e = erwartet.get(t.spur());
            if (aktuell != null && e != null && Math.abs(t.von() - e) > SPRUNG) {
                HandyErweiterung.LOG.debug("[HandyErweiterung] Stream {}: Sprung von {} nach {}", kurz(), e, t.von());
                if (aktuell.rueckstand() > REST) {
                    List<Runnable> danach = new ArrayList<>();
                    aktuell.abbrechen(danach);
                    danach.forEach(VideoUmwandler.ARBEIT::execute);
                }
                abschliessen();
            }
        }
        if (aktuell == null || aktuell.zu) {
            aktuell = new Sitzung(++nummern, versatz, kopf, spuren);
            erwartet.clear();
            sitzungen.add(aktuell);
            neue.add(aktuell);
            VideoUmwandler.ARBEIT.execute(aktuell::laufen);
        }
        for (Mp4Stuecke.Teil t : teile) {
            Double e = erwartet.put(t.spur(), t.bis());
            if (e == null || t.von() - e > NAHT) {
                aktuell.da.remove(t.spur()); // Lücke: Was dahinter kommt, hängt nicht mit dem davor zusammen
            }
        }
        aktuell.dazu(moof);
    }

    @Override
    public void daten(byte[] b, int ab, int anzahl) {
        Sitzung s = aktuell;
        if (s == null) {
            return;
        }
        s.dazu(Arrays.copyOfRange(b, ab, ab + anzahl));
        zerleger.stand((spur, von, da) -> s.da.merge(spur, new double[] {von, da}, (a, n) -> new double[] {a[0], Math.max(a[1], n[1])}));
        double[] z = s.vollstaendig();
        if (z == null) {
            return;
        }
        if (Double.isNaN(s.von)) {
            s.von = z[0];
        }
        double von = Double.isNaN(s.eingangBis) ? z[0] : Math.max(z[0], s.eingangBis);
        if (z[1] <= von) {
            return;
        }
        s.eingangBis = z[1];
        Bereich letzter = bereiche.isEmpty() ? null : bereiche.get(bereiche.size() - 1);
        if (letzter != null && letzter.sitzung == s && von <= letzter.bis) {
            von = letzter.von;
            bereiche.remove(letzter);
        }
        bereiche.add(new Bereich(s, von, z[1]));
    }

    /** Die laufende Sitzung bekommt nichts mehr, wandelt aber fertig um, was sie hat. */
    private void abschliessen() {
        if (aktuell != null) {
            aktuell.dazu(ENDE);
            aktuell = null;
        }
        erwartet.clear();
    }

    /** Angehängte Stücke bestätigen, sobald sie (fast ganz) umgewandelt sind. */
    private void freigeben(boolean trotzdem) {
        List<Wartend> l;
        List<String> texte = new ArrayList<>();
        synchronized (this) {
            double rueckstand = 0;
            for (Sitzung s : sitzungen) {
                rueckstand += s.rueckstand();
            }
            if (wartende.isEmpty() || !trotzdem && rueckstand > RUECKSTAND) {
                return;
            }
            l = List.copyOf(wartende);
            wartende.clear();
            l.forEach(w -> texte.add(antwort(w.bereiche)));
        }
        for (int i = 0; i < l.size(); i++) {
            l.get(i).antwort.complete(texte.get(i));
        }
    }

    /**
     * Manchmal kann ffmpeg mit dem, was es hat, noch nichts anfangen: ein halbes Stück, ein Film mit einem Bild pro Sekunde. Dann
     * hilft Warten nicht, denn die Seite schickt erst nach der Bestätigung mehr.
     */
    private void stillstandPruefen(CompletableFuture<String> f) {
        CompletableFuture.delayedExecutor(200, TimeUnit.MILLISECONDS, VideoUmwandler.ARBEIT).execute(() -> {
            boolean steht;
            synchronized (this) {
                steht = sitzungen.stream().allMatch(Sitzung::steht);
            }
            if (steht) {
                freigeben(true);
            }
            if (!f.isDone()) {
                stillstandPruefen(f);
            }
        });
    }

    /** Neue Sitzungen und Zeiten als JSON. */
    private String antwort(List<Bereich> angehaengt) {
        StringBuilder sb = new StringBuilder("{\"s\":[");
        for (Sitzung s : neue) {
            if (s.abgebrochen) {
                continue;
            }
            sb.append(sb.length() > 6 ? "," : "").append('[').append(s.nummer).append(',').append(s.versatz).append(",\"")
                    .append(s.mime.replace("\"", "\\\"")).append("\"]");
        }
        neue.clear();
        sb.append("],\"b\":[");
        boolean erster = true;
        for (Bereich b : angehaengt) {
            if (!b.sitzung.abgebrochen) {
                sb.append(erster ? "" : ",").append('[').append(b.sitzung.nummer).append(',').append(b.von).append(',').append(b.bis).append(']');
                erster = false;
            }
        }
        return sb.append("]}").toString();
    }

    // ------------------------------------------------------------------ ein ffmpeg

    final class Sitzung {
        final int nummer;
        final double versatz;
        final String mime;
        private final byte[] kopf;
        private final List<Mp4Stuecke.Spur> spuren;
        private final BlockingQueue<byte[]> eingang = new LinkedBlockingQueue<>();
        private final ArrayDeque<byte[]> ausgang = new ArrayDeque<>();
        private int ausgangAb;
        private final WebmZeit zeit = new WebmZeit();
        private Runnable leser;
        /** Je Spur: von wann bis wann sie ohne Lücke angekommen ist (Anzeigezeit). */
        private final Map<Integer, double[]> da = new HashMap<>();
        private volatile double von = Double.NaN;
        private volatile double eingangBis = Double.NaN;
        private volatile double ausgangBis = Double.NaN;
        private volatile Process prozess;
        private volatile boolean abgebrochen;
        private volatile boolean gelesen;
        /** ffmpeg ist fertig; im Ausgang liegt vielleicht noch etwas. */
        private volatile boolean zu;
        private final long angelegt = System.nanoTime();
        /** Seit wann ffmpeg alles hat, was da ist, und wann zuletzt etwas herauskam. */
        private volatile boolean satt;
        private volatile long zuletzt = angelegt;

        private Sitzung(int nummer, double versatz, byte[] kopf, List<Mp4Stuecke.Spur> spuren) {
            this.nummer = nummer;
            this.versatz = versatz;
            this.kopf = kopf;
            this.spuren = spuren;
            this.mime = typ(spuren);
        }

        /** Von wann bis wann Bild und Ton beide angekommen sind, oder null. */
        private double[] vollstaendig() {
            double[] z = null;
            for (boolean bild : new boolean[] {true, false}) {
                Mp4Stuecke.Spur s = spuren.stream().filter(x -> x.bild() == bild).findFirst().orElse(null); // nur die erste nimmt ffmpeg
                if (s == null) {
                    continue;
                }
                double[] t = da.get(s.nummer());
                if (t == null) {
                    return null;
                }
                z = z == null ? t.clone() : new double[] {Math.max(z[0], t[0]), Math.min(z[1], t[1])};
            }
            return z;
        }

        /** Sekunden Material, die noch auf die Umwandlung warten. */
        double rueckstand() {
            if (zu || abgebrochen || Double.isNaN(eingangBis)) {
                return 0;
            }
            double fertig = Double.isNaN(ausgangBis) ? von : ausgangBis;
            return Double.isNaN(fertig) ? 0 : Math.max(0, eingangBis - fertig);
        }

        /** Hat ffmpeg alles und gibt trotzdem nichts mehr her? Dann braucht es mehr – oder das Ende. */
        boolean steht() {
            return zu || satt && System.nanoTime() - zuletzt > STILLSTAND_NS;
        }

        private void dazu(byte[] b) {
            satt = false;
            eingang.add(b);
        }

        private void laufen() {
            try {
                Path ff = Ffmpeg.holen().get(20, TimeUnit.MINUTES);
                if (abgebrochen) {
                    return;
                }
                Process p = Ffmpeg.starten(befehl(ff.toString(), spuren, Runtime.getRuntime().availableProcessors(), Ffmpeg.tonKodierer())).start();
                prozess = p;
                if (abgebrochen) {
                    p.destroyForcibly();
                }
                CompletableFuture<String> meldungen = CompletableFuture.supplyAsync(() -> {
                    try {
                        return new String(p.getErrorStream().readAllBytes(), StandardCharsets.UTF_8).strip();
                    } catch (IOException e) {
                        return "";
                    }
                }, VideoUmwandler.ARBEIT);
                VideoUmwandler.ARBEIT.execute(() -> fuettern(p));
                try (InputStream aus = p.getInputStream()) {
                    byte[] puffer = new byte[1 << 16];
                    int n = 0;
                    int k;
                    boolean vorne = true;
                    while ((k = aus.read(puffer, n, puffer.length - n)) > 0) {
                        n += k;
                        if (vorne && ohneBilddauer(puffer, n)) {
                            vorne = false;
                        }
                        if (!vorne || n > 8000) {
                            int fertig = zeit.dazu(puffer, n);
                            ausgeben(Arrays.copyOf(puffer, fertig));
                            n -= fertig;
                            System.arraycopy(puffer, fertig, puffer, 0, n);
                        }
                    }
                    if (n > 0) {
                        ausgeben(Arrays.copyOf(puffer, n));
                    }
                }
                boolean gut = p.waitFor(10, TimeUnit.SECONDS) && p.exitValue() == 0;
                if (!abgebrochen) {
                    String text = meldungen.get(5, TimeUnit.SECONDS);
                    if (!gut) {
                        fehlschlaege++;
                        HandyErweiterung.LOG.warn("[HandyErweiterung] Stream {}-{}: ffmpeg gab auf: {}", kurz(), nummer, text);
                    } else {
                        fehlschlaege = 0;
                        HandyErweiterung.LOG.debug("[HandyErweiterung] Stream {}-{} fertig bis {} s {}", kurz(), nummer, ausgangBis, text);
                    }
                }
            } catch (Exception e) {
                if (!abgebrochen) {
                    fehlschlaege++;
                    HandyErweiterung.LOG.warn("[HandyErweiterung] Stream {}-{}: {}", kurz(), nummer, e.toString());
                }
            } finally {
                Process p = prozess;
                if (p != null && p.isAlive()) {
                    p.destroyForcibly();
                }
                beenden();
            }
        }

        private void fuettern(Process p) {
            try (OutputStream ein = p.getOutputStream()) {
                ein.write(kopf);
                byte[] b;
                while ((b = eingang.take()) != ENDE) {
                    satt = false;
                    ein.write(b);
                    if (eingang.isEmpty()) {
                        ein.flush();
                        zuletzt = System.nanoTime();
                        satt = true;
                    }
                }
            } catch (IOException e) {
                // ffmpeg ist schon zu Ende; warum, sagt seine Meldung
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        private void ausgeben(byte[] b) {
            if (b.length == 0) {
                return;
            }
            Runnable l;
            synchronized (MedienStrom.this) {
                if (Double.isNaN(ausgangBis) && ausgang.isEmpty()) {
                    HandyErweiterung.LOG.debug("[HandyErweiterung] Stream {}-{} {}: erste Daten nach {} ms", kurz(), nummer, mime,
                            (System.nanoTime() - angelegt) / 1_000_000);
                }
                ausgang.add(b);
                ausgangBis = zeit.bis();
                zuletzt = System.nanoTime();
                l = leser;
                leser = null;
            }
            if (l != null) {
                l.run();
            }
            freigeben(false);
        }

        private void beenden() {
            Runnable l;
            synchronized (MedienStrom.this) {
                zu = true;
                if (aktuell == this) {
                    aktuell = null; // das nächste Stück beginnt eine neue Sitzung
                    erwartet.clear();
                }
                l = leser;
                leser = null;
                aufraeumen();
            }
            if (l != null) {
                l.run();
            }
            freigeben(false);
        }

        private void abbrechen(List<Runnable> danach) {
            abgebrochen = true;
            zu = true;
            ausgang.clear();
            eingang.clear();
            eingang.add(ENDE);
            sitzungen.remove(this);
            if (aktuell == this) {
                aktuell = null;
                erwartet.clear();
            }
            Process p = prozess;
            if (p != null) {
                danach.add(p::destroyForcibly);
            }
            if (leser != null) {
                danach.add(leser);
                leser = null;
            }
        }

        /** Vergisst Sitzungen, die fertig und ausgelesen sind. */
        private void aufraeumen() {
            for (Iterator<Sitzung> i = sitzungen.iterator(); i.hasNext();) {
                Sitzung s = i.next();
                if (s.zu && s.ausgang.isEmpty() && s.gelesen) {
                    i.remove();
                }
            }
        }

        /**
         * Was fertig ist, abholen.
         *
         * @param spaeter wird aufgerufen, sobald es weitergeht, falls gerade nichts da ist
         * @return Anzahl der Bytes, 0 = später noch einmal, -1 = zu Ende
         */
        int lesen(byte[] ziel, int anzahl, Runnable spaeter) {
            synchronized (MedienStrom.this) {
                gelesen = true;
                benutzt = System.currentTimeMillis();
                int n = 0;
                while (n < anzahl && !ausgang.isEmpty()) {
                    byte[] b = ausgang.peek();
                    int k = Math.min(anzahl - n, b.length - ausgangAb);
                    System.arraycopy(b, ausgangAb, ziel, n, k);
                    n += k;
                    ausgangAb += k;
                    if (ausgangAb == b.length) {
                        ausgang.poll();
                        ausgangAb = 0;
                    }
                }
                if (n > 0) {
                    return n;
                }
                if (zu) {
                    aufraeumen();
                    return -1;
                }
                leser = spaeter;
                return 0;
            }
        }

        /** Die Seite holt nichts mehr ab (geschlossen oder weitergeklickt). */
        void leserWeg() {
            boolean niemand;
            synchronized (MedienStrom.this) {
                leser = null;
                niemand = !zu;
                gelesen = false;
            }
            if (niemand) {
                // kurz warten: Vielleicht liest gleich jemand weiter
                CompletableFuture.delayedExecutor(5, TimeUnit.SECONDS, VideoUmwandler.ARBEIT).execute(() -> {
                    if (!wirdGelesen() && System.currentTimeMillis() - benutzt > 4000) {
                        schliessen();
                    }
                });
            }
        }
    }

    /**
     * Streicht aus dem Anfang des WebM-Stroms die Angabe, wie lange jedes Bild dauert. ffmpeg kann sie hier nur raten. Liegt
     * sie daneben, hält der Player jede etwas größere Lücke für einen Bruch und wirft alles bis zum nächsten Schlüsselbild
     * weg. Ohne die Angabe nimmt er die echten Abstände.
     *
     * @return true, sobald der ganze Anfang (bis zu den ersten Bildern) da und bereinigt ist
     */
    static boolean ohneBilddauer(byte[] b, int n) {
        for (int i = 0; i + 4 <= n; i++) {
            if (b[i] == 0x1F && b[i + 1] == 0x43 && (b[i + 2] & 0xFF) == 0xB6 && b[i + 3] == 0x75) {
                return true; // erster Cluster
            }
            if (b[i] == 0x23 && (b[i + 1] & 0xFF) == 0xE3 && (b[i + 2] & 0xFF) == 0x83 && (b[i + 3] & 0xF0) == 0x80) {
                int laenge = 4 + (b[i + 3] & 0x0F);
                if (i + laenge > n) {
                    return false;
                }
                Arrays.fill(b, i, i + laenge, (byte) 0);
                b[i] = (byte) 0xEC; // leerer Platzhalter gleicher Länge
                b[i + 1] = (byte) (0x80 | laenge - 2);
            }
        }
        return false;
    }

    /** Was aus diesen Spuren wird, so wie es Media Source hören will. */
    static String typ(List<Mp4Stuecke.Spur> spuren) {
        boolean bild = spuren.stream().anyMatch(Mp4Stuecke.Spur::bild);
        boolean ton = spuren.stream().anyMatch(s -> !s.bild());
        return (bild ? "video" : "audio") + "/webm; codecs=\"" + (bild ? ton ? "vp8,opus" : "vp8" : "opus") + "\"";
    }

    /** Nach mehreren Fehlschlägen hintereinander lohnt kein weiterer Versuch. */
    boolean kaputt() {
        return fehlschlaege >= FEHLVERSUCHE;
    }

    boolean geschlossen() {
        return zu;
    }

    // ------------------------------------------------------------------ ffmpeg-Aufruf

    /**
     * H.264/AAC als Strom hinein, WebM als Strom heraus. Die Zeiten bleiben, wie sie sind, und ein Schlüsselbild im
     * Original wird auch eins im Ergebnis – dort setzt der Player nach dem Spulen auf.
     */
    static List<String> befehl(String ff, List<Mp4Stuecke.Spur> spuren, int kerne, String tonKodierer) {
        List<String> b = new ArrayList<>(List.of(ff, "-hide_banner", "-loglevel", "error", "-nostats",
                "-protocol_whitelist", "pipe", "-f", "mov", "-probesize", "32", "-analyzeduration", "0",
                "-threads", "2", "-copyts", "-i", "pipe:0"));
        Mp4Stuecke.Spur bild = spuren.stream().filter(Mp4Stuecke.Spur::bild).findFirst().orElse(null);
        if (bild != null) {
            int maxB = kerne >= 8 ? 1280 : kerne >= 4 ? 1024 : 854;
            int breite = bild.breite() > 0 ? Math.min(maxB, bild.breite()) : maxB;
            int hoehe = bild.breite() > 0 && bild.hoehe() > 0 ? Math.round(breite * bild.hoehe() / (float) bild.breite()) : breite * 9 / 16;
            int kbit = Math.clamp(breite * hoehe * 38L / 10_000, 500, 4000);
            b.addAll(List.of("-map", "0:v:0", "-c:v", "libvpx", "-deadline", "realtime", "-cpu-used", kerne >= 8 ? "8" : "14",
                    "-lag-in-frames", "0", "-auto-alt-ref", "0", "-b:v", kbit + "k", "-maxrate", kbit * 3 / 2 + "k", "-bufsize", kbit * 2 + "k",
                    "-force_key_frames", "source", "-g", "600", "-vf", "scale='min(" + maxB + ",iw)':-2", "-pix_fmt", "yuv420p",
                    // Zeiten auf die Millisekunde genau: Die Bildrate kann ffmpeg hier nur raten, und danach würde es sonst runden
                    Ffmpeg.alt() ? "-vsync" : "-fps_mode", "passthrough", "-enc_time_base:v", "1:1000",
                    // Nur ein Faden, wie in VideoUmwandler: Mehrere brechen ein, sobald das Spiel den Prozessor auslastet
                    "-threads", "1"));
        }
        if (spuren.stream().anyMatch(s -> !s.bild())) {
            boolean lib = tonKodierer == null || tonKodierer.equals("libopus");
            b.addAll(List.of("-map", "0:a:0", "-c:a", lib ? "libopus" : "opus"));
            if (!lib) {
                b.addAll(List.of("-strict", "-2"));
            }
            b.addAll(List.of("-b:a", "128k", "-ac", "2", "-ar", "48000"));
        }
        // Manche Streams bringen erst zwei Sekunden Bild und dann den Ton dazu. Darauf muss ffmpeg warten, sonst springt die Zeit
        // zurück, und Chromium verwirft alles
        b.addAll(List.of("-f", "webm", "-live", "1", "-cluster_time_limit", "200", "-max_interleave_delta", "30000000", "-flush_packets", "1", "pipe:1"));
        return b;
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "Stream %s (%d Sitzungen)", kurz(), nummern);
    }
}
