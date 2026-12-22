package de.ja45.handy.erweiterung.test;

import de.ja45.handy.erweiterung.addons.AddonApps;
import de.ja45.handy.erweiterung.addons.ui.AddonKategorieSeite;
import de.ja45.handy.erweiterung.addons.ui.AddonModulSeite;
import de.ja45.handy.erweiterung.addons.ui.AddonStartSeite;
import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.appstore.ui.AppDetailSeite;
import de.ja45.handy.erweiterung.appstore.ui.AppStoreSeite;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff;
import de.ja45.handy.erweiterung.ui.SuchSeite;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.BedienScreen;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import org.lwjgl.glfw.GLFW;

/** Addon-Apps mit echter Maus und Tastatur: jede Art von Zeile, Suche, Sperre und ein kaputtes Addon. */
@SuppressWarnings("UnstableApiUsage")
final class AddonClientTest {
    private final ClientGameTestContext ctx;
    private final BiConsumer<String, Boolean> pruefen;
    private final Consumer<String> info;
    /** Tippflächen, die das Handy selbst auf jede Seite legt (Strich unten, App-Übersicht). */
    private int rahmen;

    AddonClientTest(ClientGameTestContext ctx, BiConsumer<String, Boolean> pruefen, Consumer<String> info) {
        this.ctx = ctx;
        this.pruefen = pruefen;
        this.info = info;
    }

    /** Im normalen Durchlauf ist kein Addon da: Es darf nichts davon zu sehen sein. */
    static void ohneAddons(BiConsumer<String, Boolean> pruefen) {
        pruefen.accept("Ohne Addon keine Addon-Apps", AddonApps.apps().isEmpty()
                && ErweiterungsApps.registry().alle().stream().noneMatch(a -> a.kategorie().equals(AddonApps.KATEGORIE)));
    }

    private void pruefen(String name, boolean ok) {
        pruefen.accept(name, ok);
    }

    // ---------------------------------------------------------------- Bedienung

    private void zeige(Supplier<Seite> s) {
        ctx.runOnClient(mc -> {
            HandyMod.einstellungen().bedienen = "umschalten";
            HandyAnzeige a = HandyMod.anzeige();
            if (!a.offen()) {
                a.umschalten();
            }
            a.home();
            HandyIntegration.oeffnen(s.get());
            if (!(mc.screen instanceof BedienScreen)) {
                mc.setScreen(new BedienScreen(a));
            }
        });
        ctx.waitTicks(12);
    }

