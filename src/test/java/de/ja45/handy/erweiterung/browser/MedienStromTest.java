package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Mit echtem ffmpeg, falls eins auf dem Rechner ist. */
@Timeout(60)
class MedienStromTest {
    private MedienStrom strom;

    @BeforeEach
    void vorbereiten() throws Exception {
        assumeTrue(Ffmpeg.finden() != null, "kein ffmpeg da");
        Ffmpeg.holen().get(20, TimeUnit.SECONDS);
        strom = MedienStrom.holen("test" + System.nanoTime());
    }

    @AfterEach
    void aufraeumen() {
        if (strom != null) {
            strom.schliessen();
        }
    }

    /** Kopf und Stücke (moof + mdat) einer Beispieldatei. */
    private static List<byte[]> teile(String name) throws IOException {
        byte[] d = Mp4StueckeTest.datei(name);
        List<byte[]> l = new ArrayList<>();
        int von = 0;
        for (int p = 0; p < d.length;) {
            int g = (int) Mp4Stuecke.u32(d, p);
            String typ = new String(d, p + 4, 4);
            if (typ.equals("moof") || typ.equals("mfra")) {
                l.add(Arrays.copyOfRange(d, von, p));
                von = p;
            }
            p += g;
        }
        return l;
    }

    private static List<Integer> nummern(String json) {
        JsonArray a = JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("s");
        List<Integer> l = new ArrayList<>();
        a.forEach(e -> l.add(e.getAsJsonArray().get(0).getAsInt()));
        return l;
    }

    /** Welche Zeiten laut Antwort dazugekommen sind: Sitzung, von, bis. */
    private static List<double[]> bereiche(String json) {
        List<double[]> l = new ArrayList<>();
        JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("b").forEach(e -> {
            JsonArray a = e.getAsJsonArray();
            l.add(new double[] {a.get(0).getAsInt(), a.get(1).getAsDouble(), a.get(2).getAsDouble()});
        });
        return l;
    }

    /** Was gerade abholbar ist, ohne auf mehr zu warten. */
    private static byte[] bisher(MedienStrom.Sitzung s) {
        ByteArrayOutputStream aus = new ByteArrayOutputStream();
        byte[] puffer = new byte[7000];
        int n;
        while ((n = s.lesen(puffer, puffer.length, () -> { })) > 0) {
            aus.write(puffer, 0, n);
        }
        return aus.toByteArray();
    }

    private String schick(byte[] b) throws Exception {
        return strom.anhaengen(b, 0, false, false).get(20, TimeUnit.SECONDS);
    }

    /** Liest eine Sitzung bis zum Ende. */
    private static byte[] alles(MedienStrom.Sitzung s) throws Exception {
        ByteArrayOutputStream aus = new ByteArrayOutputStream();
        byte[] puffer = new byte[7000];
        while (true) {
            CompletableFuture<Void> weiter = new CompletableFuture<>();
            int n = s.lesen(puffer, puffer.length, () -> weiter.complete(null));
            if (n < 0) {
                return aus.toByteArray();
            }
            if (n == 0) {
                weiter.get(20, TimeUnit.SECONDS);
            } else {
                aus.write(puffer, 0, n);
            }
        }
    }

    /** Zeiten aller Bilder oder Töne, wie ffmpeg sie in der Ausgabe sieht. */
    private static WebmZeit zeit(byte[] webm) {
        WebmZeit z = new WebmZeit();
        z.dazu(webm, webm.length);
        return z;
    }

    private static double ersteZeit(byte[] webm) {
        for (int i = 0; i + 8 < webm.length; i++) {
            if (webm[i] == 0x1F && webm[i + 1] == 0x43 && (webm[i + 2] & 0xFF) == 0xB6 && webm[i + 3] == 0x75) {
                WebmZeit z = new WebmZeit();
                for (int n = i + 4; n < Math.min(webm.length, i + 40); n++) {
                    z = new WebmZeit();
                    z.dazu(Arrays.copyOfRange(webm, i, n), n - i);
                    if (!Double.isNaN(z.bis())) {
                        return z.bis();
                    }
                }
            }
        }
        return Double.NaN;
    }

