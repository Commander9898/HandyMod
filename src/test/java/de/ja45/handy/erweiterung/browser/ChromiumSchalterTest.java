package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChromiumSchalterTest {
    private static final String[] VON_MCEF = {"--autoplay-policy=no-user-gesture-required", "--disable-web-security", "--enable-widevine-cdm"};

    @Test
    void seitenWerdenOhneGrafikkarteZusammengesetzt() {
        List<String> l = ChromiumSchalter.liste(VON_MCEF, "de-DE", false, "Windows 11");
        // Sonst wartet das Videobild auf die Grafikkarte, die Minecraft voll auslastet: Der Ton läuft weiter, das Bild steht
        assertTrue(l.contains("--disable-gpu-compositing"));
        // WebGL (Browserspiele) soll weiter über die Grafikkarte laufen
        assertFalse(l.contains("--disable-gpu"));
        assertTrue(l.contains("--lang=de-DE"));
        assertTrue(l.contains("--hide-scrollbars"));
    }

    @Test
    void sicherheitVonChromiumBleibtAn() {
        List<String> l = ChromiumSchalter.liste(VON_MCEF, "de-DE", false, "Linux");
        assertFalse(l.contains("--disable-web-security"));
        assertEquals(List.of("--autoplay-policy=no-user-gesture-required", "--enable-widevine-cdm"), l.subList(0, 2));
    }

    @Test
    void grafikkarteAufWunschUndImmerAufDemMac() {
        assertFalse(ChromiumSchalter.liste(VON_MCEF, "de-DE", true, "Windows 11").contains("--disable-gpu-compositing"));
        // Auf dem Mac kann Chromium Seiten nur über die Grafikkarte zusammensetzen
        assertFalse(ChromiumSchalter.liste(VON_MCEF, "de-DE", false, "Mac OS X").contains("--disable-gpu-compositing"));
    }
}
