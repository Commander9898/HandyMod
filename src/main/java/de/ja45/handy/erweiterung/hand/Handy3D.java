package de.ja45.handy.erweiterung.hand;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.ja45.handy.erweiterung.mixin.GameRendererZugriff;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Matrix3x2f;

/**
 * Zeichnet das flache Handy zuerst in ein eigenes Bild (mit einem zweiten GUI-Renderer) und zeigt dieses
 * Bild danach mit echter Perspektive auf dem Bildschirm. So bleibt der Inhalt sauber zugeschnitten, egal wie
 * schräg das Handy liegt.
 */
public final class Handy3D {
    /** Abstand zum Rand im eigenen Bild (GUI-Einheiten). */
    public static final int RAND = 2;

    private static GuiRenderState zustand;
    private static GuiRenderer renderer;
    private static TextureTarget ziel;
    private static boolean zeichnet;

    private Handy3D() {
    }

    /** Vom Mixin gefragt: soll dieser GUI-Renderer in das Handy-Bild zeichnen? */
    public static RenderTarget aktivesZiel(GuiRenderer r) {
        return zeichnet && r == renderer ? ziel : null;
    }

    /** Ein leeres GuiGraphics, das ins Handy-Bild zeichnet. */
    public static GuiGraphics leinwand() {
        Minecraft mc = Minecraft.getInstance();
        if (zustand == null) {
            zustand = new GuiRenderState();
            renderer = new GuiRenderer(zustand, mc.renderBuffers().bufferSource(), mc.gameRenderer.getSubmitNodeStorage(),
                    mc.gameRenderer.getFeatureRenderDispatcher(), List.of());
        }
        RenderTarget haupt = mc.getMainRenderTarget();
        if (ziel == null) {
            ziel = new TextureTarget("HandyMod 3D", haupt.width, haupt.height, true);
        } else if (ziel.width != haupt.width || ziel.height != haupt.height) {
            ziel.resize(haupt.width, haupt.height);
        }
        return new GuiGraphics(mc, zustand, -1, -1);
    }

    /** Was auf der Leinwand liegt, jetzt ins Handy-Bild zeichnen. */
    public static void ausfuehren() {
        Minecraft mc = Minecraft.getInstance();
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(ziel.getColorTexture(), 0, ziel.getDepthTexture(), 1.0);
        FogRenderer nebel = ((GameRendererZugriff) mc.gameRenderer).handyErweiterung$nebel();
        zeichnet = true;
        try {
            renderer.render(nebel.getBuffer(FogRenderer.FogMode.NONE));
        } finally {
            zeichnet = false;
        }
    }

    static boolean bereit() {
        return ziel != null;
    }

    /** Das Handy-Bild als normale Textur (für das Handy in der Hand der Figur); gehört weiter {@link Handy3D}. */
    static final class BildTextur extends net.minecraft.client.renderer.texture.AbstractTexture {
        @Override
        public com.mojang.blaze3d.textures.GpuTexture getTexture() {
            return ziel.getColorTexture();
        }

        @Override
        public com.mojang.blaze3d.textures.GpuTextureView getTextureView() {
            return ziel.getColorTextureView();
        }

        @Override
        public com.mojang.blaze3d.textures.GpuSampler getSampler() {
            return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }

        @Override
        public void close() {
            // das Bild wird hier nur geliehen
        }
    }

    // ------------------------------------------------------------------ auf den Bildschirm bringen

    /** Vierecke mit Textur (Bildschirm) oder Farbe (Gehäuse), in der angegebenen Reihenfolge. */
    public static final class Flaeche implements GuiElementRenderState {
        private final boolean textur;
        private final TextureSetup eigeneTextur;
        private final List<float[]> ecken = new ArrayList<>(); // je 4 Ecken: x, y, u, v, farbe
        private float minX = Float.MAX_VALUE;
        private float minY = Float.MAX_VALUE;
        private float maxX = -Float.MAX_VALUE;
        private float maxY = -Float.MAX_VALUE;

        public Flaeche(boolean textur) {
            this.textur = textur;
            this.eigeneTextur = null;
        }

        /** Vierecke mit einer beliebigen Textur (z. B. dem Skin), normale Transparenz. */
        public Flaeche(TextureSetup textur) {
            this.textur = true;
            this.eigeneTextur = textur;
        }

        public void viereck(float[] a, float[] b, float[] c, float[] d) {
            // GUI-Vierecke werden je nach Umlaufsinn weggelassen – deshalb immer gleich herum ausrichten
            float flaeche = (a[0] * b[1] - b[0] * a[1]) + (b[0] * c[1] - c[0] * b[1]) + (c[0] * d[1] - d[0] * c[1]) + (d[0] * a[1] - a[0] * d[1]);
            if (flaeche > 0) {
                float[] t = b;
                b = d;
                d = t;
            }
            for (float[] p : new float[][] {a, b, c, d}) {
                ecken.add(p);
                minX = Math.min(minX, p[0]);
                minY = Math.min(minY, p[1]);
                maxX = Math.max(maxX, p[0]);
                maxY = Math.max(maxY, p[1]);
            }
        }

        public boolean leer() {
            return ecken.isEmpty();
        }

        @Override
        public void buildVertices(VertexConsumer v) {
            Matrix3x2f einheit = new Matrix3x2f();
            for (float[] p : ecken) {
                VertexConsumer c = v.addVertexWith2DPose(einheit, p[0], p[1]);
                if (textur) {
                    c.setUv(p[2], p[3]);
                }
                c.setColor((int) p[4]);
            }
        }

        @Override
        public com.mojang.blaze3d.pipeline.RenderPipeline pipeline() {
            if (eigeneTextur != null) {
                return RenderPipelines.GUI_TEXTURED;
            }
            return textur ? RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA : RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            if (eigeneTextur != null) {
                return eigeneTextur;
            }
            return textur ? TextureSetup.singleTexture(ziel.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
                    : TextureSetup.noTexture();
        }

        @Override
        public ScreenRectangle scissorArea() {
            return null;
        }

        @Override
        public ScreenRectangle bounds() {
            int x0 = (int) Math.floor(minX);
            int y0 = (int) Math.floor(minY);
            return new ScreenRectangle(x0, y0, (int) Math.ceil(maxX) - x0, (int) Math.ceil(maxY) - y0);
        }
    }

    /** Texturkoordinaten des Handy-Bildes für einen Punkt (gx, gy) in GUI-Einheiten der Leinwand. */
    public static float[] uv(float gx, float gy) {
        int skala = Minecraft.getInstance().getWindow().getGuiScale();
        return new float[] {gx * skala / ziel.width, 1f - gy * skala / ziel.height};
    }
}
