package de.ja45.handy.erweiterung.hand;

import de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff;
import de.ja45.handy.erweiterung.storage.JsonDatei;
import de.ja45.handy.erweiterung.webapp.QuerHandy;
import de.ja45.handy.mod.ModEinstellungen;
import de.ja45.handy.mod.ui.Gehaeuse;
import de.ja45.handy.mod.ui.HandyAnzeige;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

/**
 * Das Handy liegt in der Hand: räumlich gedreht mit Perspektive und sichtbarem Gehäuse, es schwingt beim
 * Umsehen nach und wird vom Minecraft-Arm des Spielers (mit seinem echten Skin) gehalten.
 *
 * Beim Bedienen dreht es sich flach, dann wird es wieder direkt gezeichnet – Tippen stimmt genau.
 */
public final class HandHalter {
    private static final HandyLage LAGE = new HandyLage();
    private static final int RASTER_X = 10;
    private static final int RASTER_Y = 20;
    private static long letzterFrame;
    private static JsonDatei<HandDaten> datei;
    private static HandDaten daten = new HandDaten();
    private static boolean fehlerGemeldet;
    private static long sichtbarBis;
    private static boolean linksGehalten;
    /** Lage des zuletzt schräg gezeichneten Handys, damit Klicks auf das sichtbare (gedrehte) Bild treffen. */
    private static HandyLage.Projektion klickLage;
    private static float klickX;
    private static float klickY;
    private static float klickB;
    private static float klickH;
    /** Wo das Handy (in der flachen Lage) auf dem Monitor liegt. Beim Zeichnen selbst gilt noch der Ort auf der Leinwand. */
    private static float ortX;
    private static float ortY;
    /** Größe des Handys auf der Leinwand (für das kleine Handy in der F5-Ansicht). */
    static float bildB;
    static float bildH;

    /** Hält gerade eine Hand das Handy (im Spiel sichtbar)? {@code links}: welche Hand gefragt ist. */
    public static boolean haeltHandy(boolean links) {
        return daten.an && System.currentTimeMillis() < sichtbarBis && linksGehalten == links;
    }

