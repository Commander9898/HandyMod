package de.ja45.handy.erweiterung.addons.ui;

import de.ja45.handy.erweiterung.addons.AddonApps;
import de.ja45.handy.erweiterung.addons.AddonLogik;
import de.ja45.handy.erweiterung.api.AddonAktion;
import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonKategorie;
import de.ja45.handy.erweiterung.api.AddonModul;
import de.ja45.handy.erweiterung.api.AddonSeite;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.visuals.ui.Zeilen;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Startseite einer Addon-App: Suche, Knöpfe, Profil, Favoriten, eingeschaltete Module, Kategorien, weitere Seiten. */
public final class AddonStartSeite extends AddonGeruest {
    /** So viele eingeschaltete Module stehen direkt auf der Startseite, damit die Kategorien erreichbar bleiben. */
    private static final int DIREKT = 5;

    /** Was an war, bleibt stehen, solange die Seite offen ist: Sonst rutscht beim Ausschalten die nächste Zeile unter die Maus. */
    private final Set<AddonModul> warenAn = new LinkedHashSet<>();
    private String gefragt;
    private long gefragtSeit;
    private String gesucht = "";
    private long gesuchtUm;
    private List<AddonModul> treffer = List.of();

    public AddonStartSeite(AddonApp app) {
        super(app, app.name(), "start", "Module suchen");
    }

    @Override
    int kopf(Zeichner z, int x, int y, int b) {
        return app.kategorien().isEmpty() ? 0 : super.kopf(z, x, y, b);
    }

    @Override
    int inhalt(Zeichner z, int x, int y, int b) {
        if (!suche.text().isBlank()) {
            return treffer(z, x, y, b);
        }
        List<AddonModul> aktiv = AddonLogik.aktive(app);
        int anzahl = AddonLogik.module(app).size();
        if (anzahl > 0) {
            Bausteine.karte(z, x, y, b, 24);
            z.kreis(x + 13, y + 12, 3.5f, aktiv.isEmpty() ? Farben.TEXT_GRAU : app.farbe());
            z.text(aktiv.isEmpty() ? "Alles aus" : aktiv.size() + " an", x + 22, y + 8, Farben.TEXT);
            z.textRechts("von " + anzahl, x + b - 8, y + 8, Farben.TEXT_GRAU);
            y += 30;
        }
        y = knoepfe(z, x, y, b);
        y = profil(z, x, y, b);
        List<AddonModul> favoriten = AddonLogik.favoriten(app);
        y = module(z, x, y, b, "Favoriten", favoriten);
        warenAn.addAll(aktiv);
        y = eingeschaltet(z, x, y, b, warenAn.stream().filter(m -> !favoriten.contains(m)).sorted((m, n) -> m.name().compareToIgnoreCase(n.name())).toList());

        List<AddonKategorie> ks = app.kategorien();
        if (!ks.isEmpty()) {
            y = Bausteine.abschnitt(z, "Kategorien", y);
            Zeilen.gruppe(z, x, y, b, ks.size());
            for (AddonKategorie k : ks) {
                long an = k.module().stream().filter(AddonModul::an).count();
                Zeilen.link(z, rolle, x, y, b, AddonLogik.farbe(k.farbe(), k.name()), AddonLogik.zeichen(k.zeichen(), k.name()), k.name(),
                        an > 0 ? an + " an" : "", () -> HandyIntegration.oeffnen(new AddonKategorieSeite(app, k.name())));
                y += Zeilen.H;
            }
            y += 8;
        }
        List<AddonSeite> seiten = app.seiten();
        if (!seiten.isEmpty()) {
            if (!ks.isEmpty()) {
                y = Bausteine.abschnitt(z, "Mehr", y);
            }
            Zeilen.gruppe(z, x, y, b, seiten.size());
            for (AddonSeite s : seiten) {
                Zeilen.link(z, rolle, x, y, b, AddonLogik.farbe(s.farbe(), s.name()), AddonLogik.zeichen(s.zeichen(), s.name()), s.name(), s.wert(),
                        () -> HandyIntegration.oeffnen(new AddonUnterSeite(app, s.name(), "seite." + s.name(), s.beschreibung(), s::gruppen)));
                y += Zeilen.H;
            }
            y += 8;
        }
        return y;
    }

    private int eingeschaltet(Zeichner z, int x, int y, int b, List<AddonModul> l) {
        if (l.size() <= DIREKT + 1) {
            return module(z, x, y, b, "Eingeschaltet", l);
        }
        y = module(z, x, y, b, "Eingeschaltet", l.subList(0, DIREKT)) - 4;
        int pb = Bausteine.pille(z, x, y, "Alle " + l.size() + " zeigen", Farben.FLAECHE, Farben.BLAU, null);
        rolle.klickbar(z, x, y, pb, 14, () -> HandyIntegration.oeffnen(new AddonKategorieSeite(app, "Eingeschaltet", l)));
        return y + 22;
    }

