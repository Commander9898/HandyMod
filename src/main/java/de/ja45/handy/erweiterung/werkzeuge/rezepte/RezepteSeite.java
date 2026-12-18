package de.ja45.handy.erweiterung.werkzeuge.rezepte;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;

/** Suche in den freigeschalteten Rezepten. */
public final class RezepteSeite implements Seite {
    private static final int MAX_ZEILEN = 150;
    private final Eingabe suche = new Eingabe(32, "Suchen, z. B. Truhe");
    private final Rollbereich scroll = new Rollbereich();
    private String letzteSuche = "";

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "Rezepte");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        suche.zeichnen(z, x, y, b, 18);
        z.klickbar(x, y, b, 18, () -> suche.fokus(true));
        y += 24;
        if (!suche.text().equals(letzteSuche)) {
            letzteSuche = suche.text();
            scroll.nachOben();
        }
        List<RezeptEintrag> treffer = Rezepte.suchen(suche.text());

        int ry = scroll.beginnen(z, y);
        if (treffer.isEmpty()) {
            ry = Bausteine.absatz(z, suche.text().isBlank() ? "Keine Rezepte bekannt." : "Kein freigeschaltetes Rezept gefunden.",
                    x + 4, ry + 4, b - 8, Farben.TEXT);
            ry = Bausteine.absatz(z, "Die App zeigt die Rezepte aus deinem Rezeptbuch. Neue Rezepte schaltest du frei, "
                    + "indem du passende Items einsammelst.", x + 4, ry + 4, b - 8, Farben.TEXT_GRAU);
            scroll.beenden(z, ry);
            return;
        }
        int n = Math.min(MAX_ZEILEN, treffer.size());
        int h = 24;
        Bausteine.karte(z, x, ry, b, n * h);
        for (int i = 0; i < n; i++) {
            RezeptEintrag r = treffer.get(i);
            int zy = ry + i * h;
            if (!scroll.sichtbar(zy, h)) {
                continue;
            }
            if (i > 0) {
                Bausteine.linie(z, x + 26, zy, b - 26);
            }
            if (scroll.ueber(z, x, zy, b, h)) {
                z.rund(x, zy, b, h, 7f, Farben.FLAECHE_HELL);
            }
            ItemZeichnen.item(z, r.ergebnis(), x + 5, zy + 4, 16);
            z.text(z.gekuerzt(r.name(), b - 46), x + 26, zy + 4, Farben.TEXT);
            String unter = r.art().name + (r.menge() > 1 ? " · ×" + r.menge() : "");
            z.text(z.gekuerzt(unter, b - 46), x + 26, zy + 13, Farben.TEXT_GRAU);
            if (r.herstellbar()) {
                z.kreis(x + b - 16, zy + h / 2f, 2.5f, Farben.GRUEN);
            }
            Bausteine.pfeil(z, x + b - 5, zy + 8);
            scroll.klickbar(z, x, zy, b, h, () -> HandyIntegration.oeffnen(new RezeptSeite(r)));
        }
        ry += n * h + 6;
        String fuss = treffer.size() + (treffer.size() == 1 ? " Rezept" : " Rezepte")
                + (treffer.size() > n ? " · Suche eingrenzen für mehr" : "") + " · ● = jetzt herstellbar";
        ry = Bausteine.absatz(z, fuss, x + 4, ry, b - 8, Farben.mitAlpha(Farben.TEXT_GRAU, 0xB0));
        scroll.beenden(z, ry + 4);
    }

    /** Für Tests. */
    public void testSuchen(String text) {
        suche.setzen(text);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return scroll.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        return suche.fokus() && suche.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        if (!suche.fokus()) {
            suche.fokus(true);
        }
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
}