    @Test
    void ganzerStromMitDenselbenZeiten() throws Exception {
        List<Integer> neu = new ArrayList<>();
        for (byte[] t : teile("beides.mp4")) {
            neu.addAll(nummern(schick(t)));
        }
        neu.addAll(nummern(strom.schluss().get()));
        assertEquals(List.of(1), neu);
        MedienStrom.Sitzung s = strom.sitzung(1);
        assertEquals("video/webm; codecs=\"vp8,opus\"", s.mime);
        byte[] webm = alles(s);
        assertEquals(0x1A, webm[0]); // WebM-Anfang
        // Nichts fehlt: weder der Anfang noch das Ende
        assertEquals(0, ersteZeit(webm), 0.07);
        assertEquals(6, zeit(webm).bis(), 0.1);
    }

    @Test
    void angehaengtHeisstUmgewandelt() throws Exception {
        String r = schick(Mp4StueckeTest.datei("bild.mp4")); // sechs Sekunden am Stück
        List<double[]> b = bereiche(r);
        assertEquals(1, b.size());
        assertEquals(1, b.get(0)[0]);
        assertEquals(0, b.get(0)[1], 0.07);
        assertEquals(6, b.get(0)[2], 0.1);
        // Player sehen jetzt im Puffer nach. Bis auf den kleinen Rest, den ffmpeg zurückhält, muss dort alles sein
        assertTrue(zeit(bisher(strom.sitzung(1))).bis() > 4.9);
    }

    @Test
    void kleineHappenBleibenNichtHaengen() throws Exception {
        byte[] d = Mp4StueckeTest.datei("beides.mp4");
        double bis = 0;
        long anfang = System.nanoTime();
        for (int p = 0; p < d.length; p += 900) {
            for (double[] b : bereiche(strom.anhaengen(Arrays.copyOfRange(d, p, Math.min(d.length, p + 900)), 0, false, false).get(5, TimeUnit.SECONDS))) {
                assertTrue(b[2] >= bis - 0.001, "rückwärts: nach " + bis + " kommt " + Arrays.toString(b));
                bis = b[2];
            }
        }
        assertEquals(6, bis, 0.1);
        assertTrue(System.nanoTime() - anfang < 15_000_000_000L, "wartet dauernd auf den Stillstand");
        strom.schluss();
        assertEquals(6, zeit(alles(strom.sitzung(1))).bis(), 0.1);
    }

    /** Prüft so streng wie Chromium: Im Cluster darf kein Bild oder Ton vor dem davor liegen und keins vor dem Anfang des Clusters. */
    private static int falscheReihenfolge(byte[] d) {
        int fehler = 0;
        int bloecke = 0;
        long letzter = 0;
        for (int p = 0; p < d.length;) {
            int id = 0;
            int n = Integer.numberOfLeadingZeros(d[p] & 0xFF) - 23;
            for (int i = 0; i < n; i++) {
                id = id << 8 | d[p++] & 0xFF;
            }
            n = Integer.numberOfLeadingZeros(d[p] & 0xFF) - 23;
            long g = d[p++] & 0xFF >> n;
            for (int i = 1; i < n; i++) {
                g = g << 8 | d[p++] & 0xFF;
            }
            switch (id) {
                case 0x18538067, 0xA0 -> {
                    // hineinschauen
                }
                case 0x1F43B675 -> letzter = 0;
                case 0xA3, 0xA1 -> {
                    int t = (short) ((d[p + 1] & 0xFF) << 8 | d[p + 2] & 0xFF);
                    fehler += t < letzter ? 1 : 0;
                    letzter = t;
                    bloecke++;
                    p += (int) g;
                }
                default -> p += (int) g;
            }
        }
        assertTrue(bloecke > 50, "nur " + bloecke);
        return fehler;
    }

