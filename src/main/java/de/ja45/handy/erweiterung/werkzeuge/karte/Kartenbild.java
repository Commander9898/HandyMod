package de.ja45.handy.erweiterung.werkzeuge.karte;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * Kleine Karte der Umgebung aus den geladenen Chunks: pro Kartenpunkt die Kartenfarbe des obersten Blocks
 * (wie bei einer Minecraft-Karte), mit Schattierung nach Höhe. Wird höchstens alle 1,5 s neu berechnet.
 */
public final class Kartenbild {
    public static final int GROESSE = 48;

    private final int[] farben = new int[GROESSE * GROESSE];
    private int mitteX;
    private int mitteZ;
    private int schritt = 2;
    private long berechnetUm;
    private String dimension = "";

    public int farbe(int zeile, int spalte) {
        return farben[zeile * GROESSE + spalte];
    }

    public int mitteX() {
        return mitteX;
    }

    public int mitteZ() {
        return mitteZ;
    }

    public int schritt() {
        return schritt;
    }

    public void setSchritt(int s) {
        if (s != schritt) {
            schritt = Math.max(1, Math.min(8, s));
            berechnetUm = 0;
        }
    }

    /** Neu berechnen, wenn nötig. */
    public void aktualisieren() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }
        int px = mc.player.getBlockX();
        int pz = mc.player.getBlockZ();
        long jetzt = System.currentTimeMillis();
        String dim = level.dimension().identifier().toString();
        boolean bewegt = Math.abs(px - mitteX) >= schritt * 2 || Math.abs(pz - mitteZ) >= schritt * 2;
        if (!dim.equals(dimension) || jetzt - berechnetUm > 1500 || (bewegt && jetzt - berechnetUm > 250)) {
            berechnen(level, px, mc.player.getBlockY(), pz);
            berechnetUm = jetzt;
            dimension = dim;
        }
    }

    private void berechnen(ClientLevel level, int px, int py, int pz) {
        mitteX = px;
        mitteZ = pz;
        boolean decke = level.dimensionType().hasCeiling();
        int[] hoehen = new int[GROESSE * GROESSE];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int halb = GROESSE / 2;
        for (int r = 0; r < GROESSE; r++) {
            for (int c = 0; c < GROESSE; c++) {
                int x = px + (c - halb) * schritt;
                int z = pz + (r - halb) * schritt;
                int y;
                if (decke) {
                    // Nether: von der eigenen Höhe nach unten den ersten festen Block suchen
                    y = Integer.MIN_VALUE;
                    for (int dy = 3; dy > -40; dy--) {
                        pos.set(x, py + dy, z);
                        if (!level.getBlockState(pos).isAir()) {
                            y = py + dy;
                            break;
                        }
                    }
                } else {
                    y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                }
                if (y == Integer.MIN_VALUE || y < level.getMinY()) {
                    farben[r * GROESSE + c] = 0;
                    hoehen[r * GROESSE + c] = Integer.MIN_VALUE;
                    continue;
                }
                pos.set(x, y, z);
                BlockState s = level.getBlockState(pos);
                MapColor mc = s.getMapColor(level, pos);
                hoehen[r * GROESSE + c] = y;
                farben[r * GROESSE + c] = mc == MapColor.NONE ? 0 : mc.col;
            }
        }
        // Schattierung wie auf Minecraft-Karten: höher als der Punkt darüber = heller, tiefer = dunkler
        for (int r = 0; r < GROESSE; r++) {
            for (int c = 0; c < GROESSE; c++) {
                int k = r * GROESSE + c;
                int f = farben[k];
                if (f == 0) {
                    continue;
                }
                int h = hoehen[k];
                int oben = r > 0 ? hoehen[k - GROESSE] : h;
                float faktor = oben == Integer.MIN_VALUE || h == oben ? 0.86f : h > oben ? 1f : 0.71f;
                int rr = (int) (((f >> 16) & 255) * faktor);
                int gg = (int) (((f >> 8) & 255) * faktor);
                int bb = (int) ((f & 255) * faktor);
                farben[k] = 0xFF000000 | (rr << 16) | (gg << 8) | bb;
            }
        }
    }
}
