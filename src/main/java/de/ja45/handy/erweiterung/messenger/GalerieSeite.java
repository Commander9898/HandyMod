package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Path;
import java.util.List;

/** Eigene Galerie des Messengers (messenger/galerie). */
public final class GalerieSeite implements Seite {
    private final Rollbereich rolle = new Rollbereich();
    private List<Path> fotos;
    private long geladen;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF000000);
        int y0 = Bausteine.seite(z, "Galerie");
        if (fotos == null || System.currentTimeMillis() - geladen > 1500) {
            fotos = SnapKamera.galerie();
            geladen = System.currentTimeMillis();
        }
        int x = z.x + 4;
        int b = z.b - 8;
        int y = rolle.beginnen(z, y0);
        if (fotos.isEmpty()) {
            y = Bausteine.absatz(z, "Noch keine Snaps. Mach eins mit der Kamera im Messenger.", x + 4, y + 8, b - 8, Farben.TEXT_GRAU);
        }
        int spalten = 3;
        int luecke = 2;
        int g = (b - (spalten - 1) * luecke) / spalten;
        int h = Math.round(g * 1.6f);
        for (int i = 0; i < fotos.size(); i++) {
            Path p = fotos.get(i);
            int fx = x + (i % spalten) * (g + luecke);
            int fy = y + (i / spalten) * (h + luecke);
            if (rolle.sichtbar(fy, h)) {
                Bilder.Textur t = Bilder.foto(p);
                if (t != null) {
                    Bilder.zeichnen(z, t, fx, fy, g, h, true);
                } else {
                    z.rechteck(fx, fy, g, h, 0xFF2C2C2E);
                }
                rolle.klickbar(z, fx, fy, g, h, () -> HandyIntegration.oeffnen(new FotoSeite(p, true, null)));
            }
        }
        y += ((fotos.size() + spalten - 1) / spalten) * (h + luecke);
        rolle.beenden(z, y + 4);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
