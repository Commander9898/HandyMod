package de.ja45.handy.erweiterung.mixin;

import org.cef.browser.CefBrowser;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Bekommt eine Seite den Fokus, setzt JCEF ihn gleich noch einmal, und Chromium meldet ihn daraufhin wieder: Das wiederholte sich
 * hunderte Male, bis der Speicher des Fadens voll war ({@code StackOverflowError}). Dieser Faden nimmt auch die Bilder entgegen,
 * also stockten bei jedem Antippen und Laden alle Seiten.
 */
@Pseudo
@Mixin(targets = "org.cef.CefClient", remap = false)
public abstract class ChromiumFokusMixin {
    /** Läuft gerade schon ein {@code setFocus} von hier? Nur auf dem Faden von Chromium benutzt. */
    @Unique
    private boolean handyErweiterung$dabei;

    @Redirect(method = "onGotFocus", at = @At(value = "INVOKE", target = "Lorg/cef/browser/CefBrowser;setFocus(Z)V"), remap = false, require = 0)
    private void handyErweiterung$nurEinmal(CefBrowser browser, boolean an) {
        if (handyErweiterung$dabei) {
            return;
        }
        handyErweiterung$dabei = true;
        try {
            browser.setFocus(an);
        } finally {
            handyErweiterung$dabei = false;
        }
    }
}
