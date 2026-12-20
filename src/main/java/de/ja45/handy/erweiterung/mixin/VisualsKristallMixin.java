package de.ja45.handy.erweiterung.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Visuals „End-Kristall“: Größe und Drehtempo. */
@Mixin(EndCrystalRenderer.class)
public abstract class VisualsKristallMixin {
    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("HEAD"))
    private void handyErweiterung$kristallGross(EndCrystalRenderState z, PoseStack pose, SubmitNodeCollector s, CameraRenderState k,
            CallbackInfo ci) {
        pose.pushPose();
        Modul m = Visuals.modul("endkristall");
        if (m.an()) {
            float g = m.f("groesse");
            pose.scale(g, g, g);
        }
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("RETURN"))
    private void handyErweiterung$kristallZurueck(EndCrystalRenderState z, PoseStack pose, SubmitNodeCollector s, CameraRenderState k,
            CallbackInfo ci) {
        pose.popPose();
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;F)V",
            at = @At("RETURN"))
    private void handyErweiterung$kristallDreh(EndCrystal e, EndCrystalRenderState z, float pt, CallbackInfo ci) {
        Modul m = Visuals.modul("endkristall");
        if (m.an()) {
            z.ageInTicks *= m.f("tempo");
        }
    }
}
