package de.ja45.handy.erweiterung.pixelgram;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;

/** Profil eines Spielers (auch das eigene), geöffnet über den Namen an einem Post oder Kommentar. */
public final class ProfilSeite implements Seite {
    private final ProfilAnsicht ansicht;

    public ProfilSeite(String name) {
        this.ansicht = new ProfilAnsicht(name);
    }

    @Override
    public boolean dunkleStatusleiste() {
        return true;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        z.rechteck(z.x, z.y, z.b, z.h, Farben.HINTERGRUND);
        int y = z.y + z.kopf(ansicht.name() == null ? "Profil" : ansicht.name(), HandyIntegration::zurueck);
        ansicht.zeichnen(z, y, z.y + z.h - 6);
        PixelgramSeite.fehlerZeigen(z);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return ansicht.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        return ansicht.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return ansicht.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return ansicht.textAktiv();
    }

    @Override
    public void fokusLoesen() {
        ansicht.fokusLoesen();
    }
}
