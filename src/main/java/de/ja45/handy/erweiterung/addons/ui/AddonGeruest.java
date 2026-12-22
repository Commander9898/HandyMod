package de.ja45.handy.erweiterung.addons.ui;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.addons.AddonLogik;
import de.ja45.handy.erweiterung.api.AddonAktion;
import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;
import org.lwjgl.glfw.GLFW;

/** Gerüst aller Addon-Seiten: Titel, Suchfeld, Rollbereich, Sperre, Fehler im Addon, Erklärungen und Tastatur. */
abstract class AddonGeruest implements Seite {
    final AddonApp app;
    final Rollbereich rolle = new Rollbereich();
    final ZeilenListe zeilen;
    /** null = Seite ohne Suche. */
    final Eingabe suche;
    private final String titel;
    private boolean fehlerGemeldet;

    AddonGeruest(AddonApp app, String titel, String kennung, String suchHinweis) {
        this.app = app;
        this.titel = titel;
        this.zeilen = new ZeilenListe(app, rolle, kennung);
        this.suche = suchHinweis == null ? null : new Eingabe(40, suchHinweis);
    }

    /** Zeichnet den Inhalt ab y und liefert die Position darunter. */
    abstract int inhalt(Zeichner z, int x, int y, int b);

    /** Fester Bereich über dem Rollbereich; liefert seine Höhe. */
    int kopf(Zeichner z, int x, int y, int b) {
        if (suche == null) {
            return 0;
        }
        suche.zeichnen(z, x, y, b, 16);
        if (!suche.text().isEmpty()) {
            z.kreis(x + b - 9, y + 8, 5f, Farben.FLAECHE_HELL);
            z.textMitte("×", x + b - 9, y + 4, Farben.TEXT);
            z.klickbar(x + b - 17, y, 17, 16, () -> {
                suche.leeren();
                suche.fokus(true);
                rolle.nachOben();
            });
        }
        return 18;
    }

    /** Eingabetaste im Suchfeld. */
    void suchen() {
    }

    @Override
    public final void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int oben = Bausteine.seite(z, titel);
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        boolean rollt = false;
        int ersteFlaeche = z.ziele().size();
        try {
            if (AddonLogik.gesperrt(app)) {
                sperre(z, x, oben + 6, b);
                zeilen.darueber(z, oben);
                return;
            }
            oben += kopf(z, x, oben, b);
            int y = rolle.beginnen(z, oben);
            rollt = true;
            y = inhalt(z, x, y, b);
            rollt = false;
            rolle.beenden(z, y + 4);
            zeilen.darueber(z, oben);
        } catch (RuntimeException | LinkageError e) {
            if (rollt) {
                rolle.beenden(z, oben);
            }
            Bausteine.absatz(z, "In „" + app.name() + "“ ist ein Fehler passiert. Vielleicht passt die Version nicht zu dieser HandyMod.",
                    x + 4, oben + 6, b - 8, Farben.ROT);
            melden(e);
        }
        List<Zeichner.Ziel> ziele = z.ziele();
        for (int i = ersteFlaeche; i < ziele.size(); i++) {
            Zeichner.Ziel t = ziele.get(i);
            ziele.set(i, new Zeichner.Ziel(t.x(), t.y(), t.b(), t.h(), () -> sicher(t.aktion())));
        }
    }

    /** Ein Fehler im Addon darf das Spiel nicht abstürzen lassen, auch nicht beim Tippen. */
    private void sicher(Runnable aktion) {
        try {
            aktion.run();
        } catch (RuntimeException | LinkageError e) {
            zeilen.melden("Das hat nicht geklappt: Fehler in „" + app.name() + "“.", true);
            melden(e);
        }
    }

    private void melden(Throwable e) {
        if (!fehlerGemeldet) { // beim Zeichnen käme sonst jedes Bild eine Meldung
            fehlerGemeldet = true;
            HandyErweiterung.LOG.error("[HandyErweiterung] Fehler in der Addon-App „{}“", app.name(), e);
        }
    }

    private void sperre(Zeichner z, int x, int y, int b) {
        int mitte = x + b / 2;
        int h = 40 + Bausteine.absatzHoehe(z, app.sperre(), b - 20);
        AddonAktion auf = app.entsperren();
        Bausteine.karte(z, x, y, b, h + (auf == null ? 4 : 28));
        z.kreis(mitte, y + 16, 7f, Farben.TEXT_GRAU);
        z.kreis(mitte, y + 16, 4.5f, Farben.FLAECHE);
        z.rund(mitte - 9, y + 16, 18, 14, 3f, Farben.TEXT_GRAU);
        Bausteine.absatz(z, app.sperre(), x + 10, y + 37, b - 20, Farben.TEXT);
        if (auf != null) {
            Bausteine.knopf(z, x + 8, y + h + 2, b - 16, auf.name(), app.farbe(), () -> zeilen.melden(auf.ausfuehren(), false));
        }
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int zusatz, HandyAnzeige anzeige) {
        if (zeilen.textAktiv()) {
            sicher(() -> zeilen.taste(taste, zusatz));
            return true;
        }
        if (suche == null || !suche.fokus()) {
            return false;
        }
        if (taste == GLFW.GLFW_KEY_ESCAPE) {
            suche.fokus(false);
        } else if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            sicher(this::suchen);
        } else {
            rolle.nachOben();
            suche.taste(taste, zusatz);
        }
        return true;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        if (zeilen.zeichen(zeichen)) {
            return true;
        }
        if (suche == null || !suche.fokus()) {
            return false;
        }
        rolle.nachOben();
        return suche.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return zeilen.textAktiv() || suche != null && suche.fokus();
    }

    @Override
    public boolean tastenAbfangen() {
        return zeilen.tastenAbfangen();
    }

    @Override
    public void fokusLoesen() {
        zeilen.fokusLoesen();
        if (suche != null) {
            suche.fokus(false);
        }
    }
}
