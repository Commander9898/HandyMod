package de.ja45.handy.erweiterung.visuals.ui;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.hud.HudEditor;
import de.ja45.handy.erweiterung.visuals.Visuals;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;
import org.lwjgl.glfw.GLFW;

/** Startseite der Visuals-App: Suche, Schnellzugriffe und Kategorien wie in den iPhone-Einstellungen. */
public final class VisualsSeite implements Seite {
    private static final String[] ZEICHEN = {"✦", "▦", "✋", "☀", "♪"};
    private final Rollbereich rolle = new Rollbereich();
    private final Eingabe suche = new Eingabe(30, "Suchen");

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Visuals.tick();
        int y0 = Bausteine.seite(z, "Visuals");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        // Suchfeld
        suche.zeichnen(z, x, y0, b, 16);
        z.klickbar(x, y0, b, 16, () -> suche.fokus(true));
        int y = rolle.beginnen(z, y0 + 20);
        String text = suche.text();
        if (!text.isBlank()) {
            y = suchergebnis(z, x, y, b, text);
        } else {
            y = start(z, x, y, b);
        }
        rolle.beenden(z, y);
    }

    private int suchergebnis(Zeichner z, int x, int y, int b, String text) {
        List<Modul> treffer = Visuals.suchen(text);
        if (treffer.isEmpty()) {
            return Bausteine.absatz(z, "Keine Treffer für „" + text.strip() + "“.", x + 4, y + 6, b - 8, Farben.TEXT_GRAU);
        }
        Zeilen.gruppe(z, x, y, b, treffer.size());
        for (Modul m : treffer) {
            modulZeile(z, rolle, x, y, b, m);
            y += Zeilen.H;
        }
        return y + 6;
    }

    /** Zeile eines Moduls: Symbol, Name (antippen = Einstellungen), Schalter. */
    static void modulZeile(Zeichner z, Rollbereich r, int x, int y, int b, Modul m) {
        Zeilen.symbol(z, x, y, m.kategorie.farbe, ZEICHEN[m.kategorie.ordinal()]);
        Zeilen.schalter(z, r, x, y, b, "vis." + m.id, m.name, m.an(), () -> Visuals.setzenAn(m.id, !m.an()),
                () -> HandyIntegration.oeffnen(new ModulSeite(m)), 26);
    }

    private int start(Zeichner z, int x, int y, int b) {
        // Kopfkarte mit Themafarben
        Bausteine.karte(z, x, y, b, 34);
        int bandB = b - 16;
        for (int i = 0; i < bandB; i += 2) {
            z.rechteck(x + 8 + i, y + 24, 2, 3, Visuals.thema(i / (float) bandB));
        }
        Bausteine.textSkaliert(z, "Visuals", x + 8, y + 6, 1.2f, Visuals.thema(0));
        z.textRechts(Visuals.anzahlAn() + " von " + Visuals.module().size() + " an", x + b - 8, y + 8, Farben.TEXT_GRAU);
        y += 40;

        Zeilen.gruppe(z, x, y, b, 5);
        Zeilen.link(z, rolle, x, y, b, 0xFF0A84FF, "✥", "HUD bearbeiten", null, HudEditor::oeffnen);
        Zeilen.link(z, rolle, x, y + Zeilen.H, b, Visuals.thema(0), "◐", "Design", Visuals.daten().regenbogen ? "Regenbogen" : null,
                () -> HandyIntegration.oeffnen(new DesignSeite()));
        Zeilen.link(z, rolle, x, y + 2 * Zeilen.H, b, 0xFF30D158, "☺", "Freunde", String.valueOf(Visuals.freunde().size()),
                () -> HandyIntegration.oeffnen(new FreundeSeite()));
        Zeilen.link(z, rolle, x, y + 3 * Zeilen.H, b, 0xFFFF9F0A, "▤", "Profile", String.valueOf(Visuals.daten().profile.size()),
                () -> HandyIntegration.oeffnen(new ProfileSeite()));
        Zeilen.link(z, rolle, x, y + 4 * Zeilen.H, b, 0xFFFF375F, "#", "Statistik", null,
                () -> HandyIntegration.oeffnen(new StatistikSeite()));
        y += 5 * Zeilen.H + 8;

        y = Bausteine.abschnitt(z, "Module", y);
        Modul.Kategorie[] ks = Modul.Kategorie.values();
        Zeilen.gruppe(z, x, y, b, ks.length);
        for (Modul.Kategorie k : ks) {
            List<Modul> l = Visuals.inKategorie(k);
            long an = l.stream().filter(Modul::an).count();
            Zeilen.link(z, rolle, x, y, b, k.farbe, ZEICHEN[k.ordinal()], k.name, an + "/" + l.size(),
                    () -> HandyIntegration.oeffnen(new KategorieSeite(k)));
            y += Zeilen.H;
        }
        y += 6;
        y = Bausteine.absatz(z, "Alle Effekte sind nur auf deinem Bildschirm zu sehen. Andere Spieler bemerken nichts davon. "
                + "Manche Server verbieten Flugbahn-Vorschauen – schalte sie dort aus.", x + 4, y, b - 8, Farben.TEXT_GRAU);
        return y + 4;
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (!suche.fokus()) {
            return false;
        }
        if (taste == GLFW.GLFW_KEY_ESCAPE || taste == GLFW.GLFW_KEY_ENTER) {
            suche.fokus(false);
            return true;
        }
        boolean r = suche.taste(taste, mods);
        rolle.nachOben();
        return r;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        if (!suche.fokus()) {
            return false;
        }
        rolle.nachOben();
        return suche.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return suche.fokus();
    }

    @Override
    public void fokusLoesen() {
        suche.fokus(false);
    }

    /** Für Tests. */
    public void testSuche(String text) {
        suche.setzen(text);
    }
}
