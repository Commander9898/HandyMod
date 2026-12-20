package de.ja45.handy.erweiterung.visuals.welt;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Vorschau der Flugbahn einer Enderperle (Vanilla-Werte: Tempo 1,5, Schwerkraft 0,03, Luftwiderstand 0,99). */
public final class Flugbahn {
    private Flugbahn() {
    }

    public static List<Vec3> berechnen(Player p, ClientLevel welt) {
        List<Vec3> punkte = new ArrayList<>();
        float xRot = p.getXRot();
        float yRot = p.getYRot();
        double vx = -Math.sin(Math.toRadians(yRot)) * Math.cos(Math.toRadians(xRot));
        double vy = -Math.sin(Math.toRadians(xRot));
        double vz = Math.cos(Math.toRadians(yRot)) * Math.cos(Math.toRadians(xRot));
        Vec3 v = new Vec3(vx, vy, vz).normalize().scale(1.5);
        Vec3 bewegung = p.getDeltaMovement();
        v = v.add(bewegung.x, p.onGround() ? 0 : bewegung.y, bewegung.z);
        Vec3 pos = p.getEyePosition().subtract(0, 0.1, 0);
        punkte.add(pos);
        for (int i = 0; i < 200; i++) {
            Vec3 naechste = pos.add(v);
            HitResult r = welt.clip(Effekte3D.clip(pos, naechste, p));
            if (r.getType() != HitResult.Type.MISS) {
                punkte.add(r.getLocation());
                break;
            }
            pos = naechste;
            punkte.add(pos);
            v = v.scale(0.99).subtract(0, 0.03, 0);
            if (pos.y < welt.getMinY() - 16) {
                break;
            }
        }
        return punkte;
    }
}
