package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.BrowserSeite;
import de.ja45.handy.erweiterung.browser.TabFlaeche;
import de.ja45.handy.erweiterung.hand.HandHalter;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.KlickOrt;
import de.ja45.handy.erweiterung.ui.Maus;
import de.ja45.handy.erweiterung.ui.MausTaste;
import de.ja45.handy.erweiterung.ui.TastenSpiel;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import org.lwjgl.glfw.GLFW;

/**
 * YouTube, Twitch oder Discord im Handy: die echte Webseite in Handy-Ansicht, bedient mit dem Finger. Im Vollbild legt sich das Handy
 * auf die lange Seite ({@link QuerHandy}); verlässt man die App, läuft das Video klein weiter ({@link KleinesFenster}).
 */
public abstract class WebAppSeite implements TastenSpiel {
    private static final int OBEN = 16;
    static final int UNTEN = 13;

    final WebApp app;
    private final TabFlaeche flaeche = new TabFlaeche();
    private final Finger finger = new Finger();
    private final WebAppMenue menue;
    private boolean fokus;
    private boolean fokusImTab;
    /** Größe des Tabs im Hochformat: Breite, Höhe, Skala. */
    private float[] hochkant;
    private long letzterWisch;
    /** Zum Anmelden per QR-Code in die PC-Ansicht gewechselt. */
    private boolean perQr;
    private long hinweisSeit;
    /** Letzter Ort der Maus auf der Seite in Seiten-Pixeln, oder -1. */
    private float mausX = -1;
    private float mausY = -1;

    protected WebAppSeite(WebApp app) {
        this.app = app;
        this.menue = new WebAppMenue(app);
        WebApp.vorbereiten();
    }

