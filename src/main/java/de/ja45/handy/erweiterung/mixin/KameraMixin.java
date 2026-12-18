package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.kamera.KameraLive;
import de.ja45.handy.mod.Kamera;
import de.ja45.handy.mod.ui.Gehaeuse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Die Foto-Taste löst die neue Kamera aus (Bildmitte bzw. Selfie). */
@Mixin(value = Kamera.class, remap = false)
public abstract class KameraMixin {
    @Inject(method = "ausloesen", at = @At("HEAD"), cancellable = true)
    private static void handyErweiterung$ausloesen(Gehaeuse.Bereich sucher, CallbackInfo ci) {
        KameraLive.ausloesen();
        ci.cancel();
    }
}
