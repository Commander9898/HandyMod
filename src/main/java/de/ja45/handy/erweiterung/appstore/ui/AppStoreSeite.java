package de.ja45.handy.erweiterung.appstore.ui;

import de.ja45.handy.erweiterung.appstore.AppInstallationen;
import de.ja45.handy.erweiterung.appstore.AppStatus;
import de.ja45.handy.erweiterung.appstore.HandyApp;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;

/** Der AppStore: Übersicht, Herunterladen, Öffnen und Entfernen von Apps. */
public final class AppStoreSeite implements Seite {
    private final Rollbereich rolle = new Rollbereich();
    private final long geoeffnet = System.currentTimeMillis();
    private boolean nurInstalliert;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        AppInstallationen inst = ErweiterungsApps.installationen();
        int oben = Bausteine.seite(z, "AppStore");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;

        // Umschalter "Entdecken | Installiert" (bei schmalem Handy "Alle | Meine")
        int segY = oben + 2;
        int segB = b / 2;
        boolean lang = segB - 8 >= z.font.width("Installiert");
        String links = lang ? "Entdecken" : "Alle";
        String rechts = lang ? "Installiert" : "Meine";
        z.rund(x, segY, b, 16, 8f, Farben.FLAECHE);
        float t = Bausteine.animiert("appstore:segment", nurInstalliert ? 1f : 0f, 16f);
        z.rund(x + 2 + t * (segB - 2), segY + 2, segB - 2, 12, 6f, Farben.FLAECHE_HELL);
        z.textMitte(links, x + segB / 2, segY + 4, nurInstalliert ? Farben.TEXT_GRAU : Farben.TEXT);
        z.textMitte(rechts, x + segB + segB / 2, segY + 4, nurInstalliert ? Farben.TEXT : Farben.TEXT_GRAU);
        z.klickbar(x, segY, segB, 16, () -> {
            nurInstalliert = false;
            rolle.nachOben();
        });
        z.klickbar(x + segB, segY, segB, 16, () -> {
            nurInstalliert = true;
            rolle.nachOben();
        });

        float ein = Bausteine.einblenden(geoeffnet, 250);
        int y = rolle.beginnen(z, segY + 20) + Math.round((1f - ein) * 10);

        List<HandyApp> apps = new ArrayList<>();
        for (HandyApp a : ErweiterungsApps.registry().alle()) {
            if (!nurInstalliert || inst.installiert(a.id())) {
                apps.add(a);
            }
        }

        if (!nurInstalliert) {
            y = hervorgehoben(z, x, y, b, inst);
            y = Bausteine.abschnitt(z, "Alle Apps", y + 4);
        }

        if (apps.isEmpty()) {
            z.textMitte("Keine Apps installiert", z.x + z.b / 2, y + 10, Farben.TEXT_GRAU);
            y += 30;
        } else {
            int h = 34;
            Bausteine.karte(z, x, y, b, h * apps.size());
            for (int i = 0; i < apps.size(); i++) {
                HandyApp app = apps.get(i);
                int zy = y + i * h;
                if (i > 0) {
                    Bausteine.linie(z, x + 34, zy, b - 34);
                }
                zeile(z, app, inst, x, zy, b, h);
            }
            y += h * apps.size();
        }

