package de.ja45.handy.erweiterung.update;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

/** Nur auf Wunsch (HANDY_ECHT=1): echtes GitHub-Release abfragen und laden. */
@EnabledIfEnvironmentVariable(named = "HANDY_ECHT", matches = "1")
class EchtesGithubTest {
    @TempDir
    Path ordner;

    @Test
    void laedtNeuesteVersion() throws Exception {
        AutoUpdate.testEinstellen("https://api.github.com", "https://github.com/", "Commander9898/HandyMod", "0.3.4");
        Path f = AutoUpdate.herunterladen(ordner);
        assertNotNull(f);
        System.out.println("[Echt] geladen: " + f.getFileName() + " " + java.nio.file.Files.size(f) + " Bytes");
    }
}
