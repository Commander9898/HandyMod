package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Visuals „Eigene Zeit“: feste Tageszeit nur auf deinem Bildschirm. */
@Mixin(ClientLevel.ClientLevelData.class)
public abstract class VisualsZeitMixin {
    @Inject(method = "getDayTime", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$zeit(CallbackInfoReturnable<Long> cir) {
        Modul m = Visuals.modul("zeit");
        if (m.an()) {
            cir.setReturnValue(Visuals.tickFuerStunde(m.zahl("stunde")));
        }
    }
}