    @Test
    void bildUndTonStehenInDerRichtigenReihenfolge() throws Exception {
        // In lang.mp4 kommen erst zwei Sekunden Bild und dann der Ton dazu. Springt die Zeit zurück, verwirft Chromium alles
        for (String name : List.of("lang.mp4", "beides.mp4", "schnitt.mp4")) {
            for (int ab : new int[] {1, 2}) { // von Anfang an und ab der Mitte
                MedienStrom m = MedienStrom.holen(name + ab);
                List<byte[]> t = teile(name);
                m.anhaengen(t.get(0), 0, false, false);
                for (byte[] b : t.subList(name.equals("beides.mp4") ? ab * 10 - 9 : ab, t.size())) {
                    m.anhaengen(b, 0, false, false).get(20, TimeUnit.SECONDS);
                }
                m.schluss();
                assertEquals(0, falscheReihenfolge(alles(m.sitzung(1))), name + " ab Stück " + ab);
                m.schliessen();
            }
        }
    }

    @Test
    void amEndeKommtAuchDerRest() throws Exception {
        List<byte[]> t = teile("bild.mp4");
        for (int i = 0; i < 5; i++) {
            schick(t.get(i));
        }
        byte[] halb = t.get(5);
        strom.anhaengen(Arrays.copyOf(halb, halb.length / 2), 0, false, false).get(5, TimeUnit.SECONDS);
        MedienStrom.Sitzung s = strom.sitzung(1);
        Thread.sleep(700);
        strom.rest(); // mitten im Stück darf nichts abreißen
        double bis = bereiche(schick(Arrays.copyOfRange(halb, halb.length / 2, halb.length))).get(0)[2];
        byte[] vorne = bisher(s);
        assertTrue(zeit(vorne).bis() < bis - 0.1, "ffmpeg hält nichts zurück?");
        Thread bitten = Thread.ofVirtual().start(() -> { // so wie die Seite: immer wieder, bis ffmpeg nichts mehr zu tun hat
            while (!Thread.currentThread().isInterrupted()) {
                strom.rest();
                java.util.concurrent.locks.LockSupport.parkNanos(100_000_000);
            }
        });
        ByteArrayOutputStream ganz = new ByteArrayOutputStream();
        ganz.writeBytes(vorne);
        ganz.writeBytes(alles(s)); // kommt zum Ende
        bitten.interrupt();
        assertEquals(bis, zeit(ganz.toByteArray()).bis(), 0.08);
        assertEquals(List.of(2), nummern(schick(t.get(6))));
    }

    @Test
    void geratenBilddauerWirdGestrichen() {
        byte[] b = new byte[60];
        byte[] dauer = {0x23, (byte) 0xE3, (byte) 0x83, (byte) 0x84, 0x01, (byte) 0xFC, (byte) 0xA0, 0x55};
        System.arraycopy(dauer, 0, b, 20, dauer.length);
        assertFalse(MedienStrom.ohneBilddauer(b, 24), "Angabe erst halb da");
        assertEquals(0x23, b[20]);
        assertFalse(MedienStrom.ohneBilddauer(b, 40), "noch kein Bild");
        assertEquals((byte) 0xEC, b[20]);
        assertEquals((byte) 0x86, b[21]);
        System.arraycopy(new byte[] {0x1F, 0x43, (byte) 0xB6, 0x75}, 0, b, 40, 4);
        assertTrue(MedienStrom.ohneBilddauer(b, 60));
    }

