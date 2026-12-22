package de.ja45.handy.erweiterung.mitteilungen;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;

/** Handy-Einstellungen › Mitteilungen: „Nicht stören“ und jede App einzeln stumm schalten. */
public final class MitteilungenSeite implements Seite {
    private final Rollbereich rolle = new Rollbereich();

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Mitteilungen");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        Bausteine.karte(z, x, y, b, 24);
        z.text("Nicht stören", x + 8, y + 8, Farben.TEXT);
        Bausteine.schalter(z, "mitt.ruhe", x + b - 30, y + 5, Mitteilungen.nichtStoeren(), true, null);
        rolle.klickbar(z, x, y, b, 24, Mitteilungen::nichtStoerenUmschalten);
        y += 28;
        y = Bausteine.absatz(z, "Keine Pop-ups und Töne, von keiner App. Anrufe siehst du trotzdem.", x + 4, y, b - 8, Farben.TEXT_GRAU) + 8;
        y = Bausteine.abschnitt(z, "Apps", y);
        List<String> apps = Mitteilungen.apps();
        Bausteine.karte(z, x, y, b, apps.size() * 22);
        for (int i = 0; i < apps.size(); i++) {
            String app = apps.get(i);
            int zy = y + i * 22;
            if (i > 0) {
                Bausteine.linie(z, x + 8, zy, b - 8);
            }
            boolean an = !Mitteilungen.stumm(app);
            z.text(z.gekuerzt(app, b - 50), x + 8, zy + 7, an ? Farben.TEXT : Farben.TEXT_GRAU);
            Bausteine.schalter(z, "mitt." + app, x + b - 30, zy + 4, an, true, null);
            rolle.klickbar(z, x, zy, b, 22, () -> Mitteilungen.stummUmschalten(app));
        }
        y += apps.size() * 22 + 4;
        y = Bausteine.absatz(z, "Ausgeschaltete Apps melden sich nicht mehr mit Pop-up und Ton. Ihre Mitteilungen stehen weiter in der "
                + "Mitteilungszentrale (oben auf die Uhrzeit tippen).", x + 4, y, b - 8, Farben.TEXT_GRAU);
        rolle.beenden(z, y + 4);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