    public final WebApp app() {
        return app;
    }

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    // ------------------------------------------------------------------ hochkant in der Hand

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        z.rechteck(z.x, z.y, z.b, z.h, app.hintergrund);
        String stand = Browser.stand();
        if (stand != null) {
            einrichten(z, stand);
            return;
        }
        boolean voll = app.vollbild(); // hierher kommt nur, was im Vollbild hochkant bleibt
        int y = voll ? z.y : z.y + OBEN;
        int h = z.y + z.h - y - (voll ? 0 : UNTEN);
        float f = ((HandyAnzeigeZugriff) (Object) anzeige).handyErweiterung$faktor();
        double[] m = HandHalter.flach() ? maus(HandHalter.ortX(), HandHalter.ortY(), f) : null;
        if (anzeige.offen()) {
            Browser.Tab t = inhalt(z, z.x, y, z.b, h, app.cssHandy, m);
            if (t != null && !voll) {
                hochkant = new float[] {t.breite(), t.hoehe(), TabFlaeche.skala((float) (z.b * z.nativ() / app.cssHandy))};
            }
            merkeOrt(t, HandHalter.ortX(), HandHalter.ortY(), f);
        } else if (app.tab() != null) {
            flaeche.zeichnenScharf(z, app.tab(), z.x, y, z.b, h); // gleitet gerade hinaus
        }
        if (!voll) {
            leiste(z, z.x, z.y + z.h - UNTEN, z.b);
        }
        if (voll) {
            drehKnopf(z, z.x + 11, z.y + Math.round(z.h * 0.17f), m);
        }
        menue.zeichnen(z, z.x, y, z.b, h, voll ? 0 : UNTEN, m);
        drueber(z, z.x, y, z.b, h);
        fremdeAdresse();
    }

    // ------------------------------------------------------------------ quer (von QuerHandy)

    /** Der Bildschirm des liegenden Handys. {@code m}: Maus in denselben Koordinaten wie {@code z}, oder null. */
    void zeichnenQuer(Zeichner z, HandyAnzeige anzeige, double[] m, float ux, float uy, float f) {
        Bausteine.frame();
        if (app.vollbild()) {
            z.rund(z.x, z.y, z.b, z.h, QuerHandy.radius(), 0xFF000000);
            Browser.Tab t = app.holen(z, z.b, z.h, querCss(z));
            if (t != null && passtZu(t, z.b, z.h)) {
                flaeche.zeichnenScharf(z, t, z.x, z.y, z.b, z.h, QuerHandy.radius());
            }
            merkeOrt(t, ux, uy, f);
            drehKnopf(z, z.x + 11, z.y + Math.round(z.h * 0.32f), m);
            drueber(z, z.x, z.y, z.b, z.h);
        } else {
            z.rund(z.x, z.y, z.b, z.h, QuerHandy.radius(), app.hintergrund);
            int x = z.x + QuerHandy.INSEL; // links liegt die Kamera, beidseits die runden Ecken
            int b = z.b - 2 * QuerHandy.INSEL;
            int h = z.h - UNTEN;
            int css = app.pc() ? WebApp.CSS_PC : Math.round(app.cssHandy * b / (float) h);
            inhalt(z, x, z.y, b, h, css, m);
            merkeOrt(app.tab(), ux, uy, f);
            leiste(z, z.x, z.y + z.h - UNTEN, z.b);
            float cy = z.y + z.h - 5;
            // Griff zum Verschieben und Knopf zurück ins Hochformat
            z.rund(z.x + z.b / 2f - 30, cy - 1, 60, 2.5f, 1.25f, Farben.WEISS);
            int dx = z.x + Math.round(z.b * 0.89f);
            WebAppMenue.liegend(z, dx, cy + 1, Farben.WEISS);
            z.klickbar(dx - 10, z.y + z.h - UNTEN, 20, UNTEN, app::drehen);
            menue.zeichnen(z, x, z.y, b, h, UNTEN, m);
            drueber(z, x, z.y, b, h);
        }
        fokusMelden();
        fremdeAdresse();
    }

    /**
     * Während sich das Handy dreht: Die Seite stellt sich schon auf die neue Form ein, und das Video ist zu sehen, sobald es so weit
     * ist – wie am echten Handy, wo es erst auf der Seite liegt und dann mit aufgerichtet wird.
     *
     * @param fertig derselbe Bildschirm in der Größe, die er am Ende hat
     */
    void zeichnenDrehend(Zeichner z, Zeichner fertig) {
        Browser.Tab t = app.vollbild() ? app.holen(fertig, z.b, z.h, querCss(z)) : null;
        if (t != null && passtZu(t, z.b, z.h)) {
            flaeche.zeichnenScharf(z, t, z.x, z.y, z.b, z.h, QuerHandy.radius());
        }
    }

    /** Beim Zurückdrehen: Die Seite wird schon wieder schmal, bevor das Handy steht. */
    void hochkantVorbereiten() {
        if (hochkant != null) {
            app.groesse(Math.round(hochkant[0]), Math.round(hochkant[1]), hochkant[2]);
        }
    }

    private int querCss(Zeichner z) {
        return Math.round(app.cssHandy * z.b / (float) z.h);
    }

    // ------------------------------------------------------------------ Nur Discord: Rückfragen, Drehknopf, Hinweise

    /**
     * Im Vollbild gibt es keine Leiste. Damit man einen Stream trotzdem hochkant oder quer legen kann, erscheint am linken Rand ein
     * Knopf, sobald die Maus auf dem Handy ist – dort hat Discord selbst nichts.
     */
    private void drehKnopf(Zeichner z, int cx, int cy, double[] m) {
        if (!app.chat || app.frage() != null) {
            return;
        }
        boolean da = m != null && m[0] >= z.x && m[0] < z.x + z.b && m[1] >= z.y && m[1] < z.y + z.h;
        float t = Bausteine.animiert("webapp-drehen", da ? 1 : 0, 14);
        if (t < 0.05f) {
            return;
        }
        z.g.nextStratum();
        boolean ueber = da && Math.hypot(m[0] - cx, m[1] - cy) <= 8;
        z.kreis(cx, cy, 8, Farben.mitAlpha(ueber ? 0xFF505058 : 0xFF202024, Math.round((ueber ? 0xF0 : 0xB0) * t)));
        WebAppMenue.liegend(z, cx, cy + 1, Farben.mitAlpha(Farben.WEISS, Math.round(255 * t)));
        if (da) {
            z.klickbar(cx - 9, cy - 9, 18, 18, app::drehen);
        }
    }

    /** Was über der Seite liegt: Rückfragen, der Knopf zum Anmelden per QR-Code und beim ersten Mal, wie man bedient. */
    private void drueber(Zeichner z, int x, int y, int b, int h) {
        if (!app.chat) {
            return;
        }
        if (app.frage() != null) {
            app.frage().zeichnen(z, app, x, y, b, h);
            return;
        }
        WebAppTab.Zustand s = app.zustand();
        boolean anmelden = s.da() && s.daheim() && s.pfad().startsWith("/login");
        if (anmelden) {
            perQr |= app.pc();
            if (!menue.offen() && !app.pc()) { // unter dem Formular ist Platz; zurück geht es mit dem Drehknopf
                z.g.nextStratum();
                String t = "Mit QR-Code anmelden";
                int kb = z.font.width(t) + 20;
                z.knopf(x + (b - kb) / 2, y + h - 26, kb, 16, t, 0xFF3A3A44, app::pcUmschalten);
            }
        } else if (perQr && app.pc() && s.pfad().startsWith("/channels")) {
            perQr = false;
            app.pcUmschalten(); // angemeldet: zurück in die Handy-Ansicht
        }
        if (s.da() && s.pfad().startsWith("/channels")) {
            hinweis(z, x, y, b);
        }
    }

    private void hinweis(Zeichner z, int x, int y, int b) {
        long jetzt = System.currentTimeMillis();
        WebAppDaten d = WebAppDaten.get();
        if (hinweisSeit == 0) {
            hinweisSeit = d.hinweisChat < 3 ? jetzt : -1;
            if (hinweisSeit > 0) {
                d.hinweisChat++;
                WebAppDaten.speichern();
            }
        }
        float s = (jetzt - hinweisSeit) / 1000f;
        if (hinweisSeit < 0 || s > 7 || menue.offen()) {
            return;
        }
        float a = Math.min(1, Math.min(s * 4, (7 - s) * 2));
        z.g.nextStratum();
        int w = Math.min(b - 12, 150);
        z.rund(x + (b - w) / 2f, y + 26, w, 24, 8, Math.round(0xE0 * a) << 24 | 0x18181C);
        int f = Farben.mitAlpha(Farben.WEISS, Math.max(5, Math.round(255 * a)));
        Bausteine.kleinMitte(z, x + b / 2, y + 30, w - 8, 0.8f, f, "Rechtsklick: zurück zur Kanalliste");
        Bausteine.kleinMitte(z, x + b / 2, y + 40, w - 8, 0.8f, f, "Nachricht gedrückt halten: Menü");
    }

    /** Gleich nach dem Drehen ist noch das Bild in der alten Form da; verzerrt soll es keiner sehen. */
    private static boolean passtZu(Browser.Tab t, int b, int h) {
        var v = t.browser.getTextureView();
        return v != null && Math.abs(v.getWidth(0) / (float) v.getHeight(0) / (b / (float) h) - 1) < 0.12f;
    }

    // ------------------------------------------------------------------ Inhalt

    private Browser.Tab inhalt(Zeichner z, int x, int y, int b, int h, int css, double[] m) {
        Browser.Tab t = app.holen(z, b, h, css);
        if (t == null) {
            laden(z, x, y, b, h, app.name + " wird geöffnet …");
            return null;
        }
        WebAppTab.Zustand s = app.zustand();
        boolean bild = flaeche.zeichnenScharf(z, t, x, y, b, h);
        if (bild && !passtZu(t, b, h)) {
            z.g.nextStratum();
            z.rechteck(x, y, b, h, app.hintergrund); // dreht sich gerade noch um
        } else if (!bild || !s.da() && app.offenSeit() < 6000) {
            z.g.nextStratum();
            z.rechteck(x, y, b, h, app.hintergrund);
            laden(z, x, y, b, h, null);
        }
        z.klickbar(x, y, b, h, () -> anfassen(t));
        if (app.seite().wartet() > 12_000) {
            z.g.nextStratum();
            z.knopf(x + b / 2 - 40, y + h - 24, 80, 16, "Neu laden", app.farbe, app::schliessen);
        }
        TabFlaeche.umwandlerHinweis(z, x, y + 4, b);
        fingerFuehren(m);
        mausFuehren(t, m, x, y, b, h);
        fokusMelden();
        return t;
    }

    private void anfassen(Browser.Tab t) {
        fokus = true;
        if (!fokusImTab) {
            fokusImTab = true;
            t.browser.setFocus(true);
        }
        finger.druecken(app, flaeche.sx(KlickOrt.x()), flaeche.sy(KlickOrt.y()));
    }

    private void fingerFuehren(double[] m) {
        if (!finger.unten()) {
            return;
        }
        if (m != null) {
            finger.bewegen(flaeche.sx(m[0]), flaeche.sy(m[1])); // auch im Bild des Loslassens, sonst fehlt bei Rucklern der letzte Weg
        }
        if (m == null || !MausTaste.links()) {
            finger.loslassen();
        }
        finger.halten();
    }

    private void mausFuehren(Browser.Tab t, double[] m, int x, int y, int b, int h) {
        boolean drauf = m != null && m[0] >= x && m[0] < x + b && m[1] >= y && m[1] < y + h;
        float nx = drauf ? flaeche.sx(m[0]) : -1;
        float ny = drauf ? flaeche.sy(m[1]) : -1;
        if (drauf && app.pc() && !finger.unten() && (Math.round(nx) != Math.round(mausX) || Math.round(ny) != Math.round(mausY))) {
            t.browser.onMouseMoved(Math.round(nx), Math.round(ny)); // Menüs, die beim Darüberfahren aufgehen
        }
        mausX = nx;
        mausY = ny;
    }

    /** Wo das Video gerade auf dem Monitor liegt – von dort startet das kleine Fenster. */
    private void merkeOrt(Browser.Tab t, float ux, float uy, float f) {
        WebAppTab.Video v = app.video();
        if (t == null || v == null || v.ort()[2] < 1) {
            return;
        }
        float[] o = v.ort();
        float x0 = flaeche.hx(o[0]);
        float y0 = flaeche.hy(o[1]);
        app.videoOrt(ux + x0 * f, uy + y0 * f, (flaeche.hx(o[0] + o[2]) - x0) * f, (flaeche.hy(o[1] + o[3]) - y0) * f);
    }

    /** Maus in den Koordinaten des Handys, oder null, wenn sie dem Spiel gehört. */
    static double[] maus(float ux, float uy, float f) {
        double[] g = Maus.ort();
        return g == null || f <= 0 ? null : new double[] {(g[0] - ux) / f, (g[1] - uy) / f};
    }

    private void fremdeAdresse() {
        String fremd = app.seite() == null ? null : app.seite().fremdeAdresse();
        if (fremd != null) {
            HandyIntegration.oeffnen(new BrowserSeite(fremd));
        }
    }

    TabFlaeche flaeche() {
        return flaeche;
    }

    Finger finger() {
        return finger;
    }

    WebAppMenue menue() {
        return menue;
    }

    // ------------------------------------------------------------------ Leiste unten: Zurück und Menü neben dem Home-Balken

    private void leiste(Zeichner z, int x, int y, int b) {
        float cy = y + UNTEN - 5;
        boolean zurueck = app.tab() != null && (app.chat ? app.zustand().tiefe() > 0 : app.tab().browser.getCefBrowser().canGoBack());
        int f = zurueck ? Farben.WEISS : 0x50FFFFFF;
        float px = x + b * 0.11f;
        for (int i = 0; i < 4; i++) { // Pfeil nach links
            z.rund(px - 1.5f + i, cy - 0.5f - i, 1.4f, 1.4f, 0, f);
            z.rund(px - 1.5f + i, cy - 0.5f + i, 1.4f, 1.4f, 0, f);
        }
        if (zurueck) {
            z.klickbar(Math.round(px) - 9, y, 18, UNTEN, app::zurueck);
        }
        float mx = x + b / 3f - 16; // spiegelbildlich zum Knopf der App-Übersicht
        for (int i = -1; i <= 1; i++) {
            z.kreis(mx + i * 4, cy, 1.2f, menue.offen() ? app.farbe : Farben.WEISS);
        }
        z.klickbar(Math.round(mx) - 9, y, 18, UNTEN, menue::umschalten);
    }

    // ------------------------------------------------------------------ Laden und Einrichten

    private void laden(Zeichner z, int x, int y, int b, int h, String text) {
        int cx = x + b / 2;
        int cy = y + h / 2;
        Bausteine.icon(z, app.symbol, cx - 16, cy - 30, 32);
        for (int i = 0; i < 8; i++) { // Kreisel
            double w = i * Math.PI / 4;
            float hell = ((System.currentTimeMillis() / 90 + 8 - i) % 8) / 8f;
            z.kreis(cx + (float) Math.cos(w) * 6, cy + 18 + (float) Math.sin(w) * 6, 1.3f, Farben.mitAlpha(app.farbe, Math.round(255 - 215 * hell)));
        }
        if (text != null) {
            z.textMitte(text, cx, cy + 34, Farben.TEXT_GRAU);
        }
    }

    private void einrichten(Zeichner z, String stand) {
        boolean fehler = Browser.fehlgeschlagen() || !Browser.verfuegbar();
        if (!fehler && Browser.eingerichtet()) {
            laden(z, z.x, z.y, z.b, z.h, null); // Chromium ist schon da und startet nur
            return;
        }
        int m = z.x + z.b / 2;
        int y = z.y + z.h / 2 - 50;
        if (fehler) {
            Bausteine.icon(z, app.symbol, m - 16, y - 24, 32);
        } else {
            laden(z, z.x, z.y, z.b, z.h - 110, null);
        }
        y += 22;
        z.textMitte(fehler ? app.name + " geht hier nicht" : app.name + " wird eingerichtet", m, y, Farben.WEISS);
        y += 16;
        for (var zeile : z.umbrechen(stand, z.b - 20)) {
            z.zeile(zeile, z.x + 10, y, fehler ? 0xFFFF9F0A : 0xFFC7C7CC);
            y += 10;
        }
        if (!fehler) {
            y += 6;
            for (var zeile : z.umbrechen("Nur beim ersten Mal: Die App lädt den eingebauten Browser herunter (einige hundert MB). "
                    + "Danach startet sie sofort.", z.b - 20)) {
                z.zeile(zeile, z.x + 10, y, 0xFF8E8E93);
                y += 10;
            }
        }
    }

    // ------------------------------------------------------------------ Zurück, Mausrad, Tastatur

    /** Rechtsklick. @return false: Die App ist ganz am Anfang, also zurück zum Startbildschirm */
    public boolean zurueck() {
        if (app.frage() != null) {
            app.frage(null);
            return true;
        }
        if (menue.offen()) {
            menue.umschalten();
            return true;
        }
        return app.zurueck();
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        Browser.Tab t = app.tab();
        if (app.frage() != null) {
            app.frage().rad(delta);
            return true;
        }
        if (t == null || mausX < 0 || menue.offen()) {
            return true;
        }
        if (app.wischtSeite()) {
            wischen(delta < 0 ? 1 : -1);
        } else {
            flaeche.rollen(t, Math.round(mausX), Math.round(mausY), delta);
        }
        return true;
    }

    /** @param richtung 1 = nächstes Video, -1 = vorheriges */
    private void wischen(int richtung) {
        long jetzt = System.currentTimeMillis();
        if (jetzt - letzterWisch < 450 || app.tab() == null) {
            return; // ein Dreh am Rad = ein Video
        }
        letzterWisch = jetzt;
        float h = app.tab().hoehe();
        finger.wischen(app, app.tab().breite() * 0.45f, h * (richtung > 0 ? 0.72f : 0.28f), h * (richtung > 0 ? 0.2f : 0.8f));
    }

    private boolean tippt() {
        return fokus && app.tab() != null && app.zustand().tippt();
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        Browser.Tab t = app.tab();
        if (t == null) {
            return false;
        }
        if (tippt()) {
            if (taste == GLFW.GLFW_KEY_ESCAPE) {
                if (app.chat && !app.zustand().fremdes()) {
                    TabFlaeche.taste(t, taste, mods); // „Esc zum Abbrechen“ beim Bearbeiten, Vorschläge schließen
                }
                fokusLoesen();
            } else {
                TabFlaeche.taste(t, taste, mods);
            }
            return true;
        }
        if (app.chat) {
            return false; // Leertaste und Pfeile gehören weiter dem Spiel, bis man in ein Feld tippt
        }
        WebAppTab.Video v = app.video();
        switch (taste) {
            case GLFW.GLFW_KEY_SPACE -> {
                if (v == null) {
                    return false;
                }
                app.seite().umschalten();
                return true;
            }
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT -> {
                if (v == null || v.live()) {
                    return false;
                }
                app.seite().spulen(taste == GLFW.GLFW_KEY_LEFT ? -10 : 10);
                return true;
            }
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN -> {
                if (!app.wischtSeite()) {
                    return false;
                }
                wischen(taste == GLFW.GLFW_KEY_DOWN ? 1 : -1);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        if (tippt()) {
            TabFlaeche.zeichen(app.tab(), zeichen);
            return true;
        }
        return false;
    }

    @Override
    public boolean textAktiv() {
        return tippt();
    }

    /**
     * Die HandyMod ruft das vor jedem Klick auf. Der Tab erfährt es erst beim nächsten Bild und nur, wenn der Klick nicht
     * wieder auf die Seite ging – sonst schließt YouTube seine Suchvorschläge, bevor man sie antippen kann.
     */
    @Override
    public void fokusLoesen() {
        fokus = false;
    }

    private void fokusMelden() {
        if (fokusImTab != fokus && app.tab() != null) {
            fokusImTab = fokus;
            app.tab().browser.setFocus(fokus);
        }
    }

    /** Vom liegenden Handy: Die Seite bekommt die Tastatur, sobald man sie antippt. */
    void fokusNehmen() {
        fokus = true;
        fokusMelden();
    }
}
