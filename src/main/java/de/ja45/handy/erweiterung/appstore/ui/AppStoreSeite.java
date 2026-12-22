package de.ja45.handy.erweiterung.appstore.ui;

import de.ja45.handy.erweiterung.addons.AddonApps;
import de.ja45.handy.erweiterung.appstore.AppInstallationen;
import de.ja45.handy.erweiterung.appstore.AppStatus;
import de.ja45.handy.erweiterung.appstore.HandyApp;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.ui.SuchLogik;
import de.ja45.handy.erweiterung.update.AutoUpdate;
import de.ja45.handy.erweiterung.update.Neuigkeiten;
import de.ja45.handy.erweiterung.update.NeuigkeitenSeite;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;

/** Der AppStore: Übersicht, Herunterladen, Öffnen und Entfernen von Apps. */
public final class AppStoreSeite implements Seite {
    /** Reihenfolge der Abschnitte. Jede App muss in einer davon sein. */
    public static final List<String> KATEGORIEN = List.of("Freunde", "Spiele", "Werkzeuge", "Unterhaltung", "Spaß", AddonApps.KATEGORIE, "System");
    private final Rollbereich rolle = new Rollbereich();
    private final long geoeffnet = System.currentTimeMillis();
    private boolean nurInstalliert;
    private final Eingabe suche = new Eingabe(32, "Apps suchen");
    private String letzteSuche = "";
    /** Gewählte Kategorie (null = alle). */
    private String kategorie;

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

        int suchY = segY + 20;
        suche.zeichnen(z, x, suchY, b, 16);
        z.klickbar(x, suchY, b, 16, () -> suche.fokus(true));
        if (!suche.text().isEmpty()) {
            z.kreis(x + b - 9, suchY + 8, 5f, Farben.FLAECHE_HELL);
            z.textMitte("×", x + b - 9, suchY + 4, Farben.TEXT);
            z.klickbar(x + b - 17, suchY, 17, 16, () -> {
                suche.leeren();
                suche.fokus(true);
            });
        }
        String gesucht = suche.text().strip();
        if (!gesucht.equals(letzteSuche)) {
            letzteSuche = gesucht;
            rolle.nachOben();
        }

        float ein = Bausteine.einblenden(geoeffnet, 250);
        int y = rolle.beginnen(z, suchY + 19) + Math.round((1f - ein) * 10);

        List<HandyApp> apps = new ArrayList<>();
        for (HandyApp a : ErweiterungsApps.registry().alle()) {
            if (!nurInstalliert || inst.installiert(a.id())) {
                apps.add(a);
            }
        }

        if (!gesucht.isEmpty()) {
            List<HandyApp> treffer = SuchLogik.finden(gesucht, apps, HandyApp::name, a -> a.kurzbeschreibung() + " " + a.kategorie(), 99);
            if (treffer.isEmpty()) {
                y = Bausteine.absatz(z, nurInstalliert ? "Keine installierte App heißt so." : "Keine App gefunden.", x + 4, y + 6, b - 8,
                        Farben.TEXT_GRAU);
            } else {
                y = liste(z, treffer, inst, x, y, b);
            }
            rolle.beenden(z, y + 6);
            return;
        }

        if (!nurInstalliert) {
            y = neuigkeiten(z, x, y, b);
            y = kategorien(z, x, y, b) + 2;
        }
        List<String> arten = nurInstalliert || kategorie == null ? KATEGORIEN : List.of(kategorie);
        for (String k : arten) {
            List<HandyApp> l = apps.stream().filter(a -> k.equals(a.kategorie())).toList();
            if (!l.isEmpty()) {
                y = Bausteine.abschnitt(z, k, y + 2);
                y = liste(z, l, inst, x, y, b) + 4;
            }
        }

