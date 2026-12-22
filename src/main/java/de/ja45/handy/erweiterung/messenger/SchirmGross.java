package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.messenger.leitung.Gespraech;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/**
 * Der geteilte Bildschirm eines Freundes groß im Spiel, neben dem Handy (oder klein in der Ecke, wenn das Handy zu ist) –
 * und der rote Hinweis, solange man selbst teilt.
 */
public final class SchirmGross {
    private static boolean an;

    private SchirmGross() {
    }

    record Quelle(String name, Identifier textur, int b, int h) {
    }

    public static void registrieren() {
        HudElementRegistry.addLast(HandyMod.id("geteilter_bildschirm"), (g, zeit) -> {
            try {
                zeichnen(g);
            } catch (RuntimeException ignored) {
                // Anzeige darf das Spiel nie stören
            }
        });
    }

    /** Für Tests: {x, y, breite, hoehe} des zuletzt groß gezeichneten Bildes oder null. */
    public static int[] flaeche() {
        return flaeche;
    }

    private static int[] flaeche;

    public static boolean an() {
        return an;
    }

    public static void umschalten() {
        an = !an;
    }

    /** Teilst du gerade deinen Bildschirm? */
    public static boolean teilt() {
        return Anrufe.bildschirm() || GruppenAnruf.bildschirm();
    }

    /** Wer gerade teilt → wann zuletzt gesehen und die Mitteilung dazu. */
    private static final Map<String, Teilt> TEILEN = new HashMap<>();

    private static final class Teilt {
        long zuletzt;
        Mitteilungen.Mitteilung mitteilung;
    }

    /** Fängt jemand an zu teilen und man sieht den Anruf gerade nicht, gibt es eine Mitteilung. */
    public static void tick() {
        List<String> jetzt = new ArrayList<>();
        if (Anrufe.zustand() == Anrufe.Zustand.VERBUNDEN && Anrufe.gegenueberBildschirm()) {
            jetzt.add(Anrufe.mit());
        }
        Gespraech g = GruppenAnruf.gespraech();
        if (g != null) {
            for (GruppenAnruf.Teilnehmer t : GruppenAnruf.andere()) {
                if (t.kamera() && g.zeigtQuer(t.name())) {
                    jetzt.add(t.name());
                }
            }
        }
        long zeit = System.currentTimeMillis();
        for (String name : jetzt) {
            Teilt t = TEILEN.get(name);
            if (t == null) {
                t = new Teilt();
                TEILEN.put(name, t);
                var handy = HandyMod.anzeige();
                if (!an && (handy == null || !handy.offen() || !AnrufRueckkehr.istAnrufSeite(handy.aktuelle()))) {
                    t.mitteilung = Mitteilungen.hinzufuegen("Messenger", "app_messenger", name, "Teilt den Bildschirm",
                            AnrufRueckkehr::zurueck);
                }
            }
            t.zuletzt = zeit;
        }
        TEILEN.values().removeIf(t -> {
            // Kurze Aussetzer im Netz sind kein Ende
            boolean vorbei = zeit - t.zuletzt > 8000 || !AnrufRueckkehr.verbunden();
            if (vorbei && t.mitteilung != null) {
                Mitteilungen.entfernen(t.mitteilung);
            }
            return vorbei;
        });
    }

    public static void teilenBeenden() {
        if (Anrufe.bildschirm()) {
            Anrufe.bildschirmTeilen(false);
        }
        if (GruppenAnruf.bildschirm()) {
            GruppenAnruf.bildschirmTeilen(false);
        }
    }

    /** Oben links kann schon die Anzeige der Visuals stehen – dann kommt der Hinweis darunter. */
    private static int obenFrei(GuiGraphics g) {
        if (!de.ja45.handy.erweiterung.visuals.Visuals.an("watermark")) {
            return 4;
        }
        var p = de.ja45.handy.erweiterung.visuals.Visuals.hud("watermark");
        int y = Math.max(0, (int) Math.round(p.y * g.guiHeight()));
        return p.x < 0.35 && y < 18 ? y + (int) Math.ceil(16 * p.skala) + 3 : 4;
    }

