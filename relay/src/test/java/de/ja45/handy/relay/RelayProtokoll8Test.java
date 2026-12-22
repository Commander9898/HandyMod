package de.ja45.handy.relay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Protokoll 8: Bild und Ton als Binärpakete, Verbindungsdaten für die Direktverbindung. */
class RelayProtokoll8Test {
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

    final class Client implements WebSocket.Listener {
        final LinkedBlockingQueue<JsonObject> ein = new LinkedBlockingQueue<>();
        final LinkedBlockingQueue<byte[]> pakete = new LinkedBlockingQueue<>();
        final StringBuilder teil = new StringBuilder();
        final ByteArrayOutputStream teilB = new ByteArrayOutputStream();
        final WebSocket ws;

        Client(String name, int kann) throws Exception {
            ws = HttpClient.newHttpClient().newWebSocketBuilder()
                    .buildAsync(URI.create("ws://127.0.0.1:" + server.port() + "/"), this).get(5, TimeUnit.SECONDS);
            warte("hallo");
            senden("{\"t\":\"login\",\"name\":\"" + name + "\",\"protokoll\":2,\"kann\":" + kann + "}");
            warte("willkommen");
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

        @Override
        public CompletionStage<?> onBinary(WebSocket w, ByteBuffer data, boolean last) {
            byte[] d = new byte[data.remaining()];
            data.get(d);
            teilB.writeBytes(d);
            if (last) {
                pakete.add(teilB.toByteArray());
                teilB.reset();
            }
            w.request(1);
            return null;
        }

        synchronized void senden(String json) {
            ws.sendText(json, true).join();
        }

        synchronized void paket(byte[] inhalt, String... an) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            b.write(1);
            b.write(an.length);
            for (String a : an) {
                b.write(a.length());
                b.writeBytes(a.getBytes(StandardCharsets.UTF_8));
            }
            b.writeBytes(inhalt);
            ws.sendBinary(ByteBuffer.wrap(b.toByteArray()), true).join();
        }

        JsonObject warte(String typ) throws InterruptedException {
            long ende = System.currentTimeMillis() + 5000;
            long rest;
            while ((rest = ende - System.currentTimeMillis()) > 0) {
                JsonObject o = ein.poll(rest, TimeUnit.MILLISECONDS);
                if (o != null && typ.equals(o.get("t").getAsString())) {
                    return o;
                }
            }
            throw new AssertionError("Keine Nachricht vom Typ " + typ);
        }

        /** Wartet, bis der Server alles bisher Geschickte bearbeitet hat. */
        void verarbeitet() throws InterruptedException {
            senden("{\"t\":\"ping\"}");
            warte("pong");
        }

        byte[] paket(long ms) throws InterruptedException {
            return pakete.poll(ms, TimeUnit.MILLISECONDS);
        }
    }

