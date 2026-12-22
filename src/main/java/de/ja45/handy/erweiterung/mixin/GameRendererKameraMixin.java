package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.kamera.KameraLive;
import de.ja45.handy.erweiterung.kamera.SelbstArm;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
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

    @Shadow
    @Final
    private Camera mainCamera;
    @Shadow
    @Final
    private GlobalSettingsUniform globalSettingsUniform;
    @Shadow
    @Final
    private FogRenderer fogRenderer;
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    public abstract void updateCamera(DeltaTracker zeit);

    @Shadow
    public abstract void renderLevel(DeltaTracker zeit);

    /** Selfie und Zoom: die Welt einmal zusätzlich aus Sicht der Handykamera zeichnen, dann erst das normale Bild. */
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel("
            + "Lnet/minecraft/client/DeltaTracker;)V"))
    private void handyErweiterung$extrabild(DeltaTracker zeit, boolean welt, CallbackInfo ci) {
        if (!KameraLive.extraFaellig()) {
            return;
        }
        Throwable fehler = null;
        KameraLive.extraBeginn();
        try {
            handyErweiterung$ausrichten(zeit);
            renderLevel(zeit);
            fogRenderer.endFrame(); // eigener Nebel-Puffer fürs normale Bild
        } catch (RuntimeException e) {
            fehler = e;
        }
        KameraLive.extraEnde(fehler);
        handyErweiterung$ausrichten(zeit);
    }

    /** Kamera und die davon abhängigen Shader-Werte neu setzen (wie am Anfang von render). */
    @Unique
    private void handyErweiterung$ausrichten(DeltaTracker zeit) {
        updateCamera(zeit);
        globalSettingsUniform.update(minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(), minecraft.options.glintStrength().get(),
                minecraft.level == null ? 0L : minecraft.level.getGameTime(), zeit, minecraft.options.getMenuBackgroundBlurriness(), mainCamera,
                minecraft.options.textureFiltering().get() == TextureFilteringMethod.RGSS);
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

    /** Alles gezeichnet, auch Anzeigen und Inventar: für „Bildschirm teilen“. */
    @Inject(method = "render", at = @At("RETURN"))
    private void handyErweiterung$bildFertig(DeltaTracker zeit, boolean welt, CallbackInfo ci) {
        de.ja45.handy.erweiterung.kamera.AnrufKamera.bildFertig();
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
