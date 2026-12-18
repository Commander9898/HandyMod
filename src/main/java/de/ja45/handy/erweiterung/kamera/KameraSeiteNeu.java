package de.ja45.handy.erweiterung.kamera;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.mod.ui.seiten.FotosSeite;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2f;

/** Neue Oberfläche der Kamera-App: Live-Sucher, Auslöser, Zoom und Umschalten auf Selfie. */
public final class KameraSeiteNeu {
    private KameraSeiteNeu() {
    }

    public static void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF000000);
        int kopf = z.kopf("", HandyIntegration::zurueck);
        int leiste = 62;
        int sx = z.x;
        int sy = z.y + kopf;
        int sb = z.b;
        int sh = z.h - kopf - leiste;
        KameraLive.sichtbar(sb / (float) sh);

        // Sucher
        TextureTarget bild = KameraLive.sucherBild();
        int[] a = KameraLive.ausschnitt();
        if (bild != null && a != null) {
            boolean spiegeln = KameraLive.selfie();
            float links = a[0] / (float) bild.width;
            float rechts = (a[0] + a[2]) / (float) bild.width;
            // Textur steht auf dem Kopf (unten = 0)
            float oben = 1f - a[1] / (float) bild.height;
            float unten = 1f - (a[1] + a[3]) / (float) bild.height;
            float u0 = spiegeln ? rechts : links;
            float u1 = spiegeln ? links : rechts;
            z.g.guiRenderState.submitBlitToCurrentLayer(new BlitRenderState(RenderPipelines.GUI_TEXTURED,
                    TextureSetup.singleTexture(bild.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)),
                    new Matrix3x2f(z.g.pose()), sx, sy, sx + sb, sy + sh, u0, u1, oben, unten, 0xFFFFFFFF, z.g.scissorStack.peek()));
        } else {
            z.textMitte("Kamera startet …", sx + sb / 2, sy + sh / 2 - 4, Farben.TEXT_GRAU);
        }
        if (!KameraLive.selfie()) {
            // Fadenkreuz-Markierung: hier wird fotografiert
            int mx = sx + sb / 2;
            int my = sy + sh / 2;
            z.rechteck(mx - 6, my, 4, 1, 0xB0FFFFFF);
            z.rechteck(mx + 3, my, 4, 1, 0xB0FFFFFF);
            z.rechteck(mx, my - 6, 1, 4, 0xB0FFFFFF);
            z.rechteck(mx, my + 3, 1, 4, 0xB0FFFFFF);
        }
        // Modus oben im Bild
        String modus = KameraLive.selfie() ? "SELFIE" : "FOTO";
        int mb = z.font.width(modus) + 12;
        z.rund(sx + (sb - mb) / 2f, sy + 5, mb, 12, 6f, 0x90000000);
        z.textMitte(modus, sx + sb / 2, sy + 7, 0xFFFFD60A);

        // Zoom
        if (!KameraLive.selfie()) {
            int n = KameraLive.ZOOM.length;
            int pw = 22;
            int zx = sx + (sb - n * pw - (n - 1) * 3) / 2;
            int zy = sy + sh - 18;
            for (int i = 0; i < n; i++) {
                boolean an = i == KameraLive.zoomStufe();
                float zz = KameraLive.ZOOM[i];
                String t = (zz == Math.floor(zz) ? String.valueOf((int) zz) : String.valueOf(zz)) + "×";
                int px = zx + i * (pw + 3);
                z.rund(px, zy, pw, 13, 6.5f, an ? 0xE0000000 : 0x80000000);
                z.textMitte(t, px + pw / 2, zy + 3, an ? 0xFFFFD60A : Farben.WEISS);
                final int stufe = i;
                z.klickbar(px, zy, pw, 13, () -> KameraLive.zoom(stufe));
            }
        }

        // Blitz nach dem Auslösen
        long seit = System.currentTimeMillis() - KameraLive.blitz();
        if (seit < 250) {
            int alpha = (int) (220 * (1 - seit / 250f));
            z.rechteck(sx, sy, sb, sh, (alpha << 24) | 0xFFFFFF);
        }

        // Leiste unten
        int ly = z.y + z.h - leiste;
        int mitte = z.x + z.b / 2;
        float r = 17;
        float ky = ly + leiste / 2f - 4;
        boolean ueber = z.ueber((int) (mitte - r), (int) (ky - r), (int) (2 * r), (int) (2 * r));
        z.kreis(mitte, ky, r, Farben.WEISS);
        z.kreis(mitte, ky, r - 2.5f, 0xFF000000);
        z.kreis(mitte, ky, r - 4f, ueber ? 0xFFDDDDDD : Farben.WEISS);
        z.klickbar((int) (mitte - r), (int) (ky - r), (int) (2 * r), (int) (2 * r), KameraLive::ausloesen);

        // links: Fotos
        int bx = z.x + 14;
        z.rund(bx, ky - 12, 24, 24, 6f, 0xFF2C2C2E);
        z.textMitte("▦", bx + 12, (int) ky - 4, Farben.WEISS);
        z.klickbar(bx, (int) ky - 12, 24, 24, () -> HandyIntegration.oeffnen(new FotosSeite()));
        z.textMitte("Fotos", bx + 12, (int) ky + 15, Farben.TEXT_GRAU);

        // rechts: Kamera drehen
        int dx = z.x + z.b - 38;
        z.kreis(dx + 12, ky, 12, 0xFF2C2C2E);
        drehenSymbol(z, dx + 12, ky);
        z.klickbar(dx, (int) ky - 12, 24, 24, KameraLive::umschalten);
        z.textMitte(KameraLive.selfie() ? "Hinten" : "Selfie", dx + 12, (int) ky + 15, Farben.TEXT_GRAU);
    }

    /** Zwei Pfeile im Kreis (Kamera drehen), aus kleinen Punkten gezeichnet. */
    private static void drehenSymbol(Zeichner z, float cx, float cy) {
        float r = 6f;
        for (int i = 0; i < 24; i++) {
            double w = Math.toRadians(i * 15);
            if (i % 12 >= 10) {
                continue; // Lücken
            }
            z.kreis(cx + (float) Math.cos(w) * r, cy + (float) Math.sin(w) * r, 0.9f, Farben.WEISS);
        }
        // Pfeilspitzen
        z.kreis(cx + r, cy - 2f, 1.4f, Farben.WEISS);
        z.kreis(cx - r, cy + 2f, 1.4f, Farben.WEISS);
    }
}
