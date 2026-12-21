package de.ja45.handy.erweiterung.messenger;

import com.mojang.blaze3d.platform.NativeImage;
import de.ja45.handy.mod.HandyMod;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Video eines Teilnehmers im Gruppenanruf: Bilder empfangen (Netzwerk-Thread), als Textur zeigen (Spiel-Thread). */
public final class VideoKanal {
    private final Identifier id;
    private volatile int[] neu;
    private volatile int neuB;
    private volatile int neuH;
    private volatile long zuletzt;
    private DynamicTexture textur;
    private int texB;
    private int texH;

    VideoKanal(String name) {
        id = HandyMod.id("gruppenanruf_" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_"));
    }

    /** Netzwerk-Thread. */
    void empfangen(String base64) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(base64)));
            if (img == null || img.getWidth() > 720 || img.getHeight() > 1280) {
                return;
            }
            int b = img.getWidth();
            int h = img.getHeight();
            int[] px = img.getRGB(0, 0, b, h, null, 0, b);
            neuB = b;
            neuH = h;
            neu = px;
            zuletzt = System.currentTimeMillis();
        } catch (IllegalArgumentException | IOException e) {
            // kaputtes Bild
        }
    }

    /** Kamen in den letzten 3 Sekunden Bilder? */
    public boolean aktiv() {
        return System.currentTimeMillis() - zuletzt < 3000;
    }

    /** Spiel-Thread: Textur mit dem neuesten Bild oder null. */
    public Identifier textur() {
        int[] px = neu;
        if (px != null) {
            neu = null;
            int b = neuB;
            int h = neuH;
            if (textur == null || texB != b || texH != h) {
                if (textur != null) {
                    Minecraft.getInstance().getTextureManager().release(id);
                }
                textur = new DynamicTexture(() -> "Gruppenanruf", b, h, false);
                Minecraft.getInstance().getTextureManager().register(id, textur);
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
        return textur == null ? null : id;
    }

    public int breite() {
        return texB;
    }

    public int hoehe() {
        return texH;
    }

    /** Spiel-Thread: Textur freigeben. */
    void schliessen() {
        if (textur != null) {
            Minecraft.getInstance().getTextureManager().release(id);
            textur = null;
        }
    }
}
