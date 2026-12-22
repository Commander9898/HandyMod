package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.kamera.SelbstArm;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Die Hand mit dem Handy zeigt auch an der eigenen Figur kein Item. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererArmMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void handyErweiterung$handBelegt(Avatar spieler, AvatarRenderState zustand, float teil, CallbackInfo ci) {
        SelbstArm.zustand(zustand);
    }
}
