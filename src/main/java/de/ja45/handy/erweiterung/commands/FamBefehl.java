package de.ja45.handy.erweiterung.commands;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import de.ja45.handy.erweiterung.familylink.Einladung;
import de.ja45.handy.erweiterung.familylink.FamilyLink;
import de.ja45.handy.erweiterung.familylink.FamilyLinkDienst;
import de.ja45.handy.erweiterung.familylink.Rolle;
import de.ja45.handy.erweiterung.familylink.Verbindung;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.permissions.Sperrmaske;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/**
 * Client-Befehl /fam (läuft nur auf deinem Client, der Server sieht ihn nicht).
 *
 * <pre>
 * /fam                          Einladungscode erstellen
 * /fam beitreten &lt;Spieler&gt; &lt;Code&gt; Mit einem Code beitreten (= Zustimmung)
 * /fam liste                    Alle Verbindungen
 * /fam status                   Was ist bei MIR gerade gesperrt?
 * /fam pause [Spieler]          Einschränkungen pausieren
 * /fam weiter [Spieler]         Einschränkungen wieder befolgen
 * /fam trennen &lt;Spieler&gt;        Verbindung beenden
 * /fam befehl &lt;msg|tell|w…&gt;     Befehl für private Nachrichten festlegen
 * /fam app | /fam appstore      App auf dem Handy öffnen
 * </pre>
 */
public final class FamBefehl {
    private FamBefehl() {
    }

    private static final SuggestionProvider<FabricClientCommandSource> SPIELER = (ctx, b) -> {
        var c = Minecraft.getInstance().getConnection();
        String ich = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getGameProfile().name() : "";
        if (c != null) {
            for (PlayerInfo p : c.getOnlinePlayers()) {
                String n = p.getProfile().name();
                if (n != null && !n.equalsIgnoreCase(ich) && n.toLowerCase().startsWith(b.getRemaining().toLowerCase())) {
                    b.suggest(n);
                }
            }
        }
        return b.buildFuture();
    };

    private static final SuggestionProvider<FabricClientCommandSource> VERBUNDENE = (ctx, b) -> {
        if (FamilyLink.bereit()) {
            for (Verbindung v : FamilyLink.dienst().verbindungen()) {
                if (v.name.toLowerCase().startsWith(b.getRemaining().toLowerCase())) {
                    b.suggest(v.name);
                }
            }
        }
        return b.buildFuture();
    };

    private static final SuggestionProvider<FabricClientCommandSource> FLUESTERN = (ctx, b) -> {
        for (String s : List.of("msg", "tell", "w", "whisper", "m", "minecraft:msg")) {
            if (s.startsWith(b.getRemaining())) {
                b.suggest(s);
            }
        }
        return b.buildFuture();
    };

