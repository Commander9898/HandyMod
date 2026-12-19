package de.ja45.handy.erweiterung.spotify;

import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.mod.HandyMod;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Zeigt, was die Spotify-App auf diesem Computer gerade spielt. Ein Hintergrund-Thread fragt einmal pro Sekunde
 * beim Betriebssystem nach (nur solange die Spotify-App im Handy installiert ist).
 */
public final class Spotify {
    private static final SpotifyQuelle QUELLE = SpotifyQuelle.fuerDiesesSystem();
    private static volatile SpotifyStand stand;
    private static volatile Identifier cover;
    private static volatile String coverUrlGeladen;
    private static volatile boolean gestartet;
    /** Für Tests: fester Stand statt echter Abfrage. */
    private static volatile SpotifyStand testStand;
    private static int coverNummer;

    private Spotify() {
    }

    public static synchronized void starten() {
        if (gestartet) {
            return;
        }
        gestartet = true;
        Thread t = new Thread(Spotify::schleife, "HandyMod-Spotify");
        t.setDaemon(true);
        t.start();
    }

    private static void schleife() {
        while (true) {
            try {
                if (testStand != null) {
                    stand = testStand;
                } else if (installiert()) {
                    SpotifyStand neu = QUELLE.lesen(stand);
                    stand = neu;
                    if (neu != null && neu.coverUrl() != null && !neu.coverUrl().equals(coverUrlGeladen)) {
                        coverLaden(neu.coverUrl());
                    }
                } else {
                    stand = null;
                }
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                return;
            } catch (Throwable ignored) {
                // nächste Runde
            }
        }
    }

    private static boolean installiert() {
        var inst = ErweiterungsApps.installationen();
        return inst != null && inst.installiert("spotify");
    }

    /** Läuft Spotify mit einem Lied (auch pausiert)? */
    public static boolean aktiv() {
        SpotifyStand s = stand;
        return s != null && s.hatLied();
    }

    public static SpotifyStand stand() {
        return stand;
    }

    public static boolean laeuftOhneLied() {
        SpotifyStand s = stand;
        return s != null && !s.hatLied();
    }

    public static String fehlt() {
        return QUELLE.fehlt();
    }

    /** Cover als Textur (128×128) oder {@code null} – unter Windows gibt es keins. */
    public static Identifier cover() {
        SpotifyStand s = stand;
        return s != null && s.coverUrl() != null && s.coverUrl().equals(coverUrlGeladen) ? cover : null;
    }

    public static void abspielenPause() {
        SpotifyStand s = stand;
        if (s != null) {
            stand = s.mitSpielt(!s.spielt()); // sofort umschalten, die nächste Abfrage bestätigt es
        }
        imHintergrund(QUELLE::abspielenPause);
    }

    public static void weiter() {
        imHintergrund(QUELLE::weiter);
    }

    public static void zurueck() {
        imHintergrund(QUELLE::zurueck);
    }

    private static void imHintergrund(Runnable r) {
        Thread t = new Thread(r, "HandyMod-Spotify-Steuerung");
        t.setDaemon(true);
        t.start();
    }

    public static void testSetzen(SpotifyStand s) {
        testStand = s;
        stand = s;
    }

    // ------------------------------------------------------------------ Cover

    private static void coverLaden(String url) {
        coverUrlGeladen = url;
        try {
            BufferedImage bild;
            if (url.startsWith("https://")) {
                HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).followRedirects(HttpClient.Redirect.NORMAL).build();
                HttpResponse<byte[]> r = c.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(6)).GET().build(),
                        HttpResponse.BodyHandlers.ofByteArray());
                if (r.statusCode() != 200 || r.body().length > 3_000_000) {
                    return;
                }
                bild = javax.imageio.ImageIO.read(new ByteArrayInputStream(r.body()));
            } else if (url.startsWith("file://")) {
                bild = javax.imageio.ImageIO.read(new java.io.File(URI.create(url)));
            } else {
                return;
            }
            if (bild == null) {
                return;
            }
            int g = 128;
            int[] px = new int[g * g];
            BufferedImage klein = new BufferedImage(g, g, BufferedImage.TYPE_INT_ARGB);
            var gr = klein.createGraphics();
            gr.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            gr.drawImage(bild, 0, 0, g, g, null);
            gr.dispose();
            klein.getRGB(0, 0, g, g, px, 0, g);
            Minecraft.getInstance().execute(() -> {
                var img = new com.mojang.blaze3d.platform.NativeImage(g, g, false);
                for (int y = 0; y < g; y++) {
                    for (int x = 0; x < g; x++) {
                        img.setPixel(x, y, px[y * g + x] | 0xFF000000);
                    }
                }
                Identifier alt = cover;
                Identifier id = HandyMod.id("spotify_cover_" + (++coverNummer));
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Spotify-Cover", img));
                cover = id;
                if (alt != null) {
                    Minecraft.getInstance().getTextureManager().release(alt);
                }
            });
        } catch (Exception ignored) {
            // ohne Cover weiter
        }
    }
}
