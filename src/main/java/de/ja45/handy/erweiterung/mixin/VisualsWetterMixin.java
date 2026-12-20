package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Visuals „Eigenes Wetter“: nur die Darstellung in deiner Client-Welt. */
@Mixin(Level.class)
public abstract class VisualsWetterMixin {
    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$regen(float pt, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ClientLevel) {
            Modul m = Visuals.modul("wetter");
            if (m.an()) {
                cir.setReturnValue(m.auswahl("art") == 0 ? 0f : 1f);
            }
        }
    }

    @Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$gewitter(float pt, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ClientLevel) {
            Modul m = Visuals.modul("wetter");
            if (m.an()) {
                cir.setReturnValue(m.auswahl("art") == 2 ? 1f : 0f);
            }
        }
    }
}
