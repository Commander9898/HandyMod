package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.ui.Bausteine;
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
                boolean dazu = Anrufe.dazuschaltenMoeglich();
                int sp = z.b / (dazu ? 8 : 4);
                int kb = 2 * sp - 2; // Platz für die Beschriftung zwischen den Knöpfen
                knopf(z, z.x + sp, by, Anrufe.stumm() ? 0xFFFFFFFF : 0x50FFFFFF, Anrufe.stumm() ? "Stumm an" : "Stumm",
                        Anrufe::stummUmschalten, kb);
                if (dazu) {
                    knopf(z, z.x + 3 * sp, by, 0x50FFFFFF, "Kamera", Anrufe::kameraUmschalten, kb);
                    knopf(z, z.x + 5 * sp, by, 0x50FFFFFF, "Teilen", () -> teilen.fragen(Anrufe.bildschirmHindernis()), kb);
                }
                knopf(z, z.x + z.b - sp, by, 0xFFFF3B30, "Auflegen", Anrufe::auflegen, kb);
                // Pegel
                float pi = Anrufe.pegelIch();
                z.rund(z.x + 20, by - 26, z.b - 40, 3, 1.5f, 0x40FFFFFF);
                z.rund(z.x + 20, by - 26, (z.b - 40) * Math.min(1f, pi), 3, 1.5f, 0xFF30D158);
                z.textKleinMitte("Mikrofon", mitte, by - 20, 0.7f, 0x90FFFFFF);
                teilen.zeichnen(z, by - 6, mit, () -> Anrufe.bildschirmTeilen(true));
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
                if (Anrufe.eigeneKamera() && !Anrufe.bildschirm()) {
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
            int w = (z.b - 8) / 5;
            int x0 = z.x + 4 + w / 2;
            boolean schirm = Anrufe.bildschirm();
            boolean kamera = Anrufe.eigeneKamera() && !schirm;
            kleinerKnopf(z, x0, by, Anrufe.stumm() ? 0xFFFFFFFF : 0x50FFFFFF, Anrufe.stumm() ? "Stumm an" : "Stumm", Anrufe::stummUmschalten);
            kleinerKnopf(z, x0 + w, by, kamera ? 0x50FFFFFF : 0xFFFFFFFF, kamera ? "Kamera" : "Kamera aus", Anrufe::kameraUmschalten);
            kleinerKnopf(z, x0 + 2 * w, by, 0x50FFFFFF, "Drehen", Anrufe::kameraDrehen);
            kleinerKnopf(z, x0 + 3 * w, by, schirm ? 0xFFFFFFFF : 0x50FFFFFF, schirm ? "Stopp" : "Teilen", () -> {
                if (Anrufe.bildschirm()) {
                    Anrufe.bildschirmTeilen(false);
                } else {
                    teilen.fragen(Anrufe.bildschirmHindernis());
                }
            });
            kleinerKnopf(z, x0 + 4 * w, by, 0xFFFF3B30, "Auflegen", Anrufe::auflegen);
            teilen.zeichnen(z, by - 6, mit, () -> Anrufe.bildschirmTeilen(true));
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

    private final TeilenFrage teilen = new TeilenFrage();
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
        String t = de.ja45.handy.erweiterung.messenger.leitung.Stufen.name(Math.max(Anrufe.texturBreite(), Anrufe.texturHoehe())) + " · " + fps + " fps";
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
            zeilen.add("Deins: " + g.wahlB() + "×" + g.wahlH() + ", " + g.wahl().fps() + " fps");
            if (Relay.datenStufe() > 0 && !g.direkt(Anrufe.mit())) {
                zeilen.add("Server spart Daten (" + Relay.datenProzent() + " % weg)");
            }
            zeilen.add(AnrufProtokoll.knopf());
        }
        int bb = 0;
        for (String s : zeilen) {
            bb = Math.max(bb, Math.round(z.font.width(s) * 0.65f));
        }
        z.rund(x, y + 13, bb + 10, zeilen.size() * 8 + 6, 5f, 0xB0000000);
        for (int i = 0; i < zeilen.size(); i++) {
            boolean knopf = g != null && i == zeilen.size() - 1;
            de.ja45.handy.erweiterung.ui.Bausteine.textSkaliert(z, zeilen.get(i), x + 5, y + 17 + i * 8, 0.65f, knopf ? 0xFF64B5FF : 0xFFE0E4EA);
            if (knopf) {
                z.klickbar(x, y + 14 + i * 8, bb + 10, 11, AnrufProtokoll::kopieren);
            }
        }
    }

    private boolean getauscht;

    /** Für Tests. */
    public boolean getauscht() {
        return getauscht;
    }

    private static void gegenueberFlaeche(Zeichner z, Freund f, String mit, int x, int y, int b, int h, boolean gross) {
        boolean quer = Anrufe.gegenueberBildschirm();
        Anrufe.gezeigt(pixel(z, quer ? b : h));
        var tex = Anrufe.gegenueberTextur();
        if (tex != null && quer && Anrufe.texturBreite() > Anrufe.texturHoehe()) {
            schirm(z, tex, Anrufe.texturBreite(), Anrufe.texturHoehe(), x, y, b, h);
            if (gross) {
                grossKnopf(z, x + b / 2, y + (h + Math.round(b * 9 / 16f)) / 2 + 8);
            }
        } else if (tex != null && Anrufe.gegenueberAktiv() && Anrufe.gegenueberKamera()) {
            vollbild(z, tex, Anrufe.texturBreite(), Anrufe.texturHoehe(), x, y, b, h);
        } else if (gross) {
            var g = Anrufe.gespraech();
            avatar(z, f, !Anrufe.gegenueberKamera() ? mit + " hat die Kamera aus" : g != null && Relay.datenStufe() == 2 && !g.direkt(mit)
                    ? "Nur Ton: Server spart Daten" : "Verbinde Video …");
        } else {
            z.rechteck(x, y, b, h, 0xFF2C2C2E);
            int g = Math.min(b - 8, 22);
            Bitmoji.kopf(z, f == null ? null : f.uuid(), f == null ? null : f.skin(), x + (b - g) / 2, y + h / 2 - g / 2 - 4, g, 0xFF3A3A3C);
            z.textKleinMitte(Anrufe.gegenueberKamera() ? "…" : "Kamera aus", x + b / 2, y + h / 2 + g / 2, 0.55f, 0xFFB0B8C4);
        }
    }

    private static void eigeneFlaeche(Zeichner z, int x, int y, int b, int h, boolean gross) {
        if (Anrufe.bildschirm()) {
            geteilt(z, x, y, b, h, gross);
        } else if (Anrufe.eigeneKamera()) {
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

    /** Platzhalter für das eigene Bild, solange man teilt (das Bild selbst würde sich endlos wiederholen). */
    static void geteilt(Zeichner z, int x, int y, int b, int h, boolean gross) {
        z.rechteck(x, y, b, h, 0xFF16324F);
        monitor(z, x + b / 2f, y + h / 2f - (gross ? 10 : 5), gross ? 30 : Math.min(18, b * 0.5f), 0xFFFFFFFF);
        if (gross) {
            z.textMitte("Du teilst deinen", x + b / 2, y + h / 2 + 14, Farben.WEISS);
            z.textMitte("Bildschirm", x + b / 2, y + h / 2 + 25, Farben.WEISS);
        } else {
            z.textKleinMitte("Geteilt", x + b / 2, y + h / 2 + 6, 0.55f, 0xFFD0D6DE);
        }
    }

    static void monitor(Zeichner z, float cx, float cy, float g, int farbe) {
        float hb = g / 2;
        float hh = g * 0.32f;
        float d = Math.max(1f, g * 0.09f);
        z.rund(cx - hb, cy - hh, g, d, 0.5f, farbe);
        z.rund(cx - hb, cy + hh - d, g, d, 0.5f, farbe);
        z.rund(cx - hb, cy - hh, d, hh * 2, 0.5f, farbe);
        z.rund(cx + hb - d, cy - hh, d, hh * 2, 0.5f, farbe);
        z.rund(cx - d / 2, cy + hh, d, g * 0.14f, 0f, farbe);
        z.rund(cx - g * 0.22f, cy + hh + g * 0.12f, g * 0.44f, d, 0.5f, farbe);
    }

    /** Geteilter Bildschirm: ganz zeigen, nichts abschneiden. */
    static void schirm(Zeichner z, net.minecraft.resources.Identifier tex, int tb, int th, int x, int y, int b, int h) {
        z.rechteck(x, y, b, h, 0xFF000000);
        int bb = b;
        int bh = Math.round(b * th / (float) tb);
        if (bh > h) {
            bh = h;
            bb = Math.round(h * tb / (float) th);
        }
        z.g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, x + (b - bb) / 2, y + (h - bh) / 2, 0, 0, bb, bh, tb, th, tb, th);
    }

    /** So viel Platz braucht {@link #grossKnopf} unter dem Bild. */
    static final int GROSS_KNOPF = 24;

    static void grossKnopf(Zeichner z, int mitte, int y) {
        String t = SchirmGross.an() ? "Nur im Handy zeigen" : "Groß im Spiel zeigen";
        int b = z.font.width(t) + 16;
        z.rund(mitte - b / 2f, y, b, 16, 8f, 0xFF0A84FF);
        z.textMitte(t, mitte, y + 4, Farben.WEISS);
        z.klickbar(mitte - b / 2, y, b, 16, SchirmGross::umschalten);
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
            case "Teilen", "Stopp" -> monitor(z, cx, y + 11, 13, f);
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
        // „Kamera aus“ zeigt schon das durchgestrichene Symbol; der lange Text stieße an den Nachbarn
        // fünf Knöpfe nebeneinander: Beschriftung passt in ihre Spalte (scharfe kleine Schrift ist etwas breiter)
        String t = text.equals("Kamera aus") ? "Kamera" : text;
        Bausteine.kleinMitte(z, cx, y + 28, (z.b - 8) / 5 - 2, 0.65f, 0xFFD0D6DE, t, kurz(t));
        z.klickbar(cx - 14, y - 2, 28, 28, aktion);
    }

    /** Kurzform, wenn die Beschriftung nicht unter den Knopf passt. */
    static String kurz(String text) {
        return switch (text) {
            case "Auflegen" -> "Ende";
            case "Stumm an" -> "Stumm";
            case "Annehmen" -> "Ran";
            case "Ablehnen" -> "Nein";
            default -> text;
        };
    }

    static void knopf(Zeichner z, int cx, int y, int farbe, String text, Runnable aktion) {
        knopf(z, cx, y, farbe, text, aktion, z.b / 2 - 4);
    }

    static void knopf(Zeichner z, int cx, int y, int farbe, String text, Runnable aktion, int breite) {
        z.kreis(cx, y + 14, 15f, farbe);
        int textFarbe = farbe == 0xFFFFFFFF ? 0xFF000000 : Farben.WEISS;
        switch (text) {
            case "Annehmen" -> de.ja45.handy.erweiterung.musik.Symbole.telefon(z, cx, y + 14, 16, textFarbe);
            case "Ablehnen", "Auflegen" -> z.rund(cx - 7, y + 12, 14, 4, 2f, textFarbe);
            case "Teilen" -> monitor(z, cx, y + 13, 16, textFarbe);
            case "Kamera" -> {
                z.rund(cx - 8, y + 9, 11, 10, 2f, textFarbe);
                de.ja45.handy.erweiterung.musik.Symbole.dreieck(z, cx + 6, y + 14, 7f, false, textFarbe);
            }
            default -> de.ja45.handy.erweiterung.musik.Symbole.mikrofon(z, cx, y + 14, 16, textFarbe, text.equals("Stumm an"));
        }
        Bausteine.kleinMitte(z, cx, y + 33, breite, 0.75f, 0xFFD0D6DE, text, kurz(text));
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
