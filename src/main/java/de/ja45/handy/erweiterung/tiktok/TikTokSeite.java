package de.ja45.handy.erweiterung.tiktok;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.BrowserSeite;
import de.ja45.handy.erweiterung.browser.TabFlaeche;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.KlickOrt;
import de.ja45.handy.erweiterung.ui.TastenSpiel;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import org.lwjgl.glfw.GLFW;

/**
 * TikTok wie auf dem Handy: Video im Vollbild, wischen zum nächsten, Doppeltipp für ein Herz, unten die Leiste mit
 * Start, Entdecken, Hochladen, Postfach und Profil.
 */
public final class TikTokSeite implements TastenSpiel {
    private static final int UNTEN = 35;
    static final int CSS_BREITE = 390;
    /** Höhe der Seite im hochkanten Handy. Beim Öffnen wird sie genau angepasst. */
    static final int CSS_HOEHE = 785;
    /** TikToks Seite zum Hochladen gibt es nur in Breit. */
    private static final int CSS_HOCHLADEN = 1000;
    private static final int WISCH_WEG = 22;
    private static final int ROT = 0xFFFE4A6B;

    private final TabFlaeche flaeche = new TabFlaeche();
    private boolean fokus;
    private String reiter = "start";
    // laufende Berührung
    private enum Griff { KEINER, OFFEN, WISCHEN, ROLLEN, ROH }

    private Griff griff = Griff.KEINER;
    private String griffArt = "liste";
    private float startX;
    private float startY;
    private float letztesY;
    private float rest;
    private boolean gewischt;
    private long letzterTipp;
    private int tippBild;
    private int bildNr;
    private float tippX;
    private float tippY;
    private long herz;
    private long letztesRad;
    private int hoverX = -1;
    private int hoverY = -1;

    public TikTokSeite() {
        TikTok.vorbereiten();
    }

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    private static TikTokTab.Zustand zustand() {
        TikTokTab s = TikTok.seite();
        return s == null ? TikTokTab.Zustand.LEER : s.zustand();
    }

