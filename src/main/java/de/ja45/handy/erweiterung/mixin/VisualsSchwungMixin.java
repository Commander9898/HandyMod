package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.visuals.HandAnsicht;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Visuals: Tempo der eigenen Schwung-Animation (nur Optik). */
@Mixin(LivingEntity.class)
public abstract class VisualsSchwungMixin {
    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void handyErweiterung$schwungDauer(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this == Minecraft.getInstance().player) {
            cir.setReturnValue(HandAnsicht.dauer(cir.getReturnValue()));
        }
    }
}
