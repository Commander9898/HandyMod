package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.ui.RundeEcken;
import de.ja45.handy.mod.ui.Zeichner;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runde Flächen ohne doppelt gemalte Mittelzeile: Bei krummen Pixelgrößen war der Radius größer als die halbe Höhe,
 * durchsichtige Pillen bekamen dadurch einen hellen Strich quer durch die Mitte.
 */
@Mixin(value = Zeichner.class, remap = false)
public abstract class ZeichnerRundMixin {
    @Inject(method = "rund", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$rund(float x, float y, float b, float h, float r, int farbe, CallbackInfo ci) {
        Zeichner z = (Zeichner) (Object) this;
        ci.cancel();
        double s = z.nativ();
        int px = (int) Math.round(x * s);
        int py = (int) Math.round(y * s);
        int pb = (int) Math.round(b * s);
        int ph = (int) Math.round(h * s);
        if (pb <= 0 || ph <= 0) {
            return;
        }
        int pr = RundeEcken.radius(r, b, h, s, pb, ph);
        GuiGraphics g = z.g;
        g.pose().pushMatrix();
        g.pose().scale((float) (1.0 / s), (float) (1.0 / s));
        if (pr <= 0) {
            g.fill(px, py, px + pb, py + ph, farbe);
        } else {
            if (ph - 2 * pr > 0) {
                g.fill(px, py + pr, px + pb, py + ph - pr, farbe);
            }
            for (int i = 0; i < pr; i++) {
                int e = RundeEcken.einzug(pr, i);
                g.fill(px + e, py + i, px + pb - e, py + i + 1, farbe);
                g.fill(px + e, py + ph - 1 - i, px + pb - e, py + ph - i, farbe);
            }
        }
        g.pose().popMatrix();
    }
}
