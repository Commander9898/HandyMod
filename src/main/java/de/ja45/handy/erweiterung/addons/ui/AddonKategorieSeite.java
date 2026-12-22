package de.ja45.handy.erweiterung.addons.ui;

import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonKategorie;
import de.ja45.handy.erweiterung.api.AddonModul;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;

/** Alle Module einer Kategorie mit Schalter, oder eine feste Liste von Modulen. */
public final class AddonKategorieSeite extends AddonGeruest {
    private final String name;
    private final List<AddonModul> fest;

    public AddonKategorieSeite(AddonApp app, String name) {
        this(app, name, null);
    }

    AddonKategorieSeite(AddonApp app, String name, List<AddonModul> fest) {
        super(app, name, "kategorie." + name, null);
        this.name = name;
        this.fest = fest;
    }

    @Override
    int inhalt(Zeichner z, int x, int y, int b) {
        List<AddonModul> l = fest;
        if (l == null) {
            l = new ArrayList<>();
            for (AddonKategorie k : app.kategorien()) {
                if (k.name().equals(name)) {
                    l.addAll(k.module());
                }
            }
        }
        if (l.isEmpty()) {
            return Bausteine.absatz(z, "Hier gibt es keine Module.", x + 4, y + 4, b - 8, Farben.TEXT_GRAU);
        }
        return AddonStartSeite.modulZeilen(z, this, x, y, b, l);
    }
}
