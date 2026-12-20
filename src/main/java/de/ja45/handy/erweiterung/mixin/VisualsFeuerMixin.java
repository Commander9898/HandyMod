package de.ja45.handy.erweiterung.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Visuals „Kein Feuer“: Feuer am Bildschirm tiefer und durchsichtiger. */
@Mixin(ScreenEffectRenderer.class)
public abstract class VisualsFeuerMixin {
    @Inject(method = "renderFire", at = @At("HEAD"))
    private static void handyErweiterung$feuerTiefer(PoseStack pose, MultiBufferSource q, TextureAtlasSprite s, CallbackInfo ci) {
        pose.pushPose();
        Modul m = Visuals.modul("keinfeuer");
        if (m.an()) {
            pose.translate(0, -m.f("tiefer"), 0);
        }
    }

    @Inject(method = "renderFire", at = @At("RETURN"))
    private static void handyErweiterung$feuerZurueck(PoseStack pose, MultiBufferSource q, TextureAtlasSprite s, CallbackInfo ci) {
        pose.popPose();
    }

    @ModifyConstant(method = "renderFire", constant = @Constant(floatValue = 0.9f))
    private static float handyErweiterung$feuerAlpha(float alt) {
        Modul m = Visuals.modul("keinfeuer");
        return m.an() ? m.f("deckkraft") * alt : alt;
    }
}
