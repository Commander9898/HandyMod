package de.ja45.handy.erweiterung.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;

/** Hand-Position, -Größe und Schwung-Animation (nur deine eigene Ansicht in der Ich-Perspektive). */
public final class HandAnsicht {
    private HandAnsicht() {
    }

    public static void anwenden(PoseStack pose, boolean rechts) {
        Modul m = Visuals.modul("handposition");
        if (!m.an()) {
            return;
        }
        float x = m.f("x") * 0.5f;
        pose.translate(rechts ? x : -x, m.f("y") * 0.4f, m.f("z") * 0.6f);
        float s = m.f("groesse");
        pose.scale(s, s, s);
    }

    /** Liefert true, wenn der normale Schwung ersetzt wurde. */
    public static boolean schwung(PoseStack pose, boolean rechts, float p) {
        Modul m = Visuals.modul("schwung");
        if (!m.an() || m.auswahl("stil") == 0) {
            return false;
        }
        int i = rechts ? 1 : -1;
        float f = Mth.sin(p * p * (float) Math.PI);
        float f1 = Mth.sin(Mth.sqrt(p) * (float) Math.PI);
        switch (m.auswahl("stil")) {
            case 1 -> {
                pose.mulPose(Axis.YP.rotationDegrees(i * (45 + f * -10)));
                pose.mulPose(Axis.XP.rotationDegrees(f1 * -40));
                pose.mulPose(Axis.YP.rotationDegrees(i * -45));
            }
            case 2 -> {
                pose.translate(0, 0.05f * f1, -0.35f * f1);
                pose.mulPose(Axis.XP.rotationDegrees(f1 * -15));
            }
            default -> {
                // ohne Ausholen: Item bleibt ruhig
            }
        }
        return true;
    }

    /** Faktor für die Schwungdauer (größer = langsamer). */
    public static int dauer(int vanilla) {
        Modul m = Visuals.modul("schwung");
        if (!m.an()) {
            return vanilla;
        }
        return Math.max(1, Math.round(vanilla / m.f("tempo")));
    }
}
