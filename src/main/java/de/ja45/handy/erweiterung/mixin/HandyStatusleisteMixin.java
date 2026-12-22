package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.mitteilungen.Zentrale;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nach der Statusleiste: Mitteilungszentrale, Kontrollzentrum und Sperrbildschirm-Knöpfe. */
@Mixin(value = HandyAnzeige.class, remap = false)
public abstract class HandyStatusleisteMixin {
    /**
     * Empfangsbalken zeigen die Verbindung zum Messenger. Vorher zeigten sie den alten „Handy-Server“, den niemand mehr
     * benutzt – also immer „kein Netz“.
     */
    @Redirect(method = "statusleiste", at = @At(value = "INVOKE",
            target = "Lde/ja45/handy/kern/HandyZustand;status()Lde/ja45/handy/kern/Verbindungsstatus;"))
    private de.ja45.handy.kern.Verbindungsstatus handyErweiterung$empfang(de.ja45.handy.kern.HandyZustand zustand) {
        return switch (de.ja45.handy.erweiterung.messenger.Relay.zustand()) {
            case ANGEMELDET -> de.ja45.handy.kern.Verbindungsstatus.VERBUNDEN;
            case VERBINDET -> de.ja45.handy.kern.Verbindungsstatus.VERBINDET;
            default -> zustand.status();
        };
    }

    @Inject(method = "statusleiste", at = @At("RETURN"))
    private void handyErweiterung$zentrale(Zeichner z, boolean dunkel, CallbackInfo ci) {
        Zentrale.zeichnen(z, (HandyAnzeige) (Object) this);
    }
}