    private static Quelle quelle(int laenge) {
        if (Anrufe.zustand() == Anrufe.Zustand.VERBUNDEN && Anrufe.gegenueberBildschirm()) {
            Anrufe.gezeigt(laenge);
            Identifier t = Anrufe.gegenueberTextur();
            return t == null || Anrufe.texturBreite() <= Anrufe.texturHoehe() ? null
                    : new Quelle(Anrufe.mit(), t, Anrufe.texturBreite(), Anrufe.texturHoehe());
        }
        Gespraech g = GruppenAnruf.gespraech();
        if (g != null) {
            for (GruppenAnruf.Teilnehmer t : GruppenAnruf.andere()) {
                if (t.kamera() && g.zeigtQuer(t.name())) {
                    GruppenAnruf.Bild b = GruppenAnruf.bild(t.name(), laenge);
                    if (b != null && b.b() > b.h()) {
                        return new Quelle(t.name(), b.textur(), b.b(), b.h());
                    }
                }
            }
        }
        return null;
    }

    static void zeichnen(GuiGraphics g) {
        flaeche = null;
        if (!AnrufRueckkehr.verbunden()) {
            an = false;
            return;
        }
        Zeichner z = new Zeichner(g, 0, 0, g.guiWidth(), g.guiHeight(), -1, -1);
        int oben = obenFrei(g);
        if (teilt()) {
            String t = "Dein Bildschirm wird geteilt";
            int b = Math.round(z.font.width(t) * 0.75f) + 18;
            z.rund(4, oben, b, 12, 6f, 0xE0D92D20);
            float puls = (float) (Math.sin(System.currentTimeMillis() / 350.0) * 0.5 + 0.5);
            z.kreis(11, oben + 6, 2.5f, Math.round(0x70 + 0x8F * puls) << 24 | 0xFFFFFF);
            Bausteine.textSkaliert(z, t, 17, oben + 3, 0.75f, 0xFFFFFFFF);
            oben += 16;
        }
        if (!an) {
            return;
        }
        boolean offen = HandyMod.anzeige() != null && HandyMod.anzeige().offen();
        int breite = Math.round(z.b * (offen ? 0.62f : 0.36f));
        boolean links = !"links".equals(HandyMod.einstellungen().position) && !"mitte".equals(HandyMod.einstellungen().position);
        if (offen) {
            // Nicht bildschirm(): das zeigt bei schräg gehaltenem Handy auf seine unsichtbare Leinwand
            var handy = (de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
            float hx = handy.handyErweiterung$ursprungX();
            float hb = de.ja45.handy.mod.ui.HandyAnzeige.EINHEITEN_B * handy.handyErweiterung$faktor();
            int frei = Math.round(links ? hx - hb * 0.08f : z.b - hx - hb * 1.08f) - 8;
            breite = Math.min(breite, frei);
        }
        if (breite < 40) {
            return;
        }
        int hoehe = breite * 9 / 16;
        Quelle q = quelle((int) Math.ceil(breite * Minecraft.getInstance().getWindow().getGuiScale()));
        if (q == null) {
            return;
        }
        hoehe = Math.round(breite * q.h() / (float) q.b());
        int x = links ? 5 : z.b - breite - 5;
        int y = links ? oben + 1 : 5;
        flaeche = new int[] {x, y, breite, hoehe};
        z.rechteck(x - 1, y - 1, breite + 2, hoehe + 2, 0xFF101418);
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, q.textur(), x, y, 0, 0, breite, hoehe, q.b(), q.h(), q.b(), q.h());
        String t = z.gekuerzt("Bildschirm von " + q.name(), breite);
        int tb = Math.round(z.font.width(t) * 0.7f) + 8;
        z.rund(x + 3, y + 3, tb, 10, 5f, 0xA0000000);
        Bausteine.textSkaliert(z, t, x + 7, y + 5, 0.7f, 0xFFFFFFFF);
    }
}
