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
        var handy = WebAppTab.ansicht(WebApps.YOUTUBE, false);
        String ua = handy.get(0).werte().get("userAgent").getAsString();
        assertTrue(ua.contains("Android") && ua.contains("Mobile") && ua.contains("HandyMod/"), ua);
        assertTrue(handy.get(1).werte().get("enabled").getAsBoolean());
        var pc = WebAppTab.ansicht(WebApps.YOUTUBE, true);
        assertEquals("", pc.get(0).werte().get("userAgent").getAsString());
        assertFalse(pc.get(1).werte().get("enabled").getAsBoolean());
    }

    @Test
    void mausIstNurInDerHandyAnsichtEinFinger() {
        for (WebApp a : WebApps.alle()) {
            for (boolean pc : new boolean[] {false, true}) {
                var b = WebAppTab.ansicht(a, pc).stream().filter(x -> x.name().equals("Emulation.setEmitTouchEventsForMouse")).findFirst().orElseThrow();
                assertEquals(!pc, b.werte().get("enabled").getAsBoolean());
            }
        }
    }

    @Test
    void eingebetteteSeiten() {
        WebAppTab.Zustand z = lesen("{\"pfad\":\"/login\",\"tippt\":true,\"fremdes\":true,\"rahmen\":[[40,200,302,78],[1]]}");
        assertTrue(z.fremdes() && z.imRahmen(66, 235) && !z.imRahmen(20, 235) && !z.imRahmen(66, 278));
        assertFalse(lesen("{\"pfad\":\"/\"}").imRahmen(1, 1));
    }

    @Test
    void discordIstEinTabletMitChrome() {
        String ua = WebAppTab.ansicht(WebApps.DISCORD, false).get(0).werte().get("userAgent").getAsString();
        assertTrue(ua.contains("Android") && ua.contains("Chrome/") && ua.contains("HandyMod/"), ua);
        assertFalse(ua.contains("Mobile"), "mit „Mobile“ schaltet Discord Sprachkanäle und Streams ab");
        String pc = WebAppTab.ansicht(WebApps.DISCORD, true).get(0).werte().get("userAgent").getAsString();
        assertTrue(pc.contains("Chrome/") && !pc.contains("Android"), pc);
    }

    @Test
    void nurDiscordBekommtMikrofonUndZusatz() {
        String d = WebAppTab.skript(WebApps.DISCORD, 1);
        assertTrue(d.contains("var erlaubt = \"discord.com\"") && d.contains("function ZUSATZ("));
        for (WebApp a : java.util.List.of(WebApps.YOUTUBE, WebApps.TWITCH)) {
            String s = WebAppTab.skript(a, 1);
            assertTrue(s.contains("var erlaubt = \"\"") && !s.contains("function ZUSATZ("), a.name);
        }
        assertFalse(d.contains("__HANDY_ERLAUBT__"));
    }

    @Test
    void sprachkanalImZustand() {
        WebAppTab.Zustand z = lesen("{\"pfad\":\"/channels/1/2\",\"sprache\":true,\"stumm\":false,\"teilt\":true,\"tiefe\":2,"
                + "\"v\":{\"l\":true,\"s\":true,\"strom\":true,\"b\":16,\"h\":9,\"r\":[0,0,16,9]}}");
        assertTrue(z.sprache() && !z.stumm() && z.teilt() && z.video().strom());
        assertEquals(2, z.tiefe());
        assertTrue(lesen("{\"pfad\":\"/\"}").stumm(), "ohne Meldung gilt das Mikrofon als aus");
    }

    @Test
    void downloadNamenSindSicher(@org.junit.jupiter.api.io.TempDir java.nio.file.Path o) throws Exception {
        assertEquals("bild.png", WebAppDateien.ziel(o, "bild.png").getFileName().toString());
        java.nio.file.Files.createFile(o.resolve("bild.png"));
        assertEquals("bild (1).png", WebAppDateien.ziel(o, "bild.png").getFileName().toString(), "nichts überschreiben");
        for (String s : new String[] {"../../etc/passwd", "..\\..\\start.bat", "C:\\x\\y.exe", "..", "", "a:b?.txt", ".bashrc", null, "CON.txt"}) {
            java.nio.file.Path p = WebAppDateien.ziel(o, s);
            assertEquals(o, p.normalize().getParent(), "bleibt im Ordner: " + s);
            assertFalse(p.getFileName().toString().matches("(?i)con\\..*|\\..*|.*[:?].*"), p.toString());
        }
        assertTrue(WebAppDateien.ziel(o, "x".repeat(400) + ".png").getFileName().toString().length() <= 120);
    }

    @Test
    void laedtNurAnhaengeVonDiscord() {
        assertTrue(WebAppDateien.erlaubt("https://cdn.discordapp.com/attachments/1/2/a.zip?ex=1"));
        assertTrue(WebAppDateien.erlaubt("https://media.discordapp.net/attachments/1/2/a.png"));
        for (String s : new String[] {"http://cdn.discordapp.com/attachments/1/2/a.zip", "https://cdn.discordapp.com.boese.de/attachments/a", "file:///etc/passwd",
                "https://cdn.discordapp.com/avatars/1", "https://boese.de/attachments/1", "", "::"}) {
            assertFalse(WebAppDateien.erlaubt(s), s);
        }
    }

    @Test
    void ausrichtungWaehlbar() {
        WebAppDaten d = WebAppDaten.get();
        d.ausrichtung = null;
        d.pruefen();
        assertEquals(WebAppDaten.Ausrichtung.AUTO, d.ausrichtung);
        WebApp a = WebApps.DISCORD;
        assertFalse(a.gedreht());
        a.ausrichtung(WebAppDaten.Ausrichtung.QUER);
        assertTrue(a.gedreht());
        a.drehen();
        assertFalse(a.gedreht(), "der Knopf dreht auch dann um");
        a.drehen();
        assertTrue(a.gedreht());
        a.ausrichtung(WebAppDaten.Ausrichtung.HOCHKANT);
        assertFalse(a.gedreht());
        a.pcUmschalten();
        assertTrue(a.gedreht(), "die PC-Ansicht braucht das Handy quer");
        a.drehen();
        assertFalse(a.gedreht() || a.pc());
        a.ausrichtung(WebAppDaten.Ausrichtung.AUTO);
        assertEquals(WebAppDaten.Ausrichtung.AUTO, WebApps.YOUTUBE.ausrichtung(), "andere Apps bleiben automatisch");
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
