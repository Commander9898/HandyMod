package de.ja45.handy.erweiterung.spotify;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.musik.Symbole;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.mod.ui.seiten.SperrSeite;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** „Jetzt läuft auf Spotify“-Karte für Sperrbildschirm, Mitteilungszentrale und Startbildschirm. */
public final class SpotifyKarte {
    public static final int GRUEN = 0xFF1ED760;
    public static final int HOEHE = 46;

    private SpotifyKarte() {
    }

    /** Cover (oder Platzhalter) in einem Quadrat. */
    public static void cover(Zeichner z, int x, int y, int g) {
        Identifier c = Spotify.cover();
        if (c != null) {
            z.g.blit(RenderPipelines.GUI_TEXTURED, c, x, y, 0f, 0f, g, g, 128, 128, 128, 128);
        } else {
            Bausteine.icon(z, "app_spotify", x, y, g);
        }
    }

    /** Zeichnet die Karte; liefert die Unterkante. {@code schliessen}: läuft vor dem Öffnen der App. */
    public static int zeichnen(Zeichner z, int x, int y, int b, Runnable schliessen) {
        SpotifyStand s = Spotify.stand();
        if (s == null || !s.hatLied()) {
            return y;
        }
        int h = HOEHE;
        z.rund(x, y, b, h, 9f, 0xD0182A1F);
        cover(z, x + 6, y + 6, 28);
        z.text("SPOTIFY", x + 40, y + 5, GRUEN);
        z.text(z.gekuerzt(s.titel(), b - 96), x + 40, y + 15, Farben.WEISS);
        z.text(z.gekuerzt(s.kuenstler(), b - 96), x + 40, y + 25, 0xB0FFFFFF);
        long jetzt = System.currentTimeMillis();
        if (s.laengeMs() > 0) {
            float anteil = Math.min(1f, s.positionJetzt(jetzt) / (float) s.laengeMs());
            z.rund(x + 6, y + h - 6, b - 12, 2, 1f, 0x50FFFFFF);
            z.rund(x + 6, y + h - 6, (b - 12) * anteil, 2, 1f, Farben.WEISS);
        }
        float cx = x + b - 46;
        float cy = y + 20;
        Symbole.zurueck(z, cx, cy, 7, Farben.WEISS);
        if (s.spielt()) {
            Symbole.pause(z, cx + 18, cy, 9, Farben.WEISS);
        } else {
            Symbole.abspielen(z, cx + 18, cy, 9, Farben.WEISS);
        }
        Symbole.weiter(z, cx + 36, cy, 7, Farben.WEISS);
        z.klickbar(x, y, b - 58, h, () -> {
            if (schliessen != null) {
                schliessen.run();
            }
            if (HandyMod.anzeige().aktuelle() instanceof SperrSeite) {
                HandyMod.anzeige().home();
            }
            HandyIntegration.oeffnen(new SpotifySeite());
        });
        z.klickbar((int) cx - 8, y, 16, h, Spotify::zurueck);
        z.klickbar((int) cx + 10, y, 16, h, Spotify::abspielenPause);
        z.klickbar((int) cx + 28, y, 16, h, Spotify::weiter);
        return y + h;
    }
}
