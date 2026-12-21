package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.ui.MausTaste;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Merkt sich, ob die linke Maustaste gerade gedrückt ist – auch während ein Bildschirm offen ist (zum Ziehen). */
@Mixin(MouseHandler.class)
public class MausTasteMixin {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void handyErweiterung$taste(long fenster, MouseButtonInfo info, int aktion, CallbackInfo ci) {
        MausTaste.melden(info.button(), aktion);
    }
}
