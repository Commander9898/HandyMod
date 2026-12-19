package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.werkzeuge.serverinfo.ServerInfo;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Merkt sich die Spielzeit aus dem Zeitpaket des Servers (für die TPS-Schätzung der Server-Info). */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerZeitMixin {
    @Inject(method = "handleSetTime", at = @At("TAIL"))
    private void handyErweiterung$zeit(ClientboundSetTimePacket paket, CallbackInfo ci) {
        ServerInfo.zeitPaket(paket.gameTime());
    }
}