    private static byte[] erwartet(String von, byte[] inhalt) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(1);
        b.write(von.length());
        b.writeBytes(von.getBytes(StandardCharsets.UTF_8));
        b.writeBytes(inhalt);
        return b.toByteArray();
    }

    private void befreunden(Client a, String an, Client b, String von) throws Exception {
        a.senden("{\"t\":\"anfrage\",\"an\":\"" + an + "\"}");
        b.warte("anfrage");
        b.senden("{\"t\":\"annehmen\",\"von\":\"" + von + "\"}");
        a.warte("neuer_freund");
        b.warte("neuer_freund");
    }

    @Test
    void anrufMitBinaerpaketenUndVerbindungsdaten() throws Exception {
        Client a = new Client("Anna", 8);
        Client b = new Client("Ben", 8);
        befreunden(a, "Ben", b, "Anna");
        byte[] bild = new byte[40_000];
        new java.util.Random(1).nextBytes(bild);
        bild[0] = 1;
        a.paket(bild); // ohne Anruf passiert nichts
        a.senden("{\"t\":\"anruf\",\"an\":\"Ben\",\"id\":\"anruf-1\",\"video\":true}");
        b.warte("anruf");
        a.paket(bild); // klingelt noch
        a.senden("{\"t\":\"signal\",\"id\":\"anruf-1\",\"d\":{\"x\":0}}");
        a.verarbeitet(); // erst dann annehmen: beide Verbindungen laufen im Server unabhängig voneinander
        b.senden("{\"t\":\"anruf_annehmen\",\"id\":\"anruf-1\"}");
        assertEquals(8, a.warte("anruf_verbunden").get("kann").getAsInt());
        assertEquals(8, b.warte("anruf_verbunden").get("kann").getAsInt());
        assertNull(b.paket(200));
        a.paket(bild);
        assertArrayEquals(erwartet("Anna", bild), b.paket(3000));
        b.paket(new byte[] {2, 9, 9}, "Anna");
        assertArrayEquals(erwartet("Ben", new byte[] {2, 9, 9}), a.paket(3000));
        a.senden("{\"t\":\"signal\",\"id\":\"anruf-1\",\"d\":{\"wege\":[\"1.2.3.4 5000\"]}}");
        JsonObject s = b.warte("signal");
        assertEquals("Anna", s.get("von").getAsString());
        assertEquals("1.2.3.4 5000", s.getAsJsonObject("d").getAsJsonArray("wege").get(0).getAsString());
        a.senden("{\"t\":\"anruf_ende\",\"id\":\"anruf-1\"}");
        b.warte("anruf_ende");
        a.paket(bild);
        assertNull(b.paket(300), "nach dem Auflegen kommt nichts mehr an");
    }

    @Test
    void alteModBekommtKeineBinaerpakete() throws Exception {
        Client a = new Client("Anna", 8);
        Client b = new Client("Ben", 7);
        befreunden(a, "Ben", b, "Anna");
        a.senden("{\"t\":\"anruf\",\"an\":\"Ben\",\"id\":\"anruf-2\"}");
        b.warte("anruf");
        b.senden("{\"t\":\"anruf_annehmen\",\"id\":\"anruf-2\"}");
        assertEquals(7, a.warte("anruf_verbunden").get("kann").getAsInt());
        b.warte("anruf_verbunden");
        a.paket(new byte[] {2, 1});
        assertNull(b.paket(300));
        a.senden("{\"t\":\"audio\",\"id\":\"anruf-2\",\"d\":\"AAAA\"}");
        assertEquals("AAAA", b.warte("audio").get("d").getAsString(), "der alte Weg geht weiter");
    }

    @Test
    void gruppeSchicktGezielt() throws Exception {
        Client a = new Client("Anna", 8);
        Client b = new Client("Ben", 8);
        Client c = new Client("Cleo", 8);
        Client d = new Client("Dora", 8);
        befreunden(a, "Ben", b, "Anna");
        befreunden(a, "Cleo", c, "Anna");
        a.senden("{\"t\":\"gruppe_neu\",\"name\":\"Bau\",\"mitglieder\":[\"Ben\",\"Cleo\"]}");
        JsonArray g = b.warte("gruppen").getAsJsonArray("liste");
        String gid = null;
        for (int i = 0; i < 10 && g.isEmpty(); i++) {
            g = b.warte("gruppen").getAsJsonArray("liste");
        }
        gid = g.get(0).getAsJsonObject().get("id").getAsString();
        a.senden("{\"t\":\"gruppenanruf_start\",\"gruppe\":\"" + gid + "\",\"id\":\"ganruf1\",\"video\":true}");
        b.warte("gruppenanruf");
        c.warte("gruppenanruf");
        b.senden("{\"t\":\"gruppenanruf_beitreten\",\"id\":\"ganruf1\"}");
        c.senden("{\"t\":\"gruppenanruf_beitreten\",\"id\":\"ganruf1\"}");
        JsonObject st;
        do {
            st = a.warte("gruppenanruf_stand");
        } while (st.getAsJsonArray("teilnehmer").size() < 3);
        assertEquals(8, st.getAsJsonArray("teilnehmer").get(1).getAsJsonObject().get("kann").getAsInt());
        byte[] p = {1, 5, 5, 5};
        a.paket(p);
        assertArrayEquals(erwartet("Anna", p), b.paket(3000));
        assertArrayEquals(erwartet("Anna", p), c.paket(3000));
        a.paket(p, "Cleo");
        assertNotNull(c.paket(3000));
        assertNull(b.paket(200), "Ben war nicht gemeint");
        d.paket(p, "Anna"); // gar nicht im Anruf
        assertNull(a.paket(200));
        a.senden("{\"t\":\"signal\",\"id\":\"ganruf1\",\"an\":\"Ben\",\"d\":{\"x\":1}}");
        assertEquals("Anna", b.warte("signal").get("von").getAsString());
        assertTrue(c.ein.stream().noneMatch(o -> "signal".equals(o.get("t").getAsString())));
    }

    @Test
    void zuVielWirdGebremst() throws Exception {
        Client a = new Client("Anna", 8);
        Client b = new Client("Ben", 8);
        befreunden(a, "Ben", b, "Anna");
        a.senden("{\"t\":\"anruf\",\"an\":\"Ben\",\"id\":\"anruf-3\",\"video\":true}");
        b.warte("anruf");
        b.senden("{\"t\":\"anruf_annehmen\",\"id\":\"anruf-3\"}");
        a.warte("anruf_verbunden");
        byte[] bild = new byte[50_000];
        bild[0] = 1;
        for (int i = 0; i < 40; i++) {
            a.paket(bild);
        }
        Thread.sleep(700);
        assertTrue(b.pakete.size() <= 26, "höchstens 600 kB pro Sekunde, kamen " + b.pakete.size());
        a.senden("{\"t\":\"ping\"}"); // Verbindung lebt noch
        a.warte("pong");
    }
}
