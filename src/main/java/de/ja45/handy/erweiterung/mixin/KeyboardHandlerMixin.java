package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.hand.InventarHandy;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Schreiben im Handy, während das Inventar offen ist. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$zeichen(long fenster, CharacterEvent ereignis, CallbackInfo ci) {
        if (InventarHandy.zeichen(ereignis.codepointAsString())) {
            ci.cancel();
        }
    }
}
