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

/** Detailseite einer App: Icon, Beschreibung, Laden/Öffnen und Deinstallieren. */
public final class AppDetailSeite implements Seite {
    private final String appId;
    private final Rollbereich rolle = new Rollbereich();
    private long entfernenBestaetigenBis;

    public AppDetailSeite(String appId) {
        this.appId = appId;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        HandyApp app = ErweiterungsApps.registry().app(appId).orElse(null);
        int oben = Bausteine.seite(z, app == null ? "App" : app.name());
        if (app == null) {
            z.textMitte("App nicht gefunden", z.x + z.b / 2, oben + 20, Farben.TEXT_GRAU);
            return;
        }
        AppInstallationen inst = ErweiterungsApps.installationen();
        AppStatus status = inst.status(appId);
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, oben);

        // Kopfbereich mit großem Icon
        int icon = Bausteine.schmal(z) ? 32 : 44;
        int tx = x + icon + 8;
        int tb = b - icon - 8;
        Bausteine.icon(z, app.symbol(), x, y, icon);
        Bausteine.textPassend(z, app.name(), tx, y + 2, tb, 1.2f, 0.75f, Farben.TEXT);
        z.text(z.gekuerzt(app.kategorie(), tb), tx, y + 14, Farben.TEXT_GRAU);
        int knopfY = y + icon + 6;
        switch (status) {
            case INSTALLIERT -> {
                Bausteine.karte(z, x, knopfY, b, 18, Farben.BLAU);
                z.textMitte("Öffnen", x + b / 2, knopfY + 5, Farben.WEISS);
                rolle.klickbar(z, x, knopfY, b, 18, app::oeffnen);
            }
            case WIRD_GELADEN -> {
                float p = Bausteine.animiert("detail:dl:" + appId, inst.fortschritt(appId), 12f);
                Bausteine.karte(z, x, knopfY, b, 18, Farben.FLAECHE_HELL);
                z.rund(x, knopfY, Math.max(14, Math.round(b * p)), 18, 7f, Farben.mitAlpha(Farben.BLAU, 0xC0));
                z.textMitte("Lädt … " + Math.round(p * 100) + " %", x + b / 2, knopfY + 5, Farben.WEISS);
            }
            default -> {
                String t = b >= 110 ? "Laden · " + app.groesse() : "Laden";
                Bausteine.karte(z, x, knopfY, b, 18, Farben.BLAU);
                z.textMitte(t, x + b / 2, knopfY + 5, Farben.WEISS);
                rolle.klickbar(z, x, knopfY, b, 18, () -> inst.herunterladen(appId));
            }
        }
        y = knopfY + 26;

        // Infos
        String statusText = status == AppStatus.INSTALLIERT ? "Installiert" : status == AppStatus.WIRD_GELADEN ? "Lädt" : "Verfügbar";
        int spaltenPlatz = b / 3 - 4;
        boolean dreiSpalten = b >= 150 && z.font.width(statusText) <= spaltenPlatz && z.font.width(app.version()) <= spaltenPlatz
                && z.font.width(app.groesse()) <= spaltenPlatz; // sonst stand dort „Installie…“
        if (dreiSpalten) {
            Bausteine.linie(z, x, y, b);
            y += 5;
            int spalte = b / 3;
            info(z, x, y, spalte, "VERSION", app.version());
            info(z, x + spalte, y, spalte, "GRÖSSE", app.groesse());
            info(z, x + 2 * spalte, y, spalte, "STATUS", statusText);
            y += 24;
            Bausteine.linie(z, x, y, b);
            y += 8;
        } else {
            Bausteine.karte(z, x, y, b, 42);
            infoZeile(z, x + 6, y + 4, b - 12, "Version", app.version());
            infoZeile(z, x + 6, y + 16, b - 12, "Größe", app.groesse());
            infoZeile(z, x + 6, y + 28, b - 12, "Status", statusText);
            y += 50;
        }

        // Beschreibung
        y = Bausteine.abschnitt(z, "Beschreibung", y);
        y = Bausteine.absatz(z, app.beschreibung(), x + 4, y, b - 8, Farben.TEXT) + 8;

        // Deinstallieren
        if (status == AppStatus.INSTALLIERT && app.entfernbar()) {
            boolean bestaetigen = System.currentTimeMillis() < entfernenBestaetigenBis;
            Bausteine.karte(z, x, y, b, 20);
            String t = bestaetigen ? (b >= 150 ? "Wirklich entfernen? Nochmal tippen" : "Nochmal tippen")
                    : (b >= 110 ? "App deinstallieren" : "Entfernen");
            z.textMitte(z.gekuerzt(t, b - 8), x + b / 2, y + 6, Farben.ROT);
            rolle.klickbar(z, x, y, b, 20, () -> {
                if (System.currentTimeMillis() < entfernenBestaetigenBis) {
                    inst.deinstallieren(appId);
                    entfernenBestaetigenBis = 0;
                } else {
                    entfernenBestaetigenBis = System.currentTimeMillis() + 3000;
                }
            });
            y += 24;
            y = Bausteine.absatz(z, "Deine Daten bleiben gespeichert.", x + 4, y, b - 8, Farben.TEXT_GRAU) + 2;
        } else if (!app.entfernbar()) {
            y = Bausteine.absatz(z, "Systemapp – kann nicht entfernt werden.", x + 4, y, b - 8, Farben.TEXT_GRAU) + 2;
        }
        rolle.beenden(z, y + 4);
    }

    private static void infoZeile(Zeichner z, int x, int y, int b, String titel, String wert) {
        z.text(titel, x, y, Farben.TEXT_GRAU);
        z.textRechts(z.gekuerzt(wert, b - z.font.width(titel) - 4), x + b, y, Farben.TEXT);
    }

    private static void info(Zeichner z, int x, int y, int b, String titel, String wert) {
        z.textMitte(titel, x + b / 2, y, Farben.mitAlpha(Farben.TEXT_GRAU, 0xC0));
        z.textMitte(z.gekuerzt(wert, b - 4), x + b / 2, y + 11, Farben.TEXT);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
