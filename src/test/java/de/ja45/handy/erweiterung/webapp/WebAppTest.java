package de.ja45.handy.erweiterung.webapp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class WebAppTest {
    private static WebAppTab.Zustand lesen(String json) {
        return WebAppTab.lesen(JsonParser.parseString(json).getAsJsonObject());
    }

    @Test
    void zustandDerSeite() {
        WebAppTab.Zustand z = lesen("{\"t\":\"zustand\",\"pfad\":\"/watch\",\"daheim\":true,\"tippt\":false,\"da\":true,\"voll\":true,"
                + "\"regler\":[[12,331,786,28],[1,2]],\"v\":{\"l\":true,\"s\":false,\"e\":false,\"w\":false,\"b\":1280,\"h\":720,\"r\":[85,0,640,360],\"live\":false}}");
        assertEquals("/watch", z.pfad());
        assertTrue(z.daheim() && z.da() && !z.tippt());
        assertEquals(1, z.regler().size(), "unvollständige Regler fallen weg");
        assertArrayEquals(new float[] {12, 331, 786, 28}, z.regler().get(0));
        assertTrue(z.video().hoerbar());
        assertFalse(z.video().hochkant());
        assertArrayEquals(new float[] {85, 0, 640, 360}, z.video().ort());
    }

    @Test
    void ohneVideoUndMitUnsinn() {
        assertNull(lesen("{\"pfad\":\"/\"}").video());
        WebAppTab.Video v = lesen("{\"v\":{\"l\":\"ja\",\"b\":\"x\",\"r\":[1,\"a\"],\"h\":5}}").video();
        assertFalse(v.laeuft());
        assertEquals(0, v.b());
        assertEquals(4, v.ort().length);
    }

    @Test
    void stummesVideoIstNichtHoerbar() {
        assertFalse(lesen("{\"v\":{\"l\":true,\"s\":true,\"b\":9,\"h\":16,\"r\":[0,0,9,16]}}").video().hoerbar());
        assertTrue(lesen("{\"v\":{\"l\":true,\"s\":true,\"b\":9,\"h\":16,\"r\":[0,0,9,16]}}").video().hochkant());
    }

    @Test
    void skriptIstVollstaendig() {
        for (WebApp a : WebApps.alle()) {
            String s = WebAppTab.skript(a, 0.5f);
            assertFalse(s.contains("__HANDY_APP__"));
            assertFalse(s.contains("__HANDY_ICH__"));
            assertTrue(s.contains("__HANDY_POST__"), "den geheimen Pfad setzt die Leitung ein");
            assertTrue(s.contains("\"laut\":0.5"));
            assertTrue(s.contains("\"" + a.hosts.get(0) + "\""));
        }
    }

    @Test
    void ansichtNenntDieHandyMod() {
        var handy = WebAppTab.ansicht(false);
        String ua = handy.get(0).werte().get("userAgent").getAsString();
        assertTrue(ua.contains("Android") && ua.contains("Mobile") && ua.contains("HandyMod/"), ua);
        assertTrue(handy.get(1).werte().get("enabled").getAsBoolean());
        var pc = WebAppTab.ansicht(true);
        assertEquals("", pc.get(0).werte().get("userAgent").getAsString());
        assertFalse(pc.get(1).werte().get("enabled").getAsBoolean());
    }

    @Test
    void kleinesFensterGroesse() {
        assertArrayEquals(new float[] {160, 90}, KleinesFenster.masse(160, 16 / 9f, 600, 300), 0.01f);
        assertArrayEquals(new float[] {90, 160}, KleinesFenster.masse(160, 9 / 16f, 600, 300), 0.01f, "hochkant so hoch wie sonst breit");
        float[] gross = KleinesFenster.masse(900, 9 / 16f, 600, 300);
        assertEquals(300, gross[1], 0.01f, "nie höher als das Fenster");
        assertEquals(9 / 16f, gross[0] / gross[1], 0.001f);
    }

    @Test
    void leiserUndWiederLauter() {
        float v = 1;
        int hin = 0;
        while (v > Leiser.LEISE) {
            v = Leiser.naechster(v, true);
            hin++;
        }
        assertTrue(hin <= 11, "in gut einer halben Sekunde leise, waren " + hin + " Ticks");
        assertEquals(Leiser.LEISE, v);
        while (v < 1) {
            v = Leiser.naechster(v, false);
        }
        assertEquals(1, v);
        assertEquals(1, Leiser.naechster(1, false));
    }

    @Test
    void kaputteEinstellungen() {
        WebAppDaten d = new WebAppDaten();
        d.querBreite = Float.NaN;
        d.querX = 7;
        d.miniBreite = 0;
        d.miniX = -9;
        d.laut = Float.POSITIVE_INFINITY;
        d.pruefen();
        assertEquals(0.46f, d.querBreite);
        assertEquals(1, d.querX);
        assertEquals(WebAppDaten.MINI_MIN, d.miniBreite);
        assertEquals(-1, d.miniX);
        assertEquals(1, d.laut);
    }
}
