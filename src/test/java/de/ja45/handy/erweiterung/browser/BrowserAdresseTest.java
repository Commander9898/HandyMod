package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BrowserAdresseTest {
    @Test
    void echteAdressenBleiben() {
        assertEquals("https://www.tiktok.com/", Browser.zuAdresse("https://www.tiktok.com/", "duckduckgo"));
        assertEquals("http://localhost:8080/a", Browser.zuAdresse("http://localhost:8080/a", "duckduckgo"));
    }

    @Test
    void domainBekommtHttps() {
        assertEquals("https://tiktok.com", Browser.zuAdresse("tiktok.com", "duckduckgo"));
        assertEquals("https://de.minecraft.wiki/w/Creeper", Browser.zuAdresse("de.minecraft.wiki/w/Creeper", "duckduckgo"));
        assertEquals("http://localhost:3000", Browser.zuAdresse("localhost:3000", "duckduckgo"));
        assertEquals("http://192.168.0.5/admin", Browser.zuAdresse("192.168.0.5/admin", "duckduckgo"));
    }

    @Test
    void textWirdGesucht() {
        assertEquals("https://duckduckgo.com/?q=wie+baue+ich+eine+farm", Browser.zuAdresse("wie baue ich eine farm", "duckduckgo"));
        assertEquals("https://www.google.com/search?q=creeper", Browser.zuAdresse("creeper", "google"));
        assertEquals("https://duckduckgo.com/?q=1.21.11", Browser.zuAdresse("1.21.11", "duckduckgo"));
    }

    @Test
    void gefaehrlicheSchemataWerdenNichtAusgefuehrt() {
        assertEquals("https://duckduckgo.com/?q=javascript%3Aalert%281%29", Browser.zuAdresse("javascript:alert(1)", "duckduckgo"));
        assertEquals("https://duckduckgo.com/?q=file%3A%2F%2F%2Fetc%2Fpasswd", Browser.zuAdresse("file:///etc/passwd", "duckduckgo"));
    }

    @Test
    void wannChromiumZuletztLief(@TempDir Path mcef) throws IOException {
        assertEquals(0, Browser.zuletztGelaufen(mcef), "noch nie");
        Path datei = Files.createDirectories(mcef.resolve("cache")).resolve("Local State");
        Files.writeString(datei, "{}");
        Files.setLastModifiedTime(datei, FileTime.fromMillis(1_700_000_000_000L));
        assertEquals(1_700_000_000_000L, Browser.zuletztGelaufen(mcef));
    }

    @Test
    void leerIstNichts() {
        assertNull(Browser.zuAdresse("   ", "duckduckgo"));
    }

    @Test
    void kurzZeigtNurDenHost() {
        assertEquals("tiktok.com", Browser.kurz("https://www.tiktok.com/@abc/video/1"));
    }
}
