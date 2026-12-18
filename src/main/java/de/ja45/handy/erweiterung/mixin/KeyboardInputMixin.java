package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.permissions.Berechtigung;
import de.ja45.handy.erweiterung.permissions.Durchsetzung;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nimmt die Sprinttaste weg, wenn "Rennen" gesperrt ist. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
    @Inject(method = "tick", at = @At("TAIL"))
    private void handyErweiterung$keinSprint(CallbackInfo ci) {
        Input i = this.keyPresses;
        if (i.sprint() && !Durchsetzung.erlaubt(Berechtigung.RENNEN)) {
            this.keyPresses = new Input(i.forward(), i.backward(), i.left(), i.right(), i.jump(), i.shift(), false);
        }
    }
}