    private String seite() {
        return ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle().getClass().getSimpleName());
    }

    /** Tippflächen in der Reihenfolge, in der die Seite sie zeichnet, als {x, y, b, h} in GUI-Einheiten. */
    private List<float[]> flaechen() {
        return ctx.computeOnClient(mc -> {
            HandyAnzeigeZugriff z = (HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
            float f = z.handyErweiterung$faktor();
            List<float[]> l = new ArrayList<>();
            for (var t : z.handyErweiterung$ziele()) {
                l.add(new float[] {z.handyErweiterung$ursprungX() + t.x() * f, z.handyErweiterung$ursprungY() + t.y() * f, t.b() * f, t.h() * f});
            }
            return l;
        });
    }

    private void maus(float[] f, double anteilX) {
        double skala = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
        ctx.getInput().setCursorPos((f[0] + f[2] * anteilX) * skala, (f[1] + f[3] / 2.0) * skala);
        ctx.waitTick();
    }

    private void klick(int nr) {
        List<float[]> l = flaechen();
        if (nr >= l.size()) {
            pruefen("Fläche " + nr + " auf " + seite() + " vorhanden (es gibt " + l.size() + ")", false);
            return;
        }
        maus(l.get(nr), 0.5);
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    private void taste(int t) {
        ctx.getInput().pressKey(t);
        ctx.waitTicks(3);
    }

    private void feldLeeren() {
        for (int i = 0; i < 12; i++) {
            ctx.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
        }
        ctx.waitTick();
    }

    // ---------------------------------------------------------------- Test

    void test() {
        TestAddon.App app = TestAddon.APP;
        List<AddonApp> apps = AddonApps.apps();
        pruefen("Addon geladen (Einstiegspunkt „handymod-addon“)", apps.contains(app) && apps.size() == 2);
        pruefen("Addon-App liegt von selbst auf dem Startbildschirm", ErweiterungsApps.installationen().installiert("testaddon"));

        ctx.runOnClient(mc -> {
            if (!HandyMod.anzeige().offen()) {
                HandyMod.anzeige().umschalten();
            }
            HandyMod.anzeige().home();
        });
        ctx.waitTicks(20);
        ctx.takeScreenshot("addon_01_startbildschirm");

        zeige(() -> new AddonStartSeite(apps.get(1)));
        ctx.takeScreenshot("addon_01b_kaputt");
        pruefen("Kaputtes Addon: Seite bleibt offen, nichts stürzt ab", seite().equals("AddonStartSeite"));
        rahmen = flaechen().size() - 1; // auf dieser Seite gibt es nur „Zurück“

        startseite(app);
        werte();
        farbeUndText();
        unterseite();
        sucheUndSperre(app);
        appStore();

        ctx.runOnClient(mc -> mc.setScreen(null));
        ctx.waitTicks(40);
        pruefen("Änderungen werden gespeichert", app.gespeichert > 0);
        info.accept("Gespeichert: " + app.gespeichert + "-mal");
    }

    private void startseite(TestAddon.App app) {
        TestAddon.modul("eins").favorit = true;
        TestAddon.modul("viel2").an = true;
        zeige(() -> new AddonStartSeite(app));
        ctx.takeScreenshot("addon_02_start");
        // 0 Zurück, 1 Suche, 2 Zählen, 3 Alles aus, 4/5 Profil, 6 Favorit (Name), 7 Schalter, 8 Modul 2 (Name), 9 Schalter, 10 Kategorie
        klick(2);
        pruefen("Knopf auf der Startseite", TestAddon.gedrueckt == 1);
        klick(3);
        pruefen("Knopf fragt erst nach", TestAddon.modul("viel2").an);
        ctx.takeScreenshot("addon_03_nachfrage");
        klick(3);
        pruefen("… und führt dann aus", !TestAddon.modul("viel2").an);
        TestAddon.modul("viel2").an = true;
        ctx.waitTicks(3);
        klick(5);
        pruefen("Profil wechseln", app.profil == 1);
        klick(9);
        pruefen("Schalter auf der Startseite", !TestAddon.modul("viel2").an);
        klick(9);
        pruefen("Die Zeile bleibt stehen, solange die Seite offen ist", TestAddon.modul("viel2").an);
        klick(8);
        pruefen("Name öffnet das Modul", seite().equals("AddonModulSeite"));
        taste(GLFW.GLFW_KEY_ESCAPE);
        app.module.forEach(m -> m.an = m.id().startsWith("viel"));
        zeige(() -> new AddonStartSeite(app));
        ctx.takeScreenshot("addon_03b_viele_an");
        klick(18); // 8 bis 17 sind die fünf direkt gezeigten Module
        pruefen("„Alle zeigen“ öffnet die ganze Liste", seite().equals("AddonKategorieSeite"));
        ctx.takeScreenshot("addon_03c_alle_eingeschalteten");
        app.module.forEach(m -> m.an = false);

        zeige(() -> new AddonKategorieSeite(app, "Viele"));
        ctx.takeScreenshot("addon_04_kategorie");
        klick(2);
        pruefen("Schalter in der Kategorie", TestAddon.modul("viel1").an);
        maus(flaechen().get(1), 0.5);
        ctx.waitTicks(20);
        ctx.takeScreenshot("addon_05_erklaerung");
    }

    private void werte() {
        zeige(() -> new AddonModulSeite(TestAddon.APP, TestAddon.modul("eins")));
        // 0 Zurück, 1 Eingeschaltet, 2 Taste, 3 Favorit, 4 Schalter, 5 Regler, 6 Zahl, 7 Regler, 8 Zahl, 9/10 Wenige, 11 Viele, 12 Standard
        klick(1);
        pruefen("Modul einschalten", TestAddon.modul("eins").an);
        ctx.waitTicks(3);
        klick(3);
        pruefen("Favorit ausschalten", !TestAddon.modul("eins").favorit);
        klick(2);
        ctx.takeScreenshot("addon_06_taste_wartet");
        taste(GLFW.GLFW_KEY_K);
        pruefen("Taste belegen", TestAddon.modul("eins").taste.code() == GLFW.GLFW_KEY_K && !TestAddon.modul("eins").taste.maus());
        klick(2);
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_5);
        ctx.waitTicks(3);
        pruefen("Maus-Seitentaste belegen", TestAddon.modul("eins").taste.maus() && TestAddon.modul("eins").taste.code() == GLFW.GLFW_MOUSE_BUTTON_5);
        klick(2);
        taste(GLFW.GLFW_KEY_ESCAPE);
        pruefen("Esc bricht ab", TestAddon.modul("eins").taste.maus() && seite().equals("AddonModulSeite"));
        klick(2);
        taste(GLFW.GLFW_KEY_DELETE);
        pruefen("Entf löscht die Taste", TestAddon.modul("eins").taste.keine());
        klick(4);
        pruefen("Schalter", TestAddon.schalter);

        maus(flaechen().get(5), 0.95);
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
        pruefen("Regler nach rechts (" + TestAddon.zahl + ")", TestAddon.zahl >= 9);
        maus(flaechen().get(7), 0.9);
        ctx.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
        double beimZiehen = TestAddon.komma;
        ctx.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
        pruefen("Regler übernimmt erst beim Loslassen (" + beimZiehen + " → " + TestAddon.komma + ")", beimZiehen == 0.5 && TestAddon.komma > 0.8);

        klick(6);
        feldLeeren();
        ctx.getInput().typeChars("250");
        ctx.waitTicks(3);
        ctx.takeScreenshot("addon_07_zahl_eintippen");
        taste(GLFW.GLFW_KEY_ENTER);
        pruefen("Zahl eintippen, auch über den Regler hinaus", TestAddon.zahl == 250);
        klick(10);
        pruefen("Auswahl blättern", TestAddon.kurz.equals("Zwei"));
        klick(9);
        pruefen("Auswahl zurückblättern", TestAddon.kurz.equals("Eins"));
        klick(11);
        pruefen("Lange Auswahl öffnet eine Liste", seite().equals("AddonListeSeite"));
        ctx.takeScreenshot("addon_08_lange_auswahl");
        klick(4); // 0 Zurück, 1 Suche, 2 Fach 1, 3 Fach 2, 4 Fach 3
        pruefen("Eintrag wählen", TestAddon.lang.equals("Fach 3"));
        klick(0);
        pruefen("Zurück zum Modul", seite().equals("AddonModulSeite"));
        ctx.waitTicks(3);
        ctx.takeScreenshot("addon_09_modul");
    }

    private void farbeUndText() {
        zeige(() -> new AddonModulSeite(TestAddon.APP, TestAddon.modul("zwei")));
        // 0 Zurück, 1 Eingeschaltet, 2 Farbe, 3 Kurztaste, 4 Text, 5 Liste, 6 Standard
        ctx.takeScreenshot("addon_10_modul_zwei");
        klick(3);
        ctx.getInput().holdShift();
        ctx.waitTicks(2);
        ctx.getInput().releaseShift();
        ctx.waitTicks(3);
        pruefen("Zusatztaste allein belegen (" + TestAddon.taste.code() + ")", TestAddon.taste.code() == GLFW.GLFW_KEY_LEFT_SHIFT);
        klick(3);
        ctx.runOnClient(mc -> HandyMod.anzeige().taste(GLFW.GLFW_KEY_M, GLFW.GLFW_MOD_CONTROL, false)); // die Testeingabe kennt keine Zusatztasten
        pruefen("Kombination belegen (" + TestAddon.taste + ")", TestAddon.taste.code() == GLFW.GLFW_KEY_M
                && TestAddon.taste.zusatz() == GLFW.GLFW_MOD_CONTROL);

        ctx.getInput().holdAlt(); // wie beim Bedienen mit gedrückter Alt-Taste
        klick(3);
        ctx.runOnClient(mc -> HandyMod.anzeige().taste(GLFW.GLFW_KEY_J, GLFW.GLFW_MOD_ALT, false));
        ctx.getInput().releaseAlt();
        pruefen("Die Bedien-Taste gehört nicht zur Kombination (" + TestAddon.taste + ")", TestAddon.taste.code() == GLFW.GLFW_KEY_J
                && TestAddon.taste.zusatz() == 0);

        klick(4);
        feldLeeren();
        ctx.getInput().typeChars("xyz");
        taste(GLFW.GLFW_KEY_ENTER);
        ctx.takeScreenshot("addon_11_text_falsch");
        pruefen("Falscher Text wird abgelehnt", TestAddon.text.equals("Hallo"));
        feldLeeren();
        ctx.getInput().typeChars("Moin");
        taste(GLFW.GLFW_KEY_ENTER);
        pruefen("Text eingeben", TestAddon.text.equals("Moin"));

        klick(2);
        pruefen("Farbseite", seite().equals("AddonFarbSeite"));
        ctx.takeScreenshot("addon_12_farbe");
        klick(5); // 0 Zurück, 1 bis 16 Palette
        pruefen("Farbe aus der Palette, Deckkraft bleibt (" + Integer.toHexString(TestAddon.farbe) + ")", TestAddon.farbe == 0x8030D158);
        klick(0);
        klick(5);
        pruefen("Blockliste", seite().equals("AddonListeSeite"));
        // 0 Zurück, 1 Suche, 2 Alle, 3 Gewählt, 4 Stein, 5 Truhe …
        klick(5);
        pruefen("Block dazu", TestAddon.bloecke.equals(Set.of("minecraft:stone", "minecraft:chest")));
        klick(4);
        pruefen("Block weg", TestAddon.bloecke.equals(Set.of("minecraft:chest")));
        ctx.takeScreenshot("addon_13_liste");
        klick(3);
        ctx.waitTicks(3);
        ctx.takeScreenshot("addon_14_nur_gewaehlte");
        pruefen("Nur Gewählte (" + flaechen().size() + " Flächen)", flaechen().size() == 7 + rahmen); // 4 oben, 1 Block, Keine, Standard
        klick(2);
        klick(1);
        ctx.getInput().typeChars("eiche");
        ctx.waitTicks(4);
        klick(5); // ein Zeichen im Suchfeld bringt das Kreuz als Fläche 2
        pruefen("Suchen und wählen", TestAddon.bloecke.contains("minecraft:oak_log"));
    }

    private void unterseite() {
        zeige(() -> new AddonModulSeite(TestAddon.APP, TestAddon.modul("drei")));
        ctx.takeScreenshot("addon_15_modul_drei");
        int vorher = TestAddon.gedrueckt;
        klick(3); // 0 Zurück, 1 Eingeschaltet, 2 Unterseite, 3 Knopf, 4 kaputter Knopf, 5 Standard
        ctx.takeScreenshot("addon_16_meldung");
        pruefen("Knopf", TestAddon.gedrueckt == vorher + 1);
        klick(4);
        ctx.takeScreenshot("addon_16b_fehler");
        pruefen("Fehler beim Tippen stürzt nicht ab", seite().equals("AddonModulSeite"));
        klick(5);
        pruefen("Zurücksetzen fragt nach", TestAddon.modul("drei").zurueckgesetzt == 0);
        klick(5);
        pruefen("Zurücksetzen", TestAddon.modul("drei").zurueckgesetzt == 1);
        klick(2);
        pruefen("Unterseite", seite().equals("AddonUnterSeite"));
        ctx.takeScreenshot("addon_17_unterseite");
        klick(3); // 0 Zurück, 1 Regler, 2 Zahl, 3 Löschen
        klick(3);
        pruefen("Löschen führt zurück", TestAddon.geloescht == 1 && seite().equals("AddonModulSeite"));
    }

    private void sucheUndSperre(TestAddon.App app) {
        zeige(() -> new AddonStartSeite(app));
        klick(1);
        ctx.getInput().typeChars("modul 1");
        ctx.waitTicks(4);
        ctx.takeScreenshot("addon_18_suche");
        taste(GLFW.GLFW_KEY_ENTER);
        pruefen("Eingabetaste öffnet den ersten Treffer", seite().equals("AddonModulSeite"));

        SuchSeite[] s = new SuchSeite[1];
        List<String> treffer = ctx.computeOnClient(mc -> {
            s[0] = new SuchSeite();
            s[0].testSuchen("regler");
            return s[0].testTreffer();
        });
        pruefen("Handy-Suche findet Module " + treffer, treffer.contains("Testaddon: Regler und Wahl"));
        app.sperre = "Bitte melde dich zuerst an.";
        pruefen("… aber nicht, solange die App gesperrt ist", !ctx.computeOnClient(mc -> s[0].testTreffer()).contains("Testaddon: Regler und Wahl"));
        zeige(() -> new AddonModulSeite(app, TestAddon.modul("eins")));
        ctx.takeScreenshot("addon_19_gesperrt");
        pruefen("Gesperrt: nur Zurück und der Knopf (" + flaechen().size() + " Flächen)", flaechen().size() == 2 + rahmen);
        klick(1);
        pruefen("Entsperren", app.sperre.isEmpty());
    }

    private void appStore() {
        zeige(() -> {
            AppStoreSeite a = new AppStoreSeite();
            a.testKategorie(AddonApps.KATEGORIE);
            return a;
        });
        ctx.takeScreenshot("addon_21_appstore");
        zeige(() -> new AppDetailSeite("testaddon"));
        ctx.takeScreenshot("addon_22_appstore_app");
        pruefen("AppStore zeigt die Addon-App", ErweiterungsApps.registry().app("testaddon").map(a -> a.beschreibung().contains("Gehört zur Mod")).orElse(false));
    }
}
