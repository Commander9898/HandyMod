package de.ja45.handy.relay;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Protokoll 7: bestätigte Zustellung, Quittungen, Reaktionen, Löschen, Spiele, verpasste Anrufe, Sicherung. */
class RelayProtokoll7Test {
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
        final StringBuilder teil = new StringBuilder();
        final WebSocket ws;
        final boolean bestaetigen;

        Client(String name, int kann, boolean bestaetigen) throws Exception {
            this.bestaetigen = bestaetigen;
            ws = HttpClient.newHttpClient().newWebSocketBuilder()
                    .buildAsync(URI.create("ws://127.0.0.1:" + server.port() + "/"), this).get(5, TimeUnit.SECONDS);
            warte("hallo");
            senden("{\"t\":\"login\",\"name\":\"" + name + "\",\"protokoll\":2" + (kann > 1 ? ",\"kann\":" + kann : "") + "}");
            warte("willkommen");
        }

        Client(String name) throws Exception {
            this(name, 7, true);
        }

        @Override
        public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
            teil.append(data);
            if (last) {
                JsonObject o = JsonParser.parseString(teil.toString()).getAsJsonObject();
                teil.setLength(0);
                ein.add(o);
                if (bestaetigen && o.has("q")) {
                    java.util.concurrent.CompletableFuture.runAsync(
                            () -> senden("{\"t\":\"angekommen\",\"q\":[\"" + o.get("q").getAsString() + "\"]}"));
                }
            }
            w.request(1);
            return null;
        }

        synchronized void senden(String json) {
            ws.sendText(json, true).join();
        }

        JsonObject warte(String typ) throws InterruptedException {
            JsonObject o = vielleicht(typ, 5000);
            assertNotNull(o, "Keine Nachricht vom Typ " + typ);
            return o;
        }

        JsonObject vielleicht(String typ, long ms) throws InterruptedException {
            long ende = System.currentTimeMillis() + ms;
            long rest;
            while ((rest = ende - System.currentTimeMillis()) > 0) {
                JsonObject o = ein.poll(rest, TimeUnit.MILLISECONDS);
                if (o != null && typ.equals(o.get("t").getAsString())) {
                    return o;
                }
            }
            return null;
        }

        void zu() throws Exception {
            ws.abort();
            Thread.sleep(300);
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
    void zugestelltErstNachBestaetigung() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben", 7, false); // bestätigt nichts
        befreunden(a, "Ben", b, "Anna");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n1\",\"text\":\"Hallo\"}");
        a.warte("gesendet");
        JsonObject n = b.warte("nachricht");
        assertNull(a.vielleicht("zugestellt", 400), "ohne Bestätigung gilt sie nicht als zugestellt");
        b.senden("{\"t\":\"angekommen\",\"q\":[\"" + n.get("q").getAsString() + "\"]}");
        assertEquals("n1", a.warte("zugestellt").get("id").getAsString());
    }

    @Test
    void nichtBestaetigteNachrichtKommtNachAbbruchNochmal() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben", 7, false);
        befreunden(a, "Ben", b, "Anna");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n1\",\"text\":\"eins\"}");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n2\",\"text\":\"zwei\"}");
        b.warte("nachricht");
        b.warte("nachricht");
        b.zu(); // Verbindung weg, bevor die Mod etwas gespeichert hat
        Client b2 = new Client("Ben");
        assertEquals("n1", b2.warte("nachricht").get("id").getAsString(), "Reihenfolge bleibt");
        assertEquals("n2", b2.warte("nachricht").get("id").getAsString());
        a.warte("zugestellt");
        a.warte("zugestellt"); // beide bestätigt, erst dann trennen
        b2.zu();
        Client b3 = new Client("Ben");
        assertNull(b3.vielleicht("nachricht", 400), "bestätigt = nicht nochmal");
    }

    @Test
    void unbestaetigtesGehtAnDieNeueVerbindungDesselbenSpielers() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben", 7, false);
        befreunden(a, "Ben", b, "Anna");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n1\",\"text\":\"Hallo\"}");
        b.warte("nachricht");
        Client b2 = new Client("Ben"); // zweite Anmeldung, die alte hing
        b.warte("ersetzt");
        assertEquals("Du hast dich woanders angemeldet.", b.warte("fehler").get("text").getAsString(), "Grund kommt noch an");
        assertEquals("n1", b2.warte("nachricht").get("id").getAsString());
    }

    @Test
    void quittungenWartenAufDenAbsender() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben");
        befreunden(a, "Ben", b, "Anna");
        b.zu();
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n1\",\"text\":\"Hallo\"}");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n2\",\"text\":\"Bist du da?\"}");
        a.warte("gesendet");
        a.warte("gesendet");
        a.zu();
        b = new Client("Ben");
        b.warte("nachricht");
        b.warte("nachricht");
        b.senden("{\"t\":\"gelesen\",\"von\":\"Anna\",\"ids\":[\"n1\"]}");
        Thread.sleep(200);
        a = new Client("Anna");
        assertEquals("n2", a.warte("zugestellt").get("id").getAsString());
        a.zu();
        a = new Client("Anna");
        assertNull(a.vielleicht("zugestellt", 300), "Quittungen kommen nur einmal");
    }

    @Test
    void geoeffnetWartetAuch() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben");
        befreunden(a, "Ben", b, "Anna");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n1\",\"text\":\"Hallo\"}");
        b.warte("nachricht");
        a.warte("zugestellt");
        a.zu();
        b.senden("{\"t\":\"gelesen\",\"von\":\"Anna\",\"ids\":[\"n1\"]}");
        Thread.sleep(200);
        a = new Client("Anna");
        assertEquals("n1", a.warte("geoeffnet").getAsJsonArray("ids").get(0).getAsString());
    }

    @Test
    void nichtGesendetNenntDieNachricht() throws Exception {
        Client a = new Client("Anna");
        new Client("Fremd");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Fremd\",\"id\":\"n1\",\"text\":\"Hallo\"}");
        JsonObject f = a.warte("nicht_gesendet");
        assertEquals("n1", f.get("id").getAsString());
        assertTrue(f.get("endgueltig").getAsBoolean());
        // Nach einem Server-Neustart: Freund wird noch wiederhergestellt → nicht endgültig
        a.senden("{\"t\":\"wiederherstellen\",\"freunde\":[\"" + Mojang.offlineUuid("Ben") + "\"]}");
        a.warte("wiederhergestellt");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n2\",\"text\":\"Hallo\"}");
        assertFalse(a.warte("nicht_gesendet").get("endgueltig").getAsBoolean());
        Client alt = new Client("Alt", 1, false);
        alt.senden("{\"t\":\"nachricht\",\"an\":\"Fremd\",\"id\":\"n3\",\"text\":\"Hallo\"}");
        alt.warte("fehler");
    }

    @Test
    void antwortOrtUndSpielKommenGeprueftAn() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben");
        befreunden(a, "Ben", b, "Anna");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n1\",\"text\":\"ja\",\"antwort\":{\"id\":\"n0\",\"von\":\"Ben\",\"text\":\""
                + "x".repeat(300) + "\",\"boese\":1}}");
        JsonObject an = b.warte("nachricht").getAsJsonObject("antwort");
        assertEquals("n0", an.get("id").getAsString());
        assertEquals(120, an.get("text").getAsString().length());
        assertFalse(an.has("boese"));
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n2\",\"text\":\"Ort\",\"ort\":{\"x\":1,\"y\":64,\"z\":-3,\"dim\":\"minecraft:the_nether\",\"welt\":\"hugosmp.net\",\"name\":\"Basis\"}}");
        JsonObject ort = b.warte("nachricht").getAsJsonObject("ort");
        assertEquals(-3, ort.get("z").getAsInt());
        assertEquals("Basis", ort.get("name").getAsString());
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n3\",\"text\":\"Spiel\",\"spiel\":{\"sid\":\"abcd1234\",\"art\":\"vier\"}}");
        assertEquals("vier", b.warte("nachricht").getAsJsonObject("spiel").get("art").getAsString());
    }

    @Test
    void reaktionUndLoeschen() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben");
        befreunden(a, "Ben", b, "Anna");
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n1\",\"text\":\"Hallo\"}");
        b.warte("nachricht");
        b.senden("{\"t\":\"reaktion\",\"an\":\"Anna\",\"id\":\"n1\",\"r\":\"herz\"}");
        JsonObject r = a.warte("reaktion");
        assertEquals("Ben", r.get("von").getAsString());
        assertEquals("herz", r.get("r").getAsString());
        a.senden("{\"t\":\"loeschen\",\"an\":\"Ben\",\"id\":\"n1\"}");
        assertEquals("n1", b.warte("geloescht").get("id").getAsString());
        // Wartet sie noch, verschwindet sie spurlos
        b.zu();
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n2\",\"text\":\"Ups\"}");
        a.warte("gesendet");
        a.senden("{\"t\":\"loeschen\",\"an\":\"Ben\",\"id\":\"n2\"}");
        Thread.sleep(200);
        b = new Client("Ben");
        assertNull(b.vielleicht("nachricht", 400));
        // Fremde können nichts schicken
        Client c = new Client("Cora");
        c.senden("{\"t\":\"reaktion\",\"an\":\"Ben\",\"id\":\"n1\",\"r\":\"herz\"}");
        assertNull(b.vielleicht("reaktion", 300));
    }

    @Test
    void vomSpielWartetNurDerNeuesteStand() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben");
        befreunden(a, "Ben", b, "Anna");
        b.zu();
        a.senden("{\"t\":\"spiel\",\"an\":\"Ben\",\"sid\":\"abcd1234\",\"art\":\"vier\",\"zuege\":[3]}");
        a.senden("{\"t\":\"spiel\",\"an\":\"Ben\",\"sid\":\"abcd1234\",\"art\":\"vier\",\"zuege\":[3,4,2]}");
        Thread.sleep(200);
        b = new Client("Ben");
        assertEquals(3, b.warte("spiel").getAsJsonArray("zuege").size());
        assertNull(b.vielleicht("spiel", 300));
    }

    @Test
    void verpassterAnrufKommtSpaeter() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben");
        befreunden(a, "Ben", b, "Anna");
        b.zu();
        a.senden("{\"t\":\"anruf\",\"an\":\"Ben\",\"id\":\"ruf1\",\"video\":true}");
        assertEquals("offline", a.warte("anruf_ende").get("grund").getAsString());
        a.senden("{\"t\":\"anruf\",\"an\":\"Ben\",\"id\":\"ruf2\"}");
        a.warte("anruf_ende");
        b = new Client("Ben");
        JsonObject v = b.warte("verpasst");
        assertEquals("Anna", v.get("von").getAsString());
        assertTrue(v.get("video").getAsBoolean());
        assertNull(b.vielleicht("verpasst", 300), "zweimal kurz hintereinander zählt einmal");
    }

    @Test
    void fremdeKoennenKeinenAnrufBeenden() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben");
        Client c = new Client("Cora");
        befreunden(a, "Ben", b, "Anna");
        a.senden("{\"t\":\"anruf\",\"an\":\"Ben\",\"id\":\"ruf1\"}");
        b.warte("anruf");
        c.senden("{\"t\":\"anruf_ende\",\"id\":\"ruf1\"}");
        assertNull(a.vielleicht("anruf_ende", 300));
        b.senden("{\"t\":\"anruf_annehmen\",\"id\":\"ruf1\"}");
        a.warte("anruf_verbunden");
    }

    @Test
    void neuesGruppenmitgliedErfaehrtEs() throws Exception {
        Client a = new Client("Anna");
        Client b = new Client("Ben");
        Client c = new Client("Cora");
        befreunden(a, "Ben", b, "Anna");
        befreunden(a, "Cora", c, "Anna");
        a.senden("{\"t\":\"gruppe_neu\",\"name\":\"Team\",\"mitglieder\":[\"Ben\"]}");
        String id = a.warte("gruppe_neu").get("id").getAsString();
        b.warte("gruppe_neu");
        a.senden("{\"t\":\"gruppe_hinzufuegen\",\"id\":\"" + id + "\",\"name\":\"Cora\"}");
        assertEquals("Team", c.warte("gruppe_neu").get("name").getAsString());
        assertNull(b.vielleicht("gruppe_neu", 300), "die anderen bekommen keine Meldung");
    }

    @Test
    void warteschlangeHatEineGroessengrenze() throws Exception {
        Speicher sp = new Speicher(ordner.resolve("s"));
        String bild = "A".repeat(2_400_000);
        int drin = 0;
        for (int i = 0; i < 40; i++) {
            JsonObject n = RelayServer.obj("nachricht");
            n.addProperty("id", "n" + i);
            n.addProperty("von", "Anna");
            n.addProperty("bild", bild);
            if (sp.einreihen("ben", n)) {
                drin++;
            }
        }
        assertEquals(12, drin, "höchstens 30 Mio. Zeichen");
        JsonObject doppelt = RelayServer.obj("nachricht");
        doppelt.addProperty("id", "n0");
        doppelt.addProperty("von", "Anna");
        assertTrue(sp.einreihen("ben", doppelt));
        assertEquals(12, sp.abholen("ben").size(), "nochmal geschickt zählt nicht doppelt");
    }

    /** Lager mit Sicherung, die wie bei Supabase den Neustart überlebt. */
    static final class LagerMitSicherung implements PixelgramLager, Sicherung {
        final AtomicReference<String> stand = new AtomicReference<>();
        volatile boolean kaputt;

        @Override
        public String messengerLaden() throws IOException {
            if (kaputt) {
                throw new IOException("weg");
            }
            return stand.get();
        }

        @Override
        public void messengerSpeichern(String json) throws IOException {
            if (kaputt) {
                throw new IOException("weg");
            }
            stand.set(json);
        }

        @Override
        public String art() {
            return "Test";
        }

        @Override
        public Stand laden() {
            return new Stand();
        }

        @Override
        public void post(Post p, byte[] png) {
        }

        @Override
        public byte[] bild(String id) {
            return null;
        }

        @Override
        public void postWeg(String id) {
        }

        @Override
        public void like(String post, String uuid, boolean an) {
        }

        @Override
        public void kommentar(Kommentar k) {
        }

        @Override
        public void kommentarWeg(String id) {
        }

        @Override
        public void profil(Profil p) {
        }

        @Override
        public void melden(String post, String uuid, long zeit) {
        }
    }

    @Test
    void mitSicherungUeberlebtAllesEinenNeustartOhneFestplatte() throws Exception {
        server.stoppen();
        LagerMitSicherung lager = new LagerMitSicherung();
        server = new RelayServer(0, ordner.resolve("eins"), true, lager);
        server.starten();
        Client a = new Client("Anna");
        Client b = new Client("Ben");
        befreunden(a, "Ben", b, "Anna");
        String instanz = server.instanzFuerTest();
        b.zu();
        a.senden("{\"t\":\"nachricht\",\"an\":\"Ben\",\"id\":\"n1\",\"text\":\"wartet\"}");
        a.warte("gesendet");
        server.stoppen();
        server = new RelayServer(0, ordner.resolve("zwei"), true, lager); // neue, leere Festplatte
        server.starten();
        assertEquals(instanz, server.instanzFuerTest(), "gleicher Datenbestand – keine Wiederherstellung nötig");
        b = new Client("Ben");
        assertEquals(1, b.warte("freunde").getAsJsonArray("liste").size());
        assertEquals("n1", b.warte("nachricht").get("id").getAsString());
        // Sicherung nicht lesbar: leer starten, aber die gute Sicherung nie überschreiben
        server.stoppen();
        String gut = lager.stand.get();
        lager.kaputt = true;
        server = new RelayServer(0, ordner.resolve("drei"), true, lager);
        server.starten();
        lager.kaputt = false;
        new Client("Cora");
        server.stoppen();
        assertEquals(gut, lager.stand.get());
    }

    @Test
    void speichernWaehrendVieleSchreiben() throws Exception {
        List<Client> l = new ArrayList<>();
        Client a = new Client("Anna");
        for (int i = 0; i < 6; i++) {
            Client c = new Client("F" + i);
            befreunden(a, "F" + i, c, "Anna");
            l.add(c);
        }
        for (Client c : l) {
            c.zu();
        }
        Thread t = new Thread(() -> {
            for (int i = 0; i < 50; i++) {
                a.senden("{\"t\":\"nachricht\",\"an\":\"F" + i % 6 + "\",\"id\":\"m" + i + "\",\"text\":\"x\"}");
            }
        });
        t.start();
        var m = RelayServer.class.getDeclaredMethod("speichern");
        m.setAccessible(true);
        while (t.isAlive()) {
            m.invoke(server); // darf nie mit ConcurrentModificationException abbrechen
        }
        Thread.sleep(200);
        m.invoke(server);
        JsonObject d = JsonParser.parseString(java.nio.file.Files.readString(ordner.resolve("relay.json"))).getAsJsonObject();
        int n = 0;
        for (var e : d.getAsJsonObject("warteschlange").entrySet()) {
            n += ((JsonArray) e.getValue()).size();
        }
        assertEquals(50, n);
    }
}
