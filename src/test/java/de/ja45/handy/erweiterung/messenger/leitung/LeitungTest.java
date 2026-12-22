package de.ja45.handy.erweiterung.messenger.leitung;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;

class LeitungTest {
    @Test
    void verschluesseltUndErkenntFremdes() throws Exception {
        Schluessel a = new Schluessel("anruf");
        Schluessel b = new Schluessel("anruf");
        Schluessel fremd = new Schluessel("anruf");
        assertFalse(a.bereit());
        a.gegenueber(b.oeffentlich());
        b.gegenueber(a.oeffentlich());
        fremd.gegenueber(b.oeffentlich());
        byte[] klar = "Hallo Bo".getBytes(StandardCharsets.UTF_8);
        byte[] zu = a.zu(klar, false);
        assertFalse(new String(zu, StandardCharsets.ISO_8859_1).contains("Hallo"));
        assertArrayEquals(klar, b.auf(zu, zu.length));
        assertNull(a.auf(zu, zu.length), "eigene Richtung hat einen anderen Schlüssel");
        assertNull(b.auf(fremd.zu(klar, false), zu.length));
        zu[12] ^= 1;
        assertNull(b.auf(zu, zu.length), "verändertes Paket");
        assertEquals(1, Schluessel.nummer(zu));
        assertTrue(Schluessel.nummer(a.zu(klar, true)) < 0, "Pings zählen getrennt");
    }

    @Test
    void stunAntwortLesen() {
        // Beispiel aus RFC 5769 (IPv4): 192.0.2.1 Port 32853
        byte[] kennung = HexFormat.of().parseHex("b7e7a701bc34d686fa87dfae");
        byte[] d = HexFormat.of().parseHex("0101003c2112a442b7e7a701bc34d686fa87dfae"
                + "8022000b7465737420766563746f7220" + "002000080001a147e112a643"
                + "000800142b91f599fd9e90c38c7489f92af9ba53f06be7d7" + "80280004c07d4c96");
        var a = Stun.antwort(d, d.length, kennung);
        assertNotNull(a);
        assertEquals("192.0.2.1", a.getAddress().getHostAddress());
        assertEquals(32853, a.getPort());
        assertNull(Stun.antwort(d, d.length, new byte[12]), "Antwort auf eine andere Anfrage");
        assertNull(Stun.antwort(new byte[] {1, 1, 0}, 3, kennung));
        assertEquals(20, Stun.anfrage(kennung).length);
    }

    @Test
    void rateBremstBeiStauUndErholtSich() {
        Rate r = new Rate(1000, 100, 5000, 70);
        long t = 0;
        for (int i = 0; i < 60; i++) {
            r.bericht(t += 100, 0, 5, 1000, r.kbit());
        }
        int oben = r.kbit();
        assertTrue(oben > 2000, "steigt nur auf " + oben);
        for (int i = 0; i < 10; i++) {
            r.bericht(t += 100, 0, 300, 900, r.kbit());
        }
        assertTrue(r.kbit() < 900, "bremst nur auf " + r.kbit());
        int unten = r.kbit();
        for (int i = 0; i < 50; i++) {
            r.bericht(t += 100, 0.01, 10, unten, r.kbit());
        }
        assertTrue(r.kbit() > unten * 1.2);
        // einzelne verlorene Pakete sind kein Grund zu bremsen
        int vorher = r.kbit();
        for (int i = 0; i < 20; i++) {
            r.bericht(t += 100, i % 5 == 0 ? 0.12 : 0, 10, vorher, vorher);
        }
        assertTrue(r.kbit() >= vorher);
    }

