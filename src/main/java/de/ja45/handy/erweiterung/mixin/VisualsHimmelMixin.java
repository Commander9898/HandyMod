package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Visuals „Himmel & Nebel“: Himmel- und Nebelfarbe einfärben (nur bei dir). */
@Mixin(EnvironmentAttributeProbe.class)
public abstract class VisualsHimmelMixin {
    @Inject(method = "getValue", at = @At("RETURN"), cancellable = true)
    private void handyErweiterung$himmel(EnvironmentAttribute<?> attribut, float pt, CallbackInfoReturnable<Object> cir) {
        if (attribut != EnvironmentAttributes.SKY_COLOR && attribut != EnvironmentAttributes.FOG_COLOR) {
            return;
        }
        Modul m = Visuals.modul("himmel");
        if (!m.an() || !(cir.getReturnValue() instanceof Integer alt)) {
            return;
        }
        int ziel = attribut == EnvironmentAttributes.SKY_COLOR ? m.farbe("himmel") : m.farbe("nebel");
        int neu = Visuals.mischen(0xFF000000 | alt, 0xFF000000 | ziel, m.f("staerke"));
        cir.setReturnValue((alt & 0xFF000000) | (neu & 0xFFFFFF));
    }
}
