package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.permissions.Berechtigung;
import de.ja45.handy.erweiterung.permissions.Durchsetzung;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blockiert gesperrte Aktionen bevor das Paket an den Server geht (nur eigener Client). */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$startDestroy(BlockPos pos, Direction dir, CallbackInfoReturnable<Boolean> cir) {
        if (!Durchsetzung.pruefen(Berechtigung.ABBAUEN)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$continueDestroy(BlockPos pos, Direction dir, CallbackInfoReturnable<Boolean> cir) {
        if (!Durchsetzung.erlaubt(Berechtigung.ABBAUEN)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$useItemOn(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
                                            CallbackInfoReturnable<InteractionResult> cir) {
        Berechtigung noetig = Durchsetzung.rechtsklickAufBlock(player.level(), hit.getBlockPos(),
                player.getItemInHand(hand), player.isSecondaryUseActive());
        if (noetig != null && !Durchsetzung.pruefen(noetig)) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$useItem(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (Durchsetzung.istEssbar(player.getItemInHand(hand)) && !Durchsetzung.pruefen(Berechtigung.ESSEN)) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$attack(Player player, Entity target, CallbackInfo ci) {
        if (!Durchsetzung.pruefen(Berechtigung.KAEMPFEN)) {
            ci.cancel();
            return;
        }
        // Visuals: Treffer-Effekte; Schläge auf den lokalen Trainings-Dummy gehen nicht an den Server.
        try {
            if (de.ja45.handy.erweiterung.visuals.Kampf.angriff(player, target)) {
                ci.cancel();
            }
        } catch (RuntimeException ignored) {
            // Effekte dürfen den Angriff nie verhindern
        }
    }

    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$interact(Player player, Entity target, InteractionHand hand,
                                           CallbackInfoReturnable<InteractionResult> cir) {
        if (!Durchsetzung.pruefen(Berechtigung.INTERAGIEREN)) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @Inject(method = "interactAt", at = @At("HEAD"), cancellable = true)
    private void handyErweiterung$interactAt(Player player, Entity target, EntityHitResult hit, InteractionHand hand,
                                             CallbackInfoReturnable<InteractionResult> cir) {
        if (!Durchsetzung.erlaubt(Berechtigung.INTERAGIEREN)) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}
