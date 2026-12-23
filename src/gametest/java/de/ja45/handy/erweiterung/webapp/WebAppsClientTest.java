package de.ja45.handy.erweiterung.webapp;

import com.mojang.blaze3d.platform.InputConstants;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.BrowserSeite;
import de.ja45.handy.erweiterung.browser.Ffmpeg;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.BedienScreen;
import de.ja45.handy.mod.ui.Gehaeuse;
import de.ja45.handy.mod.ui.HandyAnzeige;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * YouTube- und Twitch-App im echten Spiel mit echtem Chromium: Handy-Ansicht, Berührungen, Livestream aus H.264/AAC, das
 * Handy quer im Vollbild, das kleine Fenster und der leisere Spielton. Gegenüber stehen nachgebaute Seiten; mit
 * HANDY_WEBAPPS_ECHT=twitch wird stattdessen die echte Seite geöffnet (nur Bilder).
 */
@SuppressWarnings("UnstableApiUsage")
public final class WebAppsClientTest {
    private final ClientGameTestContext ctx;
    private final BiConsumer<String, Boolean> pruefen;
    private final Consumer<String> info;
    private final List<String> gemeldet = new CopyOnWriteArrayList<>();
    private int port;

    public WebAppsClientTest(ClientGameTestContext ctx, BiConsumer<String, Boolean> pruefen, Consumer<String> info) {
        this.ctx = ctx;
        this.pruefen = pruefen;
        this.info = info;
    }

    private void ok(String was, boolean gut) {
        pruefen.accept("Videos: " + was, gut);
    }

