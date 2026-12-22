package de.ja45.handy.relay;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RelayServerTest {
    @TempDir
    Path ordner;
    RelayServer server;

    @BeforeEach
    void starten() throws Exception {
        server = new RelayServer(0, ordner, true);
        server.starten();
    }

    @AfterEach
    void stoppen() {
        server.stoppen();
    }

    /** Kleiner Test-Client. */
    final class Client implements WebSocket.Listener {
        final LinkedBlockingQueue<JsonObject> ein = new LinkedBlockingQueue<>();
        final StringBuilder teil = new StringBuilder();
        WebSocket ws;

        Client(String name) throws Exception {
            ws = HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(URI.create("ws://127.0.0.1:" + server.port() + "/"), this).get(5, TimeUnit.SECONDS);
            assertEquals("hallo", warte("hallo").get("t").getAsString());
            senden("{\"t\":\"login\",\"name\":\"" + name + "\",\"protokoll\":1}");
            warte("willkommen");
            warte("freunde");
        }

        @Override
        public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
            teil.append(data);
            if (last) {
                ein.add(JsonParser.parseString(teil.toString()).getAsJsonObject());
                teil.setLength(0);
            }
            w.request(1);
            return null;
        }

        void senden(String json) {
            ws.sendText(json, true).join();
        }

        JsonObject warte(String typ, java.util.function.Predicate<JsonObject> passt) throws InterruptedException {
            long ende = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < ende) {
                JsonObject o = ein.poll(ende - System.currentTimeMillis(), TimeUnit.MILLISECONDS);
                if (o != null && typ.equals(o.get("t").getAsString()) && passt.test(o)) {
                    return o;
                }
            }
            fail("Keine passende Nachricht vom Typ " + typ);
            return null;
        }

        JsonObject warte(String typ) throws InterruptedException {
            long ende = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < ende) {
                JsonObject o = ein.poll(ende - System.currentTimeMillis(), TimeUnit.MILLISECONDS);
                if (o != null && typ.equals(o.get("t").getAsString())) {
                    return o;
                }
            }
            fail("Keine Nachricht vom Typ " + typ);
            return null;
        }

        void zu() {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "").join();
        }
    }

    private void befreunden(Client a, String an, Client b, String von) throws Exception {
        a.senden("{\"t\":\"anfrage\",\"an\":\"" + an + "\"}");
        b.warte("anfrage");
        b.senden("{\"t\":\"annehmen\",\"von\":\"" + von + "\"}");
        a.warte("neuer_freund");
        b.warte("neuer_freund");
    }

    @Test
    void wiederherstellenNachNeustartOhneDaten() throws Exception {
        // Server hat (wie nach einem Render-Neustart) keine Daten mehr; die Clients schicken ihre Kopie.
        String a = Mojang.offlineUuid("RA");
        String b = Mojang.offlineUuid("RB");
        String c = Mojang.offlineUuid("RC");
        String gruppe = "{\"id\":\"abcd1234abcd1234\",\"name\":\"Bauteam\",\"mitglieder\":[\"" + a + "\",\"" + b + "\"]}";
        Client ra = new Client("RA");
        ra.senden("{\"t\":\"wiederherstellen\",\"freunde\":[\"" + b + "\"],\"gruppen\":[" + gruppe + "]}");
        JsonObject f1 = ra.warte("freunde");
        assertEquals(0, f1.getAsJsonArray("liste").size(), "noch nicht befreundet – B hat sich nicht gemeldet");
        assertEquals(b, f1.getAsJsonArray("wartend").get(0).getAsString());
        JsonObject g1 = ra.warte("gruppen");
        assertEquals("abcd1234abcd1234", g1.getAsJsonArray("liste").get(0).getAsJsonObject().get("id").getAsString(), "Gruppe behält ihre Id");
        ra.warte("wiederhergestellt");
        // C behauptet, mit A befreundet und in der Gruppe zu sein – darf nicht klappen
        Client rc = new Client("RC");
        rc.senden("{\"t\":\"wiederherstellen\",\"freunde\":[\"" + a + "\"],\"gruppen\":[{\"id\":\"abcd1234abcd1234\",\"name\":\"x\",\"mitglieder\":[\"" + c + "\"]}]}");
        assertEquals(0, rc.warte("freunde").getAsJsonArray("liste").size());
        assertEquals(0, rc.warte("gruppen").getAsJsonArray("liste").size(), "fremde Gruppe nicht betretbar");
        rc.warte("wiederhergestellt");
        // B meldet sich: jetzt gegenseitig → Freunde, und B kommt zurück in die Gruppe
        Client rb = new Client("RB");
        rb.senden("{\"t\":\"wiederherstellen\",\"freunde\":[\"" + a + "\"],\"gruppen\":[" + gruppe + "]}");
        JsonObject f2 = rb.warte("freunde");
        assertEquals("RA", f2.getAsJsonArray("liste").get(0).getAsJsonObject().get("name").getAsString());
        JsonObject g2 = rb.warte("gruppen");
        assertEquals(2, g2.getAsJsonArray("liste").get(0).getAsJsonObject().getAsJsonArray("mitglieder").size());
        JsonObject f3 = ra.warte("freunde");
        boolean hatB = false;
        for (var e : f3.getAsJsonArray("liste")) {
            hatB |= e.getAsJsonObject().get("name").getAsString().equals("RB");
        }
        assertTrue(hatB, "A bekommt B als Freund zurück");
        // nach dem Entfernen entsteht die Freundschaft nicht durch eine alte Kopie wieder
        ra.senden("{\"t\":\"entfernen\",\"name\":\"RB\"}");
        ra.warte("freunde");
        rb.senden("{\"t\":\"wiederherstellen\",\"freunde\":[\"" + a + "\"]}");
        JsonObject f4 = rb.warte("freunde");
        assertEquals(0, f4.getAsJsonArray("liste").size());
    }

    @Test
    void instanzBleibtNachNeustart() throws Exception {
        Client x = new Client("IX");
        x.zu();
        String vorher = server.instanzFuerTest();
        server.stoppen();
        server = new RelayServer(0, ordner, true);
        server.starten();
        assertEquals(vorher, server.instanzFuerTest(), "gleiche Daten → gleiche Instanz");
    }

    @Test
    void gruppenanruf() throws Exception {
        Client a = new Client("CA");
        Client b = new Client("CB");
        Client c = new Client("CC");
        Client x = new Client("CX");
        befreunden(a, "CB", b, "CA");
        befreunden(a, "CC", c, "CA");
        a.senden("{\"t\":\"gruppe_neu\",\"name\":\"Crew\",\"mitglieder\":[\"CB\",\"CC\"]}");
        String g = b.warte("gruppen").getAsJsonArray("liste").get(0).getAsJsonObject().get("id").getAsString();
        c.warte("gruppen");
        // Fremder darf nicht anrufen
        x.senden("{\"t\":\"gruppenanruf_start\",\"gruppe\":\"" + g + "\",\"id\":\"fremd1\"}");
        assertTrue(x.warte("fehler").get("text").getAsString().contains("nicht in dieser Gruppe"));
        // A startet einen Videoanruf → B und C klingeln
        a.senden("{\"t\":\"gruppenanruf_start\",\"gruppe\":\"" + g + "\",\"id\":\"ganruf01\",\"video\":true}");
        JsonObject k = b.warte("gruppenanruf");
        assertEquals("CA", k.get("von").getAsString());
        assertEquals("Crew", k.get("name").getAsString());
        assertTrue(k.get("video").getAsBoolean());
        c.warte("gruppenanruf");
        // B tritt bei → alle sehen 2 Teilnehmer
        b.senden("{\"t\":\"gruppenanruf_beitreten\",\"id\":\"ganruf01\"}");
        JsonObject st = c.warte("gruppenanruf_stand", o -> o.getAsJsonArray("teilnehmer").size() == 2);
        assertEquals(g, st.get("gruppe").getAsString());
        // Audio von A geht an B (mit Absender), nicht an C (nicht drin)
        a.senden("{\"t\":\"audio\",\"id\":\"ganruf01\",\"d\":\"AAAA\"}");
        JsonObject au = b.warte("audio");
        assertEquals("CA", au.get("von").getAsString());
        // C startet auch „einen Anruf“ → landet im laufenden
        c.senden("{\"t\":\"gruppenanruf_start\",\"gruppe\":\"" + g + "\",\"id\":\"ganruf02\"}");
        JsonObject st3 = a.warte("gruppenanruf_stand", o -> o.getAsJsonArray("teilnehmer").size() == 3);
        assertEquals("ganruf01", st3.get("id").getAsString());
        // Video von C an A und B
        c.senden("{\"t\":\"video\",\"id\":\"ganruf01\",\"d\":\"BBBB\"}");
        assertEquals("CC", a.warte("video").get("von").getAsString());
        assertEquals("CC", b.warte("video").get("von").getAsString());
        // Kamera aus / stumm wird im Stand gemeldet
        b.senden("{\"t\":\"gruppenanruf_stumm\",\"id\":\"ganruf01\",\"an\":true}");
        assertNotNull(a.warte("gruppenanruf_stand", o -> {
            for (var e : o.getAsJsonArray("teilnehmer")) {
                if (e.getAsJsonObject().get("name").getAsString().equals("CB") && e.getAsJsonObject().get("stumm").getAsBoolean()) {
                    return true;
                }
            }
            return false;
        }));
        // 1:1-Anruf an jemanden im Gruppenanruf: besetzt
        Client d = new Client("CD");
        befreunden(d, "CA", a, "CD");
        d.senden("{\"t\":\"anruf\",\"an\":\"CA\",\"id\":\"einzel1\"}");
        assertEquals("besetzt", d.warte("anruf_ende").get("grund").getAsString());
        // B legt auf (Verbindung weg), A und C verlassen → vorbei
        b.zu();
        a.warte("gruppenanruf_stand", o -> o.getAsJsonArray("teilnehmer").size() == 2);
        a.senden("{\"t\":\"gruppenanruf_verlassen\",\"id\":\"ganruf01\"}");
        c.senden("{\"t\":\"gruppenanruf_verlassen\",\"id\":\"ganruf01\"}");
        assertEquals("vorbei", a.warte("gruppenanruf_ende", o -> "vorbei".equals(o.get("grund").getAsString())).get("grund").getAsString());
    }

    /** Am Ende eines Anrufs legen oft alle fast gleichzeitig auf: Danach darf niemand mehr „Anruf läuft“ gemeldet bekommen. */
    @Test
    void gruppenanrufAlleLegenGleichzeitigAuf() throws Exception {
        for (int satz = 0; satz < 10; satz++) { // immer wieder neue Spieler, sonst greift „Zu viele Nachrichten“
            Client a = new Client("GA" + satz);
            Client b = new Client("GB" + satz);
            Client c = new Client("GC" + satz);
            Client d = new Client("GD" + satz);
            String g = gruppe(a, "GA" + satz, b, "GB" + satz, c, "GC" + satz, d, "GD" + satz);
            for (int runde = 0; runde < 25; runde++) {
                String id = "runde" + (1000 + runde);
                a.senden("{\"t\":\"gruppenanruf_start\",\"gruppe\":\"" + g + "\",\"id\":\"" + id + "\"}");
                d.warte("gruppenanruf_stand", o -> id.equals(o.get("id").getAsString()));
                b.senden("{\"t\":\"gruppenanruf_beitreten\",\"id\":\"" + id + "\"}");
                c.senden("{\"t\":\"gruppenanruf_beitreten\",\"id\":\"" + id + "\"}");
                d.warte("gruppenanruf_stand", o -> o.getAsJsonArray("teilnehmer").size() == 3);
                String weg = "{\"t\":\"gruppenanruf_verlassen\",\"id\":\"" + id + "\"}";
                a.ws.sendText(weg, true);
                b.ws.sendText(weg, true);
                c.ws.sendText(weg, true);
                d.warte("gruppenanruf_ende", o -> "vorbei".equals(o.get("grund").getAsString()));
                d.senden("{\"t\":\"ping\"}");
                for (JsonObject o = d.ein.poll(5, TimeUnit.SECONDS); !"pong".equals(o.get("t").getAsString()); o = d.ein.poll(5, TimeUnit.SECONDS)) {
                    assertFalse("gruppenanruf_stand".equals(o.get("t").getAsString()) && !o.getAsJsonArray("teilnehmer").isEmpty(),
                            "Satz " + satz + ", Runde " + runde + ": Stand nach dem Ende: " + o);
                }
            }
        }
    }

    /** Beitreten, während der Letzte auflegt: Danach hängt niemand in einem Anruf fest, den es nicht mehr gibt. */
    @Test
    void gruppenanrufBeitretenImLetztenMoment() throws Exception {
        for (int satz = 0; satz < 10; satz++) {
            Client a = new Client("LA" + satz);
            Client b = new Client("LB" + satz);
            Client c = new Client("LC" + satz);
            String g = gruppe(a, "LA" + satz, b, "LB" + satz, c, "LC" + satz);
            for (int runde = 0; runde < 10; runde++) {
                String id = "letzt" + (1000 + runde);
                a.senden("{\"t\":\"gruppenanruf_start\",\"gruppe\":\"" + g + "\",\"id\":\"" + id + "\"}");
                b.warte("gruppenanruf_stand", o -> id.equals(o.get("id").getAsString()));
                a.ws.sendText("{\"t\":\"gruppenanruf_verlassen\",\"id\":\"" + id + "\"}", true);
                b.senden("{\"t\":\"gruppenanruf_beitreten\",\"id\":\"" + id + "\"}");
                b.senden("{\"t\":\"gruppenanruf_verlassen\",\"id\":\"" + id + "\"}");
                b.warte("gruppenanruf_ende", o -> id.equals(o.get("id").getAsString()) && "vorbei".equals(o.get("grund").getAsString()));
                String neu = "neu" + (1000 + runde);
                b.senden("{\"t\":\"gruppenanruf_start\",\"gruppe\":\"" + g + "\",\"id\":\"" + neu + "\"}");
                b.warte("gruppenanruf_stand", o -> neu.equals(o.get("id").getAsString()));
                b.senden("{\"t\":\"gruppenanruf_verlassen\",\"id\":\"" + neu + "\"}");
                b.warte("gruppenanruf_ende", o -> neu.equals(o.get("id").getAsString()) && "vorbei".equals(o.get("grund").getAsString()));
            }
        }
    }

    /** Eine Gruppe aus allen; der Erste ist mit jedem befreundet. */
    private String gruppe(Object... clientUndName) throws Exception {
        Client a = (Client) clientUndName[0];
        StringBuilder namen = new StringBuilder();
        for (int i = 2; i < clientUndName.length; i += 2) {
            befreunden(a, (String) clientUndName[i + 1], (Client) clientUndName[i], (String) clientUndName[1]);
            namen.append(i > 2 ? "," : "").append('"').append(clientUndName[i + 1]).append('"');
        }
        a.senden("{\"t\":\"gruppe_neu\",\"name\":\"Crew\",\"mitglieder\":[" + namen + "]}");
        String g = null;
        for (int i = 2; i < clientUndName.length; i += 2) {
            g = ((Client) clientUndName[i]).warte("gruppen").getAsJsonArray("liste").get(0).getAsJsonObject().get("id").getAsString();
        }
        return g;
    }

    @Test
    void statusSeiteImBrowser() throws Exception {
        HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + "/")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertTrue(r.body().contains("HandyMod-Relay"));
    }

    @Test
    void freundschaftNachrichtGelesenTippen() throws Exception {
        Client lukas = new Client("Lukas");
        Client max = new Client("Max");
        // ohne Freundschaft keine Nachricht
        lukas.senden("{\"t\":\"nachricht\",\"an\":\"Max\",\"id\":\"a1\",\"text\":\"hi\"}");
        assertTrue(lukas.warte("fehler").get("text").getAsString().contains("Freunde"));
        befreunden(lukas, "Max", max, "Lukas");
        lukas.senden("{\"t\":\"tippt\",\"an\":\"Max\"}");
        assertEquals("Lukas", max.warte("tippt").get("von").getAsString());
        lukas.senden("{\"t\":\"nachricht\",\"an\":\"Max\",\"id\":\"a2\",\"text\":\"Hallo Max\"}");
        lukas.warte("gesendet");
        JsonObject n = max.warte("nachricht");
        assertEquals("Hallo Max", n.get("text").getAsString());
        assertEquals("a2", lukas.warte("zugestellt").get("id").getAsString());
        max.senden("{\"t\":\"gelesen\",\"von\":\"Lukas\",\"ids\":[\"a2\"]}");
        JsonObject g = lukas.warte("geoeffnet");
        assertEquals("Max", g.get("von").getAsString());
    }

    @Test
    void offlineNachrichtWirdNachgeliefert() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben");
        befreunden(a, "Ben", b, "Anna");
        b.zu();
        a.warte("status");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"x1\",\"text\":\"Bist du da?\",\"bild\":\"iVBORw0KGgo=\"}");
        a.warte("gesendet");
        Client b2 = new Client("Ben");
        JsonObject n = b2.warte("nachricht");
        assertEquals("Bist du da?", n.get("text").getAsString());
        assertEquals("iVBORw0KGgo=", n.get("bild").getAsString());
        assertEquals("x1", a.warte("zugestellt").get("id").getAsString());
    }

    @Test
    void familyLinkNurGegenseitig() throws Exception {
        Client a = new Client("Papa");
        Client b = new Client("Kind");
        a.senden("{\"t\":\"automatisch\",\"namen\":[\"Kind\"]}");
        Thread.sleep(300);
        b.senden("{\"t\":\"nachricht\",\"an\":\"Papa\",\"id\":\"q\",\"text\":\"x\"}");
        b.warte("fehler"); // noch nicht befreundet
        b.senden("{\"t\":\"automatisch\",\"namen\":[\"Papa\"]}");
        assertEquals("Papa", b.warte("neuer_freund").get("name").getAsString());
        a.warte("neuer_freund");
    }

    @Test
    void standortNurAnFreundeUndGeistmodus() throws Exception {
        Client a = new Client("Alex");
        Client b = new Client("Bea");
        Client fremd = new Client("Fremd");
        befreunden(a, "Bea", b, "Alex");
        a.senden("{\"t\":\"standort\",\"x\":10.5,\"y\":64,\"z\":-20,\"dim\":\"minecraft:overworld\",\"welt\":\"play.test\"}");
        JsonObject s = b.warte("standort");
        assertEquals(10.5, s.getAsJsonObject("standort").get("x").getAsDouble());
        a.senden("{\"t\":\"standort_aus\"}");
        assertTrue(b.warte("standort").get("aus").getAsBoolean());
        Thread.sleep(200);
        assertTrue(fremd.ein.stream().noneMatch(o -> o.get("t").getAsString().equals("standort")));
    }

    @Test
    void storyMitBildUndZuschauern() throws Exception {
        Client a = new Client("Sara");
        Client b = new Client("Tom");
        befreunden(a, "Tom", b, "Sara");
        a.senden("{\"t\":\"story\",\"id\":\"st1234\",\"bild\":\"AAAA\",\"text\":\"Basis fertig!\"}");
        a.warte("story");
        JsonObject info = b.warte("story");
        assertEquals("Sara", info.get("von").getAsString());
        b.senden("{\"t\":\"story_holen\",\"id\":\"st1234\"}");
        assertEquals("AAAA", b.warte("story_bild").get("bild").getAsString());
        b.senden("{\"t\":\"story_gesehen\",\"id\":\"st1234\"}");
        JsonObject upd = a.warte("story");
        assertEquals("Tom", upd.getAsJsonArray("gesehen").get(0).getAsString());
        // Neu verbundener Freund bekommt die Story-Liste
        Client b2 = new Client("Tom");
        assertEquals("st1234", b2.warte("story").get("id").getAsString());
    }

    @Test
    void datenUeberlebenNeustart() throws Exception {
        Client a = new Client("Eins");
        Client b = new Client("Zwei");
        befreunden(a, "Zwei", b, "Eins");
        server.stoppen();
        assertTrue(Files.readString(ordner.resolve("relay.json")).contains("Zwei"));
        server = new RelayServer(0, ordner, true);
        server.starten();
        Client a2 = new Client("Eins");
        Client b2 = new Client("Zwei");
        a2.senden("{\"t\":\"nachricht\",\"an\":\"Zwei\",\"id\":\"n\",\"text\":\"noch Freunde?\"}");
        assertEquals("noch Freunde?", b2.warte("nachricht").get("text").getAsString());
    }

    @Test
    void grosseNachrichtUeberMehrereRahmen() throws Exception {
        Client a = new Client("Gross");
        Client b = new Client("Klein");
        befreunden(a, "Klein", b, "Gross");
        String bild = "A".repeat(1_500_000);
        a.senden("{\"t\":\"nachricht\",\"an\":\"Klein\",\"id\":\"g\",\"bild\":\"" + bild + "\"}");
        assertEquals(bild.length(), b.warte("nachricht").get("bild").getAsString().length());
    }

    @Test
    void familyLinkOhneFreundschaftUndPraesenz() throws Exception {
        Client papa = new Client("Papa2");
        papa.senden("{\"t\":\"beobachten\",\"namen\":[\"Kind2\"]}");
        assertFalse(papa.warte("praesenz").get("online").getAsBoolean());
        papa.senden("{\"t\":\"fl\",\"an\":\"Kind2\",\"zeile\":\"x\"}");
        assertEquals("unbekannt", papa.warte("fl_fehler").get("grund").getAsString());
        Client kind = new Client("Kind2");
        JsonObject p = papa.warte("praesenz");
        assertTrue(p.get("online").getAsBoolean());
        kind.senden("{\"t\":\"fl\",\"an\":\"Papa2\",\"zeile\":\"\u00a7fl1 j abc\"}");
        JsonObject fl = papa.warte("fl");
        assertEquals("Kind2", fl.get("von").getAsString());
        assertTrue(fl.get("zeile").getAsString().endsWith("j abc"));
        kind.zu();
        assertFalse(papa.warte("praesenz").get("online").getAsBoolean());
    }

    @Test
    void gruppenchat() throws Exception {
        Client a = new Client("GA");
        Client b = new Client("GB");
        Client c = new Client("GC");
        befreunden(a, "GB", b, "GA");
        befreunden(a, "GC", c, "GA");
        a.senden("{\"t\":\"gruppe_neu\",\"name\":\"Bauteam\",\"mitglieder\":[\"GB\",\"GC\"]}");
        JsonObject gl = b.warte("gruppen");
        assertEquals("Bauteam", gl.getAsJsonArray("liste").get(0).getAsJsonObject().get("name").getAsString());
        String id = gl.getAsJsonArray("liste").get(0).getAsJsonObject().get("id").getAsString();
        c.warte("gruppen");
        // B und C sind nicht befreundet, können aber in der Gruppe schreiben
        b.senden("{\"t\":\"nachricht\",\"gruppe\":\"" + id + "\",\"id\":\"g1\",\"text\":\"Hallo Team\"}");
        JsonObject n = c.warte("nachricht");
        assertEquals("GB", n.get("von").getAsString());
        assertEquals(id, n.get("gruppe").getAsString());
        assertEquals("Hallo Team", a.warte("nachricht").get("text").getAsString());
        b.senden("{\"t\":\"tippt\",\"gruppe\":\"" + id + "\"}");
        assertEquals(id, c.warte("tippt").get("gruppe").getAsString());
        c.senden("{\"t\":\"gruppe_verlassen\",\"id\":\"" + id + "\"}");
        assertEquals(0, c.warte("gruppen").getAsJsonArray("liste").size());
        b.senden("{\"t\":\"nachricht\",\"gruppe\":\"" + id + "\",\"id\":\"g2\",\"text\":\"ohne C\"}");
        assertEquals("ohne C", a.warte("nachricht").get("text").getAsString());
        Thread.sleep(200);
        assertTrue(c.ein.stream().noneMatch(o -> o.get("t").getAsString().equals("nachricht")));
    }

    @Test
    void sprachnachricht() throws Exception {
        Client a = new Client("SA");
        Client b = new Client("SB");
        befreunden(a, "SB", b, "SA");
        a.senden("{\"t\":\"nachricht\",\"an\":\"SB\",\"id\":\"v1\",\"audio\":\"AAAA\",\"dauer\":1500}");
        JsonObject n = b.warte("nachricht");
        assertEquals("AAAA", n.get("audio").getAsString());
        assertEquals(1500, n.get("dauer").getAsLong());
    }

    @Test
    void anrufMitAudio() throws Exception {
        Client a = new Client("AA");
        Client b = new Client("AB");
        befreunden(a, "AB", b, "AA");
        a.senden("{\"t\":\"anruf\",\"an\":\"AB\",\"id\":\"call1\"}");
        a.warte("anruf_klingelt");
        assertEquals("AA", b.warte("anruf").get("von").getAsString());
        // Audio vor dem Annehmen wird verworfen
        a.senden("{\"t\":\"audio\",\"id\":\"call1\",\"d\":\"früh\"}");
        // a und b sind getrennte Verbindungen: erst warten, bis „früh“ sicher beim Server verarbeitet ist
        Thread.sleep(300);
        b.senden("{\"t\":\"anruf_annehmen\",\"id\":\"call1\"}");
        assertEquals("AB", a.warte("anruf_verbunden").get("mit").getAsString());
        b.warte("anruf_verbunden");
        for (int i = 0; i < 20; i++) {
            a.senden("{\"t\":\"audio\",\"id\":\"call1\",\"d\":\"x" + i + "\"}");
        }
        assertEquals("x0", b.warte("audio").get("d").getAsString());
        // Dritter kann nicht anrufen: besetzt
        Client c = new Client("AC");
        befreunden(c, "AB", b, "AC");
        c.senden("{\"t\":\"anruf\",\"an\":\"AB\",\"id\":\"call2\"}");
        assertEquals("besetzt", c.warte("anruf_ende").get("grund").getAsString());
        b.senden("{\"t\":\"anruf_ende\",\"id\":\"call1\"}");
        assertEquals("aufgelegt", a.warte("anruf_ende").get("grund").getAsString());
    }

    @Test
    void videoanruf() throws Exception {
        Client a = new Client("VA");
        Client b = new Client("VB");
        befreunden(a, "VB", b, "VA");
        // Bilder in einem reinen Sprachanruf werden nicht weitergegeben
        a.senden("{\"t\":\"anruf\",\"an\":\"VB\",\"id\":\"tel1\"}");
        b.warte("anruf");
        b.senden("{\"t\":\"anruf_annehmen\",\"id\":\"tel1\"}");
        a.warte("anruf_verbunden");
        a.senden("{\"t\":\"video\",\"id\":\"tel1\",\"d\":\"nichtweiter\"}");
        b.senden("{\"t\":\"anruf_ende\",\"id\":\"tel1\"}");
        a.warte("anruf_ende");
        // Videoanruf: Flag kommt an, Bilder gehen hin und her
        a.senden("{\"t\":\"anruf\",\"an\":\"VB\",\"id\":\"vid1\",\"video\":true}");
        var k = b.warte("anruf");
        assertEquals(true, k.get("video").getAsBoolean());
        b.senden("{\"t\":\"anruf_annehmen\",\"id\":\"vid1\"}");
        a.warte("anruf_verbunden");
        b.warte("anruf_verbunden");
        a.senden("{\"t\":\"video\",\"id\":\"vid1\",\"d\":\"bild1\"}");
        assertEquals("bild1", b.warte("video").get("d").getAsString());
        b.senden("{\"t\":\"video\",\"id\":\"vid1\",\"d\":\"bild2\"}");
        assertEquals("bild2", a.warte("video").get("d").getAsString());
        a.senden("{\"t\":\"video_status\",\"id\":\"vid1\",\"an\":false}");
        assertEquals(false, b.warte("video_status").get("an").getAsBoolean());
        // Mehr als 25 Bilder pro Sekunde werden still verworfen, ohne Fehlermeldung und ohne Trennung
        for (int i = 0; i < 40; i++) {
            a.senden("{\"t\":\"video\",\"id\":\"vid1\",\"d\":\"f" + i + "\"}");
        }
        a.senden("{\"t\":\"anruf_ende\",\"id\":\"vid1\"}");
        assertEquals("aufgelegt", b.warte("anruf_ende").get("grund").getAsString());
    }

    @Test
    void pixelgramEndeZuEnde() throws Exception {
        long bis = System.currentTimeMillis() + 5000;
        while (!server.pixelgramBereit() && System.currentTimeMillis() < bis) {
            Thread.sleep(20);
        }
        assertTrue(server.pixelgramBereit());
        Client a = new Client("PA");
        Client b = new Client("PB");
        String png = java.util.Base64.getEncoder().encodeToString(new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 1, 2});
        a.senden("{\"t\":\"pg_post\",\"id\":\"pgtest000001\",\"bild\":\"" + png + "\",\"text\":\"Hallo Welt\"}");
        JsonObject p = b.warte("pg_post").getAsJsonObject("post");
        assertEquals("PA", p.get("von").getAsString(), "auch ohne Freundschaft sichtbar");
        b.senden("{\"t\":\"pg_like\",\"id\":\"pgtest000001\",\"an\":true}");
        JsonObject m = a.warte("pg_mitteilung");
        assertEquals("PB", m.get("von").getAsString());
        b.senden("{\"t\":\"pg_bild\",\"id\":\"pgtest000001\"}");
        assertEquals(png, b.warte("pg_bild").get("bild").getAsString());
        b.senden("{\"t\":\"pg_profil\",\"name\":\"pb\"}");
        assertEquals("PB", b.warte("pg_profil").get("name").getAsString(), "eigenes Profil gibt es immer");
        assertTrue(Files.exists(ordner.resolve("pixelgram").resolve("pixelgram.json")), "ohne Supabase lokal gespeichert");
    }
}
