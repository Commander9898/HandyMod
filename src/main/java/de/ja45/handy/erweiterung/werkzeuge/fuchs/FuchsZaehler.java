package de.ja45.handy.erweiterung.werkzeuge.fuchs;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

/**
 * Fuchs-Zähler (aus der Mod „Fox Counter“ übernommen): zählt die lebenden Füchse im Chunk, in dem du stehst –
 * auf Wunsch nur zwischen zwei Höhen. Die Anzahl steht über der Hotbar oder nur in der App.
 */
public final class FuchsZaehler {
    public static final class Daten {
        /** Nur zwischen {@link #von} und {@link #bis} zählen (sonst ganze Weltenhöhe). */
        public boolean hoeheBegrenzt;
        public int von = 60;
        public int bis = 100;
        /** Anzahl über der Hotbar zeigen. */
        public boolean ueberHotbar = true;
    }

    /** Ergebnis der letzten Zählung. */
    public record Stand(int gesamt, int rot, int schnee, int chunkX, int chunkZ, int von, int bis) {
    }

    private static JsonDatei<Daten> datei;
    private static Daten daten = new Daten();
    private static Stand stand = new Stand(0, 0, 0, 0, 0, 0, 0);
    private static int takt;

    private FuchsZaehler() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("fuchszaehler.json"), Daten.class, Daten::new);
        daten = datei.laden();
        if (daten == null) {
            daten = new Daten();
        }
    }

    /** Laden und die Anzeige über der Hotbar anmelden. */
    public static void starten(Path ordner) {
        initialisieren(ordner);
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.attachElementAfter(
                net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.HOTBAR,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("handymod_erweiterung", "fuchs_zaehler"),
                (g, dt) -> {
                    try {
                        zeichnenHud(g);
                    } catch (RuntimeException ignored) {
                        // Anzeige darf das Spiel nie stören
                    }
                });
    }

    public static Daten daten() {
        return daten;
    }

    public static Stand stand() {
        return stand;
    }

    public static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    /** Untere und obere Grenze, die wirklich gelten: geordnet und auf die Welt begrenzt. */
    public static int[] bereich(int weltMin, int weltMax) {
        if (!daten.hoeheBegrenzt) {
            return new int[] {weltMin, weltMax};
        }
        int a = Math.min(daten.von, daten.bis);
        int b = Math.max(daten.von, daten.bis);
        return new int[] {Math.max(weltMin, Math.min(weltMax, a)), Math.max(weltMin, Math.min(weltMax, b))};
    }

    /** Liegt ein Block-Y im Bereich (beide Grenzen eingeschlossen)? */
    public static boolean imBereich(int blockY, int von, int bis) {
        return blockY >= von && blockY <= bis;
    }

    public static void setzenVon(int y) {
        daten.von = y;
        speichern();
    }

    public static void setzenBis(int y) {
        daten.bis = y;
        speichern();
    }

    /** Alle 5 Ticks neu zählen. */
    public static void tick() {
        if (++takt % 5 != 0) {
            return;
        }
        zaehlen();
    }

    public static void zaehlen() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel welt = mc.level;
        if (welt == null || mc.player == null) {
            return;
        }
        ChunkPos chunk = new ChunkPos(mc.player.blockPosition());
        int[] b = bereich(welt.getMinY(), welt.getMaxY());
        AABB kasten = new AABB(chunk.getMinBlockX(), b[0], chunk.getMinBlockZ(), chunk.getMaxBlockX() + 1, b[1] + 1,
                chunk.getMaxBlockZ() + 1);
        int rot = 0;
        int schnee = 0;
        for (Fox f : welt.getEntitiesOfClass(Fox.class, kasten,
                f -> f.isAlive() && new ChunkPos(f.blockPosition()).equals(chunk) && imBereich(f.getBlockY(), b[0], b[1]))) {
            if (f.getVariant() == Fox.Variant.SNOW) {
                schnee++;
            } else {
                rot++;
            }
        }
        stand = new Stand(rot + schnee, rot, schnee, chunk.x, chunk.z, b[0], b[1]);
    }

    /** Ohne die App im Handy gibt es auch keine Anzeige – sonst stünde „Füchse im Chunk“ bei jedem im Bild. */
    static boolean installiert() {
        var inst = de.ja45.handy.erweiterung.integration.ErweiterungsApps.installationen();
        return inst != null && inst.installiert("fuchszaehler");
    }

    /** Text über der Hotbar (wie im Original: „Füchse im Chunk: N“). */
    public static String hudText() {
        String t = "Füchse im Chunk: " + stand.gesamt();
        if (daten.hoeheBegrenzt) {
            t += " (Y " + stand.von() + " bis " + stand.bis() + ")";
        }
        return t;
    }

    /** HUD-Element über der Hotbar. */
    public static void zeichnenHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!installiert() || !daten.ueberHotbar || mc.level == null || mc.player == null || mc.options.hideGui) {
            return;
        }
        Component text = Component.literal(hudText());
        int b = mc.font.width(text);
        int x = (g.guiWidth() - b) / 2;
        int y = g.guiHeight() - 78;
        g.fill(x - 3, y - 2, x + b + 3, y + mc.font.lineHeight + 1, 0x80000000);
        g.drawString(mc.font, text, x, y, 0xFFFFA64D);
    }
}
