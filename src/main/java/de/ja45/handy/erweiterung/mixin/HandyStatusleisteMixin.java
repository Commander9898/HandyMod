package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.mitteilungen.Zentrale;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nach der Statusleiste: Mitteilungszentrale, Kontrollzentrum und Sperrbildschirm-Knöpfe. */
@Mixin(value = HandyAnzeige.class, remap = false)
public abstract class HandyStatusleisteMixin {
    @Inject(method = "statusleiste", at = @At("RETURN"))
    private void handyErweiterung$zentrale(Zeichner z, boolean dunkel, CallbackInfo ci) {
        Zentrale.zeichnen(z, (HandyAnzeige) (Object) this);
    }
}
