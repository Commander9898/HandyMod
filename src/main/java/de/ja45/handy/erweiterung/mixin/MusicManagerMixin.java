package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.musik.Musik;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Während die Musik-App spielt, startet keine Hintergrundmusik dazwischen. */
@Mixin(MusicManager.class)
public abstract class MusicManagerMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$ruhe(CallbackInfo ci) {
        if (Musik.aktiv()) {
            ((MusicManager) (Object) this).stopPlaying();
            ci.cancel();
        }
    }
}
