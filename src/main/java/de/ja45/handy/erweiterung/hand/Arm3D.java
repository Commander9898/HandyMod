package de.ja45.handy.erweiterung.hand;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Der Arm, der das Handy hält – als echter Minecraft-Block-Arm in 3D (4×12×4 Skin-Pixel, mit Ärmel-Schicht),
 * im selben Raum und mit derselben Perspektive wie das Handy. Er kommt schräg von unten außen auf den
 * Betrachter zu, wie der Arm in der Ich-Perspektive.
 */
final class Arm3D {
    private Arm3D() {
    }

    private record Seite(float[][] ecken, float tiefe, float licht, int u, int v, int bu, int bv, boolean aermel) {
    }

    static void zeichnen(GuiGraphics g, LocalPlayer p, boolean links, HandyLage.Projektion pr, float b, float h) {
        PlayerSkin skin = p.getSkin();
        boolean schlank = skin.model() == PlayerModelType.SLIM;
        int armB = schlank ? 3 : 4;
        Identifier textur = skin.body().texturePath();
        var tex = Minecraft.getInstance().getTextureManager().getTexture(textur);
        TextureSetup ts = TextureSetup.singleTexture(tex.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));

        float s = links ? 1 : -1;
        // Hand liegt hinten im unteren Drittel des Handys
        float a = Math.max(b * 0.34f, g.guiWidth() * 0.062f) * armB / 4f; // halbe Breite – so breit wie der Minecraft-Arm
        float tiefeHalb = Math.max(b * 0.34f, g.guiWidth() * 0.062f);
        float[] hand = {s * b * 0.05f, h * 0.36f, tiefeHalb * 1.1f};
        // Richtung zur Schulter: nach unten, nach außen und auf den Betrachter zu
        float[] d = norm(new float[] {-s * 0.6f, 1f, -0.95f});
        float[] w = {0, 0, -1};
        float[] u = norm(kreuz(d, w));
        float[] v = kreuz(u, d);
        float f = h * 2.2f;
        // Länge: bis sicher unter den Bildschirmrand, aber nicht hinter die Kamera
        float laenge = b * 1.6f;
        for (int i = 0; i < 12; i++) {
            float[] ende = plus(hand, mal(d, laenge));
            if (ende[2] < -0.7f * f) {
                laenge *= 0.92f;
                break;
            }
            if (pr.punkt(ende[0], ende[1], ende[2])[1] > g.guiHeight() + b * 0.3f) {
                break;
            }
            laenge *= 1.18f;
        }
        float[] p0 = hand;
        float[] p1 = plus(hand, mal(d, laenge));

        // Skin-Bereiche: links (Vorderseite 36,52 / Ärmel +16 u), rechts (44,20 / Ärmel +16 v)
        int vorneU = links ? 36 : 44;
        int v0 = links ? 52 : 20;
        int aU = links ? 16 : 0;
        int aV = links ? 0 : 16;
        List<Seite> seiten = new ArrayList<>();
        for (int schicht = 0; schicht < 2; schicht++) {
            boolean aermel = schicht == 1;
            float k = aermel ? 1.07f : 1f;
            float ah = a * k;
            float th = tiefeHalb * k;
            int du = aermel ? aU : 0;
            int dv = aermel ? aV : 0;
            // Vorderseite (zum Betrachter, +v)
            seiten.add(seite(pr, p0, p1, u, v, ah, th, +1, 0, 1.0f, vorneU + du, v0 + dv, armB, aermel));
            // Rückseite
            seiten.add(seite(pr, p0, p1, u, v, ah, th, -1, 0, 0.55f, vorneU + armB + 4 + du, v0 + dv, armB, aermel));
            // Seiten (±u)
            seiten.add(seite(pr, p0, p1, u, v, ah, th, 0, +1, links ? 0.72f : 0.85f, vorneU + armB + du, v0 + dv, 4, aermel));
            seiten.add(seite(pr, p0, p1, u, v, ah, th, 0, -1, links ? 0.85f : 0.72f, vorneU - 4 + du, v0 + dv, 4, aermel));
        }
        seiten.sort((x, y) -> {
            int c = Float.compare(y.tiefe(), x.tiefe());
            return c != 0 ? c : Boolean.compare(x.aermel(), y.aermel());
        });
        Handy3D.Flaeche fl = new Handy3D.Flaeche(ts);
        for (Seite se : seiten) {
            int hell = Math.round(255 * se.licht());
            int farbe = 0xFF000000 | (hell << 16) | (hell << 8) | hell;
            float[][] e = se.ecken();
            // UV: u über die Breite, v von Schulter (oben im Skin) bis Hand (unten im Skin)
            float u0 = se.u() / 64f;
            float u1 = (se.u() + se.bu()) / 64f;
            float vs = se.v() / 64f;
            float vh = (se.v() + 12) / 64f;
            fl.viereck(new float[] {e[0][0], e[0][1], u0, vh, farbe}, new float[] {e[1][0], e[1][1], u0, vs, farbe},
                    new float[] {e[2][0], e[2][1], u1, vs, farbe}, new float[] {e[3][0], e[3][1], u1, vh, farbe});
        }
        g.guiRenderState.submitGuiElement(fl);
    }

    /**
     * Eine Seitenfläche des Arms. {@code sv}/{@code su}: welche Seite (±1 entlang v bzw. u).
     * Ecken: Hand-links, Schulter-links, Schulter-rechts, Hand-rechts.
     */
    private static Seite seite(HandyLage.Projektion pr, float[] p0, float[] p1, float[] u, float[] v, float a, float t, int sv, int su,
            float licht, int texU, int texV, int texB, boolean aermel) {
        float[] mitte;
        float[] quer;
        if (sv != 0) {
            mitte = mal(v, sv * t);
            quer = mal(u, a);
        } else {
            mitte = mal(u, su * a);
            quer = mal(v, t);
        }
        float[][] welt = {plus(plus(p0, mitte), mal(quer, -1)), plus(plus(p1, mitte), mal(quer, -1)), plus(plus(p1, mitte), quer),
                plus(plus(p0, mitte), quer)};
        float[][] bild = new float[4][];
        float tiefe = 0;
        for (int i = 0; i < 4; i++) {
            bild[i] = pr.punkt(welt[i][0], welt[i][1], welt[i][2]);
            tiefe += bild[i][2] / 4f;
        }
        return new Seite(bild, tiefe, licht, texU, texV, texB, 12, aermel);
    }

    private static float[] plus(float[] a, float[] b) {
        return new float[] {a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    private static float[] mal(float[] a, float k) {
        return new float[] {a[0] * k, a[1] * k, a[2] * k};
    }

    private static float[] kreuz(float[] a, float[] b) {
        return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float[] norm(float[] a) {
        float l = (float) Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        return new float[] {a[0] / l, a[1] / l, a[2] / l};
    }
}
