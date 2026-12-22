package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.addons.AddonApps;
import de.ja45.handy.erweiterung.addons.AddonLogik;
import de.ja45.handy.erweiterung.addons.ui.AddonModulSeite;
import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonModul;
import de.ja45.handy.erweiterung.appstore.AppInstallationen;
import de.ja45.handy.erweiterung.appstore.HandyApp;
import de.ja45.handy.erweiterung.appstore.ui.AppDetailSeite;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.Relay;
import de.ja45.handy.erweiterung.werkzeuge.karte.Karte;
import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import de.ja45.handy.erweiterung.werkzeuge.karte.Wegpunkt;
import de.ja45.handy.erweiterung.werkzeuge.karte.WegpunktSeite;
import de.ja45.handy.erweiterung.werkzeuge.notizen.Notizen;
import de.ja45.handy.erweiterung.werkzeuge.notizen.NotizenSeite;
import de.ja45.handy.erweiterung.werkzeuge.rechner.Rechner;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.ItemZeichnen;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.RezeptEintrag;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.RezeptSeite;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.Rezepte;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.mod.ui.seiten.StartSeite;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Suche vom Startbildschirm aus: Apps (auch noch nicht geladene), Freunde, Notizen, Wegpunkte, Rezepte und Rechnungen. */
public final class SuchSeite implements Seite {
    private interface Bild {
        void zeichnen(Zeichner z, int x, int y);
    }

    /** {@code art}: Überschrift; die Treffer kommen schon nach Art sortiert. */
    private record Treffer(String art, String titel, String unter, Bild bild, Runnable aktion) {
    }

    private static final int H = 24;
    private final Eingabe suche = new Eingabe(40, "Suchen");
    private final Rollbereich rolle = new Rollbereich();
    private String letzte = "";
    private List<Treffer> treffer = List.of();
    private long berechnet;
    private long kopiertBis;

