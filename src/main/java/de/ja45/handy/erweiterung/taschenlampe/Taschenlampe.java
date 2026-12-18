package de.ja45.handy.erweiterung.taschenlampe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;

/**
 * Taschenlampe: ein Lichtkegel in Blickrichtung, nur auf deinem Bildschirm (wie Mods mit „dynamischem Licht“).
 * Sie hellt Blöcke so auf wie eine Fackel in der Hand – Licht-Level bis 14, nach 20 Blöcken aus. Durch Wände
 * schaut man damit nicht: beleuchtet wird nur, was man sowieso sehen kann.
 *
 * Technisch: Beim Erzeugen der Chunk-Modelle wird das Blocklicht erhöht ({@link #licht}); bei Bewegung werden
 * die betroffenen Abschnitte neu gebaut (höchstens alle 100 ms).
 */
public final class Taschenlampe {
    public static final double REICHWEITE = 20;
    private static final double KEGEL = Math.cos(Math.toRadians(26));
    private static final double KEGEL_RAND = Math.cos(Math.toRadians(34));

    /** Unveränderlicher Zustand für die Render-Threads. */
    private record Kegel(double x, double y, double z, double dx, double dy, double dz) {
    }

    private static volatile Kegel kegel;
    private static boolean an;
    private static Kegel zuletztGebaut;
    private static long zuletztMs;

    private Taschenlampe() {
    }

    public static boolean an() {
        return an;
    }

    public static void umschalten() {
        setzen(!an);
    }

    public static void setzen(boolean wert) {
        if (an == wert) {
            return;
        }
        an = wert;
        Kegel alt = kegel;
        if (!an) {
            kegel = null;
            neuBauen(alt, null);
            zuletztGebaut = null;
        } else {
            aktualisieren(true);
        }
        try {
            de.ja45.handy.mod.Toene.spielen("tippen");
        } catch (RuntimeException ignored) {
            // Ton ist nicht wichtig
        }
    }

    /** Jeden Client-Tick. */
    public static void tick() {
        if (an) {
            if (Minecraft.getInstance().player == null) {
                an = false;
                kegel = null;
                return;
            }
            aktualisieren(false);
        }
    }

    private static void aktualisieren(boolean sofort) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        Vec3 auge = p.getEyePosition();
        Vec3 blick = p.getViewVector(1f);
        Kegel neu = new Kegel(auge.x, auge.y, auge.z, blick.x, blick.y, blick.z);
        kegel = neu;
        long jetzt = System.currentTimeMillis();
        Kegel alt = zuletztGebaut;
        boolean bewegt = alt == null || Math.abs(alt.x - neu.x) + Math.abs(alt.y - neu.y) + Math.abs(alt.z - neu.z) > 0.6
                || alt.dx * neu.dx + alt.dy * neu.dy + alt.dz * neu.dz < Math.cos(Math.toRadians(4));
        if (bewegt && (sofort || jetzt - zuletztMs > 100)) {
            neuBauen(alt, neu);
            zuletztGebaut = neu;
            zuletztMs = jetzt;
        }
    }

    /** Licht-Level der Taschenlampe an einer Stelle (0–14). Wird von Render-Threads aufgerufen. */
    public static int licht(BlockPos pos) {
        Kegel k = kegel;
        if (k == null) {
            return 0;
        }
        return licht(k, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    private static int licht(Kegel k, double px, double py, double pz) {
        double vx = px - k.x;
        double vy = py - k.y;
        double vz = pz - k.z;
        double d2 = vx * vx + vy * vy + vz * vz;
        if (d2 > REICHWEITE * REICHWEITE) {
            return 0;
        }
        double d = Math.sqrt(d2);
        if (d < 2.2) {
            return 10; // Streulicht direkt um dich herum
        }
        double cos = (vx * k.dx + vy * k.dy + vz * k.dz) / d;
        if (cos < KEGEL_RAND) {
            return 0;
        }
        double rand = cos >= KEGEL ? 1 : (cos - KEGEL_RAND) / (KEGEL - KEGEL_RAND);
        double staerke = 14 * rand * (1 - Math.pow(d / REICHWEITE, 1.6));
        return (int) Math.max(0, Math.min(14, Math.round(staerke)));
    }

    /** Setzt das Blocklicht im gepackten Licht-Wert höher, falls die Lampe heller ist. */
    public static int anwenden(int gepackt, BlockPos pos) {
        int lampe = licht(pos);
        if (lampe <= 0) {
            return gepackt;
        }
        int block = (gepackt >> 4) & 0xF;
        if (lampe <= block) {
            return gepackt;
        }
        return (gepackt & ~0xF0) | (lampe << 4);
    }

    /** Markiert alle Abschnitte im alten und neuen Kegel zum Neubau. */
    private static void neuBauen(Kegel alt, Kegel neu) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer == null || mc.level == null) {
            return;
        }
        java.util.Set<Long> erledigt = new java.util.HashSet<>();
        for (Kegel k : new Kegel[] {alt, neu}) {
            if (k == null) {
                continue;
            }
            int r = (int) Math.ceil(REICHWEITE / 16) + 1;
            int sx = SectionPos.blockToSectionCoord(k.x);
            int sy = SectionPos.blockToSectionCoord(k.y);
            int sz = SectionPos.blockToSectionCoord(k.z);
            for (int x = sx - r; x <= sx + r; x++) {
                for (int y = sy - r; y <= sy + r; y++) {
                    for (int z = sz - r; z <= sz + r; z++) {
                        if (!erledigt.add(SectionPos.asLong(x, y, z)) || !betroffen(k, x, y, z)) {
                            continue;
                        }
                        mc.levelRenderer.setSectionDirty(x, y, z);
                    }
                }
            }
        }
    }

    /** Liegt ein Teil des Abschnitts im Kegel? (Mitte und Ecken prüfen, großzügig.) */
    private static boolean betroffen(Kegel k, int sx, int sy, int sz) {
        double bx = sx * 16;
        double by = sy * 16;
        double bz = sz * 16;
        for (int i = 0; i < 9; i++) {
            double px = i == 8 ? bx + 8 : bx + ((i & 1) == 0 ? 0 : 16);
            double py = i == 8 ? by + 8 : by + ((i & 2) == 0 ? 0 : 16);
            double pz = i == 8 ? bz + 8 : bz + ((i & 4) == 0 ? 0 : 16);
            double vx = px - k.x;
            double vy = py - k.y;
            double vz = pz - k.z;
            double d = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (d < 18 || (d < REICHWEITE + 14 && (vx * k.dx + vy * k.dy + vz * k.dz) / d > Math.cos(Math.toRadians(60)))) {
                return true;
            }
        }
        return false;
    }
}
