package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.hand.HandHalter;
import de.ja45.handy.mod.ModEinstellungen;
import de.ja45.handy.mod.ui.HandyAnzeige;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Das Handy im Spiel (HUD) wird über {@link HandHalter} gezeichnet: in der Hand, räumlich und schräg.
 * Vorschauen in Einstellungsbildschirmen bleiben unverändert.
 */
@Mixin(value = HandyAnzeige.class, remap = false)
public abstract class HandyAnzeigeMixin {
    @Redirect(method = "zeichnenHud", at = @At(value = "INVOKE", target = "Lde/ja45/handy/mod/ui/HandyAnzeige;zeichnen"))
    private void handyErweiterung$zeichnen(HandyAnzeige self, GuiGraphics g, ModEinstellungen e, int x, int y, int breite, int mausX,
            int mausY) {
        HandHalter.zeichnen(self, g, e, x, y, breite, mausX, mausY);
    }

    @org.spongepowered.asm.mixin.Unique
    private boolean handyErweiterung$umgerechnet;

    /** Solange das Handy noch schräg in der Hand liegt, trifft ein Klick das sichtbare, gedrehte Bild. */
    @Inject(method = "klick", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$klickUmrechnen(double mx, double my, CallbackInfo ci) {
        HandyAnzeigeZugriff z = (HandyAnzeigeZugriff) (Object) this;
        if (handyErweiterung$umgerechnet) {
            de.ja45.handy.erweiterung.ui.KlickOrt.setzen((float) ((mx - z.handyErweiterung$ursprungX()) / z.handyErweiterung$faktor()),
                    (float) ((my - z.handyErweiterung$ursprungY()) / z.handyErweiterung$faktor()));
            return;
        }
        double[] f = HandHalter.flachePosition(mx, my);
        if (f == null) {
            de.ja45.handy.erweiterung.ui.KlickOrt.setzen((float) ((mx - z.handyErweiterung$ursprungX()) / z.handyErweiterung$faktor()),
                    (float) ((my - z.handyErweiterung$ursprungY()) / z.handyErweiterung$faktor()));
        }
        if (f == null) {
            return;
        }
        ci.cancel();
        handyErweiterung$umgerechnet = true;
        try {
            ((HandyAnzeige) (Object) this).klick(f[0], f[1]);
        } finally {
            handyErweiterung$umgerechnet = false;
        }
    }
}
