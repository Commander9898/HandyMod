package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.taschenlampe.Taschenlampe;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Taschenlampe: hebt das Blocklicht im Lichtkegel an (nur beim Zeichnen auf deinem Client). */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererLichtMixin {
    @Inject(method = "getLightColor(Lnet/minecraft/client/renderer/LevelRenderer$BrightnessGetter;Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
            at = @At("RETURN"), cancellable = true)
    private static void handyErweiterung$lampe(LevelRenderer.BrightnessGetter getter, BlockAndTintGetter level, BlockState state, BlockPos pos,
            CallbackInfoReturnable<Integer> cir) {
        if (Taschenlampe.an()) {
            cir.setReturnValue(Taschenlampe.anwenden(cir.getReturnValueI(), pos));
        }
    }
}
