package de.ja45.handy.erweiterung.mixin;

import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * MCEF meldet Chromium beim Ziehen „keine Taste gedrückt“. Schieberegler, Puzzles bei der Anmeldung und Karten bleiben
 * dadurch stehen. Hier kommt die gedrückte linke Taste dazu.
 */
@Pseudo
@Mixin(targets = "net.dimaskama.mcef.impl.MCEFBrowserImpl", remap = false)
public abstract class McefZiehenMixin {
    @Shadow(remap = false)
    private int lastPressedMouseButton;

    @ModifyArg(method = "onMouseMoved", at = @At(value = "INVOKE",
            target = "Ljava/awt/event/MouseEvent;<init>(Ljava/awt/Component;IJIIIIZI)V"), index = 3, remap = false, require = 0)
    private int handyErweiterung$gedrueckteTaste(int tasten) {
        return lastPressedMouseButton == MouseEvent.BUTTON1 ? tasten | InputEvent.BUTTON1_DOWN_MASK : tasten;
    }
}
