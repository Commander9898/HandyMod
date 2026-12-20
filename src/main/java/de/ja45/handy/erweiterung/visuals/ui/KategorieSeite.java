package de.ja45.handy.erweiterung.visuals.ui;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;

/** Alle Module einer Kategorie mit Schalter; Name antippen öffnet die Einstellungen. */
public final class KategorieSeite implements Seite {
    private final Modul.Kategorie kategorie;
    private final Rollbereich rolle = new Rollbereich();

    public KategorieSeite(Modul.Kategorie kategorie) {
        this.kategorie = kategorie;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Visuals.tick();
        int y0 = Bausteine.seite(z, kategorie.name);
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        List<Modul> l = Visuals.inKategorie(kategorie);
        Zeilen.gruppe(z, x, y, b, l.size());
        for (Modul m : l) {
            VisualsSeite.modulZeile(z, rolle, x, y, b, m);
            y += Zeilen.H;
        }
        y += 6;
        String hinweis = switch (kategorie) {
            case HUD -> "HUD-Elemente verschiebst und vergrößerst du unter „HUD bearbeiten“ auf der Startseite der App.";
            case WELT -> "Zeit, Wetter und Himmel ändern sich nur bei dir. Der Server und andere Spieler sehen weiter das echte Wetter.";
            default -> "Antippen des Namens öffnet die Einstellungen, der Schalter schaltet das Modul an oder aus.";
        };
        y = Bausteine.absatz(z, hinweis, x + 4, y, b - 8, Farben.TEXT_GRAU);
        rolle.beenden(z, y + 4);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
