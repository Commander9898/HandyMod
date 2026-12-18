package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.mod.ui.HandyAnzeige;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = HandyAnzeige.class, remap = false)
public interface HandyAnzeigeZugriff {
    @Accessor("ursprungX")
    void handyErweiterung$setUrsprungX(float x);

    @Accessor("ursprungY")
    void handyErweiterung$setUrsprungY(float y);
}
