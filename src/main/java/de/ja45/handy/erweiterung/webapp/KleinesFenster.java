package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.TabFlaeche;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.SchirmGross;
import de.ja45.handy.erweiterung.musik.Symbole;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Maus;
import de.ja45.handy.erweiterung.ui.MausTaste;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.BedienScreen;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * Das Video klein im Spiel, wenn man die App verlässt oder das Handy wegsteckt. Mit freier Maus (Bedien-Taste, Inventar, Chat)
 * lässt es sich verschieben, mit dem Mausrad vergrößern, anhalten, schließen und wieder ins Handy holen.
 */
public final class KleinesFenster {
    private static final int RAND = 6;
    private static final float ANIMATION_MS = 220;
    /** So lange bleibt ein zu Ende gelaufenes Video noch stehen. */
    private static final long ENDE_MS = 8000;

    private static WebApp app;
    private static long seit;
    /** Hier war das Video vorher zu sehen; von dort gleitet es an seinen Platz. */
    private static float[] von;
    private static float x;
    private static float y;
    private static float b;
    private static float h;
    private static boolean gezeichnet;
    private static long endeSeit;
    private static List<Zeichner.Ziel> ziele = List.of();
    // Ziehen
    private static boolean zieht;
    private static boolean bewegt;
    private static double startX;
    private static double startY;
    private static double abstandX;
    private static double abstandY;
    private static long geaendert;
    private static boolean hinweis;

    private KleinesFenster() {
    }

