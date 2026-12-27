package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.hand.InventarHandy;
import de.ja45.handy.erweiterung.hand.Schirmecken;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.KlickOrt;
import de.ja45.handy.erweiterung.ui.Maus;
import de.ja45.handy.erweiterung.ui.MausTaste;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.BedienScreen;
import de.ja45.handy.mod.ModEinstellungen;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Gehaeuse;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;

/**
 * Das Handy auf der langen Seite: Geht ein Video ins Vollbild, dreht es sich aus der Hand ins Querformat und schwebt frei.
 * Ziehen verschiebt es über den ganzen Bildschirm, das Mausrad ändert die Größe; beides bleibt gespeichert.
 */
public final class QuerHandy {
    /** So weit bleibt eine Seite im Querformat vom Rand weg: links liegt die Kamera, und die Ecken sind rund. */
    static final int INSEL = 14;
    /** Nur für Tests änderbar (Zeitlupe). */
    static float drehMs = 300;
    private static final float GLEIT_MS = 160;
    /** Ab so viel Weg (GUI-Einheiten) ist es Ziehen und kein Tippen mehr. */
    private static final double ZIEHEN_AB = 3;

    private enum Griff { KEINER, TIPPEN, REGLER, SCHIEBEN }

    /** 0 = hochkant in der Hand, 1 = quer. */
    private static float drehung;
    private static float gleiten;
    private static long letztesBild;
    private static boolean aktiv;
    private static WebAppSeite seite;
    // Lage der quer liegenden Fläche in GUI-Einheiten
    private static float x;
    private static float y;
    private static float b;
    private static float h;
    private static float faktor = 1;
    private static Gehaeuse.Bereich schirm;
    private static List<Zeichner.Ziel> ziele = List.of();
    // Maus
    private static Griff griff = Griff.KEINER;
    private static double startX;
    private static double startY;
    private static double abstandX;
    private static double abstandY;
    private static long geaendert;
    // Hinweis zur Bedienung
    private static long hinweisSeit;

    private QuerHandy() {
    }

