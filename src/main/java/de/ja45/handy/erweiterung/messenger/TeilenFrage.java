package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;

/** „Bildschirm teilen?“ mit Bestätigung – damit niemand aus Versehen Chat oder Koordinaten zeigt. */
final class TeilenFrage {
    private boolean offen;
    private String hinweis;
    private long hinweisBis;

    /** Knopf gedrückt; {@code hindernis} = warum es nicht geht, oder null. */
    void fragen(String hindernis) {
        if (hindernis != null) {
            hinweis = hindernis;
            hinweisBis = System.currentTimeMillis() + 4500;
            return;
        }
        offen = !offen;
    }

    /** Über den Knöpfen zeichnen; {@code unten} = Unterkante der Karte, {@code wer} = null in der Gruppe. */
    void zeichnen(Zeichner z, int unten, String wer, Runnable ja) {
        int b = z.b - 12;
        int x = z.x + 6;
        if (offen) {
            String text = (wer == null ? "Alle im Anruf sehen" : wer + " sieht") + " dann alles auf deinem Minecraft-Bildschirm: auch Inventar, "
                    + "Chat, Koordinaten und dein Handy.";
            int th = Bausteine.absatzHoehe(z, text, b - 16);
            int h = th + 48;
            int y = unten - h - 4;
            z.klickbar(z.x, z.y, z.b, unten - z.y, () -> offen = false); // daneben tippen schließt
            z.rund(x, y, b, h, 9f, 0xF5202226);
            z.text("Bildschirm teilen?", x + 8, y + 7, Farben.WEISS);
            Bausteine.absatz(z, text, x + 8, y + 19, b - 16, 0xFFC4CAD2);
            z.klickbar(x, y, b, h, () -> { });
            int kb = (b - 20) / 2;
            int ky = y + h - 22;
            z.rund(x + 8, ky, kb, 16, 8f, 0xFF3A3D43);
            z.textMitte("Abbrechen", x + 8 + kb / 2, ky + 4, Farben.WEISS);
            z.klickbar(x + 8, ky, kb, 16, () -> offen = false);
            z.rund(x + 12 + kb, ky, kb, 16, 8f, 0xFF0A84FF);
            z.textMitte("Teilen", x + 12 + kb + kb / 2, ky + 4, Farben.WEISS);
            z.klickbar(x + 12 + kb, ky, kb, 16, () -> {
                offen = false;
                ja.run();
            });
            return;
        }
        if (hinweis != null && System.currentTimeMillis() < hinweisBis) {
            int h = Bausteine.absatzHoehe(z, hinweis, b - 16) + 10;
            z.rund(x, unten - h - 4, b, h, 8f, 0xF5202226);
            Bausteine.absatz(z, hinweis, x + 8, unten - h + 1, b - 16, Farben.WEISS);
        }
    }
}
