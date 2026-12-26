package de.ja45.handy.erweiterung.browser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Womit das eingebaute Chromium startet. Gilt für alle Seiten im Handy und bis zum Ende des Spiels. */
public final class ChromiumSchalter {
    private ChromiumSchalter() {
    }

    /**
     * @param vonMcef     was MCEF selbst mitgibt
     * @param grafikkarte Seiten über die Grafikkarte zusammensetzen lassen (Einstellung im Browser, normalerweise aus)
     */
    public static List<String> liste(String[] vonMcef, String sprache, boolean grafikkarte, String system) {
        List<String> l = new ArrayList<>(List.of(vonMcef));
        // MCEF schaltet die Sicherheit zwischen Webseiten aus. In einem Browser mit echten Konten bleibt sie an.
        l.removeIf(s -> s.startsWith("--disable-web-security"));
        // Sprache von Chromium (Fehlerseiten, Accept-Language) wie in Minecraft eingestellt
        l.add("--lang=" + sprache);
        // Wie am Handy keine Desktop-Bildlaufleisten (vorher stand rechts auf jeder langen Seite ein weißer Balken)
        l.add("--hide-scrollbars");
        // Minecraft lastet die Grafikkarte aus, und Chromium muss jedes fertige Bild von dort zurückholen. Dabei blieb das Bild
        // stehen, während der Ton weiterlief. Der Prozessor schafft Seiten in Handygröße nebenbei; WebGL nutzt weiter die Karte.
        if (!grafikkarte && !system.toLowerCase(Locale.ROOT).contains("mac")) {
            l.add("--disable-gpu-compositing");
        }
        return l;
    }
}
