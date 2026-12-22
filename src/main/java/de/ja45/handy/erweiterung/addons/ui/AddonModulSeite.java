package de.ja45.handy.erweiterung.addons.ui;

import de.ja45.handy.erweiterung.addons.AddonApps;
import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonBau;
import de.ja45.handy.erweiterung.api.AddonGruppe;
import de.ja45.handy.erweiterung.api.AddonModul;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.visuals.ui.Zeilen;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;

/** Ein Modul: Schalter, Taste, Favorit, Zustand, alle Einstellungen und Zurücksetzen. */
public final class AddonModulSeite extends AddonGeruest {
    private final AddonModul m;
    private final List<AddonGruppe> ende;

    public AddonModulSeite(AddonApp app, AddonModul m) {
        super(app, m.name(), m.id(), null);
        this.m = m;
        this.ende = List.of(AddonBau.gruppe("", AddonBau.aktion("zuruecksetzen", "Alles auf Standard", "", true, false, () -> {
            m.zuruecksetzen();
            return "Alle Einstellungen stehen wieder auf Standard.";
        })));
    }

    @Override
    int inhalt(Zeichner z, int x, int y, int b) {
        if (!m.beschreibung().isBlank()) {
            y = Bausteine.absatz(z, m.beschreibung(), x + 4, y, b - 8, Farben.TEXT_GRAU) + 5;
        }
        Bausteine.karte(z, x, y, b, (1 + (m.hatTaste() ? 1 : 0) + (m.hatFavorit() ? 1 : 0)) * Zeilen.H);
        String schluessel = "addon." + app.id() + "." + m.id();
        Zeilen.schalter(z, rolle, x, y, b, schluessel, "Eingeschaltet", m.an(), () -> AddonStartSeite.umschalten(this, m), null, 8);
        y += Zeilen.H;
        if (m.hatTaste()) {
            Bausteine.linie(z, x + 8, y, b - 8);
            zeilen.zeigtAuf(z, x, y, b, Zeilen.H, schluessel + ".taste", "Diese Taste schaltet das Modul an und aus, auch ohne Handy.");
            zeilen.tastenZeile(z, x, y, b, "Taste", m.taste(), schluessel + ".taste", m::tasteSetzen);
            y += Zeilen.H;
        }
        if (m.hatFavorit()) {
            Bausteine.linie(z, x + 8, y, b - 8);
            Zeilen.schalter(z, rolle, x, y, b, schluessel + ".favorit", "Favorit", m.favorit(), () -> {
                m.favoritSetzen(!m.favorit());
                AddonApps.geaendert(app);
            }, null, 8);
            y += Zeilen.H;
        }
        if (!m.status().isBlank()) {
            y = Bausteine.absatz(z, m.status(), x + 4, y + 5, b - 8, m.an() ? app.farbe() : Farben.TEXT_GRAU);
        }
        y = zeilen.gruppen(z, x, y + 8, b, m.gruppen());
        return zeilen.gruppen(z, x, y, b, ende);
    }
}