        y += 4;
        y = Bausteine.abschnitt(z, "Updates", y);
        Bausteine.karte(z, x, y, b, 24);
        z.text(Bausteine.passend(z, b - 44, "Automatisch aktualisieren", "Automatische Updates", "Automatisch"), x + 8, y + 8, Farben.TEXT);
        Bausteine.schalter(z, "update.an", x + b - 30, y + 5, de.ja45.handy.erweiterung.update.AutoUpdate.an(), true, null);
        rolle.klickbar(z, x, y, b, 24, () -> de.ja45.handy.erweiterung.update.AutoUpdate.setzen(!de.ja45.handy.erweiterung.update.AutoUpdate.an()));
        y += 28;
        y = Bausteine.absatz(z, de.ja45.handy.erweiterung.update.AutoUpdate.beschreibung(), x + 4, y, b - 8, Farben.TEXT_GRAU) + 2;
        if (de.ja45.handy.erweiterung.update.AutoUpdate.an()) {
            int pb = Bausteine.pille(z, x + 4, y, "Jetzt suchen", Farben.FLAECHE, Farben.BLAU, null);
            rolle.klickbar(z, x + 4, y, pb, 14, () -> de.ja45.handy.erweiterung.update.AutoUpdate.pruefen(true));
            y += 20;
        }
        Bausteine.karte(z, x, y, b, 20);
        z.text("Was ist neu", x + 8, y + 6, Farben.TEXT);
        Bausteine.pfeil(z, x + b - 8, y + 6);
        rolle.klickbar(z, x, y, b, 20, () -> HandyIntegration.oeffnen(new NeuigkeitenSeite()));
        y += 26;
        y = Bausteine.absatz(z, ErweiterungsApps.registry().anzahl() + " Apps · alle Apps sind in der Mod enthalten",
                x + 4, y, b - 8, Farben.mitAlpha(Farben.TEXT_GRAU, 0xB0)) + 6;
        rolle.beenden(z, y);
    }

    /** Große Karte oben im Store: was die aktuelle Version gebracht hat. */
    private int neuigkeiten(Zeichner z, int x, int y, int b) {
        Neuigkeiten.Ausgabe a = Neuigkeiten.ausgabe(AutoUpdate.version());
        if (a == null) {
            a = Neuigkeiten.ALLE.get(0);
        }
        int h = 56;
        boolean ueber = rolle.ueber(z, x, y, b, h);
        z.rund(x, y, b, h, 9f, ueber ? 0xFF2C5BD8 : 0xFF2450C4);
        z.rund(x, y + h / 2, b, h / 2, 9f, ueber ? 0xFF4A35B8 : 0xFF3F2BA6);
        z.text("NEU IN " + a.version(), x + 8, y + 6, 0xFFBFD2FF);
        Bausteine.textPassend(z, a.titel(), x + 8, y + 17, b - 16, 1.25f, 0.7f, Farben.WEISS);
        // Icons der Apps, um die es geht
        int ix = x + 8;
        List<String> schon = new ArrayList<>();
        for (Neuigkeiten.Punkt p : a.punkte()) {
            if (!schon.contains(p.symbol()) && ix + 16 <= x + b - 20) {
                schon.add(p.symbol());
                Bausteine.icon(z, p.symbol(), ix, y + 33, 16);
                ix += 19;
            }
        }
        z.textRechts("›", x + b - 8, y + 37, Farben.WEISS);
        rolle.klickbar(z, x, y, b, h, () -> HandyIntegration.oeffnen(new NeuigkeitenSeite()));
        return y + h + 6;
    }

    /** Knöpfe zum Filtern, umbrechend. */
    private int kategorien(Zeichner z, int x, int y, int b) {
        List<String> alle = new ArrayList<>();
        alle.add(null);
        alle.addAll(KATEGORIEN.subList(0, KATEGORIEN.size() - 1)); // „System“ (nur der AppStore selbst) braucht keinen Knopf
        if (AddonApps.apps().isEmpty()) {
            alle.remove(AddonApps.KATEGORIE);
        }
        int kx = x;
        for (String k : alle) {
            String t = k == null ? "Alle" : k;
            int kb = Bausteine.pillenBreite(z, t);
            if (kx > x && kx + kb > x + b) {
                kx = x;
                y += 17;
            }
            boolean an = java.util.Objects.equals(k, kategorie);
            Bausteine.pille(z, kx, y, t, an ? Farben.BLAU : Farben.FLAECHE, an ? Farben.WEISS : Farben.TEXT_GRAU, null);
            rolle.klickbar(z, kx, y, kb, 14, () -> kategorie = k);
            kx += kb + 4;
        }
        return y + 18;
    }

    private int liste(Zeichner z, List<HandyApp> apps, AppInstallationen inst, int x, int y, int b) {
        int h = 34;
        Bausteine.karte(z, x, y, b, h * apps.size());
        for (int i = 0; i < apps.size(); i++) {
            int zy = y + i * h;
            if (!rolle.sichtbar(zy, h)) {
                continue;
            }
            if (i > 0) {
                Bausteine.linie(z, x + 34, zy, b - 34);
            }
            zeile(z, apps.get(i), inst, x, zy, b, h);
        }
        return y + h * apps.size();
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

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        return suche.fokus() && suche.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return suche.fokus() && suche.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return suche.fokus();
    }

    @Override
    public void fokusLoesen() {
        suche.fokus(false);
    }

    /** Für Tests. */
    public void testSuchen(String t) {
        suche.setzen(t);
    }

    /** Für Tests. */
    public void testKategorie(String k) {
        kategorie = k;
    }
}
