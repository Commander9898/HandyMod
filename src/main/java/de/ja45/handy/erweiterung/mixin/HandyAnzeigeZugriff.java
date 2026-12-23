package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = HandyAnzeige.class, remap = false)
public interface HandyAnzeigeZugriff {
    @Accessor("ursprungX")
    void handyErweiterung$setUrsprungX(float x);

    @Accessor("ursprungY")
    void handyErweiterung$setUrsprungY(float y);

    @Accessor("ursprungX")
    float handyErweiterung$ursprungX();

    @Accessor("ursprungY")
    float handyErweiterung$ursprungY();

    @Accessor("faktor")
    float handyErweiterung$faktor();

    @Accessor("bildschirm")
    void handyErweiterung$setBildschirm(de.ja45.handy.mod.ui.Gehaeuse.Bereich b);

    @Accessor("stapel")
    java.util.Deque<de.ja45.handy.mod.ui.Seite> handyErweiterung$stapel();

    @Accessor("ziele")
    List<Zeichner.Ziel> handyErweiterung$ziele();
}