        y += 8;
        y = Bausteine.abschnitt(z, "Updates", y);
        Bausteine.karte(z, x, y, b, 24);
        z.text("Automatisch aktualisieren", x + 8, y + 8, Farben.TEXT);
        Bausteine.schalter(z, "update.an", x + b - 30, y + 5, de.ja45.handy.erweiterung.update.AutoUpdate.an(), true, null);
        rolle.klickbar(z, x, y, b, 24, () -> de.ja45.handy.erweiterung.update.AutoUpdate.setzen(!de.ja45.handy.erweiterung.update.AutoUpdate.an()));
        y += 28;
        y = Bausteine.absatz(z, de.ja45.handy.erweiterung.update.AutoUpdate.beschreibung(), x + 4, y, b - 8, Farben.TEXT_GRAU) + 2;
        if (de.ja45.handy.erweiterung.update.AutoUpdate.an()) {
            int pb = Bausteine.pille(z, x + 4, y, "Jetzt suchen", Farben.FLAECHE, Farben.BLAU, null);
            rolle.klickbar(z, x + 4, y, pb, 14, () -> de.ja45.handy.erweiterung.update.AutoUpdate.pruefen(true));
            y += 20;
        }
        y += 4;
        y = Bausteine.absatz(z, ErweiterungsApps.registry().anzahl() + " Apps · alle Apps sind in der Mod enthalten",
                x + 4, y, b - 8, Farben.mitAlpha(Farben.TEXT_GRAU, 0xB0)) + 6;
        rolle.beenden(z, y);
    }

    /** Große Karte für Family Link oben im Store. */
    private int hervorgehoben(Zeichner z, int x, int y, int b, AppInstallationen inst) {
        HandyApp app = ErweiterungsApps.registry().app("familylink").orElse(null);
        if (app == null) {
            return y;
        }
        int h = 62;
        boolean ueber = rolle.ueber(z, x, y, b, h);
        int oben = ueber ? 0xFF1F6F5C : 0xFF1A5E4E;
        z.rund(x, y, b, h, 9f, oben);
        z.rund(x, y + h / 2, b, h / 2, 9f, 0xFF134338);
        int iconGr = b >= 120 ? 30 : 0;
        if (iconGr > 0) {
            Bausteine.icon(z, app.symbol(), x + b - iconGr - 8, y + 8, iconGr);
        }
        int textB = b - 16 - (iconGr > 0 ? iconGr + 6 : 0);
        z.text("NEU", x + 8, y + 6, 0xFF8EF0C8);
        Bausteine.textPassend(z, app.name(), x + 8, y + 17, textB, 1.25f, 0.75f, Farben.WEISS);
        z.text(z.gekuerzt(app.kurzbeschreibung(), textB), x + 8, y + 30, 0xFFCDEFE4);
        knopf(z, app, inst, x + 8, y + h - 18, Math.min(b - 16, 70));
        rolle.klickbar(z, x, y, b, h - 20, () -> HandyIntegration.oeffnen(new AppDetailSeite(app.id())));
        return y + h + 4;
    }

    private void zeile(Zeichner z, HandyApp app, AppInstallationen inst, int x, int y, int b, int h) {
        if (rolle.ueber(z, x, y, b, h)) {
            z.rund(x, y, b, h, 7f, Farben.FLAECHE_HELL);
        }
        int icon = Bausteine.schmal(z) ? 20 : 24;
        Bausteine.icon(z, app.symbol(), x + 5, y + (h - icon) / 2, icon);
        int tx = x + icon + 10;
        // Bei schmalem Handy ein runder Knopf, sonst "Laden"/"Öffnen" als Pille.
        int knopfB = Bausteine.schmal(z) ? 16 : Math.max(Bausteine.pillenBreite(z, "Öffnen"), Bausteine.pillenBreite(z, "Laden"));
        int textB = b - (tx - x) - knopfB - 8;
        boolean mitKnopf = textB >= 30;
        if (!mitKnopf) {
            knopfB = 0;
            textB = b - (tx - x) - 4;
        }
        String unter = switch (inst.status(app.id())) {
            case INSTALLIERT -> "Installiert";
            case WIRD_GELADEN -> "Wird geladen …";
            default -> app.kurzbeschreibung();
        };
        z.text(z.gekuerzt(app.name(), textB), tx, y + 7, Farben.TEXT);
        z.text(z.gekuerzt(unter, textB), tx, y + 18, Farben.TEXT_GRAU);
        rolle.klickbar(z, x, y, b - knopfB - 6, h, () -> HandyIntegration.oeffnen(new AppDetailSeite(app.id())));
        if (inst.status(app.id()) == AppStatus.WIRD_GELADEN) {
            Bausteine.fortschritt(z, tx, y + h - 5, textB, 2, inst.fortschritt(app.id()), Farben.BLAU);
        }
        if (mitKnopf) {
            int ky = y + (h - (Bausteine.schmal(z) ? 16 : 14)) / 2;
            knopf(z, app, inst, x + b - knopfB - 5, ky, knopfB);
        }
    }

    /** Laden / Fortschritt / Öffnen – je nach Status. Bei breite 16 als runder Symbolknopf. */
    private void knopf(Zeichner z, HandyApp app, AppInstallationen inst, int x, int y, int breite) {
        AppStatus s = inst.status(app.id());
        boolean rund = breite <= 16;
        float p = Bausteine.animiert("appstore:dl:" + app.id(), inst.fortschritt(app.id()), 12f);
        if (rund) {
            float cx = x + 8, cy = y + 8;
            switch (s) {
                case WIRD_GELADEN -> {
                    z.kreis(cx, cy, 7.5f, Farben.FLAECHE_HELL);
                    z.kreis(cx, cy, 2f + 5.5f * p, Farben.mitAlpha(Farben.BLAU, 0xD0));
                }
                case INSTALLIERT -> {
                    z.kreis(cx, cy, 7.5f, Farben.FLAECHE_HELL);
                    z.textMitte("›", x + 8, y + 4, Farben.BLAU);
                    rolle.klickbar(z, x - 2, y - 2, 20, 20, app::oeffnen);
                }
                default -> {
                    z.kreis(cx, cy, 7.5f, Farben.BLAU);
                    z.textMitte("↓", x + 8, y + 4, Farben.WEISS);
                    rolle.klickbar(z, x - 2, y - 2, 20, 20, () -> inst.herunterladen(app.id()));
                }
            }
            return;
        }
        switch (s) {
            case WIRD_GELADEN -> {
                z.rund(x, y, breite, 14, 7f, Farben.FLAECHE_HELL);
                z.rund(x, y, Math.max(14, Math.round(breite * p)), 14, 7f, Farben.mitAlpha(Farben.BLAU, 0xC0));
                z.textMitte(Math.round(p * 100) + "%", x + breite / 2, y + 3, Farben.WEISS);
            }
            case INSTALLIERT -> {
                z.rund(x, y, breite, 14, 7f, Farben.FLAECHE_HELL);
                z.textMitte("Öffnen", x + breite / 2, y + 3, Farben.BLAU);
                rolle.klickbar(z, x, y, breite, 14, app::oeffnen);
            }
            default -> {
                z.rund(x, y, breite, 14, 7f, Farben.BLAU);
                z.textMitte("Laden", x + breite / 2, y + 3, Farben.WEISS);
                rolle.klickbar(z, x, y, breite, 14, () -> inst.herunterladen(app.id()));
            }
        }
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