    public static void registrieren() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> registrieren(dispatcher));
    }

    private static void registrieren(CommandDispatcher<FabricClientCommandSource> d) {
        d.register(literal("fam")
                .executes(FamBefehl::einladen)
                .then(literal("beitreten").then(argument("spieler", StringArgumentType.word()).suggests(SPIELER)
                        .then(argument("code", StringArgumentType.word()).executes(FamBefehl::beitreten))))
                .then(literal("join").then(argument("spieler", StringArgumentType.word()).suggests(SPIELER)
                        .then(argument("code", StringArgumentType.word()).executes(FamBefehl::beitreten))))
                .then(literal("liste").executes(FamBefehl::liste))
                .then(literal("status").executes(FamBefehl::status))
                .then(literal("pause").executes(c -> pause(c, null, true))
                        .then(argument("spieler", StringArgumentType.word()).suggests(VERBUNDENE)
                                .executes(c -> pause(c, StringArgumentType.getString(c, "spieler"), true))))
                .then(literal("weiter").executes(c -> pause(c, null, false))
                        .then(argument("spieler", StringArgumentType.word()).suggests(VERBUNDENE)
                                .executes(c -> pause(c, StringArgumentType.getString(c, "spieler"), false))))
                .then(literal("trennen").then(argument("spieler", StringArgumentType.word()).suggests(VERBUNDENE)
                        .executes(FamBefehl::trennen)))
                .then(literal("befehl").then(argument("befehl", StringArgumentType.word()).suggests(FLUESTERN)
                        .executes(FamBefehl::befehl)))
                .then(literal("sync").executes(FamBefehl::sync))
                .then(literal("app").executes(c -> app(c, FamilyLink.APP_ID)))
                .then(literal("appstore").executes(c -> app(c, ErweiterungsApps.APPSTORE_ID)))
                .then(literal("hilfe").executes(FamBefehl::hilfe)));
    }

    private static FamilyLinkDienst dienst() {
        return FamilyLink.dienst();
    }

    private static boolean installiertOderMelden(FabricClientCommandSource src) {
        if (FamilyLink.installiert()) {
            return true;
        }
        src.sendFeedback(FamilyLink.praefix().append(Component.literal("Family Link ist nicht installiert. Öffne den ")
                .withStyle(ChatFormatting.RED)).append(Component.literal("[AppStore]")
                .withStyle(s -> s.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent.RunCommand("/fam appstore")))));
        return false;
    }

    private static int einladen(CommandContext<FabricClientCommandSource> c) {
        FabricClientCommandSource src = c.getSource();
        if (!installiertOderMelden(src)) {
            return 0;
        }
        Einladung e;
        try {
            e = dienst().einladungErstellen();
        } catch (IllegalStateException ex) {
            src.sendError(Component.literal(ex.getMessage()));
            return 0;
        }
        // Nur der Code, sonst nichts. Klick kopiert ihn.
        src.sendFeedback(Component.literal(e.code()).withStyle(s -> s.withColor(ChatFormatting.GOLD).withBold(true)
                .withClickEvent(new ClickEvent.CopyToClipboard(e.code()))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Klicken zum Kopieren")))));
        return 1;
    }

    private static int beitreten(CommandContext<FabricClientCommandSource> c) {
        FabricClientCommandSource src = c.getSource();
        if (!installiertOderMelden(src)) {
            return 0;
        }
        String name = StringArgumentType.getString(c, "spieler");
        String code = StringArgumentType.getString(c, "code");
        String fehler = dienst().beitreten(name, code);
        if (fehler != null) {
            src.sendError(Component.literal(fehler));
            return 0;
        }
        src.sendFeedback(FamilyLink.praefix().append(Component.literal("Anfrage an " + name + " gesendet … ("
                + "mit dem Code stimmst du zu, dass " + name + " deine Berechtigungen einstellen darf)").withStyle(ChatFormatting.GRAY)));
        return 1;
    }

    private static int liste(CommandContext<FabricClientCommandSource> c) {
        FabricClientCommandSource src = c.getSource();
        List<Verbindung> alle = dienst().verbindungen();
        if (alle.isEmpty()) {
            src.sendFeedback(FamilyLink.praefix().append(Component.literal("Keine Verbindungen. Erstelle mit /fam einen Code.")));
            return 1;
        }
        src.sendFeedback(FamilyLink.praefix().append(Component.literal(alle.size() + " Verbindung(en):")));
        for (Verbindung v : alle) {
            boolean on = dienst().istOnline(v.name);
            String rolle = v.istVerwalter() ? "du verwaltest" : "verwaltet dich";
            String zustand = v.beendet ? "beendet" : v.pausiert ? "pausiert" : (v.istVerwalter() && !v.synchronisiert()) ? "wird abgeglichen" : "aktiv";
            src.sendFeedback(Component.literal("  " + (on ? "● " : "○ ")).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)
                    .append(Component.literal(v.name).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" – " + rolle + ", " + zustand + ", gesperrt: " + Sperrmaske.beschreiben(v.gesperrt))
                            .withStyle(ChatFormatting.GRAY)));
        }
        return 1;
    }

    private static int status(CommandContext<FabricClientCommandSource> c) {
        FabricClientCommandSource src = c.getSource();
        List<Verbindung> v = dienst().verwalter();
        if (v.isEmpty()) {
            src.sendFeedback(FamilyLink.praefix().append(Component.literal("Niemand verwaltet dich. Nichts ist gesperrt.")));
            return 1;
        }
        if (!FamilyLink.installiert()) {
            src.sendFeedback(FamilyLink.praefix().append(Component.literal("Family Link ist nicht installiert – nichts ist gesperrt.")));
        }
        for (Verbindung x : v) {
            String z = x.beendet ? " (beendet)" : x.pausiert ? " (pausiert – gilt nicht)" : "";
            src.sendFeedback(FamilyLink.praefix().append(Component.literal(x.name + " sperrt: " + Sperrmaske.beschreiben(x.gesperrt) + z)));
        }
        src.sendFeedback(Component.literal("  Wirksam gesperrt: " + Sperrmaske.beschreiben(dienst().wirksameSperren())
                + "  ·  /fam pause hebt alles sofort auf").withStyle(ChatFormatting.GRAY));
        return 1;
    }

    private static int pause(CommandContext<FabricClientCommandSource> c, String name, boolean pause) {
        FabricClientCommandSource src = c.getSource();
        if (name == null) {
            int n = dienst().allePausieren(pause);
            src.sendFeedback(FamilyLink.praefix().append(Component.literal(pause
                    ? (n > 0 ? "Alle Einschränkungen pausiert." : "Es gab nichts zu pausieren.")
                    : (n > 0 ? "Einschränkungen werden wieder befolgt." : "Es war nichts pausiert."))));
            return 1;
        }
        if (!dienst().pausieren(name, pause)) {
            src.sendError(Component.literal(name + " verwaltet dich nicht."));
            return 0;
        }
        src.sendFeedback(FamilyLink.praefix().append(Component.literal(pause
                ? "Einschränkungen von " + name + " pausiert." : "Einschränkungen von " + name + " gelten wieder.")));
        return 1;
    }

    private static int trennen(CommandContext<FabricClientCommandSource> c) {
        FabricClientCommandSource src = c.getSource();
        String name = StringArgumentType.getString(c, "spieler");
        boolean ok = false;
        for (Rolle r : Rolle.values()) {
            Optional<Verbindung> v = dienst().finden(name, r);
            if (v.isPresent()) {
                ok |= dienst().trennen(name, r);
            }
        }
        if (!ok) {
            src.sendError(Component.literal("Keine Verbindung mit " + name + "."));
            return 0;
        }
        src.sendFeedback(FamilyLink.praefix().append(Component.literal("Verbindung mit " + name + " beendet.")));
        return 1;
    }

    private static int befehl(CommandContext<FabricClientCommandSource> c) {
        FabricClientCommandSource src = c.getSource();
        try {
            dienst().flusterBefehlSetzen(StringArgumentType.getString(c, "befehl"));
        } catch (IllegalArgumentException e) {
            src.sendError(Component.literal(e.getMessage()));
            return 0;
        }
        src.sendFeedback(FamilyLink.praefix().append(Component.literal("Private Nachrichten werden jetzt mit /"
                + dienst().daten().flusterBefehl + " verschickt.")));
        return 1;
    }

    private static int sync(CommandContext<FabricClientCommandSource> c) {
        dienst().synchronisieren();
        c.getSource().sendFeedback(FamilyLink.praefix().append(Component.literal("Abgleich angestoßen.")));
        return 1;
    }

    private static int app(CommandContext<FabricClientCommandSource> c, String id) {
        if (!FamilyLink.APP_ID.equals(id) || FamilyLink.installiert()) {
            Minecraft.getInstance().execute(() -> ErweiterungsApps.oeffnen(id));
            return 1;
        }
        installiertOderMelden(c.getSource());
        return 0;
    }

    private static int hilfe(CommandContext<FabricClientCommandSource> c) {
        FabricClientCommandSource src = c.getSource();
        String[][] zeilen = {
                {"/fam", "Einladungscode erstellen"},
                {"/fam beitreten <Spieler> <Code>", "mit Code beitreten"},
                {"/fam liste", "alle Verbindungen"},
                {"/fam status", "was ist bei dir gesperrt?"},
                {"/fam pause [Spieler]", "Einschränkungen pausieren"},
                {"/fam weiter [Spieler]", "wieder befolgen"},
                {"/fam trennen <Spieler>", "Verbindung beenden"},
                {"/fam befehl <msg|tell|w>", "Befehl für private Nachrichten"},
                {"/fam app · /fam appstore", "auf dem Handy öffnen"}};
        src.sendFeedback(FamilyLink.praefix().append(Component.literal("Befehle:")));
        for (String[] z : zeilen) {
            src.sendFeedback(Component.literal("  " + z[0]).withStyle(ChatFormatting.WHITE)
                    .append(Component.literal(" – " + z[1]).withStyle(ChatFormatting.GRAY)));
        }
        return 1;
    }
}
