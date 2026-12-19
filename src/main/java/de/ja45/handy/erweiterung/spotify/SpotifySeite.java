package de.ja45.handy.erweiterung.spotify;

import de.ja45.handy.erweiterung.musik.Symbole;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;

/** Spotify-App: großes Cover, Titel, Fortschritt und Steuerung für die Spotify-App auf diesem Computer. */
public final class SpotifySeite implements Seite {
    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        // dunkler Hintergrund mit grünem Schimmer oben
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF121212);
        for (int i = 0; i < 60; i += 3) {
            z.rechteck(z.x, z.y + i, z.b, 3, Bausteine.mischen(0x601ED760, 0x00121212, i / 60f));
        }
        int y = Bausteine.seite(z, "Spotify");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        SpotifyStand s = Spotify.stand();
        if (s == null || !s.hatLied()) {
            leer(z, x, y, b, s != null);
            return;
        }
        int g = Math.min(b - 16, z.h - (y - z.y) - 110);
        g = Math.max(48, g);
        int cx = z.x + (z.b - g) / 2;
        z.rund(cx - 1, y + 3, g + 2, g + 2, 6f, 0x60000000);
        SpotifyKarte.cover(z, cx, y + 2, g);
        y += g + 10;
        float skala = 1.25f;
        Bausteine.textSkaliert(z, z.gekuerzt(s.titel(), Math.round(b / skala)), x, y, skala, Farben.WEISS);
        y += 14;
        String unter = s.kuenstler() + (s.album() == null || s.album().isEmpty() ? "" : " · " + s.album());
        z.text(z.gekuerzt(unter, b), x, y, 0xFFB3B3B3);
        y += 14;
        long jetzt = System.currentTimeMillis();
        if (s.laengeMs() > 0) {
            float anteil = Math.min(1f, s.positionJetzt(jetzt) / (float) s.laengeMs());
            z.rund(x, y, b, 3, 1.5f, 0xFF4D4D4D);
            z.rund(x, y, b * anteil, 3, 1.5f, Farben.WEISS);
            z.kreis(x + b * anteil, y + 1.5f, 3f, Farben.WEISS);
            Bausteine.textSkaliert(z, SpotifyStand.zeit(s.positionJetzt(jetzt)), x, y + 6, 0.75f, 0xFFB3B3B3);
            String l = "-" + SpotifyStand.zeit(s.laengeMs() - s.positionJetzt(jetzt));
            Bausteine.textSkaliert(z, l, x + b - Math.round(z.font.width(l) * 0.75f), y + 6, 0.75f, 0xFFB3B3B3);
            y += 18;
        } else {
            Bausteine.textSkaliert(z, s.spielt() ? "Läuft gerade" : "Pausiert", x, y, 0.75f, 0xFFB3B3B3);
            y += 12;
        }
        // Steuerung
        int my = y + 14;
        float mitte = z.x + z.b / 2f;
        z.kreis(mitte, my, 14f, Farben.WEISS);
        if (s.spielt()) {
            Symbole.pause(z, mitte, my, 10, 0xFF121212);
        } else {
            Symbole.abspielen(z, mitte + 1, my, 10, 0xFF121212);
        }
        z.klickbar(Math.round(mitte - 15), my - 15, 30, 30, Spotify::abspielenPause);
        Symbole.zurueck(z, mitte - 40, my, 9, Farben.WEISS);
        z.klickbar(Math.round(mitte - 52), my - 12, 24, 24, Spotify::zurueck);
        Symbole.weiter(z, mitte + 40, my, 9, Farben.WEISS);
        z.klickbar(Math.round(mitte + 28), my - 12, 24, 24, Spotify::weiter);
        y = my + 22;
        if (y + 12 < z.y + z.h - 10) {
            z.textKleinMitte("Spotify-App auf diesem Computer", z.x + z.b / 2, y, 0.7f, 0xFF808080);
        }
    }

    private static void leer(Zeichner z, int x, int y, int b, boolean pausiertOhneLied) {
        int g = 56;
        Bausteine.icon(z, "app_spotify", z.x + (z.b - g) / 2, y + 16, g);
        y += g + 30;
        z.textMitte(pausiertOhneLied ? "Spotify ist pausiert" : "Gerade läuft nichts", z.x + z.b / 2, y, Farben.WEISS);
        y += 16;
        String fehlt = Spotify.fehlt();
        String text = fehlt != null ? fehlt
                : "Starte ein Lied in der Spotify-App auf diesem Computer – dann erscheint es hier und auf dem Sperrbildschirm. "
                        + "Was auf deinem echten Handy oder einem anderen Gerät läuft, kann die Mod nicht sehen.";
        Bausteine.absatz(z, text, x + 4, y, b - 8, 0xFFB3B3B3);
    }
}
