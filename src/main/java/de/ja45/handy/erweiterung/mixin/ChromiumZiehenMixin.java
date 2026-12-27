package de.ja45.handy.erweiterung.mixin;

import org.cef.browser.CefBrowser;
import org.cef.callback.CefDragData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zieht man mit der Maus einen Link oder ein Bild aus der Seite, fragt Chromium, ob das Programm das Ziehen übernimmt. MCEF sagt ja,
 * meldet aber nie, dass es vorbei ist: Danach nahm die Seite keinen Klick mehr an. Mit „nein“ geht es sofort normal weiter.
 */
@Pseudo
@Mixin(targets = "org.cef.browser.CustomCefBrowserOsr", remap = false)
public abstract class ChromiumZiehenMixin {
    @Inject(method = "startDragging", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void handyErweiterung$nichtHerausziehen(CefBrowser browser, CefDragData daten, int erlaubt, int x, int y, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
