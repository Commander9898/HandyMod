package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.messenger.leitung.Gespraech;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Technischer Verlauf des laufenden oder letzten Anrufs, zum Kopieren und Verschicken, wenn etwas nicht gut lief. Ohne Namen
 * und ohne IP-Adressen.
 */
public final class AnrufProtokoll {
    private static Gespraech von;
    private static String kopf = "";
    private static long kopiert;

    private AnrufProtokoll() {
    }

    static void beginnen(Gespraech g, boolean gruppe) {
        MessengerDaten d = Relay.daten();
        von = g;
        kopf = "HandyMod-Anruf-Protokoll\n"
                + DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").format(LocalDateTime.now())
                + ", HandyMod " + FabricLoader.getInstance().getModContainer("handymod").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?")
                + ", Server-Protokoll " + Relay.serverProtokoll() + ", " + (gruppe ? "Gruppenanruf" : "Einzelanruf") + "\n"
                + "Qualität " + new String[] {"Sparen", "Auto", "Scharf"}[Math.max(0, Math.min(2, d.videoQualitaet))]
                + ", direkte Verbindung " + (d.anrufDirekt ? "an" : "aus")
                + ", Datenbremse " + Relay.datenStufe() + " (" + Relay.datenProzent() + " %)\n"
                + System.getProperty("os.name") + ", " + Runtime.getRuntime().availableProcessors() + " Kerne, Fenster "
                + Minecraft.getInstance().getWindow().getWidth() + "x" + Minecraft.getInstance().getWindow().getHeight()
                + (FabricLoader.getInstance().isModLoaded("iris") ? ", Iris" : "")
                + (FabricLoader.getInstance().isModLoaded("sodium") ? ", Sodium" : "") + "\n\n";
    }

    /** Gibt es etwas zu kopieren? */
    public static boolean da() {
        return von != null;
    }

    public static String text() {
        return von == null ? "" : kopf + von.protokoll().text();
    }

    public static void kopieren() {
        if (von != null) {
            Minecraft.getInstance().keyboardHandler.setClipboard(text());
            kopiert = System.currentTimeMillis();
        }
    }

    /** Beschriftung des Knopfs; kurz nach dem Tippen „Kopiert“. */
    static String knopf() {
        return System.currentTimeMillis() - kopiert < 2000 ? "Kopiert" : "Protokoll kopieren";
    }
}
