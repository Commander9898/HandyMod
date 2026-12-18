package de.ja45.handy.erweiterung.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import de.ja45.handy.erweiterung.hand.Handy3D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Lässt den eigenen GUI-Renderer des Handys in dessen Bild statt auf den Bildschirm zeichnen. */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Redirect(method = "draw", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;getMainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    private RenderTarget handyErweiterung$ziel(Minecraft mc) {
        RenderTarget eigenes = Handy3D.aktivesZiel((GuiRenderer) (Object) this);
        return eigenes != null ? eigenes : mc.getMainRenderTarget();
    }
}
