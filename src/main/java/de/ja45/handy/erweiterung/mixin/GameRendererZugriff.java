package de.ja45.handy.erweiterung.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface GameRendererZugriff {
    @Accessor("fogRenderer")
    FogRenderer handyErweiterung$nebel();
}
