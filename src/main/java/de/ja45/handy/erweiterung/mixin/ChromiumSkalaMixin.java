package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.browser.Browser;
import java.awt.Rectangle;
import org.cef.browser.CefBrowser;
import org.cef.handler.CefScreenInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sagt Chromium, wie viele echte Bildpunkte ein Seiten-Pixel hat. MCEF meldet immer 1, dadurch war Schrift unscharf. */
@Pseudo
@Mixin(targets = "org.cef.browser.CustomCefBrowserOsr", remap = false)
public abstract class ChromiumSkalaMixin {
    @Shadow(remap = false)
    protected Rectangle browserRect;

    @Inject(method = "getScreenInfo", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void handyErweiterung$skala(CefBrowser browser, CefScreenInfo info, CallbackInfoReturnable<Boolean> cir) {
        float skala = Browser.skala(this);
        if (skala != 1) {
            info.Set(skala, 32, 8, false, browserRect.getBounds(), browserRect.getBounds());
            cir.setReturnValue(true);
        }
    }
}
