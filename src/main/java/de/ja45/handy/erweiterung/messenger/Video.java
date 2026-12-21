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
    /** Seitenverhältnis 9:16 (Hochformat wie ein Handy). */
    public static final float VERHAELTNIS = 9f / 16f;
    /** Stufen: Datensparen, Normal, Hoch – Breite, Höhe, Bilder pro Sekunde, JPEG-Qualität. */
    static final int[][] STUFEN = {{180, 320, 10, 60}, {270, 480, 15, 72}, {360, 640, 20, 80}};
    public static final String[] STUFEN_NAMEN = {"Sparen", "Normal", "Hoch"};
    public static final int BREITE = 144;
    public static final int HOEHE = 256;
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
    private static volatile long bilderVerworfen;
    private static com.mojang.blaze3d.buffers.GpuBuffer puffer;
    private static int pufferGroesse;
    // Bilder pro Sekunde (für die Anzeige)
    private static final long[] EMPFANG_ZEITEN = new long[30];
    private static int empfangIndex;

    private Video() {
    }

    private static volatile int grenze = -1;

    /** Höchste Stufe (z. B. im großen Gruppenanruf); -1 = keine Grenze. */
    static void stufeGrenze(int g) {
        grenze = g;
    }

    static int[] stufe() {
        int q = Relay.daten() == null ? 1 : Relay.daten().videoQualitaet;
        if (grenze >= 0) {
            q = Math.min(q, grenze);
        }
        return STUFEN[Math.max(0, Math.min(STUFEN.length - 1, q))];
    }

    public static long bilderGesendet() {
        return bilderGesendet;
    }

    public static long bilderEmpfangen() {
        return bilderEmpfangen;
    }

    public static long bilderVerworfen() {
        return bilderVerworfen;
    }

    /** Wie viele Bilder pro Sekunde gerade ankommen. */
    public static synchronized int empfangFps() {
        long jetzt = System.currentTimeMillis();
        int n = 0;
        for (long t : EMPFANG_ZEITEN) {
            if (t > 0 && jetzt - t < 1000) {
                n++;
            }
        }
        return n;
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
        bilderVerworfen = 0;
        if (textur != null) {
            Minecraft.getInstance().getTextureManager().release(TEXTUR);
            textur = null;
        }
    }

    // ------------------------------------------------------------------ Senden (Spiel-Thread)

    /**
     * Jedes Bild, solange der Videoanruf zu sehen ist: Kamera aktiv halten und regelmäßig ein Bild schicken.
     * Es wird nur der benötigte Ausschnitt von der Grafikkarte gelesen (nicht der ganze Bildschirm), sauber
     * verkleinert und im Hintergrund als JPEG kodiert. {@code senden} gibt false zurück, wenn die Leitung noch
     * belegt ist – dann wird das Bild verworfen statt sich aufzustauen.
     */
    public static void aufnehmen(java.util.function.Predicate<String> senden) {
        KameraLive.sichtbar(VERHAELTNIS);
        int[] st = stufe();
        long jetzt = System.currentTimeMillis();
        if (aufnahmeLaeuft || jetzt - letzteAufnahme < 1000 / st[2]) {
            return;
        }
        var bild = KameraLive.sucherBild();
        int[] a = KameraLive.ausschnitt();
        if (bild == null || a == null || a[2] <= 0 || a[3] <= 0) {
            return;
        }
        letzteAufnahme = jetzt;
        aufnahmeLaeuft = true;
        try {
            var tex = bild.getColorTexture();
            int th = tex.getHeight(0);
            int rx = Math.max(0, a[0]);
            int rw = Math.min(a[2], tex.getWidth(0) - rx);
            int rh = Math.min(a[3], th - Math.max(0, a[1]));
            int ry = th - (Math.max(0, a[1]) + rh); // OpenGL zählt von unten
            // Minecraft verlangt einen Puffer in Größe der ganzen Textur, liest aber nur den Ausschnitt (dicht gepackt)
            int groesse = tex.getWidth(0) * th * 4;
            var geraet = com.mojang.blaze3d.systems.RenderSystem.getDevice();
            if (puffer == null || pufferGroesse != groesse) {
                if (puffer != null) {
                    puffer.close();
                }
                puffer = geraet.createBuffer(() -> "HandyMod FaceTime", com.mojang.blaze3d.buffers.GpuBuffer.USAGE_MAP_READ
                        | com.mojang.blaze3d.buffers.GpuBuffer.USAGE_COPY_DST, groesse);
                pufferGroesse = groesse;
            }
            var p = puffer;
            var enc = geraet.createCommandEncoder();
            final int w = rw;
            final int h = rh;
            enc.copyTextureToBuffer(tex, p, 0, () -> {
                byte[] roh;
                try (var sicht = geraet.createCommandEncoder().mapBuffer(p, true, false)) {
                    var bb = sicht.data();
                    roh = new byte[w * h * 4];
                    bb.get(0, roh);
                } catch (RuntimeException e) {
                    HandyErweiterung.LOG.warn("[HandyErweiterung] Videobild lesen", e);
                    aufnahmeLaeuft = false;
                    return;
                }
                CompletableFuture.runAsync(() -> {
                    try {
                        int[] px = verkleinern(roh, w, h, st[0], st[1]);
                        String jpeg = Base64.getEncoder().encodeToString(jpeg(px, st[0], st[1], st[3] / 100f));
                        if (senden.test(jpeg)) {
                            bilderGesendet++;
                        } else {
                            bilderVerworfen++;
                        }
                    } catch (Exception e) {
                        HandyErweiterung.LOG.warn("[HandyErweiterung] Videobild", e);
                    } finally {
                        aufnahmeLaeuft = false;
                    }
                });
            }, 0, rx, ry, rw, rh);
        } catch (RuntimeException e) {
            aufnahmeLaeuft = false;
            HandyErweiterung.LOG.warn("[HandyErweiterung] Videoaufnahme", e);
        }
    }

    /**
     * RGBA-Bytes (Zeilen von unten nach oben, wie OpenGL sie liefert) auf zb×zh verkleinern: jeder Zielpunkt ist der
     * Mittelwert aller Quellpunkte, die auf ihn fallen (kein Flimmern, keine Treppen). Ergebnis ARGB, oben zuerst.
     */
    static int[] verkleinern(byte[] rgba, int w, int h, int zb, int zh) {
        int[] aus = new int[zb * zh];
        for (int y = 0; y < zh; y++) {
            int y0 = (int) ((long) y * h / zh);
            int y1 = Math.max(y0 + 1, (int) ((long) (y + 1) * h / zh));
            for (int x = 0; x < zb; x++) {
                int x0 = (int) ((long) x * w / zb);
                int x1 = Math.max(x0 + 1, (int) ((long) (x + 1) * w / zb));
                long r = 0;
                long g = 0;
                long b = 0;
                int n = 0;
                for (int sy = y0; sy < y1; sy++) {
                    int zeile = (h - 1 - sy) * w; // umdrehen: Quelle unten zuerst
                    for (int sx = x0; sx < x1; sx++) {
                        int i = (zeile + sx) * 4;
                        r += rgba[i] & 255;
                        g += rgba[i + 1] & 255;
                        b += rgba[i + 2] & 255;
                        n++;
                    }
                }
                aus[y * zb + x] = 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
            }
        }
        return aus;
    }

    static int mittel(int a, int b, int c, int d) {
        int r = (((a >> 16) & 255) + ((b >> 16) & 255) + ((c >> 16) & 255) + ((d >> 16) & 255)) >> 2;
        int g = (((a >> 8) & 255) + ((b >> 8) & 255) + ((c >> 8) & 255) + ((d >> 8) & 255)) >> 2;
        int bl = ((a & 255) + (b & 255) + (c & 255) + (d & 255)) >> 2;
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** ARGB-Pixel als JPEG. */
    static byte[] jpeg(int[] argb, int b, int h) throws IOException {
        return jpeg(argb, b, h, 0.7f);
    }

    static byte[] jpeg(int[] argb, int b, int h, float qualitaet) throws IOException {
        BufferedImage img = new BufferedImage(b, h, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, b, h, argb, 0, b);
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream(16_000);
        try (MemoryCacheImageOutputStream ios = new MemoryCacheImageOutputStream(out)) {
            w.setOutput(ios);
            ImageWriteParam p = w.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(qualitaet);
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
            if (img == null || img.getWidth() > 720 || img.getHeight() > 1280) {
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
            synchronized (Video.class) {
                EMPFANG_ZEITEN[empfangIndex] = letztesBildZeit;
                empfangIndex = (empfangIndex + 1) % EMPFANG_ZEITEN.length;
            }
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

    /** Für Tests: Breite und Höhe eines Base64-JPEGs. */
    public static int[] testGroesse(String base64) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(base64)));
            return new int[] {img.getWidth(), img.getHeight()};
        } catch (IOException e) {
            return new int[2];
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
