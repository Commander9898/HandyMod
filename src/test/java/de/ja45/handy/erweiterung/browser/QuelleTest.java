package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QuelleTest {
    private final byte[] daten = new byte[300_000];
    private final List<String> bereiche = Collections.synchronizedList(new ArrayList<>());
    private final List<String> kekse = Collections.synchronizedList(new ArrayList<>());
    private HttpServer server;
    private String basis;
    private volatile int abbruchNach = -1;
    private volatile boolean abbruchImmer;
    /** Bei diesen Anfragen (gezählt ab 1) ist der Server gerade nicht zu gebrauchen. */
    private volatile List<Integer> ueberlastet = List.of();

    @BeforeEach
    void an() throws IOException {
        new Random(1).nextBytes(daten);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.createContext("/v", this::liefern);
        server.createContext("/ohne", ex -> {
            ex.sendResponseHeaders(200, daten.length);
            ex.getResponseBody().write(daten);
            ex.close();
        });
        server.createContext("/weg", ex -> {
            ex.getResponseHeaders().add("Location", "http://localhost:" + server.getAddress().getPort() + "/v");
            ex.sendResponseHeaders(302, -1);
            ex.close();
        });
        server.createContext("/verboten", ex -> {
            ex.sendResponseHeaders(403, -1);
            ex.close();
        });
        server.start();
        basis = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void aus() {
        server.stop(0);
    }

    private void liefern(HttpExchange ex) throws IOException {
        String r = ex.getRequestHeaders().getFirst("Range");
        bereiche.add(r);
        kekse.add(String.valueOf(ex.getRequestHeaders().getFirst("Cookie")));
        if (ueberlastet.contains(bereiche.size())) {
            ex.sendResponseHeaders(503, -1);
            ex.close();
            return;
        }
        long[] b = VideoUmwandler.bereich(r, daten.length);
        int n = (int) (b[1] - b[0] + 1);
        ex.getResponseHeaders().add("Content-Range", "bytes " + b[0] + "-" + b[1] + "/" + daten.length);
        ex.sendResponseHeaders(206, n);
        int ende = n;
        if (abbruchNach >= 0) {
            ende = Math.min(n, abbruchNach);
            abbruchNach = abbruchImmer ? abbruchNach : -1;
        }
        ex.getResponseBody().write(daten, (int) b[0], ende);
        ex.close();
    }

    private static byte[] alles(Quelle q) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] p = new byte[8192];
        int n;
        while ((n = q.lesen(p)) > 0) {
            o.write(p, 0, n);
        }
        return o.toByteArray();
    }

    @Test
    void ersterHappenDannDerRest() throws IOException {
        try (Quelle q = new Quelle(basis + "/v", Map.of(), u -> "", 50_000)) {
            byte[] p = new byte[1000];
            assertEquals(1000, q.lesen(p));
            assertEquals(daten.length, q.gesamt());
            assertEquals(List.of("bytes=0-49999"), bereiche);
        }
        bereiche.clear();
        try (Quelle q = new Quelle(basis + "/v", Map.of(), u -> "", 50_000)) {
            assertArrayEquals(daten, alles(q));
        }
        assertEquals(List.of("bytes=0-49999", "bytes=50000-"), bereiche);
    }

    @Test
    void nachVerbindungsabbruchGehtEsWeiterWoEsAufhoerte() throws IOException {
        abbruchNach = 120_000;
        try (Quelle q = new Quelle(basis + "/v", Map.of(), u -> "", 0)) {
            assertArrayEquals(daten, alles(q));
        }
        assertEquals("bytes=0-", bereiche.get(0));
        assertEquals(2, bereiche.size());
    }

    @Test
    void serverOhneBereiche() throws IOException {
        try (Quelle q = new Quelle(basis + "/ohne", Map.of(), u -> "", 50_000)) {
            assertArrayEquals(daten, alles(q));
        }
    }

    @Test
    void anmeldeKeksGehtNichtAnFremdeServer() throws IOException {
        // Umleitung auf einen anderen Rechnernamen: Dort gelten nur dessen eigene Kekse
        try (Quelle q = new Quelle(basis + "/weg", Map.of("Cookie", "sitzung=geheim"), u -> u.contains("127.0.0.1") ? "sitzung=geheim" : "", 0)) {
            assertEquals(10, q.lesen(new byte[10]));
        }
        assertEquals(List.of("null"), kekse);
    }

    @Test
    void freigabeKommtVomServer() throws IOException {
        // TikTok gibt seine Videos nur für www.tiktok.com mit Anmeldung frei; ein pauschales „*“ lehnt Chromium dann ab
        server.createContext("/frei", ex -> {
            ex.getResponseHeaders().add("Access-Control-Allow-Origin", String.valueOf(ex.getRequestHeaders().getFirst("Origin")));
            ex.getResponseHeaders().add("Access-Control-Allow-Credentials", "true");
            ex.sendResponseHeaders(200, daten.length);
            ex.getResponseBody().write(daten);
            ex.close();
        });
        try (Quelle q = new Quelle(basis + "/frei", Map.of("Origin", "https://www.tiktok.com"), u -> "", 0)) {
            q.lesen(new byte[10]);
            assertEquals("https://www.tiktok.com mit", q.freigabe());
        }
        try (Quelle q = new Quelle(basis + "/v", Map.of("Origin", "https://www.tiktok.com"), u -> "", 0)) {
            q.lesen(new byte[10]);
            assertEquals("", q.freigabe(), "ohne Freigabe des Servers gibt es keine");
        }
    }

    @Test
    void fehlerDesServers() {
        IOException e = assertThrows(IOException.class, () -> {
            try (Quelle q = new Quelle(basis + "/verboten", Map.of(), u -> "", 0)) {
                q.lesen(new byte[10]);
            }
        });
        assertEquals("HTTP 403", e.getMessage());
        assertEquals(0, Arrays.asList(bereiche.toArray()).size());
    }

    @Test
    void langesVideoUeberstehtVieleAbbrueche() throws IOException {
        // Die Umwandlung macht bei langen Videos Pausen; dabei legt der Server jedes Mal auf
        abbruchNach = 20_000;
        abbruchImmer = true;
        try (Quelle q = new Quelle(basis + "/v", Map.of(), u -> "", 0)) {
            assertArrayEquals(daten, alles(q));
        }
        org.junit.jupiter.api.Assertions.assertTrue(bereiche.size() >= daten.length / 20_000, bereiche.size() + " Anfragen");
    }

    @Test
    void kurzUeberlasteterServerBrichtNichtAb() throws IOException {
        abbruchNach = 120_000;
        ueberlastet = List.of(2, 3);
        try (Quelle q = new Quelle(basis + "/v", Map.of(), u -> "", 0)) {
            assertArrayEquals(daten, alles(q));
        }
        // Wo genau es weitergeht, hängt davon ab, wie viel vor dem Abriss noch ankam – aber dreimal an derselben Stelle
        assertEquals(4, bereiche.size());
        assertEquals("bytes=0-", bereiche.get(0));
        assertEquals(1, java.util.Set.copyOf(bereiche.subList(1, 4)).size());
    }

    @Test
    void ohneFortschrittIstIrgendwannSchluss() {
        abbruchNach = 120_000;
        ueberlastet = java.util.stream.IntStream.rangeClosed(2, 50).boxed().toList();
        assertThrows(IOException.class, () -> {
            try (Quelle q = new Quelle(basis + "/v", Map.of(), u -> "", 0)) {
                alles(q);
            }
        });
        assertEquals(4, bereiche.size());
    }
}
