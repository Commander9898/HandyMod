package de.ja45.handy.erweiterung.update;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;

/** „Was ist neu“ mit den letzten Versionen. */
public final class NeuigkeitenSeite implements Seite {
    private final Rollbereich rolle = new Rollbereich();

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = rolle.beginnen(z, Bausteine.seite(z, "Was ist neu"));
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        for (Neuigkeiten.Ausgabe a : Neuigkeiten.ALLE) {
            y = Bausteine.abschnitt(z, "Version " + a.version(), y);
            Bausteine.textPassend(z, a.titel(), x + 4, y, b - 8, 1.2f, 0.8f, Farben.TEXT);
            y += 16;
            for (Neuigkeiten.Punkt p : a.punkte()) {
                int h = 20 + Bausteine.absatzHoehe(z, p.text(), b - 38);
                Bausteine.karte(z, x, y, b, h);
                Bausteine.icon(z, p.symbol(), x + 7, y + 6, 18);
                z.text(z.gekuerzt(p.titel(), b - 38), x + 31, y + 6, Farben.TEXT);
                Bausteine.absatz(z, p.text(), x + 31, y + 17, b - 38, Farben.TEXT_GRAU);
                y += h + 4;
            }
            y += 6;
        }
        rolle.beenden(z, y);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