    public void test() {
        ok("YouTube und Twitch liegen nach dem Update von selbst auf dem Handy",
                ErweiterungsApps.installationen().installiert("youtube") && ErweiterungsApps.installationen().installiert("twitch"));
        ctx.runOnClient(mc -> HandyMod.einstellungen().bedienen = "umschalten");
        if (!ctx.computeOnClient(mc -> Browser.verfuegbar())) {
            oeffnen(WebApps.YOUTUBE);
            ctx.takeScreenshot("videos_00_ohne_chromium");
            return;
        }
        for (WebApp a : WebApps.alle()) {
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().appOeffnen(new de.ja45.handy.erweiterung.appstore.ui.AppDetailSeite(a.id));
            });
            ctx.waitTicks(16);
            ctx.takeScreenshot("videos_00_appstore_" + a.id);
        }
        ctx.runOnClient(mc -> HandyMod.anzeige().home());
        if (System.getenv("HANDY_FARBEN") != null) { // nur zum Ansehen: farbige Gehäuse, schräg und gerade
            int farbe = ctx.computeOnClient(mc -> HandyMod.einstellungen().farbe);
            for (int f : new int[] {Gehaeuse.FARBEN[1], Gehaeuse.FARBEN[3]}) {
                for (String m : List.of("insel", "notch", "klassisch")) {
                    ctx.runOnClient(mc -> {
                        HandyMod.einstellungen().farbe = f;
                        HandyMod.einstellungen().modell = m;
                        mc.setScreen(null);
                    });
                    ctx.waitTicks(12);
                    ctx.takeScreenshot("farbe_" + Integer.toHexString(f) + "_" + m + "_schraeg");
                    bedienen();
                    ctx.waitTicks(8);
                    ctx.takeScreenshot("farbe_" + Integer.toHexString(f) + "_" + m + "_gerade");
                }
            }
            ctx.runOnClient(mc -> {
                HandyMod.einstellungen().farbe = farbe;
                HandyMod.einstellungen().modell = "insel";
                mc.setScreen(null);
            });
        }
        String echt = System.getenv("HANDY_WEBAPPS_ECHT");
        if (echt != null) {
            echt(echt.startsWith("twitch") ? WebApps.TWITCH : WebApps.YOUTUBE, echt.contains("/") ? echt.substring(echt.indexOf('/')) : "/");
            return;
        }
        HttpServer server = null;
        try {
            Path[] videos = {video("normal.webm", "640x360", "-c:v", "libvpx", "-b:v", "600k", "-deadline", "realtime", "-cpu-used", "8", "-c:a", "libopus"),
                    video("hochkant.webm", "360x640", "-c:v", "libvpx", "-b:v", "600k", "-deadline", "realtime", "-cpu-used", "8", "-c:a", "libopus"),
                    video("live.mp4", "854x480", "-c:v", "libx264", "-preset", "veryfast", "-profile:v", "main", "-bf", "0", "-pix_fmt", "yuv420p", "-g", "25", "-b:v",
                            "900k", "-c:a", "aac", "-movflags", "+frag_keyframe+empty_moov+default_base_moof")};
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool());
            port = server.getAddress().getPort();
            server.createContext("/", ex -> antworten(ex, videos));
            server.start();
            System.setProperty("handymod.youtube.adresse", "http://127.0.0.1:" + port + "/");
            System.setProperty("handymod.twitch.adresse", "http://127.0.0.1:" + port + "/testkanal");
            ctx.runOnClient(mc -> {
                WebAppDaten d = WebAppDaten.get();
                d.querBreite = 0.46f;
                d.querX = 0.5f;
                d.querY = 0.42f;
                d.miniBreite = 0.26f;
                d.miniX = d.miniY = -1;
                d.laut = 1;
                d.leiser = d.klein = true;
                d.hinweisQuer = d.hinweisKlein = 0;
            });
            seite();
            quer();
            klein();
            inventar();
            menue();
            shorts();
            twitch();
            aufraeumen();
            imBrowser();
        } catch (Exception | AssertionError e) {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            info.accept("Video-Test abgebrochen: " + w);
            ok("Test läuft durch", false);
        } finally {
            info.accept("Videos: letzte Meldungen: " + String.join(" | ", gemeldet.subList(Math.max(0, gemeldet.size() - 25), gemeldet.size())));
            ctx.runOnClient(mc -> WebApps.alle().forEach(WebApp::schliessen));
            if (server != null) {
                server.stop(0);
            }
        }
    }

    // ---------------------------------------------------------------- die Seite hochkant

    private void seite() {
        oeffnen(WebApps.YOUTUBE);
        ok("Chromium startet", warten(15 * 60, () -> ctx.computeOnClient(mc -> Browser.bereit())));
        ok("Seite öffnet sich", warten(40, () -> hat("seite=/")));
        warten(10, () -> hat("knopf="));
        String a = zeile("ansicht=");
        ok("Handy-Ansicht mit Touchscreen und dunklem Aussehen (" + a + ")", a.contains("b=360 ") && a.contains("touch=5") && a.contains("dunkel=true")
                && a.contains("Mobile") && a.contains("HandyMod/"));
        ok("Knopf „App öffnen“ ist ausgeblendet", hat("knopf=none"));
        ctx.waitTicks(20);
        ctx.takeScreenshot("videos_01_seite");
        ok("Schrift ist scharf: ein Bildpunkt der Seite ist einer auf dem Monitor (" + schaerfe() + ")", schaerfe().startsWith("genau"));

        // Antippen
        gemeldet.clear();
        tippen(180, 200);
        ok("Antippen startet das Video", warten(10, () -> hat("spielt")));
        ok("Es kommt als Berührung an", hat("touchstart v") && hat("touchend v") && hat("click v"));
        ok("Ton läuft, Lautstärke stimmt", warten(5, () -> ctx.computeOnClient(mc -> WebApps.YOUTUBE.hoerbar())));
        ok("Minecraft wird leiser", warten(5, () -> Leiser.wert() < 0.35f));

        // Rollen mit dem Finger, ohne dass etwas angetippt wird
        gemeldet.clear();
        double[] p = css(180, 600);
        ziehen(p, 0, -220 * p[2]);
        ok("Ziehen rollt die Seite (" + zeile("gerollt=") + ")", warten(6, () -> zahl("gerollt=") > 120));
        ok("Dabei wird nichts angetippt", !hat("click"));
        int vorher = zahl("gerollt=");
        double[] q = css(180, 600);
        ctx.getInput().setCursorPos(q[0], q[1]);
        ctx.waitTicks(3);
        ctx.getInput().scroll(-3);
        ok("Mausrad rollt die Seite", warten(6, () -> zahl("gerollt=") > vorher + 50));
        ctx.takeScreenshot("videos_02_gerollt");
        ctx.getInput().scroll(30);
        warten(5, () -> zahl("gerollt=") == 0);

        // Tippen in ein Feld
        gemeldet.clear();
        tippen(150, 72);
        warten(5, () -> ctx.computeOnClient(mc -> HandyMod.anzeige().tippt()));
        ctx.getInput().typeChars("creeper @ home");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        ok("Text eintippen und abschicken (" + zeile("suche=") + ")", warten(6, () -> hat("suche=creeper @ home")));
        // Einfügen aus der Zwischenablage (Passwort-Manager!)
        ctx.runOnClient(mc -> mc.keyboardHandler.setClipboard("-eingefügt"));
        ctx.runOnClient(mc -> HandyMod.anzeige().taste(GLFW.GLFW_KEY_V, GLFW.GLFW_MOD_CONTROL, false)); // simulierte Tasten kennen kein Strg
        ok("Einfügen mit Strg+V (" + zeile("text=") + ")", warten(6, () -> hat("text=creeper @ home-eingefügt")));
        ctx.runOnClient(mc -> HandyMod.anzeige().aktuelle().fokusLoesen());

        // Auswahlliste: Das Aufklappen zeichnet die App selbst
        gemeldet.clear();
        tippen(310, 24);
        ctx.waitTicks(14);
        ctx.takeScreenshot("videos_03_auswahl");
        double[] liste = css(100, seitenhoehe() - 34);
        klick(liste);
        ok("Auswahlliste lässt sich bedienen (" + zeile("sprache=") + ")", warten(5, () -> hat("sprache=fr")));

        // Leertaste hält an, noch einmal läuft weiter (vorher auf den Titel tippen, damit das Suchfeld die Tasten abgibt)
        tippen(60, 24);
        ctx.waitTicks(8);
        gemeldet.clear();
        ctx.getInput().pressKey(GLFW.GLFW_KEY_SPACE);
        ok("Leertaste hält an", warten(5, () -> hat("pause")));
        ctx.getInput().pressKey(GLFW.GLFW_KEY_SPACE);
        ok("Leertaste lässt weiterlaufen", warten(5, () -> hat("spielt")));
    }

    // ---------------------------------------------------------------- Vollbild: das Handy legt sich quer

    private void quer() {
        gemeldet.clear();
        QuerHandy.drehMs = 3000; // Zeitlupe für das Bild
        vollbildKnopf();
        ok("Vollbild-Knopf der Seite geht", warten(6, () -> hat("vollbild=true")));
        warten(5, () -> ctx.computeOnClient(mc -> QuerHandy.aktiv()));
        ctx.waitTicks(20);
        ctx.takeScreenshot("videos_04_dreht_sich");
        QuerHandy.drehMs = 300;
        ok("Handy dreht sich auf die lange Seite", warten(5, () -> lage() != null && lage()[2] > lage()[3] * 1.9));
        ok("Die Seite bekommt das Querformat (" + zeile("groesse=") + ")", warten(5, () -> zeile("groesse=").matches("groesse=8\\d\\dx36\\d.*")));
        ctx.waitTicks(20);
        ctx.takeScreenshot("videos_05_quer");
        ok("Quer ist scharf (" + schaerfe() + ")", schaerfe().startsWith("genau"));
        String modell = HandyMod.einstellungen().modell;
        for (String m : List.of("notch", "klassisch", "gross", "mini")) {
            ctx.runOnClient(mc -> HandyMod.einstellungen().modell = m);
            ctx.waitTicks(14);
            ctx.takeScreenshot("videos_05_modell_" + m);
            ok("Modell " + m + " liegt quer und ist scharf (" + text(lage()) + ", " + schaerfe() + ")", lage()[2] > lage()[3] * 1.9 && schaerfe().startsWith("genau"));
        }
        ctx.runOnClient(mc -> HandyMod.einstellungen().modell = modell);
        ctx.waitTicks(14);

        // Ziehen verschiebt über den ganzen Bildschirm und tippt nichts an
        gemeldet.clear();
        float[] l = lage();
        double[] mitte = gui(l[0] + l[2] / 2, l[1] + l[3] / 2);
        double[] fenster = ctx.computeOnClient(mc -> new double[] {mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), mc.getWindow().getGuiScale()});
        ziehen(mitte, -3000, -3000);
        float[] lo = lage();
        ok("Ziehen schiebt es bis oben links (" + text(lo) + ")", lo[0] < 1 && lo[1] < 1);
        ctx.takeScreenshot("videos_06_oben_links");
        ziehen(gui(lo[0] + lo[2] / 2, lo[1] + lo[3] / 2), 6000, 6000);
        float[] ru = lage();
        ok("… und bis unten rechts (" + text(ru) + ")", ru[0] + ru[2] > fenster[0] - 1 && ru[1] + ru[3] > fenster[1] - 1);
        ok("Verschieben tippt nichts an", !hat("click") && !hat("pause") && hat("touchcancel"));
        ziehen(gui(ru[0] + ru[2] / 2, ru[1] + ru[3] / 2), -fenster[0] * fenster[2] * 0.25, -fenster[1] * fenster[2] * 0.3);

        // Mausrad: Größe
        float vor = lage()[2];
        ctx.getInput().scroll(4);
        ctx.waitTicks(4);
        float gross = lage()[2];
        ok("Mausrad macht es größer (" + vor + " → " + gross + ")", gross > vor * 1.2);
        ctx.getInput().scroll(60);
        ctx.waitTicks(14);
        float[] riesig = lage();
        ok("Es bleibt immer ganz im Bild (" + text(riesig) + ")", riesig[0] >= 0 && riesig[1] >= 0 && riesig[0] + riesig[2] <= fenster[0] + 0.6 && riesig[1] + riesig[3] <= fenster[1] + 0.6);
        ctx.takeScreenshot("videos_07_riesig");
        ctx.getInput().scroll(-80);
        ctx.waitTicks(4);
        ok("Mausrad macht es kleiner (" + lage()[2] + ")", lage()[2] < vor * 0.6);
        ctx.takeScreenshot("videos_08_klein");
        ctx.getInput().scroll(11);
        ctx.waitTicks(16);

        // Zeitleiste: hier heißt Ziehen spulen
        gemeldet.clear();
        float[] fest = lage();
        double[] r = css(200, ctx.computeOnClient(mc -> WebApps.YOUTUBE.tab().hoehe()) - 11);
        ziehen(r, 250 * r[2], 0);
        ok("Auf der Zeitleiste spult Ziehen (" + zeile("gespult=") + ")", warten(5, () -> hat("gespult=0.5")));
        ok("… und das Handy bleibt liegen", Arrays.equals(fest, lage()));

        // Antippen geht weiter an das Video
        gemeldet.clear();
        klick(gui(lage()[0] + lage()[2] / 2, lage()[1] + lage()[3] / 2));
        ok("Antippen hält das Video an", warten(5, () -> hat("pause")));
        klick(gui(lage()[0] + lage()[2] / 2, lage()[1] + lage()[3] / 2));
        warten(5, () -> hat("spielt"));

        // Ohne Bedienung (man spielt weiter) bleibt es an seinem Platz
        ctx.runOnClient(mc -> mc.setScreen(null));
        ctx.waitTicks(10);
        ok("Bleibt beim Spielen an seinem Platz", lage() != null && Math.abs(lage()[0] - fest[0]) < 1);
        ctx.takeScreenshot("videos_09_beim_spielen");
        bedienen();

        // Rechtsklick: zurück ins Hochformat
        gemeldet.clear();
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        ok("Rechtsklick beendet das Vollbild", warten(5, () -> hat("vollbild=false")));
        ok("Handy steht wieder hochkant", warten(5, () -> !ctx.computeOnClient(mc -> QuerHandy.aktiv())));
        ctx.waitTicks(12);
        ctx.takeScreenshot("videos_10_wieder_hochkant");
        ok("Seite ist wieder schmal (" + zeile("groesse=") + ")", zeile("groesse=").startsWith("groesse=360x"));

        // Hochkant-Videos drehen das Handy nicht
        gehe("/watch?v=hoch");
        gemeldet.clear();
        tippen(180, 200);
        warten(8, () -> hat("spielt"));
        vollbildKnopf();
        warten(5, () -> hat("vollbild=true"));
        ctx.waitTicks(20);
        ok("Ein Video im Hochformat füllt das Handy hochkant", !ctx.computeOnClient(mc -> QuerHandy.aktiv()) && ctx.computeOnClient(mc -> WebApps.YOUTUBE.vollbild()));
        ctx.takeScreenshot("videos_11_hochkant_vollbild");
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        warten(5, () -> hat("vollbild=false"));
        gehe("/watch?v=1");
        tippen(180, 200);
        warten(8, () -> hat("spielt"));
    }

    // ---------------------------------------------------------------- kleines Fenster

    private void klein() {
        ctx.waitTicks(20);
        gemeldet.clear();
        ctx.runOnClient(mc -> HandyMod.anzeige().schliessen());
        ok("Handy weggesteckt: Das Video läuft klein weiter", warten(3, () -> mini() != null));
        ctx.waitTicks(3);
        ctx.takeScreenshot("videos_12_gleitet");
        ctx.waitTicks(24);
        ctx.takeScreenshot("videos_13_kleines_fenster");
        float t1 = zeit();
        ctx.waitTicks(30);
        ok("… und spielt wirklich (" + t1 + " → " + zeit() + " s)", zeit() > t1 + 0.4 && !hat("pause"));
        ok("Minecraft bleibt leiser", Leiser.wert() < 0.35f);

        // Die Bedien-Taste gibt die Maus auch ohne Handy frei (Taste über einen Scancode, sonst fragt die Mod die echte Tastatur)
        var alt = ctx.computeOnClient(mc -> net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(HandyMod.tasteKlicken()));
        ctx.runOnClient(mc -> {
            HandyMod.tasteKlicken().setKey(InputConstants.Type.SCANCODE.getOrCreate(777));
            HandyMod.tasteKlicken().setDown(true);
        });
        ctx.waitTicks(3);
        ok("Bedien-Taste gibt die Maus fürs kleine Fenster frei", ctx.computeOnClient(mc -> mc.screen instanceof BedienScreen && !HandyMod.anzeige().offen()));
        ctx.runOnClient(mc -> {
            HandyMod.tasteKlicken().setDown(false);
            HandyMod.tasteKlicken().setKey(alt);
        });

        float[] m = mini();
        double[] mitte = gui(m[0] + m[2] / 2, m[1] + m[3] * 0.85f);
        int r = m[0] > 200 ? -1 : 1; // je nach Hand liegt es unten rechts oder oben links
        ziehen(mitte, 260 * r, 160 * r);
        float[] n = mini();
        ok("Kleines Fenster lässt sich verschieben (" + text(m) + " → " + text(n) + ")", Math.abs(n[0] - m[0] - 130 * r) < 3 && Math.abs(n[1] - m[1] - 80 * r) < 3);
        ctx.getInput().scroll(4);
        ctx.waitTicks(12);
        ok("Mausrad ändert die Größe (" + mini()[2] + ")", mini()[2] > n[2] * 1.2);
        ctx.takeScreenshot("videos_14_bedienung");
        gemeldet.clear();
        float[] k = mini();
        klick(gui(k[0] + k[2] / 2, k[1] + k[3] / 2));
        ok("Pause im kleinen Fenster", warten(5, () -> hat("pause")));
        ok("Bei Pause wird Minecraft wieder lauter", warten(5, () -> Leiser.wert() >= 1));
        klick(gui(k[0] + k[2] / 2, k[1] + k[3] / 2));
        ok("Weiter im kleinen Fenster", warten(5, () -> hat("spielt")));

        // zurück ins Handy
        float kn = ctx.computeOnClient(mc -> Math.max(5, Math.min(9, mini()[3] * 0.13f)));
        klick(gui(k[0] + kn + 3, k[1] + kn + 3));
        ctx.waitTicks(12);
        ok("Knopf holt das Video zurück ins Handy", mini() == null && ctx.computeOnClient(mc -> WebApp.zeigt(HandyMod.anzeige(), WebApps.YOUTUBE)));
        ok("Es läuft ohne Unterbrechung weiter", !hatNach("spielt", "pause"));

        // Startbildschirm: auch dann klein weiter, und X beendet es
        bedienen();
        ctx.runOnClient(mc -> HandyMod.anzeige().home());
        ok("Auch auf dem Startbildschirm läuft es klein weiter", warten(3, () -> mini() != null));
        ctx.waitTicks(14);
        ctx.takeScreenshot("videos_15_startbildschirm");
        gemeldet.clear();
        float[] x = mini();
        klick(gui(x[0] + x[2] - kn - 3, x[1] + kn + 3));
        ok("X schließt das kleine Fenster und hält an", warten(5, () -> hat("pause")) && mini() == null);

        // Stumme Vorschau oder pausiertes Video: kein Fenster
        oeffnen(WebApps.YOUTUBE);
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> WebApps.YOUTUBE.seite().umschalten());
        ctx.waitTicks(10);
        ok("Beim Öffnen läuft das Video weiter, und man kann es anhalten", hat("spielt") && hatNach("spielt", "pause"));
        ctx.runOnClient(mc -> HandyMod.anzeige().schliessen());
        ctx.waitTicks(10);
        ok("Ein angehaltenes Video macht kein kleines Fenster auf", mini() == null);
    }

    private void inventar() {
        oeffnen(WebApps.YOUTUBE);
        ctx.waitTicks(10);
        gemeldet.clear();
        ctx.runOnClient(mc -> WebApps.YOUTUBE.seite().umschalten());
        warten(5, () -> hat("spielt"));
        ctx.runOnClient(mc -> HandyMod.anzeige().schliessen());
        warten(3, () -> mini() != null);
        ctx.runOnClient(mc -> mc.setScreen(new InventoryScreen(mc.player)));
        ctx.waitTicks(10);
        ctx.takeScreenshot("videos_16_inventar");
        float[] m = mini();
        ctx.runOnClient(mc -> mc.player.containerMenu.setCarried(new ItemStack(Items.DIAMOND, 3)));
        ziehen(gui(m[0] + m[2] / 2, m[1] + m[3] * 0.85f), -40, -120);
        float[] n = mini();
        ok("Im Inventar lässt es sich auch verschieben (" + text(m) + " → " + text(n) + ")", n[1] < m[1] - 5);
        ok("Der Gegenstand an der Maus bleibt dabei an der Maus", ctx.computeOnClient(mc -> mc.player.containerMenu.getCarried().is(Items.DIAMOND)));
        ctx.runOnClient(mc -> {
            mc.player.containerMenu.setCarried(ItemStack.EMPTY);
            HandyMod.anzeige().appOeffnen(new de.ja45.handy.erweiterung.youtube.YouTubeSeite());
        });
        ctx.waitTicks(12);
        ctx.takeScreenshot("videos_17_inventar_handy");
        ctx.runOnClient(mc -> mc.player.containerMenu.setCarried(new ItemStack(Items.DIAMOND, 3)));
        int[] h = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.hand.InventarHandy.lage());
        klick(gui(h[0] + h[2] / 2f, h[1] + h[3] * 0.8f));
        ok("Klick aufs Handy wirft im Inventar nichts weg", ctx.computeOnClient(mc -> mc.player.containerMenu.getCarried().is(Items.DIAMOND)));
        ctx.runOnClient(mc -> {
            mc.player.containerMenu.setCarried(ItemStack.EMPTY);
            mc.setScreen(null);
        });
        ctx.waitTicks(4);
        bedienen();
    }

    // ---------------------------------------------------------------- Menü und Links

    private void menue() {
        oeffnen(WebApps.YOUTUBE);
        gehe("/watch?v=1");
        ctx.waitTicks(10);
        klick(leiste(1 / 3f, -16));
        ctx.waitTicks(16);
        ctx.takeScreenshot("videos_18_menue");
        ok("Menü geht auf", ctx.computeOnClient(mc -> ((WebAppSeite) HandyMod.anzeige().aktuelle()).menue().offen()));

        // Lautstärke: Die Seite merkt nichts davon, aus dem Lautsprecher kommt weniger
        double[] regler = ctx.computeOnClient(mc -> {
            Gehaeuse.Bereich b = bereich();
            return ort(b.x() + 28 + (b.b() - 38) * 0.4f, b.y() + b.h() - WebAppSeite.UNTEN - 124 + 46 + 6);
        });
        gemeldet.clear();
        klick(regler);
        ok("Lautstärkeregler wirkt nur auf den Ton (" + zeile("zeit=") + ")", warten(5, () -> zeile("zeit=").matches(".*laut=0\\.[34]\\d seite=1")));
        ctx.runOnClient(mc -> WebAppDaten.get().laut = 1);
        ctx.runOnClient(mc -> WebApps.alle().forEach(a -> a.laut(1)));

        // PC-Ansicht: breite Seite, Handy quer, Maus statt Finger
        gemeldet.clear();
        ctx.runOnClient(mc -> WebApps.YOUTUBE.pcUmschalten());
        ctx.runOnClient(mc -> ((WebAppSeite) HandyMod.anzeige().aktuelle()).menue().umschalten());
        warten(8, () -> hat("ansicht="));
        ctx.waitTicks(30);
        String a = zeile("ansicht=") + " " + zeile("groesse=");
        ok("PC-Ansicht zeigt die breite Seite (" + a + ")", (a.contains("b=1100 ") || a.contains("groesse=1100x")) && a.contains("touch=0") && !a.contains("Mobile"));
        ok("… und das Handy liegt quer", lage() != null);
        ctx.takeScreenshot("videos_19_pc_ansicht");
        ctx.runOnClient(mc -> WebApps.YOUTUBE.drehen());
        gemeldet.clear();
        warten(8, () -> hat("ansicht="));
        ok("Zurückdrehen führt zur Handy-Ansicht", zeile("ansicht=").contains("b=360 ") || warten(5, () -> zeile("groesse=").startsWith("groesse=360x")));
        ctx.waitTicks(16);

        // Links: eigene bleiben hier (auch mit target=_blank), fremde gehen in den Browser des Handys
        gemeldet.clear();
        int y = ctx.computeOnClient(mc -> 0) + 92 + 203 + 28;
        tippen(55, y);
        ok("Eigene Links bleiben in der App", warten(6, () -> hat("seite=/watch?v=2")));
        ctx.waitTicks(16);
        rechtsklickAufSeite();
        ok("Rechtsklick geht auf der Seite zurück (" + zeile("seite=") + ")", warten(6, () -> zeile("seite=").equals("seite=/watch?v=1")));
        ctx.waitTicks(16);
        tippen(150, y);
        ok("Fremde Links öffnet der Browser des Handys", warten(6, () -> ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() instanceof BrowserSeite)));
        ctx.runOnClient(mc -> {
            Browser.startseite();
            HandyMod.anzeige().zurueck();
        });
        ctx.waitTicks(10);
        tippen(235, y);
        ok("Neue Fenster auch", warten(6, () -> ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() instanceof BrowserSeite)));
        ctx.runOnClient(mc -> {
            Browser.startseite();
            HandyMod.anzeige().zurueck();
        });
        ctx.waitTicks(6);
    }

    private void shorts() {
        gehe("/shorts/1");
        gemeldet.clear();
        double[] p = css(180, 400);
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(4);
        ctx.getInput().scroll(-1);
        ok("Mausrad wischt zum nächsten Short", warten(6, () -> hat("short=1")));
        ctx.waitTicks(12);
        ctx.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
        ok("Pfeiltaste auch", warten(6, () -> hat("short=2")));
        ctx.waitTicks(12);
        ziehen(css(180, 150), 0, 500 * p[2]);
        ok("Wischen nach unten geht zurück", warten(6, () -> hatNach("short=2", "short=1")));
        ctx.takeScreenshot("videos_20_shorts");
    }

    // ---------------------------------------------------------------- Livestream

    private void twitch() {
        gemeldet.clear();
        long t = System.currentTimeMillis();
        oeffnen(WebApps.TWITCH);
        ok("YouTube hält an, wenn Twitch aufgeht", !ctx.computeOnClient(mc -> WebApps.YOUTUBE.aktiv()));
        ok("Umwandler ist da (" + Ffmpeg.stand() + ")", warten(180, () -> Ffmpeg.stand() == Ffmpeg.Stand.BEREIT));
        ok("Player glaubt an H.264 und AAC", warten(20, () -> hat("typ=true")));
        ok("Livestream spielt (" + zeile("spielt") + ")", warten(30, () -> hat("spielt b=")));
        info.accept("Videos: Livestream nach " + (System.currentTimeMillis() - t) + " ms: " + zeile("spielt"));
        ok("Bild und Ton umgewandelt (" + zeile("spielt") + ")", zeile("spielt").contains("b=854 h=480") && zeile("spielt").contains("Infinity"));
        float z1 = zeit();
        ctx.waitTicks(80);
        ok("… und läuft flüssig weiter (" + z1 + " → " + zeit() + " s)", zeit() > z1 + 2.5);
        ok("Kein Fehler im Puffer", !hat("fehler"));
        ctx.takeScreenshot("videos_21_twitch");
        tippenUnten(322, 0, true);
        ok("Stream im Vollbild legt das Handy quer", warten(6, () -> lage() != null));
        ctx.waitTicks(24);
        ctx.takeScreenshot("videos_22_twitch_quer");
        ctx.runOnClient(mc -> HandyMod.anzeige().schliessen());
        ok("Stream läuft klein weiter", warten(3, () -> mini() != null));
        ctx.waitTicks(20);
        ctx.takeScreenshot("videos_23_twitch_klein");
        float z2 = zeit();
        ctx.waitTicks(40);
        ok("… auch das flüssig (" + z2 + " → " + zeit() + " s)", zeit() > z2 + 1);
    }

    private void aufraeumen() {
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.ui.AppWechsel.vergessen("app_twitch");
            de.ja45.handy.erweiterung.ui.AppWechsel.vergessen("app_youtube");
        });
        ctx.waitTicks(4);
        ok("Weggewischte Apps schließen ihren Tab", ctx.computeOnClient(mc -> WebApps.TWITCH.tab() == null && WebApps.YOUTUBE.tab() == null && mini() == null));
        ok("Danach ist Minecraft wieder normal laut", warten(5, () -> Leiser.wert() >= 1));
        ok("Einstellungen sind gespeichert", ctx.computeOnClient(mc -> Files.exists(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()
                .resolve("handymod-erweiterung/videos.json"))));
    }

    /** Livestreams laufen auch im Browser des Handys. */
    private void imBrowser() {
        gemeldet.clear();
        ctx.runOnClient(mc -> {
            HandyAnzeige h = HandyMod.anzeige();
            h.appOeffnen(new BrowserSeite("http://127.0.0.1:" + port + "/testkanal"));
        });
        ok("Livestream auch im Browser (" + zeile("spielt") + ")", warten(30, () -> hat("spielt b=")));
        float z = zeit();
        ctx.waitTicks(60);
        ok("… und läuft weiter (" + z + " → " + zeit() + " s)", zeit() > z + 1.5 && !hat("fehler"));
        ctx.takeScreenshot("videos_24_im_browser");
        ok("„Zurück“ führt nicht auf eine leere Seite", ctx.computeOnClient(mc -> !((Browser.Tab) browserTab()).browser.getCefBrowser().canGoBack()
                && Browser.adresse().endsWith("/testkanal")));
        ctx.runOnClient(mc -> Browser.startseite());
    }

    private static Object browserTab() {
        try {
            var f = Browser.class.getDeclaredField("instanz");
            f.setAccessible(true);
            return f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Bilder für die Info-Seite: ein „Stream“ aus dem Dorf auf den Nachbau-Seiten. */
    public void werbung(net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext welt) {
        HttpServer server = null;
        try {
            var s = welt.getServer();
            ctx.getInput().resizeWindow(1920, 1080);
            ctx.runOnClient(mc -> {
                mc.options.guiScale().set(3);
                mc.resizeDisplay();
                de.ja45.handy.erweiterung.visuals.Visuals.setzenAn("watermark", false);
                HandyMod.einstellungen().position = "links";
                HandyMod.einstellungen().bedienen = "umschalten";
                HandyMod.anzeige().schliessen();
            });
            s.runCommand("gamerule minecraft:show_advancement_messages false");
            s.runCommand("time set 1500");
            s.runCommand("forceload add -40 -40 120 120");
            ctx.waitTicks(40);
            s.runCommand("place structure minecraft:village_plains 48 -60 48");
            ctx.waitTicks(100);
            for (String i : List.of("diamond_sword", "bow", "cooked_beef 32", "torch 64", "oak_planks 64")) {
                s.runCommand("give @p minecraft:" + i);
            }
            s.runCommand("time set 12700"); // Abendrot, damit man Stream und Spiel gut unterscheidet
            stelle(s, 20, -54, 60, 50);
            Path bild = ctx.takeScreenshot("video_quelle");
            s.runCommand("time set 1500");
            Path stream = Path.of(System.getProperty("java.io.tmpdir"), "handymod-werbung.mp4");
            if (new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-loop", "1", "-i", bild.toString(), "-f", "lavfi", "-i", "sine=f=220", "-t", "60", "-r", "25",
                    "-vf", "scale=1280:720", "-c:v", "libx264", "-preset", "veryfast", "-crf", "16", "-profile:v", "main", "-bf", "0", "-pix_fmt", "yuv420p", "-g", "25",
                    "-c:a", "aac", "-movflags", "+frag_keyframe+empty_moov+default_base_moof", stream.toString()).inheritIO().start().waitFor() != 0) {
                throw new IOException("ffmpeg");
            }
            s.runCommand("clear @p");
            for (String i : List.of("iron_pickaxe", "cobblestone 40", "bread 9")) {
                s.runCommand("give @p minecraft:" + i);
            }
            stelle(s, 90, -52, 40, 48);
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool());
            port = server.getAddress().getPort();
            Path[] videos = {stream, stream, stream};
            server.createContext("/", ex -> antworten(ex, videos));
            server.start();
            System.setProperty("handymod.twitch.adresse", "http://127.0.0.1:" + port + "/testkanal");
            ctx.runOnClient(mc -> {
                mc.gui.getChat().clearMessages(true);
                WebAppDaten.get().hinweisQuer = WebAppDaten.get().hinweisKlein = 9;
                WebAppDaten.get().miniX = -1;
                WebAppDaten.get().querBreite = 0.52f;
                WebAppDaten.get().querX = 0.5f;
                WebAppDaten.get().querY = 0.36f;
            });
            oeffnen(WebApps.TWITCH);
            ok("Werbung: Stream spielt", warten(300, () -> hat("spielt b=")));
            ctx.waitTicks(30);
            ctx.runOnClient(mc -> mc.setScreen(null));
            ctx.waitTicks(20);
            ctx.takeScreenshot("video_1_hand");
            bedienen();
            tippenUnten(322, 0, true);
            warten(8, () -> lage() != null);
            ctx.runOnClient(mc -> mc.setScreen(null));
            ctx.waitTicks(40);
            ctx.takeScreenshot("video_2_quer");
            ctx.runOnClient(mc -> HandyMod.anzeige().schliessen());
            ctx.waitTicks(40);
            ctx.takeScreenshot("video_3_klein");
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().umschalten();
                HandyMod.anzeige().home();
            });
            ctx.waitTicks(40);
            ctx.takeScreenshot("video_4_start");
        } catch (Exception e) {
            info.accept("Werbung: " + e);
            ok("Werbung läuft durch", false);
        } finally {
            ctx.runOnClient(mc -> WebApps.alle().forEach(WebApp::schliessen));
            if (server != null) {
                server.stop(0);
            }
        }
    }

    private void stelle(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext s, int x, int y, int z, int ziel) {
        s.runCommand("setblock " + x + " " + (y - 1) + " " + z + " minecraft:barrier");
        s.runCommand("tp @p " + x + ".5 " + y + " " + z + ".5 facing " + ziel + " -58 " + ziel);
        ctx.waitTicks(80);
    }

    /** Die echte Seite: nur anschauen. */
    private void echt(WebApp a, String pfad) {
        oeffnen(a);
        warten(15 * 60, () -> ctx.computeOnClient(mc -> Browser.bereit()));
        ctx.waitTicks(100);
        if (!pfad.equals("/")) {
            ctx.runOnClient(mc -> a.tab().browser.getCefBrowser().loadURL((a == WebApps.TWITCH ? "https://m.twitch.tv" : "https://m.youtube.com") + pfad));
        }
        for (int i = 1; i <= 5; i++) {
            ctx.waitTicks(60);
            ctx.takeScreenshot("videos_echt_" + a.id + "_" + i);
            info.accept("Videos echt " + i * 3 + " s: " + ctx.computeOnClient(mc -> a.zustand().toString()));
        }
        if (a.video() == null) {
            return;
        }
        warten(60, () -> a.video() != null && a.video().live() && a.video().laeuft());
        ctx.waitTicks(400); // Werbung am Anfang
        for (int i = 0; i < 3 && lage() == null; i++) {
            float[] v = a.video().ort();
            tippen(v[0] + v[2] / 2, v[1] + v[3] * 0.25f); // Bedienleiste zeigen
            ctx.waitTicks(4);
            v = a.video().ort();
            ctx.takeScreenshot("videos_echt_" + a.id + "_leiste" + i);
            tippen(v[0] + v[2] - 25, v[1] + v[3] - 25);
            warten(3, () -> lage() != null);
        }
        ctx.waitTicks(30);
        ctx.takeScreenshot("videos_echt_" + a.id + "_quer");
        ctx.waitTicks(60);
        ctx.takeScreenshot("videos_echt_" + a.id + "_quer2");
        ctx.getInput().scroll(8);
        ctx.waitTicks(40);
        ctx.takeScreenshot("videos_echt_" + a.id + "_quer3");
        info.accept("Videos echt quer: " + (lage() == null ? "nein" : text(lage())) + " " + ctx.computeOnClient(mc -> a.zustand().toString()));
        ctx.runOnClient(mc -> HandyMod.anzeige().schliessen());
        ctx.waitTicks(40);
        ctx.takeScreenshot("videos_echt_" + a.id + "_klein");
        ctx.runOnClient(mc -> a.schliessen());
    }

    // ---------------------------------------------------------------- Bedienung

    private void oeffnen(WebApp a) {
        ctx.runOnClient(mc -> {
            HandyAnzeige h = HandyMod.anzeige();
            if (!h.offen()) {
                h.umschalten();
            }
            h.home();
            HandyIntegration.oeffnen(a.neueSeite());
        });
        bedienen();
        ctx.waitTicks(12);
    }

    private void bedienen() {
        ctx.runOnClient(mc -> {
            if (!(mc.screen instanceof BedienScreen)) {
                mc.setScreen(new BedienScreen(HandyMod.anzeige()));
            }
        });
        ctx.waitTicks(8);
    }

    private void gehe(String pfad) {
        gemeldet.clear();
        ctx.runOnClient(mc -> WebApps.YOUTUBE.tab().browser.getCefBrowser().loadURL("http://127.0.0.1:" + port + pfad));
        warten(8, () -> hat("seite="));
        ctx.waitTicks(16);
    }

    private static Gehaeuse.Bereich bereich() {
        // in Handy-Einheiten, wie Gehaeuse.rahmen beim Modell mit Insel
        return new Gehaeuse.Bereich(6, 6, 168, 378, 21);
    }

    /** Handy-Einheiten → Fenster-Pixel {x, y, Pixel pro Einheit}. Nur auf dem Spiel-Thread. */
    private static double[] ort(float hx, float hy) {
        double s = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
        float[] q = QuerHandy.lage();
        if (q != null) {
            float f = q[3] / 180;
            return new double[] {(q[0] + hx * f) * s, (q[1] + hy * f) * s, f * s};
        }
        var h = (HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
        float f = h.handyErweiterung$faktor();
        return new double[] {(h.handyErweiterung$ursprungX() + hx * f) * s, (h.handyErweiterung$ursprungY() + hy * f) * s, f * s};
    }

    /** Punkt auf der Seite (Seiten-Pixel) → Fenster-Pixel {x, y, Fenster-Pixel pro Seiten-Pixel}. */
    private double[] css(float x, float y) {
        return ctx.computeOnClient(mc -> {
            var f = ((WebAppSeite) HandyMod.anzeige().aktuelle()).flaeche();
            double[] p = ort(f.hx(x), f.hy(y));
            p[2] = ort(f.hx(x + 100), f.hy(y))[0] / 100 - p[0] / 100;
            return p;
        });
    }

    private double[] gui(float x, float y) {
        return ctx.computeOnClient(mc -> new double[] {x * mc.getWindow().getGuiScale(), y * mc.getWindow().getGuiScale(), 1});
    }

    private double[] leiste(float anteil, float dazu) {
        return ctx.computeOnClient(mc -> {
            Gehaeuse.Bereich b = bereich();
            return ort(b.x() + b.b() * anteil + dazu, b.y() + b.h() - 5);
        });
    }

    private int seitenhoehe() {
        return ctx.computeOnClient(mc -> WebApps.YOUTUBE.tab().hoehe());
    }

    private void tippen(float x, float y) {
        klick(css(x, y));
    }

    /** Der Vollbild-Knopf liegt auf den Nachbau-Seiten unten rechts im Video. */
    private void vollbildKnopf() {
        tippenUnten(332, 42, false);
    }

    private void tippenUnten(float x, float vonUnten, boolean twitch) {
        float unten = twitch ? 203 - 26 : 48 + 48 + 203 - vonUnten;
        // Der Player klebt oben; ganz oben auf der Seite liegt das Suchfeld noch dazwischen
        tippen(x, unten);
    }

    private void klick(double[] p) {
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(3);
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    private void rechtsklickAufSeite() {
        double[] p = css(180, 500);
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(2);
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        ctx.waitTicks(3);
    }

    private void ziehen(double[] p, double dx, double dy) {
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(3);
        ctx.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTick();
        for (int i = 1; i <= 8; i++) {
            ctx.getInput().setCursorPos(p[0] + dx * i / 8, p[1] + dy * i / 8);
            ctx.waitTick();
        }
        ctx.waitTicks(2);
        ctx.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    private float[] lage() {
        return ctx.computeOnClient(mc -> QuerHandy.lage());
    }

    private float[] mini() {
        return KleinesFenster.lage();
    }

    private static String text(float[] l) {
        return l == null ? "-" : String.format(Locale.ROOT, "%.0f,%.0f %.0f×%.0f", l[0], l[1], l[2], l[3]);
    }

    /** Vergleicht das Bild der Seite mit dem Platz auf dem Monitor. */
    private String schaerfe() {
        return ctx.computeOnClient(mc -> {
            WebApp a = ((WebAppSeite) HandyMod.anzeige().aktuelle()).app();
            var v = a.tab().browser.getTextureView();
            var f = ((WebAppSeite) HandyMod.anzeige().aktuelle()).flaeche();
            double b = ort(f.hx(a.tab().breite()), 0)[0] - ort(f.hx(0), 0)[0];
            double h = ort(0, f.hy(a.tab().hoehe()))[1] - ort(0, f.hy(0))[1];
            boolean gut = Math.abs(v.getWidth(0) - b) <= 3 && Math.abs(v.getHeight(0) - h) <= 3;
            return (gut ? "genau " : "ungenau ") + v.getWidth(0) + "×" + v.getHeight(0) + " auf " + Math.round(b) + "×" + Math.round(h);
        });
    }

    private boolean warten(int sekunden, BooleanSupplier wahr) {
        long bis = System.currentTimeMillis() + sekunden * 1000L;
        while (System.currentTimeMillis() < bis) {
            if (wahr.getAsBoolean()) {
                return true;
            }
            ctx.waitTicks(2);
        }
        return wahr.getAsBoolean();
    }

    // ---------------------------------------------------------------- Meldungen der Seite

    private boolean hat(String anfang) {
        return gemeldet.stream().anyMatch(m -> m.startsWith(anfang));
    }

    private boolean hatNach(String erst, String dann) {
        boolean da = false;
        for (String m : gemeldet) {
            if (da && m.startsWith(dann)) {
                return true;
            }
            da |= m.startsWith(erst);
        }
        return false;
    }

    private String zeile(String anfang) {
        return gemeldet.stream().filter(m -> m.startsWith(anfang)).reduce((a, b) -> b).orElse("nichts gemeldet");
    }

    private int zahl(String anfang) {
        try {
            return Integer.parseInt(zeile(anfang).substring(anfang.length()));
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private float zeit() {
        try {
            return Float.parseFloat(zeile("zeit=").substring(5).split(" ")[0]);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    // ---------------------------------------------------------------- Nachbau der Seiten

    private static Path video(String name, String groesse, String... kodierer) throws IOException, InterruptedException {
        Path p = Path.of(System.getProperty("java.io.tmpdir"), "handymod-videos2-" + name);
        if (!Files.exists(p)) {
            List<String> l = new java.util.ArrayList<>(List.of("ffmpeg", "-y", "-loglevel", "error", "-f", "lavfi", "-i", "testsrc2=s=" + groesse + ":r=25", "-f",
                    "lavfi", "-i", "sine=f=330", "-t", "90"));
            l.addAll(List.of(kodierer));
            l.add(p.toString());
            if (new ProcessBuilder(l).inheritIO().start().waitFor() != 0) {
                throw new IOException("ffmpeg fehlt für den Test");
            }
        }
        return p;
    }

    private void antworten(HttpExchange ex, Path[] videos) throws IOException {
        try {
            String pfad = ex.getRequestURI().getPath();
            String frage = ex.getRequestURI().getRawQuery();
            if (pfad.startsWith("/video/")) {
                videoSenden(ex, videos[pfad.charAt(7) - '0']);
            } else if (pfad.equals("/melde")) {
                gemeldet.add(URLDecoder.decode(frage, StandardCharsets.UTF_8));
                senden(ex, "text/plain", "ok");
            } else if (pfad.equals("/fremd")) {
                senden(ex, "text/html", "<title>Fremde Seite</title><h1>Fremde Seite</h1>");
            } else {
                String datei = pfad.startsWith("/shorts") ? "shorts.html" : pfad.equals("/testkanal") ? "twitch.html" : "youtube.html";
                String video = datei.equals("twitch.html") ? "2" : "v=hoch".equals(frage) ? "1" : "0";
                try (InputStream ein = WebAppsClientTest.class.getResourceAsStream("/webapp-nachbau/" + datei)) {
                    senden(ex, "text/html; charset=utf-8", new String(ein.readAllBytes(), StandardCharsets.UTF_8).replace("__VIDEO__", video)
                            .replace("__PORT__", String.valueOf(port)));
                }
            }
        } finally {
            ex.close();
        }
    }

    private static void senden(HttpExchange ex, String typ, String text) throws IOException {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", typ);
        ex.sendResponseHeaders(200, b.length);
        ex.getResponseBody().write(b);
    }

    private static void videoSenden(HttpExchange ex, Path datei) throws IOException {
        byte[] d = Files.readAllBytes(datei);
        String r = ex.getRequestHeaders().getFirst("Range");
        int von = 0;
        int bis = d.length - 1;
        if (r != null) {
            String[] t = r.substring(6).split("-", 2);
            von = Integer.parseInt(t[0]);
            bis = t[1].isEmpty() ? bis : Math.min(bis, Integer.parseInt(t[1]));
            ex.getResponseHeaders().add("Content-Range", "bytes " + von + "-" + bis + "/" + d.length);
        }
        ex.getResponseHeaders().add("Accept-Ranges", "bytes");
        ex.getResponseHeaders().add("Content-Type", datei.toString().endsWith("webm") ? "video/webm" : "video/mp4");
        ex.sendResponseHeaders(r == null ? 200 : 206, bis - von + 1);
        try (var aus = ex.getResponseBody()) {
            aus.write(d, von, bis - von + 1);
        } catch (IOException e) {
            // die Seite hat abgebrochen (Spulen)
        }
    }
}
