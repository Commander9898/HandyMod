package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.visuals.Kampf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Visuals „Totem Pop“: Ereignis 35 erkennen (läuft am Ende, also im Spiel-Thread). */
@Mixin(ClientPacketListener.class)
public abstract class VisualsTotemMixin {
    @Inject(method = "handleEntityEvent", at = @At("TAIL"))
    private void handyErweiterung$totem(ClientboundEntityEventPacket paket, CallbackInfo ci) {
        if (paket.getEventId() != 35 || Minecraft.getInstance().level == null) {
            return;
        }
        try {
            Entity e = paket.getEntity(Minecraft.getInstance().level);
            if (e != null) {
                Kampf.totem(e);
            }
        } catch (RuntimeException ignored) {
            // nie das Paket stören
        }
    }
}
