package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.ui.NeueStartSeite;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.mod.ui.seiten.StartSeite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Startbildschirm scrollbar machen (bei vielen Apps). */
@Mixin(value = StartSeite.class, remap = false)
public abstract class StartSeiteMixin implements Seite {
    @Inject(method = "zeichnen", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$zeichnen(Zeichner z, HandyAnzeige anzeige, CallbackInfo ci) {
        NeueStartSeite.zeichnen(z, anzeige);
        ci.cancel();
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return NeueStartSeite.rad(delta);
    }
}
