package de.ja45.handy.erweiterung.addons.ui;

import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonGruppe;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;
import java.util.function.Supplier;

/** Eine Seite aus Zeilen-Gruppen: weitere Seiten einer App und Einstellungen mit eigener Unterseite. */
public final class AddonUnterSeite extends AddonGeruest {
    private final String beschreibung;
    private final Supplier<List<AddonGruppe>> inhalt;

    public AddonUnterSeite(AddonApp app, String titel, String kennung, String beschreibung, Supplier<List<AddonGruppe>> inhalt) {
        super(app, titel, kennung, null);
        this.beschreibung = beschreibung;
        this.inhalt = inhalt;
    }

    @Override
    int inhalt(Zeichner z, int x, int y, int b) {
        if (!beschreibung.isBlank()) {
            y = Bausteine.absatz(z, beschreibung, x + 4, y, b - 8, Farben.TEXT_GRAU) + 5;
        }
        return zeilen.gruppen(z, x, y, b, inhalt.get());
    }
}
