package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.kamera.KameraSeiteNeu;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.mod.ui.seiten.KameraSeite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ersetzt die Kamera-App: eigener Live-Sucher statt „durchsichtigem“ Bildschirm. */
@Mixin(value = KameraSeite.class, remap = false)
public abstract class KameraSeiteMixin {
    @Inject(method = "zeichnen", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$zeichnen(Zeichner z, HandyAnzeige anzeige, CallbackInfo ci) {
        KameraSeiteNeu.zeichnen(z, anzeige);
        ci.cancel();
    }

    @Inject(method = "durchsichtig", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$nichtDurchsichtig(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    /** Mausrad = Zoom (überschreibt die leere Vorgabe aus {@code Seite}). */
    public boolean rad(double delta, HandyAnzeige anzeige) {
        de.ja45.handy.erweiterung.kamera.KameraLive.zoomRad(delta);
        return true;
    }
}
