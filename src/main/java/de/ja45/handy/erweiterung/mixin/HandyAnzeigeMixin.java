package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.hand.HandHalter;
import de.ja45.handy.mod.ModEinstellungen;
import de.ja45.handy.mod.ui.HandyAnzeige;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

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
}
