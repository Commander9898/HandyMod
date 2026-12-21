package de.ja45.handy.erweiterung.messenger;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.kamera.KameraLive;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Kamera des Messengers: Filter und Selfie-Zubehör live im Sucher. Sticker, Text und Infos kommen erst nach dem Foto
 * im {@link SnapEditor} dazu. Positionen sind relativ zum Bild (0..1).
 */
public final class SnapKamera {
    public enum Art { STICKER, TEXT, UHR, KOORD }

    /** Ein Element auf dem fertigen Foto. Mitte (x, y) relativ zum Bild (0..1), Größe als Faktor. */
    public static final class Element {
        public final Art art;
        public String inhalt;
        public float x;
        public float y;
        public float groesse = 1f;

        public Element(Art art, String inhalt, float x, float y) {
            this.art = art;
            this.inhalt = inhalt;
            this.x = x;
            this.y = y;
        }

        Element kopie() {
            Element e = new Element(art, inhalt, x, y);
            e.groesse = groesse;
            return e;
        }
    }

    public static final String[] STICKER = {"st_herz", "st_stern", "st_feuer", "st_blitz", "st_diamant", "st_smiley", "st_lol"};
    public static final String[] ZUBEHOER = {"zub_hut", "zub_brille", "zub_krone"};
    public static final String[] ZUBEHOER_NAMEN = {"Zylinder", "Sonnenbrille", "Krone"};
    static final float STICKER_H = 0.16f;
    public static final float MIN_GROESSE = 0.3f;
    public static final float MAX_GROESSE = 5f;
    private static final DateTimeFormatter DATEI = DateTimeFormatter.ofPattern("'snap_'yyyyMMdd_HHmmss");

    public static Filter filter = Filter.NORMAL;
    public static String zubehoer;

    private SnapKamera() {
    }

    /** Für Tests: alles, was man im Sucher ändern kann, als Text. */
    public static String zustandsText() {
        return zubehoer + "|" + KameraLive.zoom();
    }

    public static void zuruecksetzen() {
        filter = Filter.NORMAL;
        zubehoer = null;
    }

    // ------------------------------------------------------------------ Geometrie

    /** Kopfhöhe im Selfie als Anteil der Sucherhöhe (der Kopf ist bei der Frontkamera genau in der Mitte). */
    static float kopfHoehe() {
        Minecraft mc = Minecraft.getInstance();
        double fov = Math.toRadians(mc.options.fov().get());
        float d = Math.max(0.6f, KameraLive.selfieAbstand);
        return (float) (0.47 / (2 * d * Math.tan(fov / 2)) / 0.92) * KameraLive.zoom();
    }

    /** {mitteX, mitteY, breite, höhe} relativ zum Sucher für das gewählte Zubehör, oder null. */
    static float[] zubehoerRahmen(float verhaeltnis, int spriteB, int spriteH) {
        if (zubehoer == null || !KameraLive.selfie()) {
            return null;
        }
        float k = kopfHoehe();
        float oben = 0.5f - k * 0.5f;
        float w;
        float cy;
        switch (zubehoer) {
            case "zub_hut" -> {
                w = 1.25f * k;
                cy = oben - w * spriteH / spriteB * 0.3f;
            }
            case "zub_krone" -> {
                w = 0.95f * k;
                cy = oben - w * spriteH / spriteB * 0.35f;
            }
            default -> {
                w = 1.05f * k;
                cy = 0.5f + k * 0.05f;
            }
        }
        float h = w * spriteH / spriteB;
        return new float[] {0.5f, cy, w / verhaeltnis, h};
    }

    public static String uhrzeitText() {
        LocalTime t = LocalTime.now();
        return String.format("%d:%02d", t.getHour(), t.getMinute());
    }

    public static String koordinatenText() {
        var p = Minecraft.getInstance().player;
        return p == null ? "" : "X " + p.getBlockX() + "  Y " + p.getBlockY() + "  Z " + p.getBlockZ();
    }

    // ------------------------------------------------------------------ Sucher

