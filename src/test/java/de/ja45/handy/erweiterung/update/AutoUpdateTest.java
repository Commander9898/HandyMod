package de.ja45.handy.erweiterung.update;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Simuliert GitHub mit einem lokalen Server: Release abfragen, laden, Prüfsumme prüfen. */
class AutoUpdateTest {
    private HttpServer server;
    private String basis;
    private byte[] jar = "NEUE-JAR-INHALT".getBytes(StandardCharsets.UTF_8);
    private String sha;
    private String tag = "v0.3.5";

    @TempDir
    Path ordner;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        basis = "http://127.0.0.1:" + server.getAddress().getPort();
        sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jar));
        server.createContext("/repos/test/HandyMod/releases/latest", ex -> {
            String v = tag.substring(1);
            String json = "{\"tag_name\":\"" + tag + "\",\"assets\":["
                    + "{\"name\":\"handymod-" + v + ".jar\",\"browser_download_url\":\"" + basis + "/dl/jar\"},"
                    + "{\"name\":\"handymod-" + v + ".jar.sha256\",\"browser_download_url\":\"" + basis + "/dl/sha\"}]}";
            byte[] b = json.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        server.createContext("/dl/jar", ex -> {
            ex.sendResponseHeaders(200, jar.length);
            ex.getResponseBody().write(jar);
            ex.close();
        });
        server.createContext("/dl/sha", ex -> {
            byte[] b = (sha + "  handymod.jar\n").getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        server.start();
        AutoUpdate.testEinstellen(basis, basis + "/", "test/HandyMod", "0.3.4");
    }

    @AfterEach
    void stopp() {
        server.stop(0);
    }

    @Test
    void neueVersionWirdGeladenUndGeprueft() throws Exception {
        Path fertig = AutoUpdate.herunterladen(ordner);
        assertNotNull(fertig);
        assertEquals("handymod-0.3.5.jar.neu", fertig.getFileName().toString());
        assertArrayEquals(jar, Files.readAllBytes(fertig));
        assertEquals(AutoUpdate.Stand.BEREIT, AutoUpdate.stand());
    }

    @Test
    void gleicheVersionNichtsZuTun() throws Exception {
        tag = "v0.3.4";
        assertNull(AutoUpdate.herunterladen(ordner));
        assertEquals(AutoUpdate.Stand.AKTUELL, AutoUpdate.stand());
    }

    @Test
    void falschePruefsummeWirdVerworfen() {
        sha = "0".repeat(64);
        Exception e = assertThrows(Exception.class, () -> AutoUpdate.herunterladen(ordner));
        assertTrue(e.getMessage().contains("Prüfsumme"));
        assertFalse(Files.exists(ordner.resolve("handymod-0.3.5.jar.neu")));
        assertFalse(Files.exists(ordner.resolve("handymod-0.3.5.jar.part")));
    }

    @Test
    void fremdeDownloadAdresseWirdAbgelehnt() {
        AutoUpdate.testEinstellen(basis, "https://github.com/", "test/HandyMod", "0.3.4");
        Exception e = assertThrows(Exception.class, () -> AutoUpdate.herunterladen(ordner));
        assertTrue(e.getMessage().contains("Download-Adresse"));
    }

    /** Liegt schon ein Update bereit, wird es durch ein noch neueres ersetzt – aber nicht doppelt geladen. */
    @Test
    void nochNeueresErsetztDasWartende() throws Exception {
        Path erstes = AutoUpdate.herunterladen(ordner);
        assertNull(AutoUpdate.herunterladen(ordner), "dieselbe Version nicht nochmal");
        assertEquals(AutoUpdate.Stand.BEREIT, AutoUpdate.stand());
        tag = "v0.3.6";
        Path zweites = AutoUpdate.herunterladen(ordner);
        assertEquals("handymod-0.3.6.jar.neu", zweites.getFileName().toString());
        assertFalse(Files.exists(erstes));
        assertEquals("0.3.6", AutoUpdate.neueVersion());
        // Download kaputt: das wartende Update bleibt gültig
        tag = "v0.3.7";
        sha = "0".repeat(64);
        assertThrows(Exception.class, () -> AutoUpdate.herunterladen(ordner));
        assertEquals("0.3.6", AutoUpdate.neueVersion());
        assertTrue(Files.exists(zweites));
    }
}
