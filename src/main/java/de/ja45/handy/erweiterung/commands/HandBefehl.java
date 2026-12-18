package de.ja45.handy.erweiterung.commands;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import de.ja45.handy.erweiterung.hand.HandHalter;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** /handyhand [an|aus] – Hand am Handy ein- oder ausblenden (nur auf deinem Client). */
public final class HandBefehl {
    private HandBefehl() {
    }

    public static void registrieren() {
        ClientCommandRegistrationCallback.EVENT.register((d, r) -> d.register(literal("handyhand")
                .executes(c -> setzen(c.getSource(), !HandHalter.an()))
                .then(literal("an").executes(c -> setzen(c.getSource(), true)))
                .then(literal("aus").executes(c -> setzen(c.getSource(), false)))));
    }

    private static int setzen(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource q, boolean an) {
        HandHalter.setzen(an);
        q.sendFeedback(Component.literal(an ? "Hand am Handy: an" : "Hand am Handy: aus").withStyle(ChatFormatting.GRAY));
        return 1;
    }
}
