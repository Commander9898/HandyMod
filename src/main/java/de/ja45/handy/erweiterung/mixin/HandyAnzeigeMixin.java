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

    /** Mausrad gehört der Mitteilungszentrale, solange sie offen ist. */
    @Inject(method = "rad", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$rad(double delta, CallbackInfo ci) {
        if (de.ja45.handy.erweiterung.mitteilungen.Zentrale.rad(delta)) {
            ci.cancel();
        }
    }

    /** Vor dem Verlassen einer App ihren Zustand für die App-Übersicht merken. */
    @Inject(method = "home", at = @At("HEAD"))
    private void handyErweiterung$merkenHome(CallbackInfo ci) {
        de.ja45.handy.erweiterung.ui.AppWechsel.merken((HandyAnzeige) (Object) this);
    }

    @Inject(method = "oeffnen", at = @At("HEAD"))
    private void handyErweiterung$merkenOeffnen(de.ja45.handy.mod.ui.Seite seite, CallbackInfo ci) {
        de.ja45.handy.erweiterung.ui.AppWechsel.merken((HandyAnzeige) (Object) this);
    }

    /** Neben dem Home-Balken: Knopf für die App-Übersicht (zuletzt benutzte Apps). */
    @Inject(method = "homeBalken", at = @At("RETURN"))
    private void handyErweiterung$wechselKnopf(de.ja45.handy.mod.ui.Zeichner z, boolean dunkel, CallbackInfo ci) {
        HandyAnzeige a = (HandyAnzeige) (Object) this;
        if (a.aktuelle() instanceof de.ja45.handy.erweiterung.ui.AppWechslerSeite) {
            return;
        }
        int balken = z.b / 3;
        float bx = z.x + (z.b - balken) / 2f;
        float cx = bx + balken + 16;
        float cy = z.y + z.h - 5;
        int farbe = dunkel ? 0xFF000000 : 0xFFFFFFFF;
        int hinten = dunkel ? 0x90000000 : 0x90FFFFFF;
        // zwei versetzte Rahmen = „Fenster“
        z.rund(cx - 4, cy - 5, 7, 6, 1.5f, hinten);
        z.rund(cx - 2, cy - 3, 7, 6, 1.5f, farbe);
        z.rund(cx - 1, cy - 2, 5, 4, 1f, dunkel ? 0xFFFFFFFF : 0xFF000000);
        z.klickbar(Math.round(cx) - 8, z.y + z.h - 13, 16, 13, () -> de.ja45.handy.erweiterung.ui.AppWechsel.uebersicht(a));
    }
}