    @Test
    void befehlPasstZuDenSpuren() {
        Mp4Stuecke.Spur bild = new Mp4Stuecke.Spur(1, true, "avc1", 90_000, 0, 0, 0, 1920, 1080);
        Mp4Stuecke.Spur ton = new Mp4Stuecke.Spur(2, false, "mp4a", 48_000, 0, 0, 0, 0, 0);
        assertEquals("audio/webm; codecs=\"opus\"", MedienStrom.typ(List.of(ton)));
        assertEquals("video/webm; codecs=\"vp8\"", MedienStrom.typ(List.of(bild)));
        assertFalse(MedienStrom.befehl("ffmpeg", List.of(ton), 8, "libopus").contains("libvpx"));
        List<String> b = MedienStrom.befehl("ffmpeg", List.of(bild, ton), 16, "libopus");
        assertEquals("1", b.get(b.lastIndexOf("-threads") + 1), "mehr Fäden brechen ein, sobald das Spiel den Prozessor auslastet");
        assertTrue(b.lastIndexOf("-threads") > b.indexOf("-c:v"));
        assertTrue(b.contains("libvpx") && b.contains("libopus"));
        assertFalse(b.contains("+nobuffer"), "damit fehlt der Anfang");
        // auf schwachen Rechnern kleiner
        assertTrue(b.contains("scale='min(1280,iw)':-2"));
        assertTrue(MedienStrom.befehl("ffmpeg", List.of(bild), 2, null).contains("scale='min(854,iw)':-2"));
    }

    @Test
    void sprungBeginntEineNeueSitzungAbDerRichtigenZeit() throws Exception {
        List<byte[]> t = teile("bild.mp4");
        List<Integer> neu = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            neu.addAll(nummern(schick(t.get(i))));
        }
        // gespult: weiter bei Sekunde 4 (dort beginnt ein Schlüsselbild)
        for (int i = 9; i < t.size(); i++) {
            neu.addAll(nummern(schick(t.get(i))));
        }
        neu.addAll(nummern(strom.schluss().get()));
        assertEquals(List.of(1, 2), neu);
        MedienStrom.Sitzung zweite = strom.sitzung(2);
        alles(strom.sitzung(1));
        assertEquals(4, ersteZeit(alles(zweite)), 0.1);
    }

    @Test
    void neuerVersatzBeginntEineNeueSitzung() throws Exception {
        List<byte[]> t = teile("bild.mp4");
        schick(t.get(0));
        schick(t.get(1));
        String r = strom.anhaengen(t.get(2), 12.5, false, false).get(20, TimeUnit.SECONDS);
        JsonArray s = JsonParser.parseString(r).getAsJsonObject().getAsJsonArray("s").get(0).getAsJsonArray();
        assertEquals(12.5, s.get(1).getAsDouble());
    }

    @Test
    void verwerfenBeendetDieLaufendeSitzung() throws Exception {
        List<byte[]> t = teile("bild.mp4");
        schick(t.get(0));
        schick(t.get(1));
        MedienStrom.Sitzung alt = strom.sitzung(1);
        assertNotNull(alt);
        String r = strom.anhaengen(t.get(9), 0, true, true).get(20, TimeUnit.SECONDS);
        assertEquals(List.of(2), nummern(r));
        assertEquals(-1, alt.lesen(new byte[10], 10, () -> { }), "die alte Sitzung liefert nichts mehr");
    }

    @Test
    void schliessenBeendetFfmpeg() throws Exception {
        List<byte[]> t = teile("bild.mp4");
        schick(t.get(0));
        schick(t.get(1));
        assertTrue(MedienStrom.laufend() >= 1);
        MedienStrom.Sitzung s = strom.sitzung(1);
        CompletableFuture<Void> geweckt = new CompletableFuture<>();
        while (s.lesen(new byte[60_000], 60_000, () -> geweckt.complete(null)) > 0) {
            Thread.onSpinWait();
        }
        strom.schliessen();
        geweckt.get(5, TimeUnit.SECONDS); // wer noch wartet, erfährt es
        assertTrue(strom.geschlossen());
        assertEquals(-1, s.lesen(new byte[10], 10, () -> { }));
    }

    @Test
    void stueckOhneKopfWirdAbgelehnt() throws Exception {
        byte[] nurStueck = teile("bild.mp4").get(3);
        ExecutionException e = assertThrows(ExecutionException.class, () -> strom.anhaengen(nurStueck, 0, false, false).get(5, TimeUnit.SECONDS));
        assertTrue(e.getCause().getMessage().contains("ohne Kopf"));
        assertFalse(strom.kaputt());
    }
}
