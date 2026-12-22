package de.ja45.handy.relay;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Prüft die Anfragen an Supabase gegen einen kleinen Nachbau von PostgREST und Storage. */
class SupabaseLagerTest {
    HttpServer server;
    final Map<String, List<JsonObject>> tabellen = new HashMap<>();
    final Map<String, byte[]> dateien = new HashMap<>();
    boolean bucket;
    final List<String> apikeys = new CopyOnWriteArrayList<>();
    final List<String> auth = new CopyOnWriteArrayList<>();
    final Map<String, String[]> schluessel = Map.of("pg_posts", new String[] {"id"}, "pg_likes", new String[] {"post", "uuid"},
            "pg_kommentare", new String[] {"id"}, "pg_profile", new String[] {"uuid"}, "pg_meldungen", new String[] {"post", "uuid"});

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::bearbeiten);
        server.start();
    }

    @AfterEach
    void stopp() {
        server.stop(0);
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/";
    }

    static Map<String, String> parameter(String query) {
        Map<String, String> m = new HashMap<>();
        if (query != null) {
            for (String teil : query.split("&")) {
                String[] kv = teil.split("=", 2);
                m.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
            }
        }
        return m;
    }

    private synchronized void bearbeiten(HttpExchange x) throws IOException {
        apikeys.add(String.valueOf(x.getRequestHeaders().getFirst("apikey")));
        auth.add(String.valueOf(x.getRequestHeaders().getFirst("Authorization")));
        String pfad = x.getRequestURI().getPath();
        byte[] rein = x.getRequestBody().readAllBytes();
        int code = 200;
        byte[] raus = new byte[0];
        if (pfad.equals("/storage/v1/bucket/pixelgram")) {
            code = bucket ? 200 : 404;
        } else if (pfad.equals("/storage/v1/bucket")) {
            bucket = true;
        } else if (pfad.startsWith("/storage/v1/object/pixelgram/")) {
            String name = pfad.substring("/storage/v1/object/pixelgram/".length());
            switch (x.getRequestMethod()) {
                case "POST" -> {
                    assertEquals(name.endsWith(".json") ? "application/json" : "image/png", x.getRequestHeaders().getFirst("Content-Type"));
                    if (bucket) {
                        dateien.put(name, rein);
                    } else {
                        code = 404;
                    }
                }
                case "GET" -> {
                    raus = dateien.get(name);
                    if (raus == null) {
                        code = 400;
                        raus = new byte[0];
                    }
                }
                case "DELETE" -> dateien.remove(name);
                default -> code = 405;
            }
        } else if (pfad.startsWith("/rest/v1/")) {
            String tab = pfad.substring("/rest/v1/".length());
            List<JsonObject> zeilen = tabellen.computeIfAbsent(tab, k -> new ArrayList<>());
            Map<String, String> p = parameter(x.getRequestURI().getRawQuery());
            switch (x.getRequestMethod()) {
                case "GET" -> {
                    int off = Integer.parseInt(p.getOrDefault("offset", "0"));
                    int lim = Integer.parseInt(p.getOrDefault("limit", "1000"));
                    JsonArray a = new JsonArray();
                    zeilen.stream().skip(off).limit(lim).forEach(a::add);
                    raus = a.toString().getBytes(StandardCharsets.UTF_8);
                }
                case "POST" -> {
                    JsonObject z = JsonParser.parseString(new String(rein, StandardCharsets.UTF_8)).getAsJsonObject();
                    String prefer = String.valueOf(x.getRequestHeaders().getFirst("Prefer"));
                    JsonObject gleich = null;
                    for (JsonObject alt : zeilen) {
                        boolean ok = true;
                        for (String s : schluessel.get(tab)) {
                            ok &= alt.get(s).equals(z.get(s));
                        }
                        if (ok) {
                            gleich = alt;
                        }
                    }
                    if (gleich == null) {
                        zeilen.add(z);
                        code = 201;
                    } else if (prefer.contains("merge-duplicates")) {
                        zeilen.set(zeilen.indexOf(gleich), z);
                        code = 201;
                    } else if (!prefer.contains("ignore-duplicates")) {
                        code = 409;
                    }
                }
                case "DELETE" -> {
                    zeilen.removeIf(z -> p.entrySet().stream().allMatch(e -> z.has(e.getKey())
                            && ("eq." + z.get(e.getKey()).getAsString()).equals(e.getValue())));
                    if (tab.equals("pg_posts")) { // on delete cascade
                        String id = p.get("id").substring(3);
                        for (String t : List.of("pg_likes", "pg_kommentare", "pg_meldungen")) {
                            tabellen.getOrDefault(t, new ArrayList<>()).removeIf(z -> z.get("post").getAsString().equals(id));
                        }
                    }
                    code = 204;
                }
                default -> code = 405;
            }
        } else {
            code = 404;
        }
        x.sendResponseHeaders(code, code == 204 ? -1 : raus.length);
        if (code != 204) {
            x.getResponseBody().write(raus);
        }
        x.close();
    }

    @Test
    void schreibenUndWiederLaden() throws Exception {
        SupabaseLager l = new SupabaseLager(url(), "sb_secret_test");
        assertTrue(l.laden().posts.isEmpty());
        assertTrue(bucket, "Bucket wird angelegt");
        PixelgramLager.Post p = new PixelgramLager.Post();
        p.id = "post00000001";
        p.uuid = "u1";
        p.name = "Anna";
        p.zeit = 5;
        p.text = "Hallo";
        byte[] png = {(byte) 0x89, 'P', 'N', 'G'};
        l.post(p, png);
        l.like("post00000001", "u2", true);
        l.like("post00000001", "u2", true); // doppelt → ignoriert, kein Fehler
        l.like("post00000001", "u3", true);
        l.like("post00000001", "u3", false);
        PixelgramLager.Kommentar k = new PixelgramLager.Kommentar();
        k.id = "k1";
        k.post = "post00000001";
        k.uuid = "u2";
        k.name = "Ben";
        k.text = "Nice";
        k.zeit = 6;
        l.kommentar(k);
        PixelgramLager.Profil pr = new PixelgramLager.Profil();
        pr.uuid = "u1";
        pr.name = "Anna";
        pr.beschreibung = "alt";
        l.profil(pr);
        pr.beschreibung = "neu";
        l.profil(pr); // überschreiben
        l.melden("post00000001", "u2", 7);
        l.melden("post00000001", "u2", 8);

        PixelgramLager.Stand s = new SupabaseLager(url(), "sb_secret_test").laden();
        assertEquals(1, s.posts.size());
        assertEquals("Hallo", s.posts.get(0).text);
        assertEquals(java.util.Set.of("u2"), s.likes.get("post00000001"));
        assertEquals("Nice", s.kommentare.get(0).text);
        assertEquals(1, s.profile.size());
        assertEquals("neu", s.profile.get(0).beschreibung);
        assertEquals(1, s.meldungen.get("post00000001").size());
        assertArrayEquals(png, l.bild("post00000001"));
        assertNull(l.bild("gibtsnicht"));

        l.kommentarWeg("k1");
        l.postWeg("post00000001");
        PixelgramLager.Stand leer = l.laden();
        assertTrue(leer.posts.isEmpty());
        assertTrue(leer.likes.isEmpty());
        assertTrue(leer.kommentare.isEmpty());
        assertNull(l.bild("post00000001"));
        assertTrue(apikeys.stream().allMatch("sb_secret_test"::equals));
        assertTrue(auth.stream().allMatch("null"::equals), "neue Schlüssel nicht als Bearer");
    }

    @Test
    void alterSchluesselAuchAlsBearer() throws Exception {
        new SupabaseLager(url(), "eyJhbGciOi.test.jwt").laden();
        assertTrue(auth.stream().allMatch("Bearer eyJhbGciOi.test.jwt"::equals));
    }

    @Test
    void vieleZeilenSeitenweise() throws Exception {
        List<JsonObject> l = tabellen.computeIfAbsent("pg_likes", k -> new ArrayList<>());
        for (int i = 0; i < 2500; i++) {
            JsonObject z = new JsonObject();
            z.addProperty("post", "p" + (i % 7));
            z.addProperty("uuid", "u" + i);
            l.add(z);
        }
        PixelgramLager.Stand s = new SupabaseLager(url(), "sb_secret_x").laden();
        assertEquals(2500, s.likes.values().stream().mapToInt(java.util.Set::size).sum());
    }

    @Test
    void fehlerWirdGemeldet() {
        SupabaseLager l = new SupabaseLager(url(), "sb_secret_x");
        PixelgramLager.Kommentar k = new PixelgramLager.Kommentar();
        k.id = "k1";
        k.post = "p";
        k.uuid = "u";
        k.name = "n";
        k.text = "t";
        assertDoesNotThrow(() -> l.kommentar(k));
        IOException e = assertThrows(IOException.class, () -> l.kommentar(k)); // gleiche Id → 409
        assertTrue(e.getMessage().contains("409"));
    }

    @Test
    void messengerSicherungOhneNeueTabelle() throws Exception {
        SupabaseLager l = new SupabaseLager(url(), "sb_secret_x");
        assertNull(l.messengerLaden(), "noch nie gesichert");
        l.messengerSpeichern("{\"a\":1}"); // legt den Bucket selbst an
        assertEquals("{\"a\":1}", l.messengerLaden());
        l.messengerSpeichern("{\"a\":2}");
        assertEquals("{\"a\":2}", l.messengerLaden());
        server.stop(0);
        assertThrows(IOException.class, l::messengerLaden, "nicht erreichbar ist etwas anderes als „gibt es nicht“");
    }

    /** Datenzähler liegt neben der Messenger-Sicherung; Hochgeladenes zählt selbst mit. */
    @Test
    void datenverbrauchWirdAbgelegtUndGezaehlt() throws Exception {
        SupabaseLager l = new SupabaseLager(url(), "sb_secret_x");
        long[] bytes = {0};
        l.zaehler(n -> bytes[0] += n);
        assertNull(l.verbrauchLaden());
        String json = "{\"monat\":\"2026-12\",\"bytes\":123456789}";
        l.verbrauchSpeichern(json);
        assertEquals(json, l.verbrauchLaden());
        assertNull(l.messengerLaden(), "getrennt von der Messenger-Sicherung");
        assertTrue(bytes[0] >= json.length() + 4 * 400, "gezählt: " + bytes[0]);
    }

    @Test
    void zeilenumbruchImSchluesselStoertNicht() throws IOException {
        new SupabaseLager(" " + url() + "\n", "sb_secret_abc\n  def\r\n").messengerLaden();
        assertEquals("sb_secret_abcdef", apikeys.get(0));
    }

    @Test
    void ungueltigerSchluesselStehtNichtInDerMeldung() {
        SupabaseLager l = new SupabaseLager(url(), "sb_secret_gehéim\u0001");
        RuntimeException e = assertThrows(RuntimeException.class, l::messengerLaden);
        assertFalse(e.getMessage().contains("sb_secret_"));
    }
}
