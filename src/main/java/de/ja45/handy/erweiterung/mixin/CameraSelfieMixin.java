package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.kamera.KameraLive;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Für das Selfie steht die Frontkamera nah vor dem Gesicht (Armlänge) statt 4 Blöcke entfernt. */
@Mixin(Camera.class)
public abstract class CameraSelfieMixin {
    @Inject(method = "getMaxZoom", at = @At("RETURN"), cancellable = true)
    private void handyErweiterung$armlaenge(float max, CallbackInfoReturnable<Float> cir) {
        if (KameraLive.selfieBild()) {
            cir.setReturnValue(Math.min(cir.getReturnValueF(), 1.3f));
        }
    }
}
