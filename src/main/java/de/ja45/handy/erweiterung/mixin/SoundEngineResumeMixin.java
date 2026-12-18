package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.musik.Musik;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minecraft setzt beim Fortsetzen des Spiels (nach dem Pausenmenü o. Ä.) ALLE Tonkanäle fort –
 * auch ein im Handy pausiertes Lied. Danach wird es sofort wieder angehalten.
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineResumeMixin {
    @Inject(method = "resume", at = @At("TAIL"))
    private void handyErweiterung$pauseBehalten(CallbackInfo ci) {
        Musik.pauseErzwingen();
    }
}
