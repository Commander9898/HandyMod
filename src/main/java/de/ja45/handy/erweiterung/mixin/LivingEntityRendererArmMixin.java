package de.ja45.handy.erweiterung.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.ja45.handy.erweiterung.kamera.SelbstArm;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Merkt sich, wo die eigene Figur vor der Selfie-Kamera steht – daraus wird die Richtung des Arms berechnet. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererArmMixin {
    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible("
                    + "Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"))
    private void handyErweiterung$lage(LivingEntityRenderState zustand, PoseStack pose, SubmitNodeCollector sammler, CameraRenderState kamera,
            CallbackInfo ci) {
        SelbstArm.lage(zustand, pose.last().pose());
    }
}
