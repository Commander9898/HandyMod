package de.ja45.handy.erweiterung.commands;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import de.ja45.handy.erweiterung.update.AutoUpdate;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** /handyupdate [an|aus|jetzt] */
public final class UpdateBefehl {
    private UpdateBefehl() {
    }

    public static void registrieren() {
        ClientCommandRegistrationCallback.EVENT.register((d, r) -> d.register(literal("handyupdate")
                .executes(c -> {
                    c.getSource().sendFeedback(Component.literal(AutoUpdate.beschreibung()).withStyle(ChatFormatting.GRAY));
                    return 1;
                })
                .then(literal("an").executes(c -> {
                    AutoUpdate.setzen(true);
                    c.getSource().sendFeedback(Component.literal("Auto-Update: an").withStyle(ChatFormatting.GRAY));
                    return 1;
                }))
                .then(literal("aus").executes(c -> {
                    AutoUpdate.setzen(false);
                    c.getSource().sendFeedback(Component.literal("Auto-Update: aus").withStyle(ChatFormatting.GRAY));
                    return 1;
                }))
                .then(literal("jetzt").executes(c -> {
                    AutoUpdate.pruefen(true);
                    c.getSource().sendFeedback(Component.literal("Suche nach Updates …").withStyle(ChatFormatting.GRAY));
                    return 1;
                }))));
    }
}
