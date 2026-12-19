package de.ja45.handy.erweiterung.messenger;

import com.mojang.blaze3d.platform.NativeImage;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.kamera.KameraLive;
import de.ja45.handy.mod.HandyMod;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Bild für Videoanrufe („FaceTime“): Das eigene Bild ist die Spielkamera des Handys (Selfie = dein Minecraft-
 * Charakter von vorn, oder die Rückkamera), keine echte Webcam. Es wird als kleines JPEG (Hochformat) etwa
 * fünfmal pro Sekunde über den Relay an den Gesprächspartner geschickt; sein Bild kommt genauso zurück.
 */
public final class Video {
    public static final int BREITE = 144;
    public static final int HOEHE = 256;
    /** Seitenverhältnis des Suchers (Breite / Höhe). */
    public static final float VERHAELTNIS = BREITE / (float) HOEHE;
    private static final long ABSTAND_MS = 200;
    private static final float QUALITAET = 0.6f;
    private static final Identifier TEXTUR = HandyMod.id("facetime_gegenueber");

    private static volatile boolean aufnahmeLaeuft;
    private static long letzteAufnahme;
    private static volatile int[] neuesBild;
    private static volatile int neuB;
    private static volatile int neuH;
    private static DynamicTexture textur;
    private static int texB;
    private static int texH;
    private static volatile long letztesBildZeit;
    private static volatile long bilderGesendet;
    private static volatile long bilderEmpfangen;

    private Video() {
    }

    public static long bilderGesendet() {
        return bilderGesendet;
    }

    public static long bilderEmpfangen() {
        return bilderEmpfangen;
    }

    /** Bekommen wir gerade Bilder vom anderen (in den letzten 3 Sekunden)? */
    public static boolean gegenueberAktiv() {
        return System.currentTimeMillis() - letztesBildZeit < 3000 && textur != null;
    }

    public static void zuruecksetzen() {
        neuesBild = null;
        letztesBildZeit = 0;
        bilderGesendet = 0;
        bilderEmpfangen = 0;
        if (textur != null) {
            Minecraft.getInstance().getTextureManager().release(TEXTUR);
            textur = null;
        }
    }

    // ------------------------------------------------------------------ Senden (Spiel-Thread)

    /**
     * Jedes Bild, solange der Videoanruf zu sehen ist: Kamera aktiv halten und regelmäßig ein Bild schicken.
     * {@code senden} bekommt das fertige Base64-JPEG (im Hintergrund-Thread).
     */
    public static void aufnehmen(java.util.function.Consumer<String> senden) {
        KameraLive.sichtbar(VERHAELTNIS);
        long jetzt = System.currentTimeMillis();
        if (aufnahmeLaeuft || jetzt - letzteAufnahme < ABSTAND_MS) {
            return;
        }
        var bild = KameraLive.sucherBild();
        int[] a = KameraLive.ausschnitt();
        if (bild == null || a == null) {
            return;
        }
        letzteAufnahme = jetzt;
        aufnahmeLaeuft = true;
        final int[] aus = a.clone();
        try {
            Screenshot.takeScreenshot(bild, voll -> CompletableFuture.runAsync(() -> {
                try (voll) {
                    int[] px = verkleinern(voll, aus);
                    String jpeg = Base64.getEncoder().encodeToString(jpeg(px, BREITE, HOEHE));
                    bilderGesendet++;
                    senden.accept(jpeg);
                } catch (Exception e) {
                    HandyErweiterung.LOG.debug("[HandyErweiterung] Videobild", e);
                } finally {
                    aufnahmeLaeuft = false;
                }
            }));
        } catch (RuntimeException e) {
            aufnahmeLaeuft = false;
        }
    }

