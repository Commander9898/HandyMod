package de.ja45.handy.erweiterung.visuals.ui;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.visuals.Einstellung;
import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.hud.HudEditor;
import de.ja45.handy.erweiterung.visuals.Visuals;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;

/** Einstellungen eines Moduls: Ein/Aus, Regler, Auswahl, Farben, Zurücksetzen. */
public final class ModulSeite implements Seite {
    private final Modul modul;
    private final Rollbereich rolle = new Rollbereich();
    private String farbeOffen;
    private boolean zuruecksetzenFrage;

    public ModulSeite(Modul modul) {
        this.modul = modul;
    }

    public Modul modul() {
        return modul;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Visuals.tick();
        int y0 = Bausteine.seite(z, modul.name);
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        y = Bausteine.absatz(z, modul.beschreibung, x + 4, y, b - 8, Farben.TEXT_GRAU) + 4;

        Zeilen.gruppe(z, x, y, b, 1);
        Zeilen.schalter(z, rolle, x, y, b, "vis." + modul.id, "Eingeschaltet", modul.an(),
                () -> Visuals.setzenAn(modul.id, !modul.an()), null, 8);
        y += Zeilen.H + 8;

        if (!modul.einstellungen.isEmpty()) {
            y = Bausteine.abschnitt(z, "Einstellungen", y);
            int h = 0;
            for (Einstellung e : modul.einstellungen) {
                h += Zeilen.hoehe(e) + (e.id.equals(farbeOffen) ? 60 : 0);
            }
            int start = y;
            // Hintergrund zuerst grob, dann exakt nachzeichnen ist teuer – wir messen nach dem Zeichnen.
            Bausteine.karte(z, x, start, b, letzteHoehe > 0 ? letzteHoehe : h);
            for (int i = 0; i < modul.einstellungen.size(); i++) {
                Einstellung e = modul.einstellungen.get(i);
                if (i > 0) {
                    Bausteine.linie(z, x + 8, y, b - 8);
                }
                y += Zeilen.einstellung(z, rolle, x, y, b, modul, e, e.id.equals(farbeOffen),
                        () -> farbeOffen = e.id.equals(farbeOffen) ? null : e.id);
            }
            letzteHoehe = y - start;
            y += 8;
        }
        if (modul.hud) {
            Zeilen.gruppe(z, x, y, b, 1);
            Zeilen.link(z, rolle, x, y, b, 0xFF0A84FF, "✥", "Auf dem Bildschirm verschieben", null, HudEditor::oeffnen);
            y += Zeilen.H + 8;
        }
        Bausteine.karte(z, x, y, b, Zeilen.H);
        z.textMitte(zuruecksetzenFrage ? "Wirklich zurücksetzen?" : "Auf Standard zurücksetzen", x + b / 2, y + 7, Farben.ROT);
        rolle.klickbar(z, x, y, b, Zeilen.H, () -> {
            if (zuruecksetzenFrage) {
                Visuals.zuruecksetzen(modul);
                zuruecksetzenFrage = false;
            } else {
                zuruecksetzenFrage = true;
            }
        });
        y += Zeilen.H + 6;
        rolle.beenden(z, y);
    }

    private int letzteHoehe;

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public void fokusLoesen() {
        Visuals.speichern();
    }
}
