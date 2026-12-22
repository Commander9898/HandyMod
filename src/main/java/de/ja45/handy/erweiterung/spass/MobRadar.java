package de.ja45.handy.erweiterung.spass;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * Mob-Radar: Lebewesen in der Nähe, die dein Client ohnehin kennt (wie auf dem Bildschirm), als Punkte.
 * Oben ist deine Blickrichtung. Rot = feindlich, Grün = friedlich, Blau = Spieler.
 */
public final class MobRadar implements Seite {
    private static final int[] REICHWEITEN = {16, 32, 64};
    private static int reichweite = 1;

    record Treffer(String name, double dx, double dz, double dist, int farbe) {
    }

    static List<Treffer> suchen(int radius) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        List<Treffer> l = new ArrayList<>();
        if (p == null || mc.level == null) {
            return l;
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == p || !(e instanceof LivingEntity le) || !le.isAlive()) {
                continue;
            }
            double dx = e.getX() - p.getX();
            double dz = e.getZ() - p.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > radius || Math.abs(e.getY() - p.getY()) > 24) {
                continue;
            }
            int farbe = e instanceof Player ? 0xFF0A84FF : e instanceof Enemy ? 0xFFFF453A : 0xFF30D158;
            l.add(new Treffer(e.getName().getString(), dx, dz, d, farbe));
        }
        l.sort((a, b) -> Double.compare(a.dist(), b.dist()));
        return l;
    }

    /** {rechts, vorne} aus Sicht des Spielers für einen Versatz in der Welt; {@code yaw} im Bogenmaß (0 = Süden). */
    static double[] lage(double dx, double dz, double yaw) {
        return new double[] {-dx * Math.cos(yaw) - dz * Math.sin(yaw), -dx * Math.sin(yaw) + dz * Math.cos(yaw)};
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "Mob-Radar");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        LocalPlayer p = Minecraft.getInstance().player;
        int radius = REICHWEITEN[reichweite];
        List<Treffer> treffer = suchen(radius);
        float r = Math.min(b / 2f - 4, 78);
        float cx = z.x + z.b / 2f;
        float cy = y + r + 4;
        z.kreis(cx, cy, r, 0xFF0B2A17);
        for (int i = 3; i >= 1; i--) {
            z.kreis(cx, cy, r * i / 3f, i % 2 == 0 ? 0xFF0F3A20 : 0xFF0B2A17);
        }
        z.rund(cx - 0.5f, cy - r, 1, 2 * r, 0f, 0x4030D158);
        z.rund(cx - r, cy - 0.5f, 2 * r, 1, 0f, 0x4030D158);
        // Strahl
        double winkel = (System.currentTimeMillis() % 3000) / 3000.0 * Math.PI * 2;
        for (int i = 0; i < 18; i++) {
            float f = i / 18f;
            z.kreis(cx + (float) Math.sin(winkel) * r * f, cy - (float) Math.cos(winkel) * r * f, 1.4f, 0x8030D158);
        }
        double yaw = p == null ? 0 : Math.toRadians(p.getYRot());
        int feinde = 0;
        for (Treffer t : treffer) {
            double[] lage = lage(t.dx(), t.dz(), yaw);
            float px = cx + (float) (lage[0] / radius * r);
            float py = cy - (float) (lage[1] / radius * r);
            z.kreis(px, py, 3.2f, t.farbe());
            if (t.farbe() == 0xFFFF453A) {
                feinde++;
            }
        }
        z.kreis(cx, cy, 3f, Farben.WEISS);
        de.ja45.handy.erweiterung.musik.Symbole.dreieck(z, cx, cy - 6, 6, false, Farben.WEISS);
        y = Math.round(cy + r + 8);
        int px = x;
        for (int i = 0; i < REICHWEITEN.length; i++) {
            final int idx = i;
            px += Bausteine.pille(z, px, y, REICHWEITEN[i] + " m", i == reichweite ? 0xFF30D158 : Farben.FLAECHE,
                    i == reichweite ? Farben.WEISS : Farben.TEXT, () -> reichweite = idx) + 4;
        }
        y += 20;
        z.text(feinde == 0 ? "Keine feindlichen Mobs in der Nähe." : feinde + (feinde == 1 ? " feindlicher Mob" : " feindliche Mobs") + " in der Nähe!",
                x + 2, y, feinde == 0 ? 0xFF30D158 : Farben.ROT);
        y += 14;
        for (int i = 0; i < Math.min(5, treffer.size()); i++) {
            Treffer t = treffer.get(i);
            z.kreis(x + 5, y + 4, 3f, t.farbe());
            z.text(z.gekuerzt(t.name(), b - 50), x + 12, y, Farben.TEXT);
            z.textRechts(Math.round(t.dist()) + " m", x + b, y, Farben.TEXT_GRAU);
            y += 12;
        }
    }

    /** Für Tests. */
    public static int testAnzahl(int radius) {
        return suchen(radius).size();
    }
}