    static void registrieren() {
        // Im Chat von Minecraft liegt die Maus frei: auch dort lässt sich das Handy verschieben
        ScreenEvents.AFTER_INIT.register((mc, screen, breite, hoehe) -> {
            if (screen instanceof ChatScreen) {
                ScreenMouseEvents.allowMouseClick(screen).register((s, k) -> k.button() != 0 || !(klick(k.x(), k.y()) || KleinesFenster.klick(k.x(), k.y())));
                ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, hor, ver) -> !(ueber(mx, my) && rad(ver) || KleinesFenster.rad(mx, my, ver)));
            } else if (screen instanceof BedienScreen) {
                // Beim Tippen ignoriert das Handy den Rechtsklick sonst. In Discord steht der Cursor nach jeder Nachricht noch im Textfeld,
                // und in eingebetteten Seiten weiß niemand, ob dort überhaupt eins ist
                ScreenMouseEvents.allowMouseClick(screen).register((s, k) -> {
                    HandyAnzeige handy = HandyMod.anzeige();
                    if (k.button() != 1 || !handy.offen() || !handy.tippt() || !(handy.aktuelle() instanceof WebAppSeite seite)
                            || !seite.app.chat && !seite.app.zustand().fremdes()) {
                        return true;
                    }
                    seite.fokusLoesen();
                    handy.zurueck();
                    return false;
                });
            }
        });
    }

    /** Liegt das Handy gerade quer (oder dreht es sich)? Dann gibt es das hochkante nicht. */
    public static boolean aktiv() {
        return aktiv && (HandyMod.anzeige().offen() || System.currentTimeMillis() - letztesBild < 250);
    }

    /** Für Tests und das Inventar: {x, y, Breite, Höhe} in GUI-Einheiten, oder null. */
    public static float[] lage() {
        return aktiv() && drehung >= 1 ? new float[] {x, y, b, h} : null;
    }

    public static boolean ueber(double mx, double my) {
        return aktiv() && mx >= x && mx < x + b && my >= y && my < y + h;
    }

    private static float verhaeltnis(ModEinstellungen e) {
        return Gehaeuse.verhaeltnis(e.modell);
    }

    /**
     * Zeichnet das Handy quer, wenn es quer liegt oder sich gerade dreht.
     *
     * @param hx Lage des hochkanten Handys (Start der Drehung)
     * @return false: bitte wie immer hochkant zeichnen
     */
    public static boolean zeichnen(HandyAnzeige handy, GuiGraphics g, ModEinstellungen e, float hx, float hy, float hb) {
        long jetzt = System.currentTimeMillis();
        boolean soll = handy.aktuelle() instanceof WebAppSeite s && s.app().quer();
        float dt = jetzt - letztesBild;
        if (dt > 250) { // kommt gerade erst ins Bild: ohne Drehung, dafür gleitet es herein
            drehung = soll ? 1 : 0;
            gleiten = 0;
            griff = Griff.KEINER;
        }
        letztesBild = jetzt;
        if (soll && drehung == 0) {
            hinweisSeit = 0;
        }
        drehung = schritt(drehung, soll, dt / drehMs);
        gleiten = schritt(gleiten, handy.offen(), dt / GLEIT_MS);
        aktiv = drehung > 0;
        if (!aktiv) {
            ziele = List.of();
            return false;
        }
        if (soll) {
            seite = (WebAppSeite) handy.aktuelle();
        }
        lageBerechnen(g, e);
        double[] m = drehung >= 1 && gleiten >= 1 ? Maus.ort() : null;
        if (griff != Griff.KEINER) {
            griffFuehren(g, m);
            lageBerechnen(g, e);
        }
        zeichnen(handy, g, e, hx, hy, hb, m, soll);
        return true;
    }

    private static float schritt(float v, boolean hin, float um) {
        return Math.max(0, Math.min(1, v + (hin ? um : -um)));
    }

    /** Größe und Platz aus den gemerkten Anteilen, immer ganz im Fenster und auf ganzen Bildpunkten. */
    private static void lageBerechnen(GuiGraphics g, ModEinstellungen e) {
        WebAppDaten d = WebAppDaten.get();
        float gw = g.guiWidth();
        float gh = g.guiHeight();
        float v = verhaeltnis(e);
        b = Math.min(d.querBreite * gw, (gh - 2) * v);
        h = b / v;
        double s = Zeichner.skala();
        x = (float) (Math.round(Math.max(0, Math.min(gw - b, d.querX * gw - b / 2)) * s) / s);
        y = (float) (Math.round(Math.max(0, Math.min(gh - h, d.querY * gh - h / 2)) * s) / s);
        faktor = b / (HandyAnzeige.EINHEITEN_B * v);
    }

    private static void zeichnen(HandyAnzeige handy, GuiGraphics g, ModEinstellungen e, float hx, float hy, float hb, double[] m, boolean soll) {
        int kurz = HandyAnzeige.EINHEITEN_B;
        int lang = Math.round(kurz * verhaeltnis(e));
        float t = weich(drehung);
        float f = mischen(hb / kurz, faktor, t);
        float runter = (1 - weich(gleiten)) * (g.guiHeight() - y + 4);
        g.nextStratum();
        g.pose().pushMatrix();
        if (t >= 1) {
            g.pose().translate(x, y + runter);
            g.pose().scale(f, f);
        } else { // um die Mitte drehen: oben wird links
            g.pose().translate(mischen(hx + hb / 2, x + b / 2, t), mischen(hy + hb * verhaeltnis(e) / 2, y + h / 2, t) + runter);
            g.pose().rotate((float) Math.toRadians(90 * (1 - t)));
            g.pose().scale(f, f);
            g.pose().translate(-lang / 2f, -kurz / 2f);
        }
        List<Zeichner.Ziel> neu = new ArrayList<>();
        Zeichner rahmen = new Zeichner(g, 0, 0, kurz, lang, -1, -1, f, new ArrayList<>());
        gedreht(g, kurz, () -> schirm = Gehaeuse.rahmen(rahmen, e.modell, e.farbe, 0, 0, kurz, lang));
        double[] lokal = m == null ? null : new double[] {(m[0] - x) / f, (m[1] - y) / f};
        Zeichner z = new Zeichner(g, schirm.y(), kurz - schirm.x() - schirm.b(), schirm.h(), schirm.b(), lokal == null ? -1 : (int) Math.floor(lokal[0]),
                lokal == null ? -1 : (int) Math.floor(lokal[1]), f, neu);
        if (t >= 1 && handy.offen()) {
            z.schere(z.x, z.y, z.x + z.b, z.y + z.h);
            seite.zeichnenQuer(z, handy, lokal, x, y, f);
            hinweis(z);
            z.schereAus();
        } else {
            z.rund(z.x, z.y, z.b, z.h, schirm.radius(), 0xFF000000); // gleitet es hinaus, ist das Video schon im kleinen Fenster
            if (handy.offen() && soll) {
                seite.zeichnenDrehend(z, new Zeichner(g, z.x, z.y, z.b, z.h, -1, -1, faktor, new ArrayList<>()));
            } else if (handy.offen() && handy.aktuelle() == seite) {
                seite.hochkantVorbereiten();
            }
        }
        g.nextStratum();
        gedreht(g, kurz, () -> Schirmecken.kamera(rahmen, e.modell, schirm)); // Ecken deckt nichts ab: Der Inhalt ist schon rund
        g.pose().popMatrix();
        ziele = t >= 1 ? neu : List.of();
        if (geaendert != 0 && griff == Griff.KEINER && System.currentTimeMillis() - geaendert > 800) {
            geaendert = 0;
            WebAppDaten.speichern();
        }
    }

    static float radius() {
        return schirm == null ? 0 : schirm.radius();
    }

    /** Zeichnet in hochkanten Koordinaten: Das Gehäuse der HandyMod kennt nur das stehende Handy. */
    private static void gedreht(GuiGraphics g, int kurz, Runnable was) {
        g.pose().pushMatrix();
        g.pose().translate(0, kurz);
        g.pose().rotate((float) Math.toRadians(-90));
        was.run();
        g.pose().popMatrix();
    }

    private static float weich(float t) {
        return t * t * (3 - 2 * t);
    }

    private static float mischen(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** In den ersten Malen kurz einblenden, was man mit der Maus machen kann. */
    private static void hinweis(Zeichner z) {
        WebAppDaten d = WebAppDaten.get();
        long jetzt = System.currentTimeMillis();
        if (hinweisSeit == 0) {
            hinweisSeit = d.hinweisQuer < 3 && Maus.ort() != null ? jetzt : -1;
            if (hinweisSeit > 0) {
                d.hinweisQuer++;
                WebAppDaten.speichern();
            }
        }
        float s = (jetzt - hinweisSeit) / 1000f;
        if (hinweisSeit < 0 || s > 6) {
            return;
        }
        float a = Math.min(1, Math.min(s * 4, (6 - s) * 2));
        boolean video = seite.app().vollbild();
        String t = video ? "Ziehen: verschieben  ·  Mausrad: Größe  ·  Rechtsklick: zurück" : "Unten oder am Rand ziehen: verschieben  ·  dort Mausrad: Größe";
        z.g.nextStratum();
        int w = Math.min(z.b - 60, Math.round(z.font.width(t) * 0.8f) + 16);
        z.rund(z.x + (z.b - w) / 2f, z.y + 8, w, 14, 7, Math.round(0xD0 * a) << 24 | 0x18181C);
        Bausteine.kleinMitte(z, z.x + z.b / 2, z.y + 12, w - 8, 0.8f, Farben.mitAlpha(Farben.WEISS, Math.max(5, Math.round(255 * a))), t,
                video ? "Ziehen: verschieben  ·  Mausrad: Größe" : "Unten ziehen: verschieben");
    }

    // ------------------------------------------------------------------ Maus

    /** Linksklick. @return true, wenn er dem quer liegenden Handy galt */
    public static boolean klick(double mx, double my) {
        if (!aktiv() || !ueber(mx, my)) {
            return false;
        }
        if (drehung < 1 || gleiten < 1 || schirm == null) {
            return true;
        }
        double lx = (mx - x) / faktor;
        double ly = (my - y) / faktor;
        KlickOrt.setzen((float) lx, (float) ly);
        WebApp app = seite.app();
        startX = mx;
        startY = my;
        abstandX = mx - (x + b / 2);
        abstandY = my - (y + h / 2);
        boolean drin = lx >= schirm.y() && lx < schirm.y() + schirm.h() && ly >= HandyAnzeige.EINHEITEN_B - schirm.x() - schirm.b()
                && ly < HandyAnzeige.EINHEITEN_B - schirm.x();
        if (app.vollbild() && drin) {
            for (int i = ziele.size() - 1; i >= 0; i--) { // im Vollbild nur Drehknopf und Rückfragen von Discord
                if (ziele.get(i).trifft(lx, ly)) {
                    ziele.get(i).aktion().run();
                    return true;
                }
            }
        }
        if (app.vollbild() && drin && app.seite() != null) {
            // Video: Tippen gehört der Seite, Ziehen verschiebt das Handy – außer auf Reglern wie der Zeitleiste
            float sx = seite.flaeche().sx(lx);
            float sy = seite.flaeche().sy(ly);
            seite.fokusNehmen();
            seite.finger().druecken(app, sx, sy);
            griff = aufRegler(app, sx, sy) ? Griff.REGLER : Griff.TIPPEN;
            return true;
        }
        seite.fokusLoesen();
        for (int i = ziele.size() - 1; drin && i >= 0; i--) {
            if (ziele.get(i).trifft(lx, ly)) {
                ziele.get(i).aktion().run();
                return true;
            }
        }
        griff = Griff.SCHIEBEN; // am Rahmen oder an der Leiste unten angefasst
        return true;
    }

    private static boolean aufRegler(WebApp app, float sx, float sy) {
        for (float[] r : app.zustand().regler()) {
            if (sx >= r[0] - 6 && sx < r[0] + r[2] + 6 && sy >= r[1] && sy < r[1] + r[3]) {
                return true;
            }
        }
        return false;
    }

    private static void griffFuehren(GuiGraphics g, double[] m) {
        Finger finger = seite.finger();
        if (m != null) {
            double weg = Math.hypot(m[0] - startX, m[1] - startY);
            if (griff == Griff.TIPPEN && weg > ZIEHEN_AB) {
                finger.abbrechen();
                griff = Griff.SCHIEBEN;
            }
            if (griff == Griff.SCHIEBEN && (weg > ZIEHEN_AB || geaendert != 0)) {
                WebAppDaten d = WebAppDaten.get();
                float gw = g.guiWidth();
                float gh = g.guiHeight();
                d.querX = (float) Math.max(b / 2, Math.min(gw - b / 2, m[0] - abstandX)) / gw;
                d.querY = (float) Math.max(h / 2, Math.min(gh - h / 2, m[1] - abstandY)) / gh;
                geaendert = System.currentTimeMillis();
            } else if (griff == Griff.REGLER) {
                finger.bewegen(seite.flaeche().sx((m[0] - x) / faktor), seite.flaeche().sy((m[1] - y) / faktor));
            }
        }
        if (m == null || !MausTaste.links()) {
            finger.loslassen(); // nach dem Verschieben hat sie schon nichts mehr
            griff = Griff.KEINER;
        }
        if (finger.halten()) {
            griff = Griff.KEINER; // sonst zöge die Maus auf dem Weg zum Menü das ganze Handy mit
        }
    }

    /** Mausrad: im Vollbild die Größe, sonst rollt es die Seite. @return true, wenn verbraucht */
    public static boolean rad(double delta) {
        if (!aktiv() || drehung < 1) {
            return false;
        }
        if (!seite.app().vollbild()) {
            double[] m = Maus.ort();
            boolean rahmen = m != null && ueber(m[0], m[1]) && ((m[1] - y) / faktor > HandyAnzeige.EINHEITEN_B - schirm.x() - WebAppSeite.UNTEN
                    || (m[0] - x) / faktor < schirm.y() + INSEL || (m[0] - x) / faktor > schirm.y() + schirm.h() - INSEL);
            if (!rahmen) {
                return seite.rad(delta, HandyMod.anzeige());
            }
        }
        WebAppDaten d = WebAppDaten.get();
        Minecraft mc = Minecraft.getInstance();
        float gw = mc.getWindow().getGuiScaledWidth();
        float gh = mc.getWindow().getGuiScaledHeight();
        float groesste = Math.min(WebAppDaten.QUER_MAX, (gh - 2) * verhaeltnis(HandyMod.einstellungen()) / gw);
        d.querBreite = Math.max(WebAppDaten.QUER_MIN, Math.min(groesste, Math.min(d.querBreite, groesste) * (float) Math.pow(1.07, delta)));
        geaendert = System.currentTimeMillis();
        return true;
    }

    /** Im Inventar zeichnet {@link InventarHandy}; der Platz ist derselbe wie im Spiel. */
    public static boolean rechtsklick(double mx, double my) {
        if (!ueber(mx, my)) {
            return false;
        }
        HandyMod.anzeige().zurueck();
        return true;
    }
}
