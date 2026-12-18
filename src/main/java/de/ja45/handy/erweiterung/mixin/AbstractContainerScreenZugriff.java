package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.hand.InventarHandy;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenZugriff implements InventarHandy.ContainerZugriff {
    @Shadow
    protected int leftPos;
    @Shadow
    protected int imageWidth;

    @Override
    public int handyErweiterung$links() {
        return leftPos;
    }

    @Override
    public int handyErweiterung$breite() {
        return imageWidth;
    }
}