    /** Ausschnitt {x, y, b, h} des großen Bildes auf BREITE×HOEHE verkleinern (2×2 gemittelt). ARGB. */
    private static int[] verkleinern(NativeImage voll, int[] a) {
        int[] px = new int[BREITE * HOEHE];
        int vb = voll.getWidth();
        int vh = voll.getHeight();
        for (int y = 0; y < HOEHE; y++) {
            for (int x = 0; x < BREITE; x++) {
                int sx = a[0] + (int) ((x + 0.25f) * a[2] / BREITE);
                int sy = a[1] + (int) ((y + 0.25f) * a[3] / HOEHE);
                int sx2 = Math.min(vb - 1, a[0] + (int) ((x + 0.75f) * a[2] / BREITE));
                int sy2 = Math.min(vh - 1, a[1] + (int) ((y + 0.75f) * a[3] / HOEHE));
                sx = Math.min(vb - 1, sx);
                sy = Math.min(vh - 1, sy);
                px[y * BREITE + x] = mittel(voll.getPixel(sx, sy), voll.getPixel(sx2, sy), voll.getPixel(sx, sy2), voll.getPixel(sx2, sy2));
            }
        }
        return px;
    }

    static int mittel(int a, int b, int c, int d) {
        int r = (((a >> 16) & 255) + ((b >> 16) & 255) + ((c >> 16) & 255) + ((d >> 16) & 255)) >> 2;
        int g = (((a >> 8) & 255) + ((b >> 8) & 255) + ((c >> 8) & 255) + ((d >> 8) & 255)) >> 2;
        int bl = ((a & 255) + (b & 255) + (c & 255) + (d & 255)) >> 2;
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** ARGB-Pixel als JPEG. */
    static byte[] jpeg(int[] argb, int b, int h) throws IOException {
        BufferedImage img = new BufferedImage(b, h, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, b, h, argb, 0, b);
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream(16_000);
        try (MemoryCacheImageOutputStream ios = new MemoryCacheImageOutputStream(out)) {
            w.setOutput(ios);
            ImageWriteParam p = w.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(QUALITAET);
            w.write(null, new IIOImage(img, null, null), p);
        } finally {
            w.dispose();
        }
        return out.toByteArray();
    }

    // ------------------------------------------------------------------ Empfangen

    /** Netzwerk-Thread: ein Bild vom anderen. Zu große oder kaputte Bilder werden verworfen. */
    static void empfangen(String base64) {
        try {
            byte[] daten = Base64.getDecoder().decode(base64);
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(daten));
            if (img == null || img.getWidth() > 480 || img.getHeight() > 854) {
                return;
            }
            int b = img.getWidth();
            int h = img.getHeight();
            int[] px = img.getRGB(0, 0, b, h, null, 0, b);
            neuB = b;
            neuH = h;
            neuesBild = px;
            letztesBildZeit = System.currentTimeMillis();
            bilderEmpfangen++;
        } catch (IllegalArgumentException | IOException e) {
            // kaputtes Bild
        }
    }

    /** Spiel-Thread: die Textur mit dem neuesten Bild vom anderen, oder null. */
    public static Identifier gegenueberTextur() {
        int[] px = neuesBild;
        if (px != null) {
            neuesBild = null;
            int b = neuB;
            int h = neuH;
            if (textur == null || texB != b || texH != h) {
                if (textur != null) {
                    Minecraft.getInstance().getTextureManager().release(TEXTUR);
                }
                textur = new DynamicTexture(() -> "FaceTime", b, h, false);
                Minecraft.getInstance().getTextureManager().register(TEXTUR, textur);
                texB = b;
                texH = h;
            }
            NativeImage ni = textur.getPixels();
            if (ni != null) {
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < b; x++) {
                        ni.setPixel(x, y, px[y * b + x] | 0xFF000000);
                    }
                }
                textur.upload();
            }
        }
        return textur == null ? null : TEXTUR;
    }

    public static int texturBreite() {
        return texB;
    }

    public static int texturHoehe() {
        return texH;
    }

    /** Für Tests: ein einfarbiges Testbild als Base64-JPEG. */
    public static String testbild(int argb) {
        int[] px = new int[BREITE * HOEHE];
        java.util.Arrays.fill(px, argb);
        try {
            return Base64.getEncoder().encodeToString(jpeg(px, BREITE, HOEHE));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Für Tests: Farbe in der Mitte eines Base64-JPEGs. */
    public static int testMitte(String base64) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(base64)));
            return img.getRGB(img.getWidth() / 2, img.getHeight() / 2);
        } catch (IOException e) {
            return 0;
        }
    }
}