    static void registrieren() {
        // Erst nach dem Start: dann liegt die Ebene unter dem Handy und unter dem Chat
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                HandyErweiterung.id("kleines_fenster"), (g, t) -> {
                    if (!(mc.screen instanceof AbstractContainerScreen<?>)) { // im Inventar zeichnet InventarHandy es darüber
                        zeichnen(g);
                    }
                }));
        ScreenEvents.AFTER_INIT.register((mc, screen, breite, hoehe) -> {
            if (screen instanceof BedienScreen) {
                // Bei geschlossenem Handy bedient man hier nur das kleine Fenster; die Handy-Taste holt das Handy dazu
                ScreenKeyboardEvents.allowKeyPress(screen).register((s, taste) -> {
                    HandyAnzeige handy = HandyMod.anzeige();
                    if (handy != null && !handy.offen() && HandyMod.taste().matches(taste)) {
                        handy.umschalten();
                        return false;
                    }
                    return true;
                });
            }
        });
    }

    static WebApp app() {
        return app;
    }

    static void zeigen(WebApp a) {
        app = a;
        seit = System.currentTimeMillis();
        von = a.videoOrt();
        endeSeit = 0;
        zieht = false;
        WebAppDaten d = WebAppDaten.get();
        hinweis = d.hinweisKlein < 3;
        if (hinweis) {
            d.hinweisKlein++;
            WebAppDaten.speichern();
        }
    }

    static void aus() {
        app = null;
        gezeichnet = false;
        ziele = List.of();
        HandyAnzeige handy = HandyMod.anzeige();
        if (handy != null && !handy.offen() && handy.bedient()) {
            handy.bedienenBeenden(); // es gibt nichts mehr zu bedienen
        }
    }

    /** Ist gerade ein kleines Fenster zu sehen? Dann öffnet die Bedien-Taste auch ohne Handy die Maus. */
    public static boolean sichtbar() {
        return app != null;
    }

    /** Für Tests: {x, y, Breite, Höhe} in GUI-Einheiten, oder null. */
    public static float[] lage() {
        return app != null && gezeichnet ? new float[] {x, y, b, h} : null;
    }

    private static boolean ueber(double mx, double my) {
        return app != null && gezeichnet && mx >= x && mx < x + b && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------ Zeichnen

    public static void zeichnen(GuiGraphics g) {
        if (app == null) {
            return;
        }
        Browser.Tab t = app.tab();
        WebAppTab.Video v = app.video();
        long jetzt = System.currentTimeMillis();
        if (t == null || t.abgestuerzt() || v == null || v.ort()[2] < 8 || v.ort()[3] < 8) {
            // Seitenwechsel (nächstes Video) dauert einen Moment, danach ist wirklich keins mehr da
            gezeichnet = false;
            endeSeit = endeSeit == 0 ? jetzt : endeSeit;
            if (jetzt - endeSeit > ENDE_MS || t == null || t.abgestuerzt()) {
                WebApp a = app;
                aus();
                a.anhalten();
            }
            return;
        }
        if (!v.zuEnde()) {
            endeSeit = 0;
        } else if (endeSeit == 0) {
            endeSeit = jetzt;
        } else if (jetzt - endeSeit > ENDE_MS) {
            WebApp a = app;
            aus();
            a.anhalten();
            return;
        }
        double[] m = Maus.ort();
        lageBerechnen(g, v);
        ziehen(g, m);
        double s = Zeichner.skala();
        float an = Math.min(1, (jetzt - seit) / ANIMATION_MS);
        an = 1 - (1 - an) * (1 - an) * (1 - an);
        float zx = x;
        float zy = y;
        float zb = b;
        float zh = h;
        if (an < 1 && von != null) {
            zx = von[0] + (x - von[0]) * an;
            zy = von[1] + (y - von[1]) * an;
            zb = von[2] + (b - von[2]) * an;
            zh = von[3] + (h - von[3]) * an;
        }
        int px = (int) Math.round(zx * s);
        int py = (int) Math.round(zy * s);
        int pb = Math.max(2, (int) Math.round(zb * s));
        int ph = Math.max(2, (int) Math.round(zh * s));
        // Die Seite behält ihr Aussehen, nur die Auflösung passt sich dem Fenster an
        app.groesse(t.breite(), t.hoehe(), TabFlaeche.skala((float) (b * s / v.ort()[2])));

        g.nextStratum();
        List<Zeichner.Ziel> neu = new ArrayList<>();
        Zeichner z = new Zeichner(g, 0, 0, g.guiWidth(), g.guiHeight(), m == null ? -1 : (int) Math.floor(m[0]), m == null ? -1 : (int) Math.floor(m[1]), 1f, neu);
        int r = (int) Math.round(4 * s);
        z.rund(zx - 1, zy - 1, zb + 2, zh + 2, 5, 0x70000000);
        var view = t.browser.getTextureView();
        if (view == null) {
            z.rund(zx, zy, zb, zh, 4, 0xFF000000);
        } else {
            float tb = t.breite();
            float th = t.hoehe();
            float[] o = v.ort();
            TabFlaeche.bild(g, view, 1 / s, px, py, pb, ph, anteil(o[0], tb), anteil(o[1], th), anteil(o[0] + o[2], tb), anteil(o[1] + o[3], th), r);
        }
        gezeichnet = true;
        if (an >= 1) {
            bedienung(z, v, m);
        }
        ziele = neu;
        if (geaendert != 0 && !zieht && jetzt - geaendert > 800) {
            geaendert = 0;
            WebAppDaten.speichern();
        }
    }

    private static float anteil(float v, float ganz) {
        return Math.max(0, Math.min(1, v / ganz));
    }

    private static void lageBerechnen(GuiGraphics g, WebAppTab.Video v) {
        WebAppDaten d = WebAppDaten.get();
        float gw = g.guiWidth();
        float gh = g.guiHeight();
        float[] m = masse(d.miniBreite * gw, v.ort()[2] / v.ort()[3], gw - 2 * RAND, gh - 2 * RAND);
        b = m[0];
        h = m[1];
        float mx;
        float my;
        if (d.miniX < 0 || d.miniY < 0) {
            // Noch nie verschoben: gegenüber vom Handy. Oben rechts kommen Mitteilungen, unten links der Chat.
            boolean handyLinks = "links".equals(HandyMod.einstellungen().position);
            mx = handyLinks ? gw - RAND - b / 2 : RAND + b / 2;
            my = handyLinks ? gh - RAND - h / 2 : Math.max(RAND, SchirmGross.obenFrei(g) + 1) + h / 2;
        } else {
            mx = d.miniX * gw;
            my = d.miniY * gh;
        }
        x = Math.max(0, Math.min(gw - b, mx - b / 2));
        y = Math.max(0, Math.min(gh - h, my - h / 2));
    }

    /** Breite und Höhe bei gleicher „Größe“: Hochkant-Videos werden so hoch, wie Quervideos breit sind. */
    static float[] masse(float groesse, float verhaeltnis, float maxB, float maxH) {
        float bb = verhaeltnis >= 1 ? groesse : groesse * verhaeltnis;
        float hh = verhaeltnis >= 1 ? groesse / verhaeltnis : groesse;
        float k = Math.min(1, Math.min(maxB / bb, maxH / hh));
        return new float[] {bb * k, hh * k};
    }

    private static void bedienung(Zeichner z, WebAppTab.Video v, double[] m) {
        boolean drauf = m != null && (ueber(m[0], m[1]) || zieht);
        float cx = x + b / 2;
        float cy = y + h / 2;
        float k = Math.max(5, Math.min(9, h * 0.13f)); // halbe Knopfgröße
        if (!drauf) {
            if (v.wartet()) {
                Bausteine.laden(z, Math.round(cx), Math.round(cy), Farben.WEISS);
            } else if (!v.laeuft() && !app.chat) {
                z.kreis(cx, cy, k * 1.2f, 0xA0000000);
                Symbole.abspielen(z, cx, cy, k * 1.1f, Farben.WEISS);
            }
            hinweis(z);
            return;
        }
        z.g.nextStratum();
        z.rund(x, y, b, h, 4, 0x60000000);
        if (app.chat) { // einen Stream hält man nicht an; praktischer ist das eigene Mikrofon
            boolean stumm = app.zustand().stumm();
            if (app.zustand().sprache()) {
                knopf(z, m, cx, cy, k * 1.4f, () -> SprachPille.mikrofon(app));
                Symbole.mikrofon(z, cx, cy, k * 1.7f, stumm ? 0xFFFF6961 : Farben.WEISS, stumm);
            }
        } else {
            knopf(z, m, cx, cy, k * 1.4f, app.seite()::umschalten);
            if (v.laeuft()) {
                Symbole.pause(z, cx, cy, k * 1.3f, Farben.WEISS);
            } else {
                Symbole.abspielen(z, cx, cy, k * 1.3f, Farben.WEISS);
            }
        }
        if (!v.live() && b > k * 9) {
            knopf(z, m, cx - k * 3.2f, cy, k, () -> app.seite().spulen(-10));
            Symbole.zurueck(z, cx - k * 3.2f, cy, k * 0.75f, Farben.WEISS);
            knopf(z, m, cx + k * 3.2f, cy, k, () -> app.seite().spulen(10));
            Symbole.weiter(z, cx + k * 3.2f, cy, k * 0.75f, Farben.WEISS);
        }
        // oben links: zurück ins Handy, oben rechts: schließen
        float ex = x + k + 3;
        float ey = y + k + 3;
        knopf(z, m, ex, ey, k, KleinesFenster::insHandy);
        z.rund(ex - k * 0.3f, ey - k * 0.55f, k * 0.6f, k * 1.1f, k * 0.15f, Farben.WEISS);
        z.rund(ex - k * 0.18f, ey - k * 0.4f, k * 0.36f, k * 0.7f, 0, 0xFF202024);
        float sx = x + b - k - 3;
        knopf(z, m, sx, ey, k, () -> {
            WebApp a = app;
            aus();
            a.anhalten();
        });
        for (int i = -4; i <= 4; i++) {
            float w = i * k * 0.1f;
            z.rund(sx + w - k * 0.07f, ey + w - k * 0.07f, k * 0.16f, k * 0.16f, 0, Farben.WEISS);
            z.rund(sx + w - k * 0.07f, ey - w - k * 0.07f, k * 0.16f, k * 0.16f, 0, Farben.WEISS);
        }
    }

    private static void knopf(Zeichner z, double[] m, float cx, float cy, float r, Runnable aktion) {
        boolean ueber = Math.hypot(m[0] - cx, m[1] - cy) <= r;
        z.kreis(cx, cy, r, ueber ? 0xE0505058 : 0xC0202024);
        z.klickbar(Math.round(cx - r), Math.round(cy - r), Math.round(2 * r), Math.round(2 * r), aktion);
    }

    /** In den ersten Malen steht darunter, wie man an die Maus kommt. */
    private static void hinweis(Zeichner z) {
        float s = (System.currentTimeMillis() - seit) / 1000f;
        if (!hinweis || s > 7 || Minecraft.getInstance().screen != null) {
            return;
        }
        String taste = HandyMod.tasteKlicken().getTranslatedKeyMessage().getString();
        String t = taste + ("umschalten".equals(HandyMod.einstellungen().bedienen) ? " drücken" : " halten") + ": verschieben, Größe, schließen";
        float a = Math.min(1, Math.min(s * 4, (7 - s) * 2));
        float w = z.font.width(t) * 0.75f + 10;
        float hx = Math.max(2, Math.min(z.b - w - 2, x + (b - w) / 2));
        float hy = y + h + 14 < z.h ? y + h + 3 : y - 14;
        z.rund(hx, hy, w, 11, 5.5f, Math.round(0xC0 * a) << 24 | 0x18181C);
        Bausteine.kleinMitte(z, Math.round(hx + w / 2), Math.round(hy + 3), Math.round(w), 0.75f, Farben.mitAlpha(Farben.WEISS, Math.max(5, Math.round(255 * a))), t);
    }

    private static void insHandy() {
        WebApp a = app;
        HandyIntegration.oeffnen(a.neueSeite());
    }

    // ------------------------------------------------------------------ Maus

    /** Linksklick. @return true, wenn er dem kleinen Fenster galt */
    public static boolean klick(double mx, double my) {
        if (!ueber(mx, my)) {
            return false;
        }
        for (int i = ziele.size() - 1; i >= 0; i--) {
            if (ziele.get(i).trifft(mx, my)) {
                ziele.get(i).aktion().run();
                return true;
            }
        }
        zieht = true;
        bewegt = false;
        startX = mx;
        startY = my;
        abstandX = mx - (x + b / 2);
        abstandY = my - (y + h / 2);
        return true;
    }

    private static void ziehen(GuiGraphics g, double[] m) {
        if (!zieht) {
            return;
        }
        if (m != null) {
            bewegt |= Math.hypot(m[0] - startX, m[1] - startY) > 2;
            if (bewegt) {
                WebAppDaten d = WebAppDaten.get();
                d.miniX = (float) Math.max(b / 2, Math.min(g.guiWidth() - b / 2, m[0] - abstandX)) / g.guiWidth();
                d.miniY = (float) Math.max(h / 2, Math.min(g.guiHeight() - h / 2, m[1] - abstandY)) / g.guiHeight();
                x = d.miniX * g.guiWidth() - b / 2;
                y = d.miniY * g.guiHeight() - h / 2;
                geaendert = System.currentTimeMillis();
            }
        }
        if (m == null || !MausTaste.links()) {
            zieht = false;
        }
    }

    /** Mausrad über dem Fenster: Größe. @return true, wenn verbraucht */
    public static boolean rad(double mx, double my, double delta) {
        if (!ueber(mx, my)) {
            return false;
        }
        WebAppDaten d = WebAppDaten.get();
        d.miniBreite = WebAppDaten.gueltig(d.miniBreite * (float) Math.pow(1.08, delta), WebAppDaten.MINI_MIN, WebAppDaten.MINI_MAX, 0.26f);
        geaendert = System.currentTimeMillis();
        return true;
    }
}
