package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Visuals „Tab-Liste“: Ping als Zahl, Freunde grün. */
@Mixin(PlayerTabOverlay.class)
public abstract class VisualsTabMixin {
    @Inject(method = "renderPingIcon", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$ping(GuiGraphics g, int breite, int x, int y, PlayerInfo info, CallbackInfo ci) {
        Modul m = Visuals.modul("tabliste");
        if (!m.an() || !m.schalter("ping")) {
            return;
        }
        int ms = info.getLatency();
        int farbe = ms < 0 ? 0xFF8E8E93 : ms < 80 ? 0xFF30D158 : ms < 160 ? 0xFFFFD60A : ms < 300 ? 0xFFFF9F0A : 0xFFFF453A;
        String t = ms < 0 ? "?" : String.valueOf(ms);
        var font = Minecraft.getInstance().font;
        g.pose().pushMatrix();
        g.pose().translate(x + breite - 1, y + 1);
        g.pose().scale(0.75f, 0.75f);
        g.drawString(font, t, -font.width(t), 0, farbe, true);
        g.pose().popMatrix();
        ci.cancel();
    }

    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void handyErweiterung$freund(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        Modul m = Visuals.modul("tabliste");
        if (m.an() && m.schalter("freunde") && Visuals.istFreund(info.getProfile().name())) {
            cir.setReturnValue(cir.getReturnValue().copy().withStyle(s -> s.withColor(0x30D158)));
        }
    }
}
