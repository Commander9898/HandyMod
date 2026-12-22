package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.kamera.KameraLive;
import de.ja45.handy.erweiterung.kamera.SelfieWinkel;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Für das Selfie steht die Frontkamera nah vor dem Gesicht (Armlänge) statt 4 Blöcke entfernt, und zwar da, wo die
 * Hand das Handy hält: etwas seitlich und über den Augen.
 */
@Mixin(Camera.class)
public abstract class CameraSelfieMixin {
    @Inject(method = "getMaxZoom", at = @At("RETURN"), cancellable = true)
    private void handyErweiterung$armlaenge(float max, CallbackInfoReturnable<Float> cir) {
        if (KameraLive.selfieBild()) {
            cir.setReturnValue(Math.min(cir.getReturnValueF(), KameraLive.SELFIE_ABSTAND));
        }
    }

    /** Dritter Aufruf in setup: die Drehung für die Ansicht von vorn. */
    @ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 2), index = 0)
    private float handyErweiterung$seite(float yaw) {
        return KameraLive.selfieBild() ? yaw + SelfieWinkel.seite() : yaw;
    }

    @ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 2), index = 1)
    private float handyErweiterung$hoehe(float pitch) {
        return KameraLive.selfieBild() ? -SelfieWinkel.neigung(-pitch) : pitch;
    }
}
