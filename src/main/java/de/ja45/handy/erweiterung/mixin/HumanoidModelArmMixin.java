package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.kamera.SelbstArm;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Eigene Figur: Der Arm mit dem Handy streckt sich zur Selfie-Kamera bzw. hält es in der F5-Ansicht. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelArmMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void handyErweiterung$arm(HumanoidRenderState zustand, CallbackInfo ci) {
        SelbstArm.haltung((HumanoidModel<?>) (Object) this, zustand);
    }
}
