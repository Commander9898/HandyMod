package de.ja45.handy.erweiterung.hand;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.ja45.handy.erweiterung.kamera.SelbstArm;
import de.ja45.handy.erweiterung.kamera.SelfieWinkel;
import de.ja45.handy.mod.HandyMod;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/**
 * F5-Ansicht: ein kleines Handy in der Hand der eigenen Figur. Auf dem Bildschirm ist zu sehen, was das Handy gerade
 * wirklich zeigt.
 */
public final class HandyInHand extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier WEISS = HandyMod.id("handy_in_hand_weiss");
    private static final Identifier SCHIRM = HandyMod.id("handy_in_hand_schirm");
    private static final int HELL = 0xF000F0;
    // Maße in Blöcken (Arm-Raum: y zeigt zur Hand, -z nach oben, wenn der Arm nach vorn zeigt)
    private static final float BREIT = 4.6f / 16f;
    private static final float HOCH = 9.4f / 16f;
    private static final float DICK = 0.8f / 16f;
    private static boolean registriert;

    private HandyInHand(RenderLayerParent<AvatarRenderState, PlayerModel> eltern) {
        super(eltern);
    }

    public static void registrieren() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((art, renderer, helfer, kontext) -> {
            if (renderer instanceof AvatarRenderer<?> a) {
                helfer.register(new HandyInHand(a));
            }
        });
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector sammler, int licht, AvatarRenderState s, float yRot, float xRot) {
        if (s.isInvisible || !SelbstArm.handyInHand(s)) {
            return;
        }
        if (!registriert) {
            registriert = true;
            NativeImage punkt = new NativeImage(1, 1, false);
            punkt.setPixel(0, 0, 0xFFFFFFFF);
            var tm = Minecraft.getInstance().getTextureManager();
            tm.register(WEISS, new DynamicTexture(() -> "HandyMod weiss", punkt));
            tm.register(SCHIRM, new Handy3D.BildTextur());
        }
        boolean links = SelfieWinkel.links();
        pose.pushPose();
        getParentModel().translateToHand(s, links ? HumanoidArm.LEFT : HumanoidArm.RIGHT, pose);
        // Mitte der Hand, Finger unten am Handy
        pose.translate((links ? 1f : -1f) / 16f, 10.2f / 16f, -2.6f / 16f);
        float b = BREIT / 2;
        float h = HOCH / 2;
        int rahmen = 0xFF000000 | mischen(HandyMod.einstellungen().farbe & 0xFFFFFF);
        sammler.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(WEISS), (p, v) -> quader(p, v, b, h, DICK, rahmen, licht));
        if (HandHalter.bildB > 0 && Handy3D.bereit()) {
            float[] lo = Handy3D.uv(Handy3D.RAND, Handy3D.RAND);
            float[] ru = Handy3D.uv(Handy3D.RAND + HandHalter.bildB, Handy3D.RAND + HandHalter.bildH);
            float y = -0.002f;
            sammler.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(SCHIRM), (p, v) -> {
                // Bildschirm zeigt zum Gesicht (-y); von dort aus gesehen liegt +x links
                punkt(p, v, b, y, -h, lo[0], lo[1], -1, HELL, 0, -1, 0);
                punkt(p, v, b, y, h, lo[0], ru[1], -1, HELL, 0, -1, 0);
                punkt(p, v, -b, y, h, ru[0], ru[1], -1, HELL, 0, -1, 0);
                punkt(p, v, -b, y, -h, ru[0], lo[1], -1, HELL, 0, -1, 0);
            });
        }
        pose.popPose();
    }

    private static int mischen(int farbe) {
        int r = (((farbe >> 16) & 255) * 2 + 0xA8 * 3) / 5;
        int g = (((farbe >> 8) & 255) * 2 + 0xAE * 3) / 5;
        int b = ((farbe & 255) * 2 + 0xB6 * 3) / 5;
        return r << 16 | g << 8 | b;
    }

    private static void quader(PoseStack.Pose p, VertexConsumer v, float b, float h, float d, int c, int l) {
        flaeche(p, v, new float[][] {{-b, 0, -h}, {b, 0, -h}, {b, 0, h}, {-b, 0, h}}, 0xFF101012, l, 0, -1, 0);
        flaeche(p, v, new float[][] {{-b, d, h}, {b, d, h}, {b, d, -h}, {-b, d, -h}}, c, l, 0, 1, 0);
        flaeche(p, v, new float[][] {{-b, 0, h}, {-b, d, h}, {-b, d, -h}, {-b, 0, -h}}, c, l, -1, 0, 0);
        flaeche(p, v, new float[][] {{b, 0, -h}, {b, d, -h}, {b, d, h}, {b, 0, h}}, c, l, 1, 0, 0);
        flaeche(p, v, new float[][] {{-b, 0, -h}, {-b, d, -h}, {b, d, -h}, {b, 0, -h}}, c, l, 0, 0, -1);
        flaeche(p, v, new float[][] {{b, 0, h}, {b, d, h}, {-b, d, h}, {-b, 0, h}}, c, l, 0, 0, 1);
        // Kamera-Buckel hinten oben
        float k = b * 0.42f;
        float kx = -b * 0.45f;
        float kz = -h * 0.72f;
        float t = d + 0.012f;
        flaeche(p, v, new float[][] {{kx - k, t, kz + k}, {kx + k, t, kz + k}, {kx + k, t, kz - k}, {kx - k, t, kz - k}}, 0xFF26262A, l, 0, 1, 0);
    }

    private static void flaeche(PoseStack.Pose p, VertexConsumer v, float[][] e, int c, int l, float nx, float ny, float nz) {
        for (int i = 0; i < 4; i++) {
            punkt(p, v, e[i][0], e[i][1], e[i][2], i == 1 || i == 2 ? 1 : 0, i > 1 ? 1 : 0, c, l, nx, ny, nz);
        }
    }

    private static void punkt(PoseStack.Pose p, VertexConsumer v, float x, float y, float z, float u, float w, int c, int l, float nx, float ny,
            float nz) {
        v.addVertex(p, x, y, z).setColor(c).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(p, nx, ny, nz);
    }
}
