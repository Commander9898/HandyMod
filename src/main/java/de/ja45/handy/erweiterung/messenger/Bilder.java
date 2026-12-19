package de.ja45.handy.erweiterung.messenger;

import com.mojang.blaze3d.platform.NativeImage;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Zeichner;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Fotos von der Platte als Texturen (mit kleinem Zwischenspeicher) und die Sticker-Bilder als Pixelfelder. */
public final class Bilder {
    public record Textur(Identifier id, int breite, int hoehe) {
    }

    public record Pixel(int[] argb, int breite, int hoehe) {
    }

    private static final int MAX = 48;
    private static final LinkedHashMap<Path, Textur> CACHE = new LinkedHashMap<>(16, 0.75f, true);
    private static final Map<String, Pixel> SPRITES = new HashMap<>();
    private static int nummer;

    private Bilder() {
    }

    /** Foto als Textur (nur im Spiel-Thread aufrufen); {@code null}, wenn die Datei fehlt oder kaputt ist. */
    public static Textur foto(Path p) {
        if (p == null) {
            return null;
        }
        Textur t = CACHE.get(p);
        if (t != null) {
            return t;
        }
        try {
            if (!Files.exists(p) || Files.size(p) > 8_000_000) {
                return null;
            }
            NativeImage img;
            try (InputStream in = Files.newInputStream(p)) {
                img = NativeImage.read(in);
            }
            Identifier id = HandyMod.id("snapfoto_" + (++nummer));
            t = new Textur(id, img.getWidth(), img.getHeight());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Snap-Foto", img));
            CACHE.put(p, t);
            while (CACHE.size() > MAX) {
                var alt = CACHE.entrySet().iterator().next();
                Minecraft.getInstance().getTextureManager().release(alt.getValue().id());
                CACHE.remove(alt.getKey());
            }
            return t;
        } catch (Exception e) {
            return null;
        }
    }

    /** Datei hat sich geändert oder ist weg. */
    public static void vergessen(Path p) {
        Textur t = CACHE.remove(p);
        if (t != null) {
            Minecraft.getInstance().getTextureManager().release(t.id());
        }
    }

    /** Zeichnet ein Foto eingepasst ({@code fuellen}: Fläche ganz füllen und überstehendes abschneiden). */
    public static void zeichnen(Zeichner z, Textur t, int x, int y, int b, int h, boolean fuellen) {
        float sb = b / (float) t.breite();
        float sh = h / (float) t.hoehe();
        float s = fuellen ? Math.max(sb, sh) : Math.min(sb, sh);
        int w = Math.round(t.breite() * s);
        int hh = Math.round(t.hoehe() * s);
        int px = x + (b - w) / 2;
        int py = y + (h - hh) / 2;
        z.g.nextStratum();
        if (fuellen) {
            z.schere(x, y, x + b, y + h);
        }
        z.g.blit(RenderPipelines.GUI_TEXTURED, t.id(), px, py, 0f, 0f, w, hh, t.breite(), t.hoehe(), t.breite(), t.hoehe());
        if (fuellen) {
            z.schereAus();
        }
        z.g.nextStratum();
    }

    /** Sticker/Zubehör aus assets/handymod/textures/gui/snap/&lt;name&gt;.png als Pixelfeld (für das gespeicherte Foto). */
    public static synchronized Pixel sprite(String name) {
        return SPRITES.computeIfAbsent(name, n -> {
            try (InputStream in = Minecraft.getInstance().getResourceManager()
                    .open(HandyMod.id("textures/gui/snap/" + n + ".png")); NativeImage img = NativeImage.read(in)) {
                int[] px = new int[img.getWidth() * img.getHeight()];
                for (int y = 0; y < img.getHeight(); y++) {
                    for (int x = 0; x < img.getWidth(); x++) {
                        px[y * img.getWidth() + x] = img.getPixel(x, y);
                    }
                }
                return new Pixel(px, img.getWidth(), img.getHeight());
            } catch (Exception e) {
                return new Pixel(new int[] {0}, 1, 1);
            }
        });
    }

    public static Identifier spriteId(String name) {
        return HandyMod.id("textures/gui/snap/" + name + ".png");
    }
}
