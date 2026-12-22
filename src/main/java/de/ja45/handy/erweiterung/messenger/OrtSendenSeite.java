package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import de.ja45.handy.erweiterung.werkzeuge.karte.Wegpunkt;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;

/** Einen Wegpunkt an einen Freund oder eine Gruppe schicken. */
public final class OrtSendenSeite implements Seite {
    private static final int H = 24;
    private final Wegpunkt w;
    private final Rollbereich rolle = new Rollbereich();

    public OrtSendenSeite(Wegpunkt w) {
        this.w = w;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "Senden an …");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        y = rolle.beginnen(z, y);
        Bausteine.karte(z, x, y, b, 28);
        z.kreis(x + 13, y + 14, 5f, Navigation.FARBEN[Math.floorMod(w.farbe, Navigation.FARBEN.length)]);
        z.text(z.gekuerzt(w.name, b - 34), x + 26, y + 5, Farben.TEXT);
        z.text(z.gekuerzt(w.x + " / " + w.y + " / " + w.z + " · " + Navigation.dimensionName(w.dimension), b - 34), x + 26, y + 16, Farben.TEXT_GRAU);
        y += 34;
        int n = Relay.gruppen().size() + Relay.freunde().size();
        if (n == 0) {
            y = Bausteine.absatz(z, Relay.angemeldet() ? "Du hast noch keine Freunde im Messenger." : "Der Messenger ist gerade nicht verbunden.",
                    x + 4, y, b - 8, Farben.TEXT_GRAU);
            rolle.beenden(z, y);
            return;
        }
        Bausteine.karte(z, x, y, b, n * H);
        for (Relay.Gruppe g : Relay.gruppen()) {
            ChatSeite.gruppenBild(z, g, x + 5, y + 4, 16);
            zeile(z, x, y, b, g.name(), "#" + g.id());
            y += H;
        }
        for (Freund f : Relay.freunde()) {
            Bitmoji.kopf(z, f.uuid(), f.skin(), x + 5, y + 4, 16, 0);
            zeile(z, x, y, b, f.name(), f.name());
            y += H;
        }
        rolle.beenden(z, y);
    }

    private void zeile(Zeichner z, int x, int y, int b, String name, String an) {
        z.text(z.gekuerzt(name, b - 44), x + 27, y + 8, Farben.TEXT);
        Bausteine.pfeil(z, x + b - 6, y + 8);
        rolle.klickbar(z, x, y, b, H, () -> {
            MessengerDaten.Ort o = new MessengerDaten.Ort();
            o.x = w.x;
            o.y = w.y;
            o.z = w.z;
            o.dim = w.dimension;
            o.welt = Relay.welt();
            o.name = w.name;
            Relay.ortSenden(an, o);
            HandyIntegration.zurueck();
            HandyIntegration.oeffnen(new ChatSeite(an)); // gleich sehen, dass es angekommen ist
        });
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
