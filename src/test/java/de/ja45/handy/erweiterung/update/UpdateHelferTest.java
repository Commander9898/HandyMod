package de.ja45.handy.erweiterung.update;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdateHelferTest {
    @TempDir
    Path mods;

    @Test
    void wartetAufProzessUndTauscht() throws Exception {
        Path alt = Files.writeString(mods.resolve("handymod-0.3.6.jar"), "ALT");
        Path neu = Files.writeString(mods.resolve("handymod-0.3.7.jar.neu"), "NEU");
        Path ziel = mods.resolve("handymod-0.3.7.jar");
        // ein kurzer Prozess steht für Minecraft
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-version").start();
        UpdateHelfer.main(new String[] {String.valueOf(p.pid()), alt.toString(), neu.toString(), ziel.toString()});
        assertFalse(Files.exists(alt));
        assertFalse(Files.exists(neu));
        assertEquals("NEU", Files.readString(ziel));
    }
}