    public SuchSeite() {
        suche.fokus(true);
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "Suchen");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        suche.zeichnen(z, x, y, b, 18);
        z.klickbar(x, y, b, 18, () -> suche.fokus(true));
        if (!suche.text().isEmpty()) {
            z.kreis(x + b - 10, y + 9, 5f, Farben.FLAECHE_HELL);
            z.textMitte("×", x + b - 10, y + 5, Farben.TEXT);
            z.klickbar(x + b - 18, y, 18, 18, () -> {
                suche.leeren();
                suche.fokus(true);
            });
        }
        y += 22;
        String t = suche.text().strip();
        long jetzt = System.currentTimeMillis();
        if (!t.equals(letzte)) {
            letzte = t;
            rolle.nachOben();
            berechnet = 0;
        }
        if (jetzt - berechnet > 1000) { // nicht jedes Bild neu suchen
            berechnet = jetzt;
            treffer = suchen(t);
        }
        int ry = rolle.beginnen(z, y);
        if (t.isEmpty()) {
            ry = vorschlaege(z, x, ry, b, anzeige);
        } else if (treffer.isEmpty()) {
            ry = Bausteine.absatz(z, "Nichts gefunden.", x + 4, ry + 6, b - 8, Farben.TEXT);
            ry = Bausteine.absatz(z, "Du kannst nach Apps, Freunden, Notizen, Wegpunkten und Rezepten suchen – oder rechnen, z. B. 3*64+5.",
                    x + 4, ry + 4, b - 8, Farben.TEXT_GRAU);
        } else {
            String art = null;
            for (int i = 0; i < treffer.size(); i++) {
                Treffer tr = treffer.get(i);
                if (!tr.art.equals(art)) {
                    art = tr.art;
                    ry = Bausteine.abschnitt(z, art, ry + (i > 0 ? 4 : 0));
                    int n = 1;
                    while (i + n < treffer.size() && treffer.get(i + n).art.equals(art)) {
                        n++;
                    }
                    Bausteine.karte(z, x, ry, b, n * H);
                } else {
                    Bausteine.linie(z, x + 26, ry, b - 26);
                }
                zeile(z, tr, x, ry, b);
                ry += H;
            }
        }
        rolle.beenden(z, ry + 4);
    }

    private void zeile(Zeichner z, Treffer t, int x, int y, int b) {
        if (!rolle.sichtbar(y, H)) {
            return;
        }
        if (rolle.ueber(z, x, y, b, H)) {
            z.rund(x, y, b, H, 7f, Farben.FLAECHE_HELL);
        }
        t.bild.zeichnen(z, x + 5, y + 4);
        z.text(z.gekuerzt(t.titel, b - 40), x + 26, y + 4, Farben.TEXT);
        z.text(z.gekuerzt(t.unter, b - 40), x + 26, y + 13, Farben.TEXT_GRAU);
        Bausteine.pfeil(z, x + b - 5, y + 8);
        rolle.klickbar(z, x, y, b, H, t.aktion);
    }

    /** Noch nichts getippt: zuletzt benutzte Apps als Kacheln. */
    private int vorschlaege(Zeichner z, int x, int y, int b, HandyAnzeige anzeige) {
        List<StartSeite.App> apps = new ArrayList<>();
        List<StartSeite.App> alle = NeueStartSeite.sortiert();
        for (AppWechsel.Eintrag e : AppWechsel.liste()) {
            alle.stream().filter(a -> a.symbol().equals(e.symbol)).findFirst().ifPresent(apps::add);
        }
        boolean zuletzt = !apps.isEmpty();
        for (StartSeite.App a : alle) {
            if (apps.size() < 8 && !apps.contains(a)) {
                apps.add(a);
            }
        }
        y = Bausteine.abschnitt(z, zuletzt ? "Zuletzt benutzt" : "Vorschläge", y);
        int zelle = b / 4;
        int g = Math.min(28, zelle - 8);
        int n = Math.min(8, apps.size());
        Bausteine.karte(z, x, y, b, (n + 3) / 4 * (g + 18) + 4);
        for (int i = 0; i < n; i++) {
            StartSeite.App a = apps.get(i);
            int ax = x + i % 4 * zelle + (zelle - g) / 2;
            int ay = y + 5 + i / 4 * (g + 18);
            Bausteine.icon(z, a.symbol(), ax, ay, g);
            if (rolle.ueber(z, ax, ay, g, g)) {
                z.rund(ax, ay, g, g, g * 0.22f, 0x30FFFFFF);
            }
            z.textKleinMitte(z.gekuerzt(a.name(), Math.round(zelle / 0.65f) - 2), ax + g / 2, ay + g + 3, 0.65f, Farben.TEXT_GRAU);
            rolle.klickbar(z, ax - 2, ay - 2, g + 4, g + 14, () -> appOeffnen(a, anzeige));
        }
        y += (n + 3) / 4 * (g + 18) + 12;
        return Bausteine.absatz(z, "Tipp: Eine Rechnung wie 3*64+5 geht hier auch.", x + 4, y, b - 8, Farben.mitAlpha(Farben.TEXT_GRAU, 0xB0));
    }

    private static void appOeffnen(StartSeite.App a, HandyAnzeige anzeige) {
        Seite s = a.seite().get();
        AppWechsel.appGeoeffnet(a, s);
        anzeige.oeffne(s);
    }

    private static boolean da(String app) {
        AppInstallationen inst = ErweiterungsApps.installationen();
        return inst != null && inst.installiert(app);
    }

    private static Bild icon(String symbol) {
        return (z, x, y) -> Bausteine.icon(z, symbol, x, y, 16);
    }

    private List<Treffer> suchen(String t) {
        List<Treffer> aus = new ArrayList<>();
        if (t.isEmpty()) {
            return aus;
        }
        BigDecimal wert = SuchLogik.rechnung(t);
        if (wert != null) {
            String ergebnis = Rechner.format(wert);
            String stacks = Rechner.stacks(wert);
            aus.add(new Treffer("Rechnen", "= " + ergebnis, System.currentTimeMillis() < kopiertBis ? "Kopiert ✓"
                    : wert.compareTo(BigDecimal.valueOf(64)) > 0 && stacks != null ? stacks : "Antippen zum Kopieren", icon("app_rechner"), () -> {
                        Minecraft.getInstance().keyboardHandler.setClipboard(wert.stripTrailingZeros().toPlainString().replace('.', ','));
                        kopiertBis = System.currentTimeMillis() + 1500;
                        berechnet = 0;
                    }));
        }
        HandyAnzeige anzeige = de.ja45.handy.mod.HandyMod.anzeige();
        List<StartSeite.App> start = NeueStartSeite.sortiert();
        for (StartSeite.App a : SuchLogik.finden(t, start, StartSeite.App::name, a -> beschreibung(a.symbol()), 6)) {
            aus.add(new Treffer("Apps", a.name(), "Öffnen", icon(a.symbol()), () -> appOeffnen(a, anzeige)));
        }
        List<HandyApp> store = new ArrayList<>();
        for (HandyApp a : ErweiterungsApps.registry().alle()) {
            if (!da(a.id())) {
                store.add(a);
            }
        }
        for (HandyApp a : SuchLogik.finden(t, store, HandyApp::name, a -> a.kurzbeschreibung() + " " + a.kategorie(), 4)) {
            aus.add(new Treffer("Im AppStore", a.name(), a.kurzbeschreibung(), icon(a.symbol()),
                    () -> HandyIntegration.oeffnen(new AppDetailSeite(a.id()))));
        }
        for (AddonApp app : AddonApps.apps()) {
            addonModule(aus, app, t);
        }
        for (var f : SuchLogik.finden(t, Relay.freunde(), f -> f.name(), f -> "", 5)) {
            aus.add(new Treffer("Freunde", f.name(), f.online() ? "Online" : "Chat öffnen",
                    (z, x, y) -> de.ja45.handy.erweiterung.messenger.Bitmoji.kopf(z, f.uuid(), f.skin(), x, y, 16, 0),
                    () -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.ChatSeite(f.name()))));
        }
        for (var g : SuchLogik.finden(t, Relay.gruppen(), g -> g.name(), g -> "", 3)) {
            aus.add(new Treffer("Gruppen", g.name(), (g.mitglieder().size()) + " Mitglieder", icon("app_messenger"),
                    () -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.ChatSeite("#" + g.id()))));
        }
        if (da("notizen")) {
            for (Notizen.Notiz n : SuchLogik.finden(t, Notizen.alle(), n -> n.titel, n -> n.text, 5)) {
                aus.add(new Treffer("Notizen", n.titel.isBlank() ? "Notiz" : n.titel, n.text.replace('\n', ' '), icon("app_notizen"),
                        () -> HandyIntegration.oeffnen(new NotizenSeite(n))));
            }
        }
        if (da(Karte.APP_ID)) {
            for (Wegpunkt w : SuchLogik.finden(t, Karte.wegpunkte(), w -> w.name, w -> "", 5)) {
                aus.add(new Treffer("Wegpunkte", w.name, w.x + " / " + w.y + " / " + w.z + " · " + Navigation.dimensionName(w.dimension),
                        (z, x, y) -> z.kreis(x + 8, y + 8, 5f, Navigation.FARBEN[Math.floorMod(w.farbe, Navigation.FARBEN.length)]),
                        () -> HandyIntegration.oeffnen(new WegpunktSeite(w))));
            }
        }
        if (da("rezepte") && t.length() >= 3) {
            for (RezeptEintrag r : SuchLogik.finden(t, Rezepte.alle(), RezeptEintrag::name, r -> "", 4)) {
                aus.add(new Treffer("Rezepte", r.name(), r.art().name, (z, x, y) -> ItemZeichnen.item(z, r.ergebnis(), x, y, 16),
                        () -> HandyIntegration.oeffnen(new RezeptSeite(r))));
            }
        }
        return aus;
    }

    /** Module aus Apps anderer Mods. */
    private static void addonModule(List<Treffer> aus, AddonApp app, String t) {
        if (t.length() < 2 || !da(app.id())) {
            return;
        }
        try {
            if (!AddonLogik.gesperrt(app)) {
                for (AddonModul m : AddonLogik.suchen(app, t, false, 4)) {
                    aus.add(new Treffer(app.name(), m.name(), m.an() ? "An" : "Aus", icon(app.symbol()),
                            () -> HandyIntegration.oeffnen(new AddonModulSeite(app, m))));
                }
            }
        } catch (RuntimeException | LinkageError e) {
            HandyErweiterung.LOG.debug("[HandyErweiterung] Suche in {}", app.id(), e);
        }
    }

    private static String beschreibung(String symbol) {
        String id = symbol.startsWith("app_") ? symbol.substring(4) : symbol;
        return ErweiterungsApps.registry().app(id).map(a -> a.kurzbeschreibung() + " " + a.kategorie()).orElse("");
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if ((taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) && suche.fokus() && !suche.text().isBlank()) {
            List<Treffer> l = suchen(suche.text().strip());
            if (!l.isEmpty()) {
                l.get(0).aktion.run(); // Enter öffnet den ersten Treffer
            }
            return true;
        }
        return suche.fokus() && suche.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        suche.fokus(true);
        return suche.zeichen(zeichen);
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

    /** Für Tests: „Art: Titel“ je Treffer. */
    public List<String> testTreffer() {
        return suchen(suche.text().strip()).stream().map(x -> x.art + ": " + x.titel).toList();
    }
}
