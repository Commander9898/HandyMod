package de.ja45.handy.erweiterung.networking;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * Überträgt Family-Link-Nachrichten als private Nachricht über den ganz normalen Minecraft-Server.
 * Es wird nichts auf dem Server installiert – der Server leitet nur die /msg weiter.
 */
public final class MinecraftTransport implements Transport {
    private final Supplier<String> flusterBefehl;

    public MinecraftTransport(Supplier<String> flusterBefehl) {
        this.flusterBefehl = flusterBefehl;
    }

    @Override
    public String meinName() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            return null;
        }
        return mc.player.getGameProfile().name();
    }

    @Override
    public boolean istOnline(String name) {
        PlayerInfo info = info(name);
        return info != null;
    }

    @Override
    public boolean senden(String empfaenger, String zeile) {
        ClientPacketListener c = Minecraft.getInstance().getConnection();
        if (c == null || !Protokoll.gueltigerName(empfaenger)) {
            return false;
        }
        String befehl = flusterBefehl.get() + " " + empfaenger + " " + zeile;
        if (befehl.length() > 256) {
            return false;
        }
        c.sendCommand(befehl);
        return true;
    }

    /** Tab-Listen-Eintrag eines Spielers (Groß-/Kleinschreibung egal) oder null. */
    public static PlayerInfo info(String name) {
        ClientPacketListener c = Minecraft.getInstance().getConnection();
        if (c == null || name == null) {
            return null;
        }
        return c.getPlayerInfoIgnoreCase(name);
    }
}