    @Test
    void stufenPassenSichAn() {
        assertEquals(new Stufen.Wahl(5, 60), Stufen.waehlen(Stufen.AUTO, 5000, 12, 1000, 5, 144, null));
        assertEquals(5, Stufen.waehlen(Stufen.SCHARF, 2000, 12, 1000, 5, 144, null).stufe());
        assertEquals(30, Stufen.waehlen(Stufen.SCHARF, 5000, 12, 1000, 5, 144, null).fps());
        assertEquals(new Stufen.Wahl(3, 30), Stufen.waehlen(Stufen.AUTO, 900, 12, 1000, 5, 144, null));
        assertEquals(3, Stufen.waehlen(Stufen.AUTO, 5000, 12, 1000, 3, 144, null).stufe(), "mehr sieht der andere nicht");
        assertEquals(3, Stufen.waehlen(Stufen.AUTO, 5000, 12, 430, 5, 144, null).stufe(), "Kamera hat nicht mehr Pixel");
        assertEquals(30, Stufen.waehlen(Stufen.AUTO, 5000, 12, 1000, 5, 60, null).fps(), "Minecraft geht vor");
        Stufen.Wahl langsam = Stufen.waehlen(Stufen.AUTO, 5000, 60, 1000, 5, 144, null);
        assertTrue(langsam.fps() >= 30 && langsam.stufe() < 5, "langsamer PC: " + langsam);
        assertTrue(Stufen.waehlen(Stufen.SPAREN, 600, 12, 1000, 5, 144, null).stufe() <= 3);
        // kein Hin und Her knapp an der Grenze
        Stufen.Wahl drei = new Stufen.Wahl(3, 60);
        assertEquals(3, Stufen.waehlen(Stufen.AUTO, 1450, 12, 1000, 5, 144, drei).stufe());
        assertEquals(4, Stufen.waehlen(Stufen.AUTO, 1450, 12, 1000, 5, 144, new Stufen.Wahl(4, 60)).stufe());
        assertEquals(5, Stufen.fuerHoehe(1300));
        assertEquals(1, Stufen.fuerHoehe(200));
    }

    @Test
    void bilderKommenGeordnetUndFehlendesWirdNachgefordert() {
        List<String> aus = new ArrayList<>();
        List<String> bitten = new ArrayList<>();
        BildEmpfang e = new BildEmpfang(new BildEmpfang.Ziel() {
            @Override
            public void bild(byte[] daten, long zeit) {
                aus.add(new String(daten, StandardCharsets.UTF_8));
            }

            @Override
            public void nachfordern(int nr, int[] fehlt) {
                bitten.add(nr + ":" + java.util.Arrays.toString(fehlt));
            }

            @Override
            public void vollbildBitte() {
                bitten.add("voll");
            }
        });
        e.teil(65535, 0, 1, true, 0, "V".getBytes(), 1000, false);
        e.teil(0, 1, 2, false, 0, "b".getBytes(), 1010, false);
        e.teil(1, 0, 1, false, 0, "c".getBytes(), 1020, false);
        assertEquals(List.of("V"), aus);
        e.takt(1040, true);
        assertEquals(List.of("0:[0]"), bitten);
        e.teil(0, 0, 2, false, 0, "a".getBytes(), 1050, false);
        assertEquals(List.of("V", "ab", "c"), aus);
        e.teil(0, 0, 2, false, 0, "a".getBytes(), 1055, false); // doppelt
        e.teil(3, 0, 1, false, 0, "e".getBytes(), 1060, false); // 2 fehlt ganz
        for (long t = 1070; t < 1400; t += 10) {
            e.takt(t, true);
        }
        assertTrue(bitten.contains("2:[]"), bitten.toString());
        assertEquals("voll", bitten.get(bitten.size() - 1));
        assertEquals(3, aus.size());
        e.teil(4, 0, 1, true, 0, "N".getBytes(), 1500, false);
        e.teil(5, 0, 1, false, 0, "O".getBytes(), 1510, false);
        assertEquals(List.of("V", "ab", "c", "N", "O"), aus);
    }

    @Test
    void tonPufferUeberbruecktLuecken() {
        TonPuffer p = new TonPuffer(2);
        short[] s = new short[TonPuffer.BLOCK];
        java.util.Arrays.fill(s, (short) 5000);
        assertNull(p.naechster());
        p.pcm(s);
        assertNull(p.naechster(), "erst mit etwas Vorrat anfangen");
        p.pcm(s);
        assertNotNull(p.naechster());
        assertNotNull(p.naechster());
        assertTrue(p.pegel() > 0.5f);
        int leer = 0;
        for (int i = 0; i < 10; i++) {
            leer += p.naechster() == null ? 1 : 0;
        }
        assertTrue(leer >= 6, "nach kurzer Überbrückung ist Stille");
        assertEquals(0f, p.pegel());
    }
}