    private static void sag(java.util.function.Consumer<TikTokTab> was) {
        TikTokTab s = TikTok.seite();
        if (s != null) {
            was.accept(s);
        }
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF000000);
        int bh = z.h - UNTEN;
        String stand = Browser.stand();
        if (stand != null) {
            einrichten(z, stand, bh);
        } else {
            TikTokTab.Zustand s = zustand();
            int css = s.bereich().equals("hochladen") ? CSS_HOCHLADEN : CSS_BREITE;
            Browser.Tab t = TikTok.holen(z, css, bh);
            if (t != null) {
                seite(z, t, s, bh);
            } else {
                laden(z, bh, null);
            }
            String fremd = TikTok.seite() == null ? null : TikTok.seite().fremdeAdresse();
            if (fremd != null) {
                HandyIntegration.oeffnen(new BrowserSeite(fremd));
            }
        }
        leiste(z);
    }

    // ------------------------------------------------------------------ Seite

    private void seite(Zeichner z, Browser.Tab t, TikTokTab.Zustand s, int bh) {
        bildNr++;
        boolean bild = flaeche.zeichnenScharf(z, t, z.x, z.y, z.b, bh);
        if (!bild || !s.da() && TikTok.offenSeit() < 4000) {
            z.rechteck(z.x, z.y, z.b, bh, 0xFF000000);
            laden(z, bh, null);
        }
        z.klickbar(z.x, z.y, z.b, bh, () -> anfassen(t));
        if (s.video() && !s.dialog() && (s.bereich().equals("start") || s.bereich().equals("folge"))) {
            obenFeed(z, s);
        } else if (s.da() && !s.dialog() && !s.suche() && t.browser.getCefBrowser().canGoBack() && !s.bereich().equals("start")) {
            z.kreis(z.x + 12, z.y + 24, 7, 0x80000000);
            for (int i = 0; i < 4; i++) { // Pfeil nach links
                z.rechteck(z.x + 9 + i, z.y + 24 - i, 1, 1 + 2 * i > 5 ? 2 : 1, Farben.WEISS);
                z.rechteck(z.x + 9 + i, z.y + 24 + i, 1, 1, Farben.WEISS);
            }
            z.klickbar(z.x + 3, z.y + 16, 18, 16, () -> t.browser.getCefBrowser().goBack());
        }
        if (s.gast() && (s.dialog() || s.bereich().equals("anmelden"))) {
            anmeldeHinweis(z, z.y + bh);
        }
        if (!s.da() && TikTok.offenSeit() > 12_000) {
            z.g.nextStratum();
            z.knopf(z.x + z.b / 2 - 40, z.y + bh - 24, 80, 16, "Neu laden", ROT, TikTok::neuLaden);
        }
        TabFlaeche.umwandlerHinweis(z, z.x, z.y + 34, z.b);
        maus(z, t, s, bh);
        herzZeichnen(z);
    }

    /** „Folge ich | Für dich“ und die Lupe über dem Video. */
    private void obenFeed(Zeichner z, TikTokTab.Zustand s) {
        boolean folge = s.bereich().equals("folge");
        int y = z.y + 18;
        int m = z.x + z.b / 2;
        z.text("Folge ich", m - 6 - z.font.width("Folge ich"), y, folge ? Farben.WEISS : 0xB0FFFFFF);
        z.text("Für dich", m + 6, y, folge ? 0xB0FFFFFF : Farben.WEISS);
        int sb = z.font.width(folge ? "Folge ich" : "Für dich");
        z.rechteck(folge ? m - 6 - sb / 2 - 6 : m + 6 + sb / 2 - 6, y + 10, 12, 1, Farben.WEISS);
        z.klickbar(m - 8 - z.font.width("Folge ich"), y - 3, z.font.width("Folge ich") + 6, 16, () -> gehe("folge"));
        z.klickbar(m + 2, y - 3, z.font.width("Für dich") + 8, 16, () -> gehe("start"));
        lupe(z, z.x + z.b - 14, y + 3, Farben.WEISS, 0);
        z.klickbar(z.x + z.b - 24, y - 4, 22, 18, () -> {
            gehe("suche");
            fokus = true; // gleich lostippen
            TikTok.tab().browser.setFocus(true);
        });
    }

    private static void anmeldeHinweis(Zeichner z, int unten) {
        z.g.nextStratum();
        // umgebrochen statt fester Zeilen: bei scharfer kleiner Schrift lief die erste Zeile über den Rand
        String t = "Am schnellsten: „QR-Code nutzen“ und mit der TikTok-App auf deinem Handy scannen.";
        int h = 6 + 9 * Bausteine.kleinZeilen(z, t, z.b - 8, 0.72f);
        z.rechteck(z.x, unten - h, z.b, h, 0xF0202024);
        Bausteine.kleinAbsatzMitte(z, t, z.x + z.b / 2, unten - h + 4, z.b - 8, 9, 0.72f, Farben.WEISS);
    }

    private static void laden(Zeichner z, int bh, String text) {
        float cx = z.x + z.b / 2f;
        float cy = z.y + bh / 2f;
        // vier Balken, die nacheinander wachsen
        for (int i = 0; i < 4; i++) {
            double w = System.currentTimeMillis() % 1000 / 1000.0 * Math.PI * 2 - i * 0.7;
            float hoehe = 6 + 8 * (float) Math.max(0, Math.sin(w));
            z.rund(cx - 14 + i * 8, cy - hoehe / 2, 4, hoehe, 2, i % 2 == 0 ? ROT : Farben.WEISS);
        }
        if (text != null) {
            z.textMitte(text, Math.round(cx), Math.round(cy) + 14, Farben.TEXT_GRAU);
        }
    }

    private void einrichten(Zeichner z, String stand, int bh) {
        boolean fehler = Browser.fehlgeschlagen() || !Browser.verfuegbar();
        if (!fehler && Browser.eingerichtet()) {
            laden(z, bh, null); // Chromium ist schon da und startet nur
            return;
        }
        int y = z.y + bh / 2 - 40;
        if (!fehler) {
            laden(z, bh - 90, null);
        }
        z.textMitte(fehler ? "TikTok geht hier nicht" : "TikTok wird eingerichtet", z.x + z.b / 2, y + 12, Farben.WEISS);
        y += 28;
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

    // ------------------------------------------------------------------ Tippen, Wischen, Ziehen

    private void anfassen(Browser.Tab t) {
        if (griff == Griff.OFFEN) {
            tippen(t); // zwei Tipps zwischen zwei Bildern (niedrige Bildrate)
        }
        startX = KlickOrt.x();
        startY = KlickOrt.y();
        letztesY = startY;
        rest = 0;
        gewischt = false;
        fokus = true;
        t.browser.setFocus(true);
        griffArt = zustand().art();
        if (griffArt.equals("roh")) {
            // Schieberegler und Puzzles brauchen echtes Ziehen
            griff = Griff.ROH;
            TabFlaeche.druecken(t, flaeche.px(startX), flaeche.py(startY));
        } else {
            griff = Griff.OFFEN;
        }
    }

    private void maus(Zeichner z, Browser.Tab t, TikTokTab.Zustand s, int bh) {
        boolean unten = TabFlaeche.linksGedrueckt();
        boolean gueltig = z.mausX >= 0 && z.mausY >= 0;
        if (griff != Griff.KEINER && gueltig) {
            ziehen(z, t); // auch im Bild des Loslassens, sonst geht ein schneller Wisch bei niedriger Bildrate verloren
        }
        if (griff != Griff.KEINER && !unten) {
            if (griff == Griff.ROH) {
                TabFlaeche.loslassen(t, flaeche.px(gueltig ? z.mausX : startX), flaeche.py(gueltig ? z.mausY : startY));
            } else if (griff == Griff.OFFEN) {
                tippen(t);
            }
            griff = Griff.KEINER;
        }
        if (gueltig && (griff == Griff.ROH || griff == Griff.KEINER && z.ueber(z.x, z.y, z.b, bh))) {
            int mx = flaeche.px(z.mausX);
            int my = flaeche.py(z.mausY);
            if (mx != hoverX || my != hoverY) {
                hoverX = mx;
                hoverY = my;
                t.browser.onMouseMoved(mx, my);
            }
        }
    }

    private void ziehen(Zeichner z, Browser.Tab t) {
        if (griff == Griff.OFFEN && (Math.abs(z.mausY - startY) > 4 || Math.abs(z.mausX - startX) > 4)) {
            griff = griffArt.equals("video") || griffArt.equals("knopf") ? Griff.WISCHEN : Griff.ROLLEN;
        }
        if (griff == Griff.WISCHEN && !gewischt && Math.abs(z.mausY - startY) > WISCH_WEG) {
            gewischt = true; // ein Wisch = ein Video
            int richtung = z.mausY < startY ? 1 : -1;
            sag(s -> s.weiter(richtung));
        }
        if (griff == Griff.ROLLEN) {
            // Inhalt folgt dem Finger: nach oben ziehen = nach unten scrollen
            rest += (z.mausY - letztesY) * t.breite() / z.b;
            letztesY = z.mausY;
            while (Math.abs(rest) >= 45) {
                float r = Math.signum(rest);
                t.browser.onMouseScrolled(flaeche.px(startX), flaeche.py(startY), r);
                rest -= r * 45;
            }
        }
    }

    private void tippen(Browser.Tab t) {
        long jetzt = System.currentTimeMillis();
        // Ruckelt das Spiel, liegen zwei schnelle Tipps weit auseinander, aber nur wenige Bilder
        boolean schnell = jetzt - letzterTipp < 320 || letzterTipp > 0 && bildNr - tippBild <= 4;
        boolean doppelt = griffArt.equals("video") && schnell && Math.hypot(startX - tippX, startY - tippY) < 14;
        // Der erste Tipp pausiert, der zweite lässt weiterlaufen – beim Doppeltipp läuft das Video also einfach weiter
        TabFlaeche.klick(t, flaeche.px(startX), flaeche.py(startY));
        if (doppelt) {
            sag(TikTokTab::gefaellt);
            herz = jetzt;
        }
        letzterTipp = doppelt ? 0 : jetzt;
        tippBild = bildNr;
        tippX = startX;
        tippY = startY;
    }

    private void herzZeichnen(Zeichner z) {
        float p = (System.currentTimeMillis() - herz) / 700f;
        if (p < 0 || p >= 1) {
            return;
        }
        int alpha = Math.round(255 * Math.min(1, (1 - p) * 2)) << 24;
        float r = 5 + 3 * (float) Math.sin(Math.min(1, p * 3) * Math.PI / 2);
        float y = tippY - 8 - p * 14;
        z.g.nextStratum();
        herz(z, tippX, y, r, alpha | ROT & 0xFFFFFF);
    }

    private static void herz(Zeichner z, float cx, float cy, float r, int farbe) {
        int n = Math.round(r * 2);
        for (int zeile = -Math.round(r); zeile <= n; zeile++) {
            for (int s = -n; s <= n; s++) {
                double a = s / (r * 1.25);
                double b = -zeile / (r * 1.25);
                double f = a * a + b * b - 1;
                if (f * f * f - a * a * b * b * b <= 0) {
                    z.rechteck(Math.round(cx) + s, Math.round(cy) + zeile, 1, 1, farbe);
                }
            }
        }
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        Browser.Tab t = TikTok.tab();
        if (t == null || hoverX < 0) {
            return false;
        }
        String art = zustand().art();
        if (art.equals("video") || art.equals("knopf")) {
            long jetzt = System.currentTimeMillis();
            if (jetzt - letztesRad > 350) {
                letztesRad = jetzt;
                sag(s -> s.weiter(delta < 0 ? 1 : -1));
            }
        } else {
            flaeche.rollen(t, hoverX, hoverY, delta);
        }
        return true;
    }

    // ------------------------------------------------------------------ Tastatur

    private boolean tippt() {
        return fokus && TikTok.tab() != null && zustand().tippt();
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        Browser.Tab t = TikTok.tab();
        if (t == null) {
            return false;
        }
        if (tippt()) {
            if (taste == GLFW.GLFW_KEY_ESCAPE) {
                fokusLoesen();
            } else {
                TabFlaeche.taste(t, taste, mods);
            }
            return true;
        }
        if (taste == GLFW.GLFW_KEY_DOWN || taste == GLFW.GLFW_KEY_UP) {
            sag(s -> s.weiter(taste == GLFW.GLFW_KEY_DOWN ? 1 : -1));
            return true;
        }
        if (taste == GLFW.GLFW_KEY_SPACE && zustand().video()) {
            sag(TikTokTab::pausieren);
            return true;
        }
        return false;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        if (tippt()) {
            TabFlaeche.zeichen(TikTok.tab(), zeichen);
            return true;
        }
        return false;
    }

    @Override
    public boolean textAktiv() {
        return tippt();
    }

    @Override
    public void fokusLoesen() {
        fokus = false;
        if (TikTok.tab() != null) {
            TikTok.tab().browser.setFocus(false);
        }
    }

    // ------------------------------------------------------------------ Leiste unten

    private void gehe(String ziel) {
        sag(s -> s.gehe(ziel));
    }

    private void leiste(Zeichner z) {
        int y = z.y + z.h - UNTEN;
        z.rechteck(z.x, y, z.b, UNTEN, 0xFF000000);
        z.rechteck(z.x, y, z.b, 1, 0xFF26262A);
        String b = zustand().bereich();
        switch (b) {
            case "start", "folge" -> reiter = "start";
            case "entdecken", "postfach", "profil", "hochladen" -> reiter = b;
            default -> {
                // Video, Anmeldung: der letzte Reiter bleibt markiert
            }
        }
        String[][] r = {{"start", "Start"}, {"entdecken", "Entdecken|Suche"}, {"hochladen", ""}, {"postfach", "Postfach|Post"}, {"profil", "Profil"}};
        int w = z.b / 5;
        for (int i = 0; i < 5; i++) {
            int x = z.x + i * w;
            String id = r[i][0];
            boolean an = reiter.equals(id);
            int f = an || z.ueber(x, y, w, 24) ? Farben.WEISS : 0xFF8E8E93;
            symbol(z, id, x + w / 2, y + 9, f, an);
            if (!r[i][1].isEmpty()) {
                Bausteine.kleinMitte(z, x + w / 2, y + 17, w - 2, 0.6f, f, r[i][1].split("\\|"));
            }
            z.klickbar(x, y, w, 25, () -> gehe(id));
        }
    }

    private static void symbol(Zeichner z, String id, int cx, int cy, int f, boolean voll) {
        int leer = 0xFF000000;
        switch (id) {
            case "start" -> { // Haus
                for (int i = 0; i < 5; i++) {
                    z.rechteck(cx - i - 1, cy - 5 + i, 2 * i + 2, 1, f);
                }
                z.rechteck(cx - 4, cy, 8, 5, f);
                z.rechteck(cx - 1, cy + 2, 2, 3, leer);
            }
            case "entdecken" -> lupe(z, cx - 1, cy - 1, f, leer);
            case "hochladen" -> { // Plus im Kasten
                z.rund(cx - 11, cy - 5, 22, 14, 4f, ROT);
                z.rund(cx - 9, cy - 5, 18, 14, 4f, Farben.WEISS);
                z.rechteck(cx - 3, cy + 1, 7, 1, leer);
                z.rechteck(cx, cy - 2, 1, 7, leer);
            }
            case "postfach" -> { // Sprechblase
                z.rund(cx - 5, cy - 5, 10, 8, 2.5f, f);
                z.rechteck(cx - 2, cy + 3, 3, 1, f);
                z.rechteck(cx - 1, cy + 4, 1, 1, f);
                if (!voll) {
                    z.rund(cx - 4, cy - 4, 8, 6, 2f, leer);
                }
                z.rechteck(cx - 2, cy - 1, 4, 1, voll ? leer : f);
            }
            default -> { // Person
                z.kreis(cx, cy - 2.5f, 2.6f, f);
                z.rund(cx - 4, cy + 1, 8, 6, 3f, f);
                z.rechteck(cx - 5, cy + 5, 10, 3, leer);
            }
        }
    }

    private static void lupe(Zeichner z, int cx, int cy, int f, int innen) {
        z.kreis(cx, cy, 4f, f);
        z.kreis(cx, cy, 2.8f, innen == 0 ? 0xFF1A1A1E : innen);
        for (int i = 0; i < 3; i++) {
            z.rechteck(cx + 2 + i, cy + 2 + i, 2, 2, f);
        }
    }
}
