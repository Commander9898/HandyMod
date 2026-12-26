package de.ja45.handy.erweiterung;

import com.mojang.blaze3d.platform.InputConstants;
import de.ja45.handy.erweiterung.commands.FamBefehl;
import de.ja45.handy.erweiterung.familylink.FamilyLink;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.networking.ChatEmpfang;
import de.ja45.handy.erweiterung.permissions.StatusAnzeige;
import de.ja45.handy.erweiterung.spiele.Bestwerte;
import de.ja45.handy.erweiterung.spiele.blockblast.BlockBlast;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Einstiegspunkt der HandyMod-Erweiterung (AppStore + Family Link).
 * Reine Client-Mod: nichts auf dem Server installieren.
 */
public final class HandyErweiterung implements ClientModInitializer {
    public static final String ID = "handymod_erweiterung";
    public static final Logger LOG = LoggerFactory.getLogger("HandyErweiterung");

    private static KeyMapping tasteAppStore;
    private static KeyMapping.Category tastenKategorie;

    @Override
    public void onInitializeClient() {
        Path ordner = FabricLoader.getInstance().getConfigDir().resolve("handymod-erweiterung");
        boolean schonBenutzt = Files.exists(ordner.resolve("apps.json"));
        try {
            Files.createDirectories(ordner);
        } catch (IOException e) {
            LOG.error("[HandyErweiterung] Konnte {} nicht anlegen", ordner, e);
        }

        FamilyLink.initialisieren(ordner);
        BlockBlast.initialisieren(ordner);
        Bestwerte.initialisieren(ordner);
        de.ja45.handy.erweiterung.hand.HandHalter.initialisieren(ordner);
        de.ja45.handy.erweiterung.hand.HandyInHand.registrieren();
        de.ja45.handy.erweiterung.webapp.WebApps.initialisieren(ordner); // vor dem Handy, damit das kleine Fenster darunter liegt
        handyUnterDenChat();
        de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr.initialisieren(ordner);
        de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.initialisieren(ordner);
        de.ja45.handy.erweiterung.messenger.Relay.initialisieren(ordner);
        de.ja45.handy.erweiterung.werkzeuge.bauliste.Bauliste.initialisieren(ordner);
        de.ja45.handy.erweiterung.werkzeuge.tod.Tode.initialisieren(ordner);
        de.ja45.handy.erweiterung.werkzeuge.notizen.Notizen.initialisieren(ordner);
        de.ja45.handy.erweiterung.spass.Spass.initialisieren(ordner);
        de.ja45.handy.erweiterung.browser.Browser.initialisieren(ordner);
        de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler.initialisieren(ordner);
        de.ja45.handy.erweiterung.visuals.VisualsStart.starten(ordner);
        de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.initialisieren(ordner);
        de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.starten(ordner);
        de.ja45.handy.erweiterung.messenger.SchirmGross.registrieren(); // unter den Mitteilungen
        de.ja45.handy.erweiterung.mitteilungen.HudPopups.registrieren();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((h, s, c) ->
                de.ja45.handy.erweiterung.werkzeuge.serverinfo.ServerInfo.beigetreten());
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, c) ->
                de.ja45.handy.erweiterung.werkzeuge.serverinfo.ServerInfo.verlassen());
        de.ja45.handy.erweiterung.spotify.Spotify.starten();
        de.ja45.handy.erweiterung.ui.NeueStartSeite.initialisieren(ordner);
        de.ja45.handy.erweiterung.werkzeuge.karte.Karte.initialisieren(ordner);
        de.ja45.handy.erweiterung.werkzeuge.karte.ZielAnzeige.registrieren();
        de.ja45.handy.erweiterung.spiele.zwei048.Seite2048.initialisieren(ordner);
        HandyIntegration.startbildschirmVerbinden();
        ErweiterungsApps.initialisieren(ordner);
        ChatEmpfang.registrieren();
        FamBefehl.registrieren();
        de.ja45.handy.erweiterung.commands.HandBefehl.registrieren();
        de.ja45.handy.erweiterung.hand.InventarHandy.registrieren();
        de.ja45.handy.erweiterung.ui.TastenSpiel.registrieren();
        de.ja45.handy.erweiterung.commands.UpdateBefehl.registrieren();
        de.ja45.handy.erweiterung.update.AutoUpdate.initialisieren(ordner);
        de.ja45.handy.erweiterung.update.Neuigkeiten.initialisieren(schonBenutzt);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            de.ja45.handy.erweiterung.musik.Musik.tick();
            de.ja45.handy.erweiterung.taschenlampe.Taschenlampe.tick();
            de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr.tick();
            de.ja45.handy.erweiterung.messenger.Relay.tick();
            de.ja45.handy.erweiterung.messenger.Anrufe.tick();
            de.ja45.handy.erweiterung.messenger.Flammen.tick();
            de.ja45.handy.erweiterung.messenger.GruppenAnruf.tick();
            de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.tick();
            de.ja45.handy.erweiterung.messenger.SchirmGross.tick();
            de.ja45.handy.erweiterung.messenger.Sprachnachrichten.tick();
            de.ja45.handy.erweiterung.messenger.ton.MikrofonTest.tick();
            de.ja45.handy.erweiterung.werkzeuge.tod.Tode.tick();
            de.ja45.handy.erweiterung.werkzeuge.serverinfo.ServerInfo.tick();
            de.ja45.handy.erweiterung.spass.Spass.tick();
            de.ja45.handy.erweiterung.visuals.VisualsStart.tick();
            de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.tick();
            de.ja45.handy.erweiterung.browser.Browser.tick();
            de.ja45.handy.erweiterung.tiktok.TikTok.tick();
            de.ja45.handy.erweiterung.webapp.WebApps.tick();
            de.ja45.handy.erweiterung.update.AutoUpdate.tick();
            de.ja45.handy.erweiterung.update.Neuigkeiten.tick();
            de.ja45.handy.erweiterung.werkzeuge.karte.ZielAnzeige.tick();
            nachrichtenVerbinden();
        });
        StatusAnzeige.registrieren();

        KeyMapping.Category kategorie = tastenKategorie();
        tasteAppStore = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.handymod_erweiterung.appstore",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, kategorie));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (tasteAppStore.consumeClick()) {
                if (mc.player != null) {
                    ErweiterungsApps.oeffnen(ErweiterungsApps.APPSTORE_ID);
                }
            }
        });

        LOG.info("[HandyErweiterung] {} geladen – AppStore, Family Link und Spiele bereit", version());
    }

    /** Eigener Abschnitt in den Tasteneinstellungen; darf nur einmal angemeldet werden. */
    public static KeyMapping.Category tastenKategorie() {
        if (tastenKategorie == null) {
            tastenKategorie = KeyMapping.Category.register(id("erweiterung"));
        }
        return tastenKategorie;
    }

    public static Identifier id(String pfad) {
        return Identifier.fromNamespaceAndPath(ID, pfad);
    }

    public static String version() {
        // Eigenständig: Version dieser Mod. In die HandyMod eingebaut: Version der HandyMod.
        FabricLoader l = FabricLoader.getInstance();
        return l.getModContainer(ID).or(() -> l.getModContainer("handymod"))
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("dev");
    }

    private static boolean nachrichtenVerbunden;

    /** Nachrichten aus HandyMod auch in die Mitteilungszentrale (sobald HandyMod bereit ist). */
    private static void nachrichtenVerbinden() {
        if (nachrichtenVerbunden || de.ja45.handy.mod.HandyMod.zustand() == null) {
            return;
        }
        nachrichtenVerbunden = true;
        de.ja45.handy.mod.HandyMod.zustand().beiBenachrichtigung(n -> net.minecraft.client.Minecraft.getInstance().execute(() ->
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Nachrichten", "app_nachrichten", n.name(), n.vorschau(),
                        () -> de.ja45.handy.erweiterung.integration.HandyIntegration.oeffnen(new de.ja45.handy.mod.ui.seiten.ChatSeite(n.chat())))));
    }

    /**
     * Die HandyMod hängt das Handy als letzte HUD-Ebene an, also über den Chat: Arm und Handy verdeckten Chat-Nachrichten
     * („Hallo, ga…richt“). Wie ein Gegenstand in der Hand liegt es jetzt unter Chat, Spielerliste und Untertiteln.
     */
    private static void handyUnterDenChat() {
        // Erst, wenn alle Mods geladen sind: Die Reihenfolge der Start-Einträge ist nicht fest.
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            var id = de.ja45.handy.mod.HandyMod.id("handy");
            try {
                net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.removeElement(id);
            } catch (IllegalArgumentException e) {
                LOG.warn("[HandyErweiterung] Handy-Ebene nicht gefunden, bleibt über dem Chat");
                return;
            }
            // Fabric merkt sich entfernte Namen, darum unter eigenem Namen neu einhängen
            net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.attachElementBefore(
                    net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.CHAT,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("handymod_erweiterung", "handy"),
                    (g, t) -> de.ja45.handy.mod.HandyMod.anzeige().zeichnenHud(g, t));
        });
    }
}
