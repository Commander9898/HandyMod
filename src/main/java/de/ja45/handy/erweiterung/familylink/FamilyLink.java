package de.ja45.handy.erweiterung.familylink;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.networking.MinecraftTransport;
import de.ja45.handy.erweiterung.storage.FamilyLinkDaten;
import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Verbindet den Minecraft-unabhängigen {@link FamilyLinkDienst} mit dem Spiel. */
public final class FamilyLink {
    public static final String APP_ID = "familylink";

    private static JsonDatei<FamilyLinkDaten> datei;
    private static FamilyLinkDaten daten;
    private static FamilyLinkDienst dienst;
    private static int takt;

    private FamilyLink() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("familylink.json"), FamilyLinkDaten.class, FamilyLinkDaten::new);
        daten = datei.laden().pruefen();
        // Family Link läuft über den Messenger-Server (HandyMod-Relay), nicht mehr über /msg
        de.ja45.handy.erweiterung.networking.RelayTransport transport = new de.ja45.handy.erweiterung.networking.RelayTransport();
        dienst = new FamilyLinkDienst(transport, System::currentTimeMillis, daten, FamilyLink::speichern, FamilyLink::zeigen);
        // Bis der AppStore geladen ist, gilt: nicht installiert = nicht aktiv.
        dienst.setAktiv(false);

        ClientTickEvents.END_CLIENT_TICK.register(FamilyLink::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> dienst.beimBetreten());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> dienst.beimVerlassen());
    }

    public static FamilyLinkDienst dienst() {
        return dienst;
    }

    public static boolean bereit() {
        return dienst != null;
    }

    public static boolean installiert() {
        return ErweiterungsApps.installationen() != null && ErweiterungsApps.installationen().installiert(APP_ID);
    }

    /** Vom Chat-Filter aufgerufen. true = Nachricht verstecken. */
    public static boolean verarbeiten(String text, String bestaetigterAbsender) {
        if (dienst == null) {
            return false;
        }
        return dienst.verarbeiten(text, bestaetigterAbsender);
    }

    public static void speichern() {
        if (datei != null && daten != null) {
            datei.speichern(daten);
        }
    }

    private static void tick(Minecraft mc) {
        if (dienst == null) {
            return;
        }
        dienst.tick();
        if (++takt % 40 == 0 && mc.getConnection() != null) {
            uuidsAktualisieren();
        }
    }

    /** Merkt sich die UUID verbundener Personen, sobald sie online gesehen werden (für Profilbild/Farbe). */
    private static void uuidsAktualisieren() {
        boolean geaendert = false;
        for (Verbindung v : dienst.verbindungen()) {
            PlayerInfo info = MinecraftTransport.info(v.name);
            if (info != null) {
                String id = info.getProfile().id().toString();
                if (!id.equals(v.uuid)) {
                    v.uuid = id;
                    geaendert = true;
                }
                String echterName = info.getProfile().name();
                if (echterName != null && !echterName.equals(v.name) && echterName.equalsIgnoreCase(v.name)) {
                    v.name = echterName;
                    geaendert = true;
                }
            }
        }
        if (geaendert) {
            speichern();
        }
    }

    /** UUID einer Verbindung, oder eine stabile Ersatz-UUID aus dem Namen. */
    public static UUID uuidVon(Verbindung v) {
        if (v.uuid != null) {
            try {
                return UUID.fromString(v.uuid);
            } catch (IllegalArgumentException ignored) {
                // fällt auf Ersatz zurück
            }
        }
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + v.name).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** Zeigt einen Hinweis lokal im eigenen Chat (nur für dich sichtbar). */
    public static void zeigen(Hinweis h) {
        de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Family Link", "app_familylink", "Family Link", h.text(),
                () -> de.ja45.handy.erweiterung.integration.HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.familylink.ui.FamilyLinkSeite()));
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            HandyErweiterung.LOG.info("[Family Link] {}", h.text());
            return;
        }
        ChatFormatting farbe = switch (h.art()) {
            case ERFOLG -> ChatFormatting.GREEN;
            case WARNUNG -> ChatFormatting.GOLD;
            case FEHLER -> ChatFormatting.RED;
            default -> ChatFormatting.WHITE;
        };
        mc.player.displayClientMessage(praefix().append(Component.literal(h.text()).withStyle(farbe)), false);
    }

    public static MutableComponent praefix() {
        return Component.literal("[Family Link] ").withStyle(ChatFormatting.AQUA);
    }
}