    /** Zeichnet den gefilterten Sucher und alle Ebenen darüber. */
    public static void sucher(Zeichner z, int sx, int sy, int sb, int sh) {
        KameraLive.sichtbar(sb / (float) sh);
        TextureTarget bild = KameraLive.sucherBild();
        int[] a = KameraLive.ausschnitt();
        // Eigene Ebene, damit der Sucher sicher über dem Hintergrund und unter den Stickern liegt
        // (innerhalb einer Ebene sortiert Minecraft nach Pipeline, nicht nach Reihenfolge)
        z.g.nextStratum();
        if (bild != null && a != null) {
            boolean spiegeln = KameraLive.selfie();
            float links = a[0] / (float) bild.width;
            float rechts = (a[0] + a[2]) / (float) bild.width;
            float oben = 1f - a[1] / (float) bild.height;
            float unten = 1f - (a[1] + a[3]) / (float) bild.height;
            z.g.guiRenderState.submitBlitToCurrentLayer(new net.minecraft.client.gui.render.state.BlitRenderState(filter.pipeline(),
                    net.minecraft.client.gui.render.TextureSetup.singleTexture(bild.getColorTextureView(),
                            com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR)),
                    new org.joml.Matrix3x2f(z.g.pose()), sx, sy, sx + sb, sy + sh, spiegeln ? rechts : links, spiegeln ? links : rechts,
                    oben, unten, filter.sucherFarbe(System.currentTimeMillis()), z.g.scissorStack.peek()));
        } else {
            z.rechteck(sx, sy, sb, sh, 0xFF111111);
            z.textMitte("Kamera startet …", sx + sb / 2, sy + sh / 2 - 4, 0xFF8E8E93);
        }
        z.g.nextStratum();
        ebenen(z, sx, sy, sb, sh);
    }

    static void ebenen(Zeichner z, int sx, int sy, int sb, int sh) {
        float verh = sb / (float) sh;
        if (zubehoer != null) {
            Bilder.Pixel p = Bilder.sprite(zubehoer);
            float[] r = zubehoerRahmen(verh, p.breite(), p.hoehe());
            if (r != null) {
                sprite(z, zubehoer, p, sx + r[0] * sb, sy + r[1] * sh, r[2] * sb, r[3] * sh);
            }
        }
    }

    // ------------------------------------------------------------------ Elemente (Bearbeiten nach dem Foto)

    /** Höhe eines Elements als Anteil der Bildhöhe (bei Text: Schrifthöhe). */
    static float hoehe(Element e) {
        float basis = switch (e.art) {
            case STICKER -> STICKER_H;
            case TEXT -> 0.035f;
            case UHR -> 0.065f;
            case KOORD -> 0.028f;
        };
        return basis * e.groesse;
    }

    /** {breite, höhe} des Elements in Bildpunkten eines Bildes der Höhe {@code bildH}; {@code textBreite} misst 1 Zeichenhöhe = 8. */
    static float[] masse(Element e, float bildH, java.util.function.ToIntFunction<String> textBreite) {
        float h = hoehe(e) * bildH;
        if (e.art == Art.STICKER) {
            Bilder.Pixel p = Bilder.sprite(e.inhalt);
            return new float[] {h * p.breite() / p.hoehe(), h};
        }
        float sk = h / 8f;
        float w = textBreite.applyAsInt(e.inhalt) * sk;
        if (e.art == Art.TEXT) {
            return new float[] {w + h * 1.2f, h * 1.8f};
        }
        return new float[] {w, h};
    }

    /** Zeichnet ein Element in einen Bildbereich auf dem Bildschirm. */
    static void zeichneElement(Zeichner z, Element e, int bx, int by, int bb, int bh) {
        float cx = bx + e.x * bb;
        float cy = by + e.y * bh;
        float[] m = masse(e, bh, t -> z.font.width(t));
        float th = hoehe(e) * bh;
        switch (e.art) {
            case STICKER -> sprite(z, e.inhalt, Bilder.sprite(e.inhalt), cx, cy, m[0], m[1]);
            case TEXT -> {
                z.rund(cx - m[0] / 2, cy - m[1] / 2, m[0], m[1], Math.min(m[1] / 2, 6f), 0x99000000);
                textGui(z, e.inhalt, Math.round(cx - (m[0] - th * 1.2f) / 2), Math.round(cy - th / 2), th / 8f, 0xFFFFFFFF);
            }
            default -> textGui(z, e.inhalt, Math.round(cx - m[0] / 2), Math.round(cy - m[1] / 2), th / 8f, 0xFFFFFFFF);
        }
    }

    /** Rechnet ein Element in das Pixelfeld ein (für das fertige Foto). */
    static void einrechnen(int[] aus, int w, int h, Element e) {
        float cx = e.x * w;
        float cy = e.y * h;
        if (e.art == Art.STICKER) {
            Bilder.Pixel p = Bilder.sprite(e.inhalt);
            float sh = hoehe(e) * h;
            einfuegen(aus, w, h, p, cx, cy, sh * p.breite() / p.hoehe(), sh);
            return;
        }
        float th = hoehe(e) * h;
        int sk = Math.max(1, Math.round(th / 8f));
        int tb = Pixelschrift.breite(e.inhalt, sk);
        int tx = Math.round(cx - tb / 2f);
        int ty = Math.round(cy - 4 * sk);
        if (e.art == Art.TEXT) {
            int pad = Math.round(th * 0.6f);
            int bh = Math.round(th * 1.8f);
            int x0 = tx - pad;
            int y0 = Math.round(cy - bh / 2f);
            for (int y = Math.max(0, y0); y < Math.min(h, y0 + bh); y++) {
                for (int x = Math.max(0, x0); x < Math.min(w, x0 + tb + 2 * pad); x++) {
                    aus[y * w + x] = mischen(aus[y * w + x], 0xFF000000, 0.6f);
                }
            }
        } else {
            Pixelschrift.schreiben(aus, w, h, e.inhalt, tx + sk, ty + sk, sk, 0xFF3F3F3F);
        }
        Pixelschrift.schreiben(aus, w, h, e.inhalt, tx, ty, sk, 0xFFFFFFFF);
    }

    /**
     * Fertiges Foto: Rohbild + Elemente, als neues Bild in der Galerie gespeichert. {@code fertig} läuft im Spiel-Thread
     * (bei einem Fehler mit {@code null}).
     */
    public static void fertigstellen(Path roh, List<Element> elemente, Consumer<Path> fertig) {
        List<Element> kopie = new ArrayList<>();
        for (Element e : elemente) {
            if (e.inhalt != null && !e.inhalt.isBlank()) {
                kopie.add(e.kopie());
                if (e.art == Art.STICKER) {
                    Bilder.sprite(e.inhalt); // im Spiel-Thread laden
                }
            }
        }
        Path ordner = Relay.ordner().resolve("galerie");
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            Path ergebnis = null;
            try (var in = Files.newInputStream(roh); NativeImage img = NativeImage.read(in)) {
                int w = img.getWidth();
                int h = img.getHeight();
                int[] aus = new int[w * h];
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        aus[y * w + x] = img.getPixel(x, y) | 0xFF000000;
                    }
                }
                for (Element e : kopie) {
                    einrechnen(aus, w, h, e);
                }
                ergebnis = speichern(ordner, aus, w, h);
            } catch (Exception ex) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Snap konnte nicht fertiggestellt werden", ex);
            }
            Path p = ergebnis;
            Minecraft.getInstance().execute(() -> fertig.accept(p));
        });
    }

    private static Path speichern(Path ordner, int[] aus, int w, int h) throws Exception {
        Files.createDirectories(ordner);
        Path ziel = ordner.resolve(LocalDateTime.now().format(DATEI) + ".png");
        for (int i = 2; Files.exists(ziel); i++) {
            ziel = ordner.resolve(LocalDateTime.now().format(DATEI) + "_" + i + ".png");
        }
        try (NativeImage img = new NativeImage(w, h, false)) {
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    img.setPixel(x, y, aus[y * w + x]);
                }
            }
            img.writeToFile(ziel);
        }
        return ziel;
    }

    /** Ordner für noch nicht fertige Fotos (wird beim Start geleert). */
    static Path rohOrdner() {
        return Relay.ordner().resolve("snap_roh");
    }

    /** Alte Rohbilder wegräumen. */
    public static void rohAufraeumen() {
        try (var s = Files.list(rohOrdner())) {
            s.forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (Exception ignored) {
                    // egal
                }
            });
        } catch (Exception ignored) {
            // kein Ordner
        }
    }

    private static void sprite(Zeichner z, String name, Bilder.Pixel p, float cx, float cy, float w, float h) {
        int x0 = Math.round(cx - w / 2);
        int y0 = Math.round(cy - h / 2);
        z.g.blit(RenderPipelines.GUI_TEXTURED, Bilder.spriteId(name), x0, y0, 0f, 0f, Math.round(w), Math.round(h), p.breite(), p.hoehe(),
                p.breite(), p.hoehe());
    }

    private static void textGui(Zeichner z, String t, int x, int y, float skala, int farbe) {
        z.g.pose().pushMatrix();
        z.g.pose().translate(x, y);
        z.g.pose().scale(skala, skala);
        z.g.drawString(z.font, t, 0, 0, farbe, true);
        z.g.pose().popMatrix();
    }

    // ------------------------------------------------------------------ Auslösen

    /** Foto aufnehmen (mit Filter und Zubehör) als Rohbild zum Bearbeiten; {@code fertig} läuft im Spiel-Thread. */
    public static boolean ausloesen(Consumer<Path> fertig) {
        TextureTarget bild = KameraLive.sucherBild();
        int[] a = KameraLive.ausschnitt();
        if (bild == null || a == null) {
            return false;
        }
        Filter f = filter;
        boolean spiegeln = KameraLive.selfie();
        float zeit = ((System.currentTimeMillis() % 4000) / 4000f);
        String zub = zubehoer;
        float[] zubRahmen = null;
        if (zub != null) {
            Bilder.Pixel p = Bilder.sprite(zub);
            zubRahmen = zubehoerRahmen(a[2] / (float) a[3], p.breite(), p.hoehe());
        }
        final float[] zr = zubRahmen;
        // Sprites vorher im Spiel-Thread laden
        if (zub != null) {
            Bilder.sprite(zub);
        }
        Path ordner = rohOrdner();
        Screenshot.takeScreenshot(bild, voll -> java.util.concurrent.CompletableFuture.runAsync(() -> {
            try (voll) {
                int vw = voll.getWidth();
                int vh = voll.getHeight();
                int[] px = new int[vw * vh];
                for (int y = 0; y < vh; y++) {
                    for (int x = 0; x < vw; x++) {
                        px[y * vw + x] = voll.getPixel(x, y) | 0xFF000000;
                    }
                }
                int[] gefiltert = f == Filter.NORMAL ? px : f.anwenden(px, vw, vh, zeit);
                int w = a[2];
                int h = a[3];
                int[] aus = new int[w * h];
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int qx = Math.min(vw - 1, a[0] + (spiegeln ? w - 1 - x : x));
                        int qy = Math.min(vh - 1, a[1] + y);
                        aus[y * w + x] = gefiltert[qy * vw + qx];
                    }
                }
                if (zr != null) {
                    einfuegen(aus, w, h, Bilder.sprite(zub), zr[0] * w, zr[1] * h, zr[2] * w, zr[3] * h);
                }
                Path ziel = speichern(ordner, aus, w, h);
                Path fertigPfad = ziel;
                Minecraft.getInstance().execute(() -> fertig.accept(fertigPfad));
            } catch (Exception e) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Snap konnte nicht gespeichert werden", e);
            }
        }));
        return true;
    }

    /** Sprite mittig bei (cx, cy) mit Größe w×h einfügen (nächster Nachbar, mit Transparenz). */
    static void einfuegen(int[] bild, int bb, int bh, Bilder.Pixel p, float cx, float cy, float w, float h) {
        int x0 = Math.round(cx - w / 2);
        int y0 = Math.round(cy - h / 2);
        int iw = Math.max(1, Math.round(w));
        int ih = Math.max(1, Math.round(h));
        for (int y = 0; y < ih; y++) {
            int zy = y0 + y;
            if (zy < 0 || zy >= bh) {
                continue;
            }
            int sy = Math.min(p.hoehe() - 1, y * p.hoehe() / ih);
            for (int x = 0; x < iw; x++) {
                int zx = x0 + x;
                if (zx < 0 || zx >= bb) {
                    continue;
                }
                int sx = Math.min(p.breite() - 1, x * p.breite() / iw);
                int q = p.argb()[sy * p.breite() + sx];
                int alpha = q >>> 24;
                if (alpha == 0) {
                    continue;
                }
                bild[zy * bb + zx] = alpha == 255 ? q | 0xFF000000 : mischen(bild[zy * bb + zx], q | 0xFF000000, alpha / 255f);
            }
        }
    }

    static int mischen(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** Alle Fotos der Messenger-Galerie, neueste zuerst. */
    public static List<Path> galerie() {
        List<Path> l = new ArrayList<>();
        try (var s = Files.list(Relay.ordner().resolve("galerie"))) {
            s.filter(p -> p.getFileName().toString().endsWith(".png")).forEach(l::add);
        } catch (Exception ignored) {
            // leer
        }
        l.sort((x, y) -> y.getFileName().toString().compareTo(x.getFileName().toString()));
        return l;
    }
}
