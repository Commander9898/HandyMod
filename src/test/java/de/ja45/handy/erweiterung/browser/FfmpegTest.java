package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class FfmpegTest {
    @Test
    void alteVersionenWerdenErkannt() {
        assertFalse(Ffmpeg.neuGenug("ffmpeg version 4.4.2-0ubuntu0.22.04.1 Copyright (c) 2000-2021 the FFmpeg developers"));
        assertFalse(Ffmpeg.neuGenug("ffmpeg version n5.0.1 Copyright"));
        assertFalse(Ffmpeg.neuGenug("ffmpeg version 3.4.11"));
        assertTrue(Ffmpeg.neuGenug("ffmpeg version 5.1.6-0+deb12u1 Copyright"));
        assertTrue(Ffmpeg.neuGenug("ffmpeg version 6.1.1-3ubuntu5"));
        assertTrue(Ffmpeg.neuGenug("ffmpeg version 7.1.1 Copyright (c) 2000-2025 the FFmpeg developers"));
        assertTrue(Ffmpeg.neuGenug("ffmpeg version 10.0"));
    }

    @Test
    void entwicklerstaendeGeltenAlsNeu() {
        assertTrue(Ffmpeg.neuGenug("ffmpeg version N-118193-g5f38c82536-20241230 Copyright"));
        assertTrue(Ffmpeg.neuGenug("ffmpeg version 2024-12-19-git-494c961379-full_build-www.gyan.dev Copyright"));
        assertTrue(Ffmpeg.neuGenug(""));
    }

    @Test
    void umwandlungGehtDemSpielNichtVor() throws Exception {
        List<String> befehl = List.of("sh", "-c", "nice");
        assertEquals(befehl, Ffmpeg.gleichrangig(befehl, 0));
        assertEquals(befehl, Ffmpeg.gleichrangig(befehl, 5));
        assumeTrue(Files.isExecutable(Path.of("/usr/bin/nice")));
        assertEquals(List.of("/usr/bin/nice", "-n", "8", "sh", "-c", "nice"), Ffmpeg.gleichrangig(befehl, -8));
        // Von hier gestartet bleibt alles, wie es ist
        String normal = ausgabe(new ProcessBuilder(befehl));
        assertEquals(normal, ausgabe(Ffmpeg.starten(befehl)));
    }

    private static String ausgabe(ProcessBuilder b) throws Exception {
        return new String(b.start().getInputStream().readAllBytes()).strip();
    }
}
