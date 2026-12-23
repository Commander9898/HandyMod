package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class Mp4StueckeTest {
    /** Schreibt mit, was der Zerleger meldet. */
    private static final class Mitschrift implements Mp4Stuecke.Ziel {
        final List<String> kopfe = new ArrayList<>();
        final List<double[]> stuecke = new ArrayList<>();
        final ByteArrayOutputStream alles = new ByteArrayOutputStream();

        @Override
        public void kopf(byte[] bytes, List<Mp4Stuecke.Spur> spuren) {
            StringBuilder sb = new StringBuilder();
            for (Mp4Stuecke.Spur s : spuren) {
                sb.append(s.codec()).append(' ').append(s.breite()).append('x').append(s.hoehe()).append(' ').append(s.takt()).append(';');
            }
            kopfe.add(sb.toString());
            alles.writeBytes(bytes);
        }

        @Override
        public void stueck(byte[] moof, List<Mp4Stuecke.Teil> teile) {
            stuecke.add(new double[] {teile.stream().mapToDouble(Mp4Stuecke.Teil::von).min().orElseThrow(),
                    teile.stream().mapToDouble(Mp4Stuecke.Teil::bis).max().orElseThrow()});
            alles.writeBytes(moof);
        }

        @Override
        public void daten(byte[] b, int ab, int anzahl) {
            alles.write(b, ab, anzahl);
        }
    }

    /** Was vom laufenden Stück in jeder Spur da ist: Spur → {ab, da}. */
    private static Map<Integer, double[]> stand(Mp4Stuecke z) {
        Map<Integer, double[]> m = new TreeMap<>();
        z.stand((spur, ab, da) -> m.put(spur, new double[] {ab, da}));
        return m;
    }

    static byte[] datei(String name) throws IOException {
        try (var ein = Mp4StueckeTest.class.getResourceAsStream("/stream/" + name)) {
            return ein.readAllBytes();
        }
    }

    @Test
    void spurenUndZeiten() throws IOException {
        Mitschrift m = new Mitschrift();
        new Mp4Stuecke(m).dazu(datei("beides.mp4"));
        assertEquals(List.of("avc1 192x108 15360;mp4a 0x0 44100;"), m.kopfe);
        assertEquals(0, m.stuecke.get(0)[0], 0.05);
        double[] letztes = m.stuecke.get(m.stuecke.size() - 1);
        assertEquals(6, letztes[1], 0.1);
        for (double[] s : m.stuecke) {
            assertTrue(s[1] > s[0], "Stück ohne Länge: " + Arrays.toString(s));
        }
    }

    @Test
    void stueckeSchliessenAneinanderAn() throws IOException {
        Mitschrift m = new Mitschrift();
        new Mp4Stuecke(m).dazu(datei("bild.mp4"));
        for (int i = 1; i < m.stuecke.size(); i++) {
            assertEquals(m.stuecke.get(i - 1)[1], m.stuecke.get(i)[0], 0.002, "Lücke vor Stück " + i);
        }
    }

    @Test
    void beliebigZerschnittenKommtDasselbeHeraus() throws IOException {
        byte[] d = datei("beides.mp4");
        Mitschrift ganz = new Mitschrift();
        new Mp4Stuecke(ganz).dazu(d);
        Random zufall = new Random(7);
        for (int versuch = 0; versuch < 20; versuch++) {
            Mitschrift m = new Mitschrift();
            Mp4Stuecke z = new Mp4Stuecke(m);
            for (int p = 0; p < d.length;) {
                int n = Math.min(d.length - p, 1 + zufall.nextInt(versuch < 3 ? 7 : 5000));
                z.dazu(Arrays.copyOfRange(d, p, p + n));
                p += n;
            }
            assertEquals(ganz.stuecke.size(), m.stuecke.size());
            assertArrayEquals(ganz.alles.toByteArray(), m.alles.toByteArray());
        }
    }

    @Test
    void halbesStueckZaehltNurSoWeitEsDaIst() throws IOException {
        for (String name : List.of("bild.mp4", "beides.mp4", "schnitt.mp4")) {
            byte[] d = datei(name);
            Mitschrift m = new Mitschrift();
            Mp4Stuecke z = new Mp4Stuecke(m);
            int stuecke = 0;
            Map<Integer, double[]> vorher = Map.of();
            Map<Integer, Integer> zwischen = new TreeMap<>();
            for (int p = 0; p < d.length; p++) {
                boolean fertig = z.amEnde();
                z.dazu(new byte[] {d[p]});
                Map<Integer, double[]> da = stand(z);
                if (m.stuecke.size() > stuecke) {
                    stuecke = m.stuecke.size();
                    assertTrue(da.isEmpty(), "erst der Kopf ist da");
                    assertFalse(z.amEnde());
                    vorher = Map.of();
                    zwischen.clear();
                }
                for (var e : da.entrySet()) {
                    double[] v = vorher.get(e.getKey());
                    assertTrue(v == null || e.getValue()[1] >= v[1], "rückwärts");
                    if (v == null || e.getValue()[1] > v[1]) {
                        zwischen.merge(e.getKey(), 1, Integer::sum);
                    }
                }
                assertTrue(da.size() >= vorher.size());
                vorher = da;
                if (!fertig && z.amEnde() && stuecke > 0 && !da.isEmpty()) {
                    double[] s = m.stuecke.get(stuecke - 1);
                    String wo = name + ", Stück " + stuecke + ": " + zwischen;
                    assertEquals(s[1], da.values().stream().mapToDouble(v -> v[1]).max().orElseThrow(), 0.15, wo);
                    assertTrue(s[1] - s[0] < 0.3 || zwischen.values().stream().allMatch(n -> n >= 5), wo);
                }
            }
            assertTrue(stuecke > 2);
        }
    }

    @Test
    void schnittlisteZaehlt() throws IOException {
        byte[] d = datei("schnitt.mp4");
        Mitschrift m = new Mitschrift();
        Mp4Stuecke z = new Mp4Stuecke(m);
        int p = 0;
        while (m.stuecke.isEmpty() || !z.amEnde()) {
            z.dazu(new byte[] {d[p++]});
        }
        // Bild: 25 Bilder zu 0,04 s, das erste ist laut Schnittliste bei 0 zu sehen. Ton: 45 × 1024 Werte, die ersten 1024 davor
        Map<Integer, double[]> da = stand(z);
        assertArrayEquals(new double[] {0, 1}, da.get(1), 0.001);
        assertArrayEquals(new double[] {-1024 / 48000.0, 44 * 1024 / 48000.0}, da.get(2), 0.001);
    }

    @Test
    void nachAbbruchBeginntEinNeuesStueck() throws IOException {
        byte[] d = datei("bild.mp4");
        Mitschrift m = new Mitschrift();
        Mp4Stuecke z = new Mp4Stuecke(m);
        z.dazu(Arrays.copyOf(d, d.length / 2)); // mittendrin aufgehört
        int vorher = m.stuecke.size();
        z.zuruecksetzen();
        z.dazu(d);
        assertEquals(2, m.kopfe.size());
        assertTrue(m.stuecke.size() > vorher + 5);
    }

    @Test
    void unsinnWirdAbgelehnt() {
        assertThrows(IOException.class, () -> new Mp4Stuecke(new Mitschrift()).dazu("<html>Das ist kein Video</html>".getBytes()));
    }
}
