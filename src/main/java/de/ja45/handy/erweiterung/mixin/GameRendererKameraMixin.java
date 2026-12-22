package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.kamera.KameraLive;
import de.ja45.handy.erweiterung.kamera.SelbstArm;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nimmt nach dem Zeichnen der Welt (vor allen Anzeigen) das Kamerabild ab. */
@Mixin(GameRenderer.class)
public abstract class GameRendererKameraMixin {
    /** Vor dem Ausrichten der Spielkamera (updateCamera läuft vor renderLevel). */
    @Inject(method = "render", at = @At("HEAD"))
    private void handyErweiterung$vorWelt(DeltaTracker zeit, boolean welt, CallbackInfo ci) {
        KameraLive.vorWelt();
    }

    /** Zoom: dieses eine Bild mit engerem Blickwinkel (die Hand hat ihren eigenen und wird gar nicht gezeichnet). */
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void handyErweiterung$zoom(Camera kamera, float teil, boolean einstellung, CallbackInfoReturnable<Float> cir) {
        if (einstellung) {
            cir.setReturnValue(KameraLive.blickwinkel(cir.getReturnValueF()));
        }
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$ohneHand(float teil, boolean schlaeft, org.joml.Matrix4f projektion, CallbackInfo ci) {
        if (KameraLive.zoomBild()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void handyErweiterung$weltBeginn(DeltaTracker zeit, CallbackInfo ci) {
        SelbstArm.weltBeginn();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void handyErweiterung$nachWelt(DeltaTracker zeit, CallbackInfo ci) {
        SelbstArm.weltEnde();
        KameraLive.nachWelt();
    }
}
