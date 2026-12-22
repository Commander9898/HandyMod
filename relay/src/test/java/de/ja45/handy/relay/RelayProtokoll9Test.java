package de.ja45.handy.relay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

/** Protokoll 9: Datenbremse und Kamera/Bildschirm im Sprachanruf. */
class RelayProtokoll9Test {
    @TempDir
    Path ordner;
    RelayServer server;

    @BeforeEach
    void starten() throws Exception {
        neu(10_000_000);
    }

    private void neu(long grenze) throws Exception {
        server = new RelayServer(0, ordner, true, new LokalesLager(ordner.resolve("pg")), grenze);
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

    private String verbinden(Client a, Client b, boolean video) throws Exception {
        befreunden(a, "Bea", b, "Alex");
        a.senden("{\"t\":\"anruf\",\"an\":\"Bea\",\"id\":\"anruf-9\"" + (video ? ",\"video\":true" : "") + "}");
        b.warte("anruf");
        b.senden("{\"t\":\"anruf_annehmen\",\"id\":\"anruf-9\"}");
        a.warte("anruf_verbunden");
        b.warte("anruf_verbunden");
        return "anruf-9";
    }

    /** Meldung mit dieser Stufe abwarten (die Prozentzahl kann sich dazwischen einzeln ändern). */
    private JsonObject stufe(Client c, int stufe) throws Exception {
        server.datenTakt();
        JsonObject d;
        do {
            d = c.warte("daten");
        } while (d.get("stufe").getAsInt() != stufe);
        return d;
    }

    @Test
    void bremseStufen() throws Exception {
        Client a = new Client("Alex", 9);
        assertEquals(0, a.warte("daten").get("stufe").getAsInt());
        Client b = new Client("Bea", 9);
        b.warte("daten");
        verbinden(a, b, true);
        byte[] bild = {1, 0, 0, 0, 0, 42};
        byte[] ton = {2, 0, 0, 0, 0, 43};
        a.paket(bild);
        assertArrayEquals(erwartet("Alex", bild), b.paket(3000));
        server.daten().raus(6_000_000);
        JsonObject d = stufe(a, 1);
        assertTrue(d.get("prozent").getAsInt() >= 60);
        a.paket(bild);
        assertArrayEquals(erwartet("Alex", bild), b.paket(3000));
        server.daten().raus(2_600_000);
        a.paket(bild);
        a.paket(ton);
        assertArrayEquals(erwartet("Alex", ton), b.paket(3000), "Bild kommt nicht mehr über den Server, Ton schon");
        assertNull(b.paket(300));
        stufe(a, 2);
    }

    @Test
    void alteModBekommtKeineDatenmeldung() throws Exception {
        Client a = new Client("Alex", 8);
        a.verarbeitet();
        assertTrue(a.ein.stream().noneMatch(o -> "daten".equals(o.get("t").getAsString())));
    }

    @Test
    void kameraImSprachanrufDazuschalten() throws Exception {
        Client a = new Client("Alex", 9);
        Client b = new Client("Bea", 9);
        String id = verbinden(a, b, false);
        a.senden("{\"t\":\"video_status\",\"id\":\"" + id + "\",\"an\":true}");
        assertTrue(b.warte("video_status").get("an").getAsBoolean());
    }

    @Test
    void alteModErfaehrtImSprachanrufNichtsVonKamera() throws Exception {
        Client a = new Client("Alex", 9);
        Client b = new Client("Bea", 8);
        String id = verbinden(a, b, false);
        a.senden("{\"t\":\"video_status\",\"id\":\"" + id + "\",\"an\":true}");
        a.verarbeitet();
        b.verarbeitet();
        assertTrue(b.ein.stream().noneMatch(o -> "video_status".equals(o.get("t").getAsString())));
    }

    @Test
    void zaehltAllesWasRausgeht() throws Exception {
        long vorher = server.daten().bytes();
        Client a = new Client("Alex", 9);
        a.verarbeitet();
        assertTrue(server.daten().bytes() > vorher + 100);
    }

    @Test
    void ohneGrenzeKeineBremse() throws Exception {
        server.stoppen();
        neu(0);
        server.daten().raus(50_000_000_000L);
        assertEquals(0, server.daten().stufe());
        assertFalse(server.daten().begrenzt());
        assertEquals(5_000_000_000L, Datenzaehler.grenzeAusUmgebung(null, true));
        assertEquals(0, Datenzaehler.grenzeAusUmgebung(null, false));
        assertEquals(100_000_000_000L, Datenzaehler.grenzeAusUmgebung("100", true));
        assertEquals(0, Datenzaehler.grenzeAusUmgebung("0", true));
        assertEquals(2_500_000_000L, Datenzaehler.grenzeAusUmgebung("2,5", false));
    }

    /** Sicherung wie bei Supabase, die auch mal nicht erreichbar ist. */
    static final class Ablage implements Sicherung {
        String verbrauch;
        boolean kaputt;

        @Override
        public String messengerLaden() {
            return null;
        }

        @Override
        public void messengerSpeichern(String json) {
        }

        @Override
        public String verbrauchLaden() throws java.io.IOException {
            if (kaputt) {
                throw new java.io.IOException("weg");
            }
            return verbrauch;
        }

        @Override
        public void verbrauchSpeichern(String json) {
            verbrauch = json;
        }
    }

    @Test
    void zaehlerUeberlebtNeustartUndBeginntImNeuenMonatVonVorn() {
        Ablage ablage = new Ablage();
        long[] jetzt = {java.time.Instant.parse("2026-12-30T10:00:00Z").toEpochMilli()};
        Datenzaehler eins = new Datenzaehler(10_000_000, ordner.resolve("eins.json"), ablage, () -> jetzt[0]);
        eins.takt(false);
        eins.raus(6_000_000);
        eins.takt(false);
        assertTrue(ablage.verbrauch.contains("2026-12"));
        // Neustart mit leerer Festplatte, Ablage erst nicht erreichbar
        ablage.kaputt = true;
        Datenzaehler zwei = new Datenzaehler(10_000_000, ordner.resolve("zwei.json"), ablage, () -> jetzt[0]);
        zwei.raus(500_000);
        String gut = ablage.verbrauch;
        zwei.takt(true);
        assertEquals(gut, ablage.verbrauch, "ohne alten Stand nichts überschreiben");
        assertEquals(5, zwei.prozent());
        ablage.kaputt = false;
        zwei.takt(true);
        assertEquals(65, zwei.prozent());
        assertEquals(1, zwei.stufe());
        jetzt[0] = java.time.Instant.parse("2027-01-01T00:00:01Z").toEpochMilli();
        assertEquals(0, zwei.prozent());
        assertEquals(0, zwei.stufe());
        zwei.raus(1_000_000);
        zwei.takt(true);
        assertTrue(ablage.verbrauch.contains("2027-01"));
        assertEquals(10, zwei.prozent());
    }
}
