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
}
