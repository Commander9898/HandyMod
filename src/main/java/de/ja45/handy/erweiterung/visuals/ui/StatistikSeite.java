package de.ja45.handy.erweiterung.visuals.ui;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.visuals.Visuals;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.Locale;

/** Statistik: Treffer, Krits, Kills, beste Combo, Totems, Sprünge – lokal gezählt. */
public final class StatistikSeite implements Seite {
    private final Rollbereich rolle = new Rollbereich();
    private boolean frage;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Statistik");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        Visuals.Statistik s = Visuals.daten().statistik;
        String[][] zeilen = {
                {"Treffer", String.valueOf(s.treffer)},
                {"Kritische Treffer", s.krits + (s.treffer > 0 ? String.format(Locale.GERMAN, " (%.0f %%)", 100.0 * s.krits / s.treffer) : "")},
                {"Kills", String.valueOf(s.kills)},
                {"Beste Combo", String.valueOf(s.maxCombo)},
                {"Schaden verteilt", String.format(Locale.GERMAN, "%.1f ❤", s.schadenGesamt / 2)},
                {"Totems gesehen", String.valueOf(s.totems)},
                {"Sprünge", String.valueOf(s.spruenge)}};
        Zeilen.gruppe(z, x, y, b, zeilen.length);
        for (String[] r : zeilen) {
            de.ja45.handy.erweiterung.ui.Bausteine.linksRechts(z, r[0], x + 8, r[1], x + b - 8, y + 7, Farben.TEXT, Farben.TEXT_GRAU);
            y += Zeilen.H;
        }
        y += 8;
        Bausteine.karte(z, x, y, b, Zeilen.H);
        z.textMitte(frage ? "Wirklich zurücksetzen?" : "Statistik zurücksetzen", x + b / 2, y + 7, Farben.ROT);
        rolle.klickbar(z, x, y, b, Zeilen.H, () -> {
            if (frage) {
                Visuals.daten().statistik = new Visuals.Statistik();
                Visuals.speichern();
                frage = false;
            } else {
                frage = true;
            }
        });
        y += Zeilen.H + 6;
        y = Bausteine.absatz(z, "Gezählt wird nur, was dein Client sieht. Kills zählen, wenn dein letztes Ziel kurz nach deinem Treffer stirbt.",
                x + 4, y, b - 8, Farben.TEXT_GRAU);
        rolle.beenden(z, y + 4);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