    private int treffer(Zeichner z, int x, int y, int b) {
        String text = suche.text().strip();
        long jetzt = System.currentTimeMillis();
        if (!text.equals(gesucht) || jetzt - gesuchtUm > 1000) {
            gesucht = text;
            gesuchtUm = jetzt;
            treffer = AddonLogik.suchen(app, text, true, 60);
        }
        if (treffer.isEmpty()) {
            return Bausteine.absatz(z, "Kein Modul gefunden.", x + 4, y + 4, b - 8, Farben.TEXT_GRAU);
        }
        return module(z, x, y, b, "", treffer);
    }

    @Override
    void suchen() {
        List<AddonModul> l = AddonLogik.suchen(app, suche.text().strip(), true, 1);
        if (!l.isEmpty()) {
            HandyIntegration.oeffnen(new AddonModulSeite(app, l.get(0)));
        }
    }

    private int module(Zeichner z, int x, int y, int b, String titel, List<AddonModul> l) {
        if (l.isEmpty()) {
            return y;
        }
        if (!titel.isEmpty()) {
            y = Bausteine.abschnitt(z, titel, y);
        }
        return modulZeilen(z, this, x, y, b, l) + 8;
    }

    /** Module mit Schalter; der Name öffnet die Einstellungen. */
    static int modulZeilen(Zeichner z, AddonGeruest s, int x, int y, int b, List<AddonModul> l) {
        Bausteine.karte(z, x, y, b, l.size() * Zeilen.H);
        for (int i = 0; i < l.size(); i++) {
            AddonModul m = l.get(i);
            if (s.rolle.sichtbar(y, Zeilen.H)) {
                if (i > 0) {
                    Bausteine.linie(z, x + 8, y, b - 8);
                }
                s.zeilen.zeigtAuf(z, x, y, b, Zeilen.H, m.id(), m.beschreibung());
                Zeilen.schalter(z, s.rolle, x, y, b, "addon." + s.app.id() + "." + m.id(), m.name(), m.an(), () -> umschalten(s, m),
                        () -> HandyIntegration.oeffnen(new AddonModulSeite(s.app, m)), 8);
            }
            y += Zeilen.H;
        }
        return y;
    }

    static void umschalten(AddonGeruest s, AddonModul m) {
        m.umschalten();
        AddonApps.geaendert(s.app);
    }

    private int knoepfe(Zeichner z, int x, int y, int b) {
        List<AddonAktion> l = app.aktionen();
        if (l.isEmpty()) {
            return y;
        }
        int abstand = 6;
        int kb = (b - abstand) / 2;
        for (int i = 0; i < l.size(); i++) {
            AddonAktion a = l.get(i);
            int kx = x + i % 2 * (kb + abstand);
            int ky = y + i / 2 * 24;
            String name = a.name();
            boolean frage = name.equals(gefragt) && System.currentTimeMillis() - gefragtSeit < 4000;
            int farbe = frage ? Farben.ROT : a.hervorgehoben() ? app.farbe() : Farben.FLAECHE;
            z.rund(kx, ky, kb, 20, 7f, rolle.ueber(z, kx, ky, kb, 20) ? Zeichner.heller(farbe) : farbe);
            z.textMitte(z.gekuerzt(frage ? "Wirklich?" : name, kb - 6), kx + kb / 2, ky + 6, Farben.TEXT);
            rolle.klickbar(z, kx, ky, kb, 20, () -> {
                if (a.nachfragen() && !frage) {
                    gefragt = name;
                    gefragtSeit = System.currentTimeMillis();
                    return;
                }
                gefragt = null;
                zeilen.melden(a.ausfuehren(), false);
            });
        }
        return y + (l.size() + 1) / 2 * 24 + 6;
    }

    private int profil(Zeichner z, int x, int y, int b) {
        List<String> l = app.profile();
        int aktiv = app.aktivesProfil();
        if (l.size() < 2 || aktiv < 0 || aktiv >= l.size()) {
            return y;
        }
        Zeilen.gruppe(z, x, y, b, 1);
        Zeilen.auswahl(z, rolle, x, y, b, "Profil", aktiv, l, app::profilWechseln);
        y += Zeilen.H;
        if (!app.profilHinweis().isBlank()) {
            y = Bausteine.absatz(z, app.profilHinweis(), x + 4, y + 4, b - 8, Farben.TEXT_GRAU);
        }
        return y + 8;
    }
}
