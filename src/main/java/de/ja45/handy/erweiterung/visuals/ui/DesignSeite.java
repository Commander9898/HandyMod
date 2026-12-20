package de.ja45.handy.erweiterung.visuals.ui;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.visuals.Visuals;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;

/** Themafarben: alle Effekte mit „Thema“-Farbe nutzen diesen Verlauf. */
public final class DesignSeite implements Seite {
    private final Rollbereich rolle = new Rollbereich();
    private int offen;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Design");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        Bausteine.karte(z, x, y, b, 30);
        int bandB = b - 16;
        for (int i = 0; i < bandB; i += 2) {
            z.rechteck(x + 8 + i, y + 8, 2, 14, Visuals.thema(i / (float) bandB));
        }
        y += 36;
        Visuals.Daten d = Visuals.daten();
        int start = y;
        Bausteine.karte(z, x, y, b, hoehe > 0 ? hoehe : 3 * Zeilen.H);
        y += Zeilen.farbe(z, rolle, x, y, b, "Farbe 1", d.thema1, offen == 1, () -> offen = offen == 1 ? 0 : 1, c -> {
            d.thema1 = c;
            Visuals.speichern();
        }, false);
        Bausteine.linie(z, x + 8, y, b - 8);
        y += Zeilen.farbe(z, rolle, x, y, b, "Farbe 2", d.thema2, offen == 2, () -> offen = offen == 2 ? 0 : 2, c -> {
            d.thema2 = c;
            Visuals.speichern();
        }, false);
        Bausteine.linie(z, x + 8, y, b - 8);
        Zeilen.schalter(z, rolle, x, y, b, "vis.regenbogen", "Regenbogen", d.regenbogen, () -> {
            d.regenbogen = !d.regenbogen;
            Visuals.speichern();
        }, null, 8);
        y += Zeilen.H;
        hoehe = y - start;
        y += 6;
        y = Bausteine.absatz(z, "Effekte, deren Farbe auf „Thema 1“ oder „Thema 2“ steht, wechseln weich zwischen beiden Farben "
                + "(oder laufen durch den Regenbogen).", x + 4, y, b - 8, Farben.TEXT_GRAU);
        rolle.beenden(z, y + 4);
    }

    private int hoehe;

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
