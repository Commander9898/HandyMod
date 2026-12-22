package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;

/** Anruf-Bildschirm: eingehend (Annehmen/Ablehnen), ausgehend (Auflegen) und verbunden (Stumm/Auflegen). */
public final class AnrufSeite implements Seite {
    private long endeGesehen;

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        AnrufRueckkehr.merken(anzeige);
        if (Anrufe.video() && Anrufe.zustand() != Anrufe.Zustand.KEINER) {
            facetime(z);
            return;
        }
        // Hintergrund: dunkler Verlauf
        for (int i = 0; i < z.h; i += 4) {
            z.rechteck(z.x, z.y + i, z.b, Math.min(4, z.h - i), mischen(0xFF1E2A38, 0xFF0B0F14, i / (float) z.h));
        }
        Anrufe.Zustand st = Anrufe.zustand();
        String mit = Anrufe.mit();
        Freund f = mit == null ? null : Relay.freund(mit);
        int mitte = z.x + z.b / 2;
        int g = 52;
        int ky = z.y + 46;
        if (st == Anrufe.Zustand.VERBUNDEN) {
            float p = Anrufe.pegelAnderer();
            z.kreis(mitte, ky + g / 2f, g / 2f + 6 + p * 10, 0x3030D158);
        } else if (st == Anrufe.Zustand.KLINGELT) {
            float puls = (float) (Math.sin(System.currentTimeMillis() / 180.0) * 0.5 + 0.5);
            z.kreis(mitte, ky + g / 2f, g / 2f + 4 + puls * 8, 0x30FFFFFF);
        }
        Bitmoji.kopf(z, f == null ? null : f.uuid(), f == null ? null : f.skin(), mitte - g / 2, ky, g, 0xFF2C2C2E);
        int ty = ky + g + 14;
        z.textKleinMitte(mit == null ? "" : mit, mitte, ty, 1.5f, Farben.WEISS);
        ty += 18;
        String unter = switch (st) {
            case KLINGELT -> Anrufe.video() ? "FaceTime-Video …" : "Messenger-Anruf …";
            case WAEHLT -> Anrufe.meldung() == null ? "Ruft an …" : Anrufe.meldung();
            case VERBUNDEN -> zeit(Anrufe.dauerMs());
            default -> Anrufe.meldung() == null ? "Anruf beendet" : Anrufe.meldung();
        };
        z.textMitte(unter, mitte, ty, 0xFFB0B8C4);
        String fehler = Anrufe.tonFehler();
        if (fehler != null) {
            z.textMitte(z.gekuerzt(fehler, z.b - 12), mitte, ty + 14, 0xFFFF9F0A);
        }
        int by = z.y + z.h - 56;
        switch (st) {
            case KLINGELT -> {
                knopf(z, z.x + z.b / 4, by, 0xFFFF3B30, "Ablehnen", Anrufe::ablehnen);
                knopf(z, z.x + 3 * z.b / 4, by, 0xFF30D158, "Annehmen", Anrufe::annehmen);
            }
            case WAEHLT -> knopf(z, mitte, by, 0xFFFF3B30, "Auflegen", Anrufe::auflegen);
            case VERBUNDEN -> {
                knopf(z, z.x + z.b / 4, by, Anrufe.stumm() ? 0xFFFFFFFF : 0x50FFFFFF, Anrufe.stumm() ? "Stumm an" : "Stumm",
                        Anrufe::stummUmschalten);
                knopf(z, z.x + 3 * z.b / 4, by, 0xFFFF3B30, "Auflegen", Anrufe::auflegen);
                // Pegel
                float pi = Anrufe.pegelIch();
                z.rund(z.x + 20, by - 26, z.b - 40, 3, 1.5f, 0x40FFFFFF);
                z.rund(z.x + 20, by - 26, (z.b - 40) * Math.min(1f, pi), 3, 1.5f, 0xFF30D158);
                z.textKleinMitte("Mikrofon", mitte, by - 20, 0.7f, 0x90FFFFFF);
            }
            default -> {
                if (endeGesehen == 0) {
                    endeGesehen = System.currentTimeMillis();
                }
                if (System.currentTimeMillis() - endeGesehen > 1800) {
                    endeGesehen = 0;
                    HandyIntegration.zurueck();
                }
            }
        }
    }

    // ------------------------------------------------------------------ FaceTime

    private void facetime(Zeichner z) {
        Anrufe.videoTick();
        Anrufe.Zustand st = Anrufe.zustand();
        String mit = Anrufe.mit();
        Freund f = mit == null ? null : Relay.freund(mit);
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF000000);
        boolean klingelt = st == Anrufe.Zustand.KLINGELT;
        if (st == Anrufe.Zustand.VERBUNDEN) {
            // Groß: der andere – oder, nach Antippen des kleinen Bildes, du selbst (wie bei WhatsApp/FaceTime)
            if (getauscht) {
                eigeneFlaeche(z, z.x, z.y, z.b, z.h, true);
                if (Anrufe.eigeneKamera()) {
                    int unter = Math.round(Math.max(36, z.b / 4) / Video.VERHAELTNIS); // unter dem kleinen Bild
                    de.ja45.handy.erweiterung.kamera.SelfieWinkel.ziehen(z, z.x, z.y + 26 + unter, z.b, z.h - 96 - unter);
                }
            } else {
                gegenueberFlaeche(z, f, mit, z.x, z.y, z.b, z.h, true);
            }
            // Klein oben rechts – antippen tauscht
            int pb = Math.max(36, z.b / 4);
            int ph = Math.round(pb / Video.VERHAELTNIS);
            int px = z.x + z.b - pb - 8;
            int py = z.y + 20;
            z.rechteck(px - 1, py - 1, pb + 2, ph + 2, 0xC0FFFFFF);
            if (getauscht) {
                gegenueberFlaeche(z, f, mit, px, py, pb, ph, false);
            } else {
                eigeneFlaeche(z, px, py, pb, ph, false);
            }
            z.klickbar(px - 2, py - 2, pb + 4, ph + 4, () -> getauscht = !getauscht);
            // Name und Zeit oben links
            String kopf = (mit == null ? "" : mit) + " · " + zeit(Anrufe.dauerMs());
            int kb = Math.min(z.b - pb - 24, z.font.width(kopf) + 12);
            z.rund(z.x + 6, z.y + 20, kb, 13, 6.5f, 0x90000000);
            z.text(z.gekuerzt(kopf, kb - 10), z.x + 12, z.y + 23, Farben.WEISS);
            guete(z, z.x + 6, z.y + 36);
            // Knöpfe unten
            int by = z.y + z.h - 58;
            z.rund(z.x + 4, by - 6, z.b - 8, 50, 14f, 0x90000000);
            int w = (z.b - 8) / 4;
            int x0 = z.x + 4 + w / 2;
            kleinerKnopf(z, x0, by, Anrufe.stumm() ? 0xFFFFFFFF : 0x50FFFFFF, Anrufe.stumm() ? "Stumm an" : "Stumm", Anrufe::stummUmschalten);
            kleinerKnopf(z, x0 + w, by, Anrufe.eigeneKamera() ? 0x50FFFFFF : 0xFFFFFFFF, Anrufe.eigeneKamera() ? "Kamera" : "Kamera aus",
                    Anrufe::kameraUmschalten);
            kleinerKnopf(z, x0 + 2 * w, by, 0x50FFFFFF, "Drehen", Anrufe::kameraDrehen);
            kleinerKnopf(z, x0 + 3 * w, by, 0xFFFF3B30, "Auflegen", Anrufe::auflegen);
            String fehler = Anrufe.tonFehler();
            if (fehler != null) {
                z.textMitte(z.gekuerzt(fehler, z.b - 12), z.x + z.b / 2, by - 18, 0xFFFF9F0A);
            }
            return;
        }
        // Wählen: eigenes Bild groß; Klingeln: Profil des Anrufers
        if (klingelt) {
            avatar(z, f, "FaceTime-Video …");
        } else {
            eigenesBild(z, z.x, z.y, z.b, z.h);
            de.ja45.handy.erweiterung.kamera.SelfieWinkel.ziehen(z, z.x, z.y + 70, z.b, z.h - 136);
            z.rechteck(z.x, z.y, z.b, 70, 0x60000000);
            z.textKleinMitte(mit == null ? "" : mit, z.x + z.b / 2, z.y + 26, 1.5f, Farben.WEISS);
            z.textMitte(Anrufe.meldung() == null ? "FaceTime …" : z.gekuerzt(Anrufe.meldung(), z.b - 10), z.x + z.b / 2, z.y + 46, 0xFFD0D6DE);
        }
        int by = z.y + z.h - 56;
        if (klingelt) {
            knopf(z, z.x + z.b / 4, by, 0xFFFF3B30, "Ablehnen", Anrufe::ablehnen);
            knopf(z, z.x + 3 * z.b / 4, by, 0xFF30D158, "Annehmen", Anrufe::annehmen);
        } else {
            knopf(z, z.x + z.b / 2, by, 0xFFFF3B30, "Auflegen", Anrufe::auflegen);
        }
    }

    /** Wie hoch eine Fläche in echten Bildschirmpixeln ist. */
    static int pixel(Zeichner z, int h) {
        var p = z.g.pose();
        return (int) Math.ceil(h * Math.hypot(p.m10(), p.m11()) * net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale());
    }

    private boolean details;

    /** Für Tests. */
    public boolean details() {
        return details;
    }

    /** Bildqualität unter dem Namen; antippen zeigt Genaueres. */
    private void guete(Zeichner z, int x, int y) {
        if (!Anrufe.gegenueberAktiv()) {
            return;
        }
        int fps = Anrufe.empfangFps();
        var g = Anrufe.gespraech();
        String t = de.ja45.handy.erweiterung.messenger.leitung.Stufen.name(Anrufe.texturHoehe()) + " · " + fps + " fps";
        int b = Math.round(z.font.width(t) * 0.75f) + 18;
        int farbe = fps >= 24 ? 0xFF30D158 : fps >= 14 ? 0xFFFFD60A : 0xFFFF9F0A;
        z.rund(x, y, b, 11, 5.5f, 0x90000000);
        z.kreis(x + 7, y + 5.5f, 2.5f, farbe);
        de.ja45.handy.erweiterung.ui.Bausteine.textSkaliert(z, t, x + 12, y + 3, 0.75f, Farben.WEISS);
        z.klickbar(x - 2, y - 2, b + 4, 15, () -> details = !details);
        if (!details) {
            return;
        }
        List<String> zeilen = new java.util.ArrayList<>();
        zeilen.add("Bild: " + Anrufe.texturBreite() + "×" + Anrufe.texturHoehe());
        if (g == null) {
            zeilen.add(Anrufe.mit() + " hat eine alte HandyMod");
        } else {
            zeilen.add(g.direkt(Anrufe.mit()) ? "Direkt verbunden" : "Über den Server");
            zeilen.add("Verzögerung: " + g.rtt(Anrufe.mit()) / 2 + " ms");
            zeilen.add("Deins: " + g.wahl().breite() + "×" + g.wahl().hoehe() + ", " + g.wahl().fps() + " fps");
        }
        int bb = 0;
        for (String s : zeilen) {
            bb = Math.max(bb, Math.round(z.font.width(s) * 0.65f));
        }
        z.rund(x, y + 13, bb + 10, zeilen.size() * 8 + 6, 5f, 0xB0000000);
        for (int i = 0; i < zeilen.size(); i++) {
            de.ja45.handy.erweiterung.ui.Bausteine.textSkaliert(z, zeilen.get(i), x + 5, y + 17 + i * 8, 0.65f, 0xFFE0E4EA);
        }
    }

    private boolean getauscht;

    /** Für Tests. */
    public boolean getauscht() {
        return getauscht;
    }

    private static void gegenueberFlaeche(Zeichner z, Freund f, String mit, int x, int y, int b, int h, boolean gross) {
        Anrufe.gezeigt(pixel(z, h));
        var tex = Anrufe.gegenueberTextur();
        if (tex != null && Anrufe.gegenueberAktiv() && Anrufe.gegenueberKamera()) {
            vollbild(z, tex, Anrufe.texturBreite(), Anrufe.texturHoehe(), x, y, b, h);
        } else if (gross) {
            avatar(z, f, Anrufe.gegenueberKamera() ? "Verbinde Video …" : mit + " hat die Kamera aus");
        } else {
            z.rechteck(x, y, b, h, 0xFF2C2C2E);
            int g = Math.min(b - 8, 22);
            Bitmoji.kopf(z, f == null ? null : f.uuid(), f == null ? null : f.skin(), x + (b - g) / 2, y + h / 2 - g / 2 - 4, g, 0xFF3A3A3C);
            z.textKleinMitte(Anrufe.gegenueberKamera() ? "…" : "Kamera aus", x + b / 2, y + h / 2 + g / 2, 0.55f, 0xFFB0B8C4);
        }
    }

    private static void eigeneFlaeche(Zeichner z, int x, int y, int b, int h, boolean gross) {
        if (Anrufe.eigeneKamera()) {
            eigenesBild(z, x, y, b, h);
        } else {
            z.rechteck(x, y, b, h, gross ? 0xFF1C1C1E : 0xFF2C2C2E);
            z.textKleinMitte("Kamera aus", x + b / 2, y + h / 2 - 2, gross ? 1f : 0.6f, 0xFFB0B8C4);
        }
    }

    private static void avatar(Zeichner z, Freund f, String text) {
        for (int i = 0; i < z.h; i += 4) {
            z.rechteck(z.x, z.y + i, z.b, Math.min(4, z.h - i), mischen(0xFF1E2A38, 0xFF0B0F14, i / (float) z.h));
        }
        int g = 56;
        int mitte = z.x + z.b / 2;
        int ky = z.y + z.h / 2 - 70;
        Bitmoji.kopf(z, f == null ? null : f.uuid(), f == null ? null : f.skin(), mitte - g / 2, ky, g, 0xFF2C2C2E);
        z.textKleinMitte(f == null ? Anrufe.mit() : f.name(), mitte, ky + g + 10, 1.4f, Farben.WEISS);
        z.textMitte(z.gekuerzt(text, z.b - 10), mitte, ky + g + 28, 0xFFB0B8C4);
    }

    /** Bild so zeichnen, dass es die Fläche ganz füllt (Ränder werden abgeschnitten). */
    static void vollbild(Zeichner z, net.minecraft.resources.Identifier tex, int tb, int th, int x, int y, int b, int h) {
        float zielV = b / (float) h;
        float quelleV = tb / (float) th;
        float u0 = 0;
        float v0 = 0;
        float ub = tb;
        float vh = th;
        if (quelleV > zielV) {
            ub = th * zielV;
            u0 = (tb - ub) / 2;
        } else {
            vh = tb / zielV;
            v0 = (th - vh) / 2;
        }
        z.g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, x, y, u0, v0, b, h, Math.round(ub), Math.round(vh), tb, th);
    }

    /** Eigenes Kamerabild (Selfie gespiegelt, wie man es von Handys kennt). */
    static void eigenesBild(Zeichner z, int x, int y, int b, int h) {
        de.ja45.handy.erweiterung.kamera.KameraLive.sichtbar(Video.VERHAELTNIS);
        var bild = de.ja45.handy.erweiterung.kamera.KameraLive.sucherBild();
        int[] a = de.ja45.handy.erweiterung.kamera.KameraLive.ausschnitt();
        if (bild == null || a == null) {
            z.rechteck(x, y, b, h, 0xFF1C1C1E);
            z.textKleinMitte("Kamera …", x + b / 2, y + h / 2 - 2, 0.6f, 0xFF8E8E93);
            return;
        }
        // Ausschnitt auf das Seitenverhältnis der Fläche zuschneiden
        float zielV = b / (float) h;
        float ax = a[0];
        float ay = a[1];
        float aw = a[2];
        float ah = a[3];
        if (aw / ah > zielV) {
            float neu = ah * zielV;
            ax += (aw - neu) / 2;
            aw = neu;
        } else {
            float neu = aw / zielV;
            ay += (ah - neu) / 2;
            ah = neu;
        }
        boolean spiegeln = de.ja45.handy.erweiterung.kamera.KameraLive.selfie();
        float links = ax / bild.width;
        float rechts = (ax + aw) / bild.width;
        float oben = 1f - ay / bild.height;
        float unten = 1f - (ay + ah) / bild.height;
        z.g.nextStratum();
        z.g.guiRenderState.submitBlitToCurrentLayer(new net.minecraft.client.gui.render.state.BlitRenderState(
                Filter.NORMAL.pipeline(),
                net.minecraft.client.gui.render.TextureSetup.singleTexture(bild.getColorTextureView(),
                        com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR)),
                new org.joml.Matrix3x2f(z.g.pose()), x, y, x + b, y + h, spiegeln ? rechts : links, spiegeln ? links : rechts, oben, unten,
                0xFFFFFFFF, z.g.scissorStack.peek()));
        z.g.nextStratum();
    }

    static void kleinerKnopf(Zeichner z, int cx, int y, int farbe, String text, Runnable aktion) {
        z.kreis(cx, y + 12, 12f, farbe);
        int f = farbe == 0xFFFFFFFF ? 0xFF000000 : Farben.WEISS;
        switch (text) {
            case "Auflegen" -> z.rund(cx - 6, y + 10, 12, 4, 2f, f);
            case "Drehen" -> de.ja45.handy.erweiterung.musik.Symbole.wiederholen(z, cx, y + 12, 11, f);
            case "Kamera", "Kamera aus" -> {
                z.rund(cx - 7, y + 8, 10, 8, 2f, f);
                de.ja45.handy.erweiterung.musik.Symbole.dreieck(z, cx + 5, y + 12, 6f, false, f);
                if (text.equals("Kamera aus")) {
                    for (int i = -7; i <= 7; i++) {
                        z.rechteck(cx + i, y + 12 + i, 2, 1, f);
                    }
                }
            }
            default -> de.ja45.handy.erweiterung.musik.Symbole.mikrofon(z, cx, y + 12, 13, f, text.equals("Stumm an"));
        }
        z.textKleinMitte(text, cx, y + 28, 0.65f, 0xFFD0D6DE);
        z.klickbar(cx - 14, y - 2, 28, 28, aktion);
    }

    static void knopf(Zeichner z, int cx, int y, int farbe, String text, Runnable aktion) {
        z.kreis(cx, y + 14, 15f, farbe);
        int textFarbe = farbe == 0xFFFFFFFF ? 0xFF000000 : Farben.WEISS;
        switch (text) {
            case "Annehmen" -> de.ja45.handy.erweiterung.musik.Symbole.telefon(z, cx, y + 14, 16, textFarbe);
            case "Ablehnen", "Auflegen" -> z.rund(cx - 7, y + 12, 14, 4, 2f, textFarbe);
            default -> de.ja45.handy.erweiterung.musik.Symbole.mikrofon(z, cx, y + 14, 16, textFarbe, text.equals("Stumm an"));
        }
        z.textKleinMitte(text, cx, y + 33, 0.75f, 0xFFD0D6DE);
        z.klickbar(cx - 16, y - 2, 32, 32, aktion);
    }

    public static String zeit(long ms) {
        long s = ms / 1000;
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    private static int mischen(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