    private HandHalter() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("hand.json"), HandDaten.class, HandDaten::new);
        daten = datei.laden();
    }

    public static boolean an() {
        return daten.an;
    }

    public static void setzen(boolean an) {
        daten.an = an;
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    public static HandyLage lage() {
        return LAGE;
    }

    static boolean links(ModEinstellungen e) {
        return !"rechts".equals(e.position);
    }

    /** Ersetzt das Zeichnen des Handys im HUD. */
    public static void zeichnen(HandyAnzeige handy, GuiGraphics g, ModEinstellungen e, int x, int y, int b, int mausX, int mausY) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) {
            return; // im Inventar zeichnet InventarHandy das Handy flach neben das Inventar
        }
        klickLage = null;
        if (!daten.an || p == null) {
            if (!QuerHandy.zeichnen(handy, g, e, x, y, b)) {
                gerade(handy, g, e, x, y, b, mausX, mausY);
            }
            return;
        }
        y = Math.max(4, y - Math.round(b * 0.62f)); // anheben: unten Platz für den Arm
        long jetzt = System.nanoTime();
        float dt = letzterFrame == 0 ? 0f : (jetzt - letzterFrame) / 1e9f;
        letzterFrame = jetzt;
        LAGE.schritt(dt, handy.bedient(), p.getYRot(), p.getXRot(), b);
        if (QuerHandy.zeichnen(handy, g, e, x, y, b)) {
            return; // liegt für ein Video quer und schwebt frei, ohne Arm
        }
        boolean links = links(e);
        float h = b * Gehaeuse.verhaeltnis(e.modell);
        HandyLage.Projektion pr = LAGE.projektion(x, y, b, h, links, g.guiWidth() / 2f, g.guiHeight() / 2f);
        float s = links ? 1 : -1;

        sichtbarBis = System.currentTimeMillis() + 200;
        linksGehalten = links;
        bildB = b;
        bildH = h;
        if (mc.options.getCameraType().isFirstPerson()) {
            Arm3D.zeichnen(g, p, links, pr, b, h);
        } // sonst hält die Figur selbst das Handy (HandyInHand)

        if (LAGE.schraeg() < 0.01f) {
            gerade(handy, g, e, x, y, b, mausX, mausY); // Tippflächen exakt
            return;
        }
        ortX = x;
        ortY = y;
        try {
            GuiGraphics leinwand = Handy3D.leinwand();
            handy.zeichnen(leinwand, e, Handy3D.RAND, Handy3D.RAND, b, -1, -1);
            Handy3D.ausfuehren();
        } catch (RuntimeException ex) {
            if (!fehlerGemeldet) {
                fehlerGemeldet = true;
                de.ja45.handy.erweiterung.HandyErweiterung.LOG.warn("[HandyErweiterung] 3D-Handy nicht möglich, zeichne flach", ex);
            }
            handy.zeichnen(g, e, x, y, b, mausX, mausY);
            return;
        }
        // Tippflächen gehören zur flachen Lage (wichtig, sobald man bedient)
        ((HandyAnzeigeZugriff) (Object) handy).handyErweiterung$setUrsprungX(x);
        ((HandyAnzeigeZugriff) (Object) handy).handyErweiterung$setUrsprungY(y);

        klickLage = pr;
        klickX = x;
        klickY = y;
        klickB = b;
        klickH = h;
        gehaeuse(g, e, pr, b, h);
        bildschirm(g, pr, b, h, radius(e, b), 0);
    }

    private static float radius(ModEinstellungen e, float b) {
        return b * ("klassisch".equals(e.modell) ? 0.12f : 0.15f);
    }

    /**
     * Das Handy gerade von vorn, Bildpunkt für Bildpunkt wie gezeichnet. Auch hier geht es über die Leinwand, denn nur so
     * lässt es sich rund ausschneiden: Die Ecken des (eckigen) Bildschirms standen sonst schwarz über das Gehäuse hinaus.
     */
    static void gerade(HandyAnzeige handy, GuiGraphics g, ModEinstellungen e, int x, int y, int b, int mausX, int mausY) {
        ortX = x;
        ortY = y;
        try {
            GuiGraphics leinwand = Handy3D.leinwand();
            handy.zeichnen(leinwand, e, Handy3D.RAND, Handy3D.RAND, b, mausX < 0 ? -1 : mausX - x + Handy3D.RAND, mausY < 0 ? -1 : mausY - y + Handy3D.RAND);
            Handy3D.ausfuehren();
        } catch (RuntimeException ex) {
            handy.zeichnen(g, e, x, y, b, mausX, mausY);
            return;
        }
        HandyAnzeigeZugriff z = (HandyAnzeigeZugriff) (Object) handy;
        z.handyErweiterung$setUrsprungX(x);
        z.handyErweiterung$setUrsprungY(y);
        Gehaeuse.Bereich s = handy.bildschirm();
        z.handyErweiterung$setBildschirm(new Gehaeuse.Bereich(s.x() - Handy3D.RAND + x, s.y() - Handy3D.RAND + y, s.b(), s.h(), s.radius()));
        float h = b * Gehaeuse.verhaeltnis(e.modell);
        float mx = x + b / 2f;
        float my = y + h / 2;
        g.nextStratum();
        bildschirm(g, (lx, ly, lz) -> new float[] {mx + lx, my + ly, 0}, b, h, radius(e, b), b / 360f);
    }

    public static float ortX() {
        return ortX;
    }

    public static float ortY() {
        return ortY;
    }

    /** Liegt das Handy flach zum Spieler (dann stimmen Mauskoordinaten direkt)? */
    public static boolean flach() {
        return klickLage == null;
    }

    /**
     * Rechnet einen Mausklick auf das gerade schräg gezeichnete Handy in die flache Lage um, in der die
     * Tippflächen liegen. {@code null}, wenn das Handy flach liegt (dann stimmt der Klick schon).
     */
    public static double[] flachePosition(double mx, double my) {
        HandyLage.Projektion pr = klickLage;
        if (pr == null) {
            return null;
        }
        float[] l = umkehren(pr, (float) mx, (float) my);
        if (l == null) {
            return null;
        }
        return new double[] {klickX + l[0] + klickB / 2, klickY + l[1] + klickH / 2};
    }

    /** Für Tests: wo ein Punkt der flachen Lage gerade auf dem Bildschirm zu sehen ist. */
    public static double[] sichtbarePosition(double fx, double fy) {
        HandyLage.Projektion pr = klickLage;
        if (pr == null) {
            return new double[] {fx, fy};
        }
        float[] p = pr.punkt((float) (fx - klickX - klickB / 2), (float) (fy - klickY - klickH / 2), 0);
        return new double[] {p[0], p[1]};
    }

    /** Sucht den lokalen Punkt (Mitte = 0) auf der Bildschirmfläche, der auf (mx, my) abgebildet wird (Newton-Verfahren). */
    static float[] umkehren(HandyLage.Projektion pr, float mx, float my) {
        float lx = 0;
        float ly = 0;
        float eps = 0.5f;
        for (int i = 0; i < 30; i++) {
            float[] p = pr.punkt(lx, ly, 0);
            float ex = p[0] - mx;
            float ey = p[1] - my;
            if (Math.abs(ex) < 0.01f && Math.abs(ey) < 0.01f) {
                break;
            }
            float[] px = pr.punkt(lx + eps, ly, 0);
            float[] py = pr.punkt(lx, ly + eps, 0);
            float a = (px[0] - p[0]) / eps;
            float c = (px[1] - p[1]) / eps;
            float bb = (py[0] - p[0]) / eps;
            float d = (py[1] - p[1]) / eps;
            float det = a * d - bb * c;
            if (Math.abs(det) < 1e-6f) {
                return null;
            }
            lx -= (d * ex - bb * ey) / det;
            ly -= (-c * ex + a * ey) / det;
            if (!Float.isFinite(lx) || !Float.isFinite(ly)) {
                return null;
            }
        }
        return new float[] {lx, ly};
    }

    // ------------------------------------------------------------------ 3D-Gehäuse

    /** Umriss des Handys (abgerundetes Rechteck) in lokalen Koordinaten. */
    private static List<float[]> umriss(float b, float h, float r) {
        List<float[]> l = new ArrayList<>();
        float[][] mitten = {{b / 2 - r, -h / 2 + r}, {b / 2 - r, h / 2 - r}, {-b / 2 + r, h / 2 - r}, {-b / 2 + r, -h / 2 + r}};
        for (int ecke = 0; ecke < 4; ecke++) {
            for (int i = 0; i <= 6; i++) {
                double w = Math.toRadians(-90 + ecke * 90 + i * 15);
                l.add(new float[] {mitten[ecke][0] + (float) Math.cos(w) * r, mitten[ecke][1] + (float) Math.sin(w) * r});
            }
        }
        return l;
    }

    private static void gehaeuse(GuiGraphics g, ModEinstellungen e, HandyLage.Projektion pr, float b, float h) {
        float r = b * ("klassisch".equals(e.modell) ? 0.12f : 0.15f);
        float tiefe = b * 0.17f;
        int farbe = mischen(0xFF000000 | (e.farbe & 0xFFFFFF), 0xFFA8AEB6, 0.6f); // Metallrahmen
        List<float[]> um = umriss(b, h, r);
        record Seite(float[] a, float[] b, float[] c, float[] d, float tiefe, int farbe) {
        }
        List<Seite> seiten = new ArrayList<>();
        for (int i = 0; i < um.size(); i++) {
            float[] p = um.get(i);
            float[] q = um.get((i + 1) % um.size());
            float[] v1 = pr.punkt(p[0], p[1], 0);
            float[] v2 = pr.punkt(q[0], q[1], 0);
            float[] h2 = pr.punkt(q[0], q[1], tiefe);
            float[] h1 = pr.punkt(p[0], p[1], tiefe);
            // Licht von oben links: Kanten nach oben hell, nach unten dunkel
            float nx = q[1] - p[1];
            float ny = -(q[0] - p[0]);
            float len = (float) Math.max(1e-4, Math.hypot(nx, ny));
            float licht = 0.75f + 0.45f * ((-nx * 0.5f - ny * 0.85f) / len);
            int c = dunkler(farbe, Math.max(0.25f, Math.min(1f, licht)));
            seiten.add(new Seite(v1, v2, h2, h1, (v1[2] + v2[2] + h1[2] + h2[2]) / 4, c));
        }
        seiten.sort((a2, b2) -> Float.compare(b2.tiefe(), a2.tiefe())); // hinten zuerst
        Handy3D.Flaeche f = new Handy3D.Flaeche(false);
        // Rückseite als Abschluss
        float[] mitte = pr.punkt(0, 0, tiefe);
        for (int i = 0; i < um.size(); i++) {
            float[] p = um.get(i);
            float[] q = um.get((i + 1) % um.size());
            float[] a = pr.punkt(p[0], p[1], tiefe);
            float[] c = pr.punkt(q[0], q[1], tiefe);
            int dunkel = dunkler(farbe, 0.3f);
            f.viereck(farbig(mitte, dunkel), farbig(a, dunkel), farbig(c, dunkel), farbig(mitte, dunkel));
        }
        for (Seite sei : seiten) {
            f.viereck(farbig(sei.a(), sei.farbe()), farbig(sei.d(), sei.farbe()), farbig(sei.c(), sei.farbe()), farbig(sei.b(), sei.farbe()));
        }
        g.guiRenderState.submitGuiElement(f);
    }

    private static float[] farbig(float[] p, int farbe) {
        return new float[] {p[0], p[1], 0, 0, farbe};
    }

    /**
     * Das Handy-Bild als feines Gitter, jeder Punkt einzeln projiziert (echte Perspektive).
     * Das Gitter wird auf den abgerundeten Umriss des Gehäuses zugeschnitten, damit die Ecken des
     * Bildes nicht über das 3D-Gehäuse hinausragen (bei großen Eckradien sonst sichtbare Spitzen).
     *
     * @param rand so weit reicht das Bild über den Umriss hinaus (die helle Kante des Gehäuses)
     */
    private static void bildschirm(GuiGraphics g, HandyLage.Projektion pr, float ib, float ih, float ir, float rand) {
        Handy3D.Flaeche f = new Handy3D.Flaeche(true);
        float b = ib + 2 * rand;
        float h = ih + 2 * rand;
        float r = ir + rand;
        float[] xs = teilung(b, r, RASTER_X);
        float[] ys = teilung(h, r, RASTER_Y);
        float[][][] punkte = new float[ys.length][xs.length][];
        for (int j = 0; j < ys.length; j++) {
            for (int i = 0; i < xs.length; i++) {
                float[] l = inUmriss(xs[i] - b / 2, ys[j] - h / 2, b, h, r);
                float[] p = pr.punkt(l[0], l[1], 0);
                float[] uv = Handy3D.uv(Handy3D.RAND + l[0] + ib / 2, Handy3D.RAND + l[1] + ih / 2);
                punkte[j][i] = new float[] {p[0], p[1], uv[0], uv[1], 0xFFFFFFFF};
            }
        }
        for (int j = 0; j + 1 < ys.length; j++) {
            for (int i = 0; i + 1 < xs.length; i++) {
                f.viereck(punkte[j][i], punkte[j + 1][i], punkte[j + 1][i + 1], punkte[j][i + 1]);
            }
        }
        g.guiRenderState.submitGuiElement(f);
    }

    /** Gleichmäßige Teilung von 0..laenge, an beiden Rändern im Eckbereich feiner (für die Rundung). */
    static float[] teilung(float laenge, float r, int schritte) {
        java.util.TreeSet<Float> t = new java.util.TreeSet<>();
        for (int i = 0; i <= schritte; i++) {
            t.add(laenge * i / schritte);
        }
        for (int k = 1; k < 8; k++) {
            float d = r * (1f - (float) Math.cos(Math.toRadians(k * 90.0 / 8)));
            t.add(d);
            t.add(laenge - d);
        }
        t.add(r);
        t.add(laenge - r);
        float[] a = new float[t.size()];
        int n = 0;
        for (float v : t) {
            a[n++] = v;
        }
        return a;
    }

    /** Schiebt einen Punkt (lokal, Mitte = 0) auf den abgerundeten Umriss, wenn er in einer Ecke außerhalb liegt. */
    static float[] inUmriss(float x, float y, float b, float h, float r) {
        float mx = b / 2 - r;
        float my = h / 2 - r;
        float ax = Math.abs(x);
        float ay = Math.abs(y);
        if (r <= 0 || ax <= mx || ay <= my) {
            return new float[] {x, y};
        }
        float dx = ax - mx;
        float dy = ay - my;
        float d = (float) Math.hypot(dx, dy);
        if (d <= r) {
            return new float[] {x, y};
        }
        float k = r / d;
        return new float[] {Math.signum(x) * (mx + dx * k), Math.signum(y) * (my + dy * k)};
    }

    private static int mischen(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bb = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (gg << 8) | bb;
    }

    private static int dunkler(int c, float f) {
        int r = Math.min(255, (int) (((c >> 16) & 255) * f));
        int gg = Math.min(255, (int) (((c >> 8) & 255) * f));
        int bb = Math.min(255, (int) ((c & 255) * f));
        return (c & 0xFF000000) | (r << 16) | (gg << 8) | bb;
    }
}
