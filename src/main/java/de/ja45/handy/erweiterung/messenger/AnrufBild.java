package de.ja45.handy.erweiterung.messenger;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import de.ja45.handy.erweiterung.messenger.leitung.BildPuffer;
import de.ja45.handy.mod.HandyMod;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

/** Bringt die fertigen Videobilder eines Teilnehmers als Textur auf den Bildschirm (Spiel-Thread). */
public final class AnrufBild {
    private final Identifier id;
    private DynamicTexture textur;
    private int b;
    private int h;

    AnrufBild(String name) {
        id = HandyMod.id("anruf_" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_"));
    }

    /** Textur mit dem aktuellen Bild oder null, solange noch keins da ist. */
    Identifier textur(BildPuffer p) {
        BildPuffer.Bild neu = p == null ? null : p.neues();
        if (neu != null) {
            if (textur == null || b != neu.b || h != neu.h) {
                schliessen();
                b = neu.b;
                h = neu.h;
                textur = new Glatt(b, h);
                Minecraft.getInstance().getTextureManager().register(id, textur);
            }
            NativeImage ni = textur.getPixels();
            if (ni != null) {
                MemoryUtil.memIntBuffer(ni.getPointer(), b * h).put(neu.px, 0, b * h);
                textur.upload();
            }
            p.zurueck(neu);
        }
        return textur == null ? null : id;
    }

    int breite() {
        return b;
    }

    int hoehe() {
        return h;
    }

    void schliessen() {
        if (textur != null) {
            Minecraft.getInstance().getTextureManager().release(id);
            textur = null;
        }
    }

    /** Weich statt pixelig vergrößert und verkleinert. */
    private static final class Glatt extends DynamicTexture {
        Glatt(int b, int h) {
            super(() -> "HandyMod Anruf", b, h, false);
        }

        @Override
        public GpuSampler getSampler() {
            return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
}
