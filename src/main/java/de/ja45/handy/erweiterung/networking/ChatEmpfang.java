package de.ja45.handy.erweiterung.networking;

import de.ja45.handy.erweiterung.familylink.FamilyLink;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;

/**
 * Fängt eingehende Family-Link-Nachrichten ab, bevor sie im Chat erscheinen.
 *
 * <ul>
 *   <li>Vanilla-Server: /msg kommt als signierte Spielernachricht (ALLOW_CHAT). Der Absender ist
 *       vom Server bestätigt und wird zusätzlich geprüft.</li>
 *   <li>Paper/Spigot/Essentials: /msg kommt meist als Systemnachricht (ALLOW_GAME), z. B. "[Anna -&gt; mir] …".</li>
 * </ul>
 * Normale Spieler ohne Mod bekommen nie Family-Link-Nachrichten, weil nur verbundene Personen
 * angeschrieben werden.
 */
public final class ChatEmpfang {
    private ChatEmpfang() {
    }

    public static void registrieren() {
        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signed, sender, params, receptionTimestamp) -> {
            String text = textVon(message, signed);
            if (!Protokoll.siehtAusWieFamilyLink(text)) {
                return true;
            }
            String bestaetigt = sender != null ? sender.name() : null;
            return !FamilyLink.verarbeiten(text, bestaetigt);
        });
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (overlay) {
                return true;
            }
            String text = message.getString();
            if (!Protokoll.siehtAusWieFamilyLink(text)) {
                return true;
            }
            return !FamilyLink.verarbeiten(text, null);
        });
    }

    private static String textVon(Component message, PlayerChatMessage signed) {
        if (signed != null) {
            String inhalt = signed.signedContent();
            if (Protokoll.siehtAusWieFamilyLink(inhalt)) {
                return inhalt;
            }
        }
        return message.getString();
    }
}
