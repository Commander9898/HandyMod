package de.ja45.handy.relay;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PixelgramTest {
    static final String A = "00000000-0000-0000-0000-00000000000a";
    static final String B = "00000000-0000-0000-0000-00000000000b";
    static final String C = "00000000-0000-0000-0000-00000000000c";
    static final String D = "00000000-0000-0000-0000-00000000000d";
    static final String PNG = Base64.getEncoder().encodeToString(new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 1, 2, 3});

    @TempDir
    Path ordner;

    record Gesendet(String an, JsonObject o) {
    }

    final List<Gesendet> raus = new ArrayList<>();
    final Set<String> online = new LinkedHashSet<>(List.of(A, B, C, D));
    final AtomicLong uhr = new AtomicLong(1_000_000);
    PixelgramLager lager;
    boolean kaputt;
    Pixelgram pg;

    @BeforeEach
    void start() throws Exception {
        LokalesLager echt = new LokalesLager(ordner);
        lager = new PixelgramLager() {
            void pruefen() throws IOException {
                if (kaputt) {
                    throw new IOException("kaputt");
                }
            }

            public String art() {
                return "test";
            }

            public Stand laden() throws IOException {
                return echt.laden();
            }

            public void post(Post p, byte[] png) throws IOException {
                pruefen();
                echt.post(p, png);
            }

            public byte[] bild(String id) throws IOException {
                return echt.bild(id);
            }

            public void postWeg(String id) throws IOException {
                pruefen();
                echt.postWeg(id);
            }

            public void like(String post, String uuid, boolean an) throws IOException {
                pruefen();
                echt.like(post, uuid, an);
            }

            public void kommentar(Kommentar k) throws IOException {
                pruefen();
                echt.kommentar(k);
            }

            public void kommentarWeg(String id) throws IOException {
                pruefen();
                echt.kommentarWeg(id);
            }

            public void profil(Profil p) throws IOException {
                pruefen();
                echt.profil(p);
            }

            public void melden(String post, String uuid, long zeit) throws IOException {
                pruefen();
                echt.melden(post, uuid, zeit);
            }
        };
        pg = neu();
        pg.anmelden(A, "Anna", null);
        pg.anmelden(B, "Ben", null);
        pg.anmelden(C, "Cem", null);
        pg.anmelden(D, "Dora", null);
    }

    Pixelgram neu() throws IOException {
        Pixelgram p = new Pixelgram(lager, new Pixelgram.Ausgang() {
            public void an(String uuid, JsonObject o) {
                raus.add(new Gesendet(uuid, o));
            }

            public Iterable<String> online() {
                return online;
            }
        }, 1_000_000, Set.of("dora"), uhr::get);
        p.laden();
        return p;
    }

    static JsonObject o(String json) {
        return com.google.gson.JsonParser.parseString(json).getAsJsonObject();
    }

    JsonObject letzte(String an, String typ) {
        for (int i = raus.size() - 1; i >= 0; i--) {
            Gesendet g = raus.get(i);
            if (g.an().equals(an) && typ.equals(g.o().get("t").getAsString())) {
                return g.o();
            }
        }
        return null;
    }

    void posten(String uuid, String name, String id, String text) {
        uhr.addAndGet(10);
        pg.verarbeiten(uuid, name, o("{\"t\":\"pg_post\",\"id\":\"" + id + "\",\"bild\":\"" + PNG + "\",\"text\":\"" + text + "\"}"));
    }

    JsonArray feed(String uuid, Long vor) {
        pg.verarbeiten(uuid, "x", o("{\"t\":\"pg_feed\"" + (vor == null ? "" : ",\"vor\":" + vor) + "}"));
        return letzte(uuid, "pg_feed").getAsJsonArray("liste");
    }

    @Test
    void postGehtAnAlleUndStehtImFeed() {
        posten(A, "Anna", "post00000001", "Meine Basis");
        for (String u : online) {
            JsonObject p = letzte(u, "pg_post").getAsJsonObject("post");
            assertEquals("Anna", p.get("von").getAsString());
            assertEquals("Meine Basis", p.get("text").getAsString());
        }
        JsonArray f = feed(B, null);
        assertEquals(1, f.size());
        assertEquals("post00000001", f.get(0).getAsJsonObject().get("id").getAsString());
    }

    @Test
    void feedSeiten() {
        for (int i = 0; i < 25; i++) {
            posten(A, "Anna", String.format("post%08d", i), "Nr " + i);
        }
        JsonArray s1 = feed(B, null);
        assertEquals(20, s1.size());
        assertTrue(letzte(B, "pg_feed").get("mehr").getAsBoolean());
        assertEquals("post00000024", s1.get(0).getAsJsonObject().get("id").getAsString(), "neueste zuerst");
        long vor = s1.get(19).getAsJsonObject().get("zeit").getAsLong();
        JsonArray s2 = feed(B, vor);
        assertEquals(5, s2.size());
        assertFalse(letzte(B, "pg_feed").get("mehr").getAsBoolean());
        assertEquals("post00000004", s2.get(0).getAsJsonObject().get("id").getAsString());
    }

    @Test
    void likeDoppelt() {
        posten(A, "Anna", "post00000001", "x");
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_like\",\"id\":\"post00000001\",\"an\":true}"));
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_like\",\"id\":\"post00000001\",\"an\":true}"));
        JsonObject fuerB = letzte(B, "pg_post").getAsJsonObject("post");
        assertEquals(1, fuerB.get("likes").getAsInt());
        assertTrue(fuerB.get("geliked").getAsBoolean());
        assertFalse(letzte(C, "pg_post").getAsJsonObject("post").get("geliked").getAsBoolean(), "für jeden passend");
        JsonObject m = letzte(A, "pg_mitteilung");
        assertEquals("like", m.get("art").getAsString());
        assertEquals("Ben", m.get("von").getAsString());
        long mitteilungen = raus.stream().filter(g -> g.o().get("t").getAsString().equals("pg_mitteilung")).count();
        assertEquals(1, mitteilungen, "nur beim ersten Like");
        for (int i = 0; i < 3; i++) {
            pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_like\",\"id\":\"post00000001\",\"an\":false}"));
            pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_like\",\"id\":\"post00000001\",\"an\":true}"));
        }
        assertEquals(1, raus.stream().filter(g -> g.o().get("t").getAsString().equals("pg_mitteilung")).count(), "Herz an/aus nervt nicht");
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_like\",\"id\":\"post00000001\",\"an\":false}"));
        assertEquals(0, letzte(B, "pg_post").getAsJsonObject("post").get("likes").getAsInt());
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_like\",\"id\":\"gibtsnicht01\",\"an\":true}"));
    }

    @Test
    void kommentareUndLoeschen() {
        posten(A, "Anna", "post00000001", "x");
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_kommentar\",\"id\":\"post00000001\",\"text\":\"Krass!\"}"));
        assertEquals("kommentar", letzte(A, "pg_mitteilung").get("art").getAsString());
        JsonObject p = letzte(C, "pg_post").getAsJsonObject("post");
        assertEquals(1, p.get("kommentare").getAsInt());
        assertEquals("Krass!", p.getAsJsonArray("letzte").get(0).getAsJsonObject().get("text").getAsString());
        pg.verarbeiten(C, "Cem", o("{\"t\":\"pg_kommentare\",\"id\":\"post00000001\"}"));
        JsonArray k = letzte(C, "pg_kommentare").getAsJsonArray("liste");
        assertEquals(1, k.size());
        String kid = k.get(0).getAsJsonObject().get("id").getAsString();
        // Fremder darf nicht löschen, Post-Autor schon
        pg.verarbeiten(C, "Cem", o("{\"t\":\"pg_kommentar_loeschen\",\"id\":\"post00000001\",\"kid\":\"" + kid + "\"}"));
        assertEquals(1, letzte(C, "pg_post").getAsJsonObject("post").get("kommentare").getAsInt());
        pg.verarbeiten(A, "Anna", o("{\"t\":\"pg_kommentar_loeschen\",\"id\":\"post00000001\",\"kid\":\"" + kid + "\"}"));
        assertEquals(0, letzte(C, "pg_post").getAsJsonObject("post").get("kommentare").getAsInt());
    }

    @Test
    void nurEigeneLoeschen() {
        posten(A, "Anna", "post00000001", "x");
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_loeschen\",\"id\":\"post00000001\"}"));
        assertEquals(1, feed(C, null).size());
        assertNull(letzte(C, "pg_weg"));
        pg.verarbeiten(A, "Anna", o("{\"t\":\"pg_loeschen\",\"id\":\"post00000001\"}"));
        assertEquals("post00000001", letzte(C, "pg_weg").get("id").getAsString());
        assertEquals(0, feed(C, null).size());
        posten(B, "Ben", "post00000002", "y");
        pg.verarbeiten(D, "Dora", o("{\"t\":\"pg_loeschen\",\"id\":\"post00000002\"}"));
        assertEquals(0, feed(C, null).size(), "Admin darf alles löschen");
    }

    @Test
    void meldenAbDreiAusgeblendet() {
        posten(A, "Anna", "post00000001", "Mist");
        pg.verarbeiten(A, "Anna", o("{\"t\":\"pg_melden\",\"id\":\"post00000001\"}")); // eigener zählt nicht
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_melden\",\"id\":\"post00000001\"}"));
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_melden\",\"id\":\"post00000001\"}"));
        pg.verarbeiten(C, "Cem", o("{\"t\":\"pg_melden\",\"id\":\"post00000001\"}"));
        assertEquals(1, feed(D, null).size(), "erst zwei verschiedene");
        assertEquals(0, feed(B, null).size(), "wer gemeldet hat, sieht ihn nicht mehr – auch nach einem Neustart des Spiels");
        pg.verarbeiten(D, "Dora", o("{\"t\":\"pg_melden\",\"id\":\"post00000001\"}"));
        assertEquals(0, feed(B, null).size());
        assertEquals("post00000001", letzte(B, "pg_weg").get("id").getAsString());
        pg.verarbeiten(A, "Anna", o("{\"t\":\"pg_profil\",\"name\":\"anna\"}"));
        JsonObject eigen = letzte(A, "pg_profil").getAsJsonArray("posts").get(0).getAsJsonObject();
        assertTrue(eigen.get("versteckt").getAsBoolean(), "Autorin sieht, dass er ausgeblendet ist");
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_profil\",\"name\":\"Anna\"}"));
        assertEquals(0, letzte(B, "pg_profil").getAsJsonArray("posts").size());
    }

    @Test
    void limitProTag() {
        for (int i = 0; i < 31; i++) {
            posten(A, "Anna", String.format("post%08d", i), "n");
        }
        assertEquals(20, feed(B, null).size());
        assertTrue(letzte(A, "pg_fehler").get("text").getAsString().contains("30"));
        uhr.addAndGet(24L * 3600 * 1000);
        posten(A, "Anna", "postneu00001", "n");
        assertEquals("postneu00001", feed(B, null).get(0).getAsJsonObject().get("id").getAsString());
    }

    @Test
    void ungueltigesWirdAbgelehnt() {
        pg.verarbeiten(A, "Anna", o("{\"t\":\"pg_post\",\"id\":\"post00000001\",\"bild\":\"" + Base64.getEncoder().encodeToString("kein png".getBytes()) + "\"}"));
        pg.verarbeiten(A, "Anna", o("{\"t\":\"pg_post\",\"id\":\"../böse\",\"bild\":\"" + PNG + "\"}"));
        pg.verarbeiten(A, "Anna", o("{\"t\":\"pg_post\",\"id\":\"post00000002\",\"bild\":\"%%%\"}"));
        assertEquals(0, feed(B, null).size());
        posten(A, "Anna", "post00000003", "x".repeat(400));
        assertEquals(300, feed(B, null).get(0).getAsJsonObject().get("text").getAsString().length());
    }

    @Test
    void lagerFehlerAendertNichts() {
        kaputt = true;
        posten(A, "Anna", "post00000001", "x");
        assertNotNull(letzte(A, "pg_fehler"));
        assertEquals(0, feed(B, null).size());
        kaputt = false;
        posten(A, "Anna", "post00000001", "x");
        kaputt = true;
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_like\",\"id\":\"post00000001\",\"an\":true}"));
        assertEquals(0, feed(B, null).get(0).getAsJsonObject().get("likes").getAsInt());
    }

    @Test
    void profilBeschreibungUndNeustart() throws Exception {
        pg.verarbeiten(A, "Anna", o("{\"t\":\"pg_profil_text\",\"text\":\"Baue Redstone. " + "!".repeat(200) + "\"}"));
        posten(A, "Anna", "post00000001", "x");
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_like\",\"id\":\"post00000001\",\"an\":true}"));
        pg.verarbeiten(B, "Ben", o("{\"t\":\"pg_kommentar\",\"id\":\"post00000001\",\"text\":\"Nice\"}"));
        // „Neustart“: alles aus dem Lager neu laden
        pg = neu();
        pg.verarbeiten(C, "Cem", o("{\"t\":\"pg_profil\",\"name\":\"ANNA\"}"));
        JsonObject p = letzte(C, "pg_profil");
        assertEquals("Anna", p.get("name").getAsString());
        assertTrue(p.get("beschreibung").getAsString().startsWith("Baue Redstone."));
        assertEquals(150, p.get("beschreibung").getAsString().length());
        JsonObject post = p.getAsJsonArray("posts").get(0).getAsJsonObject();
        assertEquals(1, post.get("likes").getAsInt());
        assertEquals(1, post.get("kommentare").getAsInt());
        pg.verarbeiten(C, "Cem", o("{\"t\":\"pg_bild\",\"id\":\"post00000001\"}"));
        assertEquals(PNG, letzte(C, "pg_bild").get("bild").getAsString());
    }
}
