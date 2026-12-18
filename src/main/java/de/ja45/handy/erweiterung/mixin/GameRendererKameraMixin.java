package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.kamera.KameraLive;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nimmt nach dem Zeichnen der Welt (vor allen Anzeigen) das Kamerabild ab. */
@Mixin(GameRenderer.class)
public abstract class GameRendererKameraMixin {
    /** Vor dem Ausrichten der Spielkamera (updateCamera läuft vor renderLevel). */
    @Inject(method = "render", at = @At("HEAD"))
    private void handyErweiterung$vorWelt(DeltaTracker zeit, boolean welt, CallbackInfo ci) {
        KameraLive.vorWelt();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void handyErweiterung$nachWelt(DeltaTracker zeit, CallbackInfo ci) {
        KameraLive.nachWelt();
    }
}
