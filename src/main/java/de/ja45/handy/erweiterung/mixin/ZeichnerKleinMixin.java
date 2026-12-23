package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.ui.KleineSchrift;
import de.ja45.handy.mod.ui.Zeichner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Kleine Schrift nie unter ein echtes Pixel pro Schrift-Pixel, sonst fehlen Buchstabenteile (siehe {@link KleineSchrift}). */
@Mixin(value = Zeichner.class, remap = false)
public abstract class ZeichnerKleinMixin {
    @Inject(method = "textKleinMitte", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$klein(String s, int mitteX, int y, float faktor, int farbe, CallbackInfo ci) {
        Zeichner z = (Zeichner) (Object) this;
        float f = KleineSchrift.skala(faktor, z.nativ());
        if (f == faktor) {
            return;
        }
        ci.cancel();
        String t = KleineSchrift.passend(s, z.font.width(s), faktor, f, z::gekuerzt);
        z.g.pose().pushMatrix();
        z.g.pose().translate(mitteX - z.font.width(t) * f / 2f, y);
        z.g.pose().scale(f, f);
        z.g.drawString(z.font, t, 0, 0, farbe, false);
        z.g.pose().popMatrix();
    }
}
