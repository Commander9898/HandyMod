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

    /** Runde Ecken, die den farbigen Rahmen heil lassen. */
    @Redirect(method = "zeichnen", at = @At(value = "INVOKE",
            target = "Lde/ja45/handy/mod/ui/Gehaeuse;oben(Lde/ja45/handy/mod/ui/Zeichner;Ljava/lang/String;Lde/ja45/handy/mod/ui/Gehaeuse$Bereich;)V"))
    private void handyErweiterung$ecken(de.ja45.handy.mod.ui.Zeichner z, String modell, de.ja45.handy.mod.ui.Gehaeuse.Bereich s, GuiGraphics g,
            ModEinstellungen e, int x, int y, int breite, int mausX, int mausY) {
        if (de.ja45.handy.mod.ui.Gehaeuse.hatHomeKnopf(modell)) {
            de.ja45.handy.mod.ui.Gehaeuse.oben(z, modell, s);
            return;
        }
        int b = HandyAnzeige.EINHEITEN_B;
        de.ja45.handy.erweiterung.hand.Schirmecken.zeichnen(z, 0xFF000000 | e.farbe, b, Math.round(b * de.ja45.handy.mod.ui.Gehaeuse.verhaeltnis(modell)), s);
        de.ja45.handy.erweiterung.hand.Schirmecken.kamera(z, modell, s);
    }

    @org.spongepowered.asm.mixin.Unique
    private boolean handyErweiterung$umgerechnet;

    /** Solange das Handy noch schräg in der Hand liegt, trifft ein Klick das sichtbare, gedrehte Bild. */
    @Inject(method = "klick", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$klickUmrechnen(double mx, double my, CallbackInfo ci) {
        HandyAnzeigeZugriff z = (HandyAnzeigeZugriff) (Object) this;
        if (!handyErweiterung$umgerechnet && de.ja45.handy.erweiterung.webapp.QuerHandy.aktiv()) {
            if (!de.ja45.handy.erweiterung.webapp.QuerHandy.klick(mx, my)) { // das stehende Handy gibt es gerade nicht
                ((HandyAnzeige) (Object) this).aktuelle().fokusLoesen();
            }
            ci.cancel();
            return;
        }
        if (!handyErweiterung$umgerechnet && !handyErweiterung$aufHandy(mx, my) && de.ja45.handy.erweiterung.webapp.KleinesFenster.klick(mx, my)) {
            ci.cancel();
            return;
        }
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

    /** Liegt der Punkt auf dem stehenden Handy? */
    @org.spongepowered.asm.mixin.Unique
    private boolean handyErweiterung$aufHandy(double mx, double my) {
        HandyAnzeige a = (HandyAnzeige) (Object) this;
        HandyAnzeigeZugriff z = (HandyAnzeigeZugriff) (Object) this;
        double lx = (mx - z.handyErweiterung$ursprungX()) / z.handyErweiterung$faktor();
        double ly = (my - z.handyErweiterung$ursprungY()) / z.handyErweiterung$faktor();
        return a.offen() && lx >= 0 && lx < HandyAnzeige.EINHEITEN_B && ly >= 0
                && ly < HandyAnzeige.EINHEITEN_B * de.ja45.handy.mod.ui.Gehaeuse.verhaeltnis(de.ja45.handy.mod.HandyMod.einstellungen().modell);
    }

    /** Läuft ein Video im kleinen Fenster, gibt die Bedien-Taste die Maus auch bei geschlossenem Handy frei. */
    @Redirect(method = "tastenPruefen", at = @At(value = "FIELD", target = "Lde/ja45/handy/mod/ui/HandyAnzeige;offen:Z",
            opcode = org.objectweb.asm.Opcodes.GETFIELD))
    private boolean handyErweiterung$bedienbar(HandyAnzeige self) {
        return self.offen() || de.ja45.handy.erweiterung.webapp.KleinesFenster.sichtbar();
    }

    /** „Zurück“ geht in Apps mit einer Webseite erst einmal auf der Seite zurück. */
    @Inject(method = "zurueck", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$zurueck(CallbackInfo ci) {
        HandyAnzeige a = (HandyAnzeige) (Object) this;
        if (!a.offen() || a.aktuelle() instanceof de.ja45.handy.erweiterung.webapp.WebAppSeite s && s.zurueck()) {
            ci.cancel();
        }
    }

    /** Mausrad gehört der Mitteilungszentrale, solange sie offen ist. */
    @Inject(method = "rad", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$rad(double delta, CallbackInfo ci) {
        double[] m = de.ja45.handy.erweiterung.ui.Maus.ort();
        if (de.ja45.handy.erweiterung.webapp.QuerHandy.rad(delta)
                || m != null && !handyErweiterung$aufHandy(m[0], m[1]) && de.ja45.handy.erweiterung.webapp.KleinesFenster.rad(m[0], m[1], delta)
                || !((HandyAnzeige) (Object) this).offen()) {
            ci.cancel();
            return;
        }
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
