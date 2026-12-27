package de.ja45.handy.erweiterung.webapp;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.BrowserSeite;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.BedienScreen;
import de.ja45.handy.mod.ui.HandyAnzeige;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import org.lwjgl.glfw.GLFW;

/**
 * Discord-App im echten Spiel mit echtem Chromium. Gegenüber steht eine selbst gebaute Chat-Seite mit denselben Bausteinen (Menüknopf,
 * Textfeld, Rechtsklick-Menü, Übertragung über WebRTC); mit HANDY_DISCORD_ECHT=1 wird das echte Discord bis zur Anmeldung geöffnet.
 */
@SuppressWarnings("UnstableApiUsage")
public final class DiscordClientTest {
    private static final WebApp APP = WebApps.DISCORD;
    private final ClientGameTestContext ctx;
    private final BiConsumer<String, Boolean> pruefen;
    private final Consumer<String> info;
    private final List<String> gemeldet = new CopyOnWriteArrayList<>();
    private volatile String orte = "";
    private int port;

    public DiscordClientTest(ClientGameTestContext ctx, BiConsumer<String, Boolean> pruefen, Consumer<String> info) {
        this.ctx = ctx;
        this.pruefen = pruefen;
        this.info = info;
    }

    private void ok(String was, boolean gut) {
        pruefen.accept("Discord: " + was, gut);
    }

    /** Vor dem ersten Start von Chromium: Nur dann bekommt es den Schalter für Mikrofon und Übertragung. */
    public void laden() {
        ok("Liegt zum Herunterladen im AppStore, nicht ungefragt auf dem Handy", !ErweiterungsApps.installationen().installiert("discord"));
        ctx.runOnClient(mc -> {
            HandyAnzeige h = HandyMod.anzeige();
            if (!h.offen()) {
                h.umschalten();
            }
            h.home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.appstore.ui.AppDetailSeite("discord"));
        });
        ctx.waitTicks(20);
        ctx.takeScreenshot("discord_00_appstore");
        ctx.runOnClient(mc -> ErweiterungsApps.installationen().herunterladen("discord"));
        ok("Lädt herunter", warten(20, () -> ErweiterungsApps.installationen().installiert("discord")));
        ctx.runOnClient(mc -> HandyMod.anzeige().home());
        ctx.waitTicks(20);
        ctx.takeScreenshot("discord_01_startbildschirm");
    }

    public void test() {
        ctx.runOnClient(mc -> HandyMod.einstellungen().bedienen = "umschalten");
        if (!ctx.computeOnClient(mc -> Browser.verfuegbar())) {
            return;
        }
        if (System.getenv("HANDY_DISCORD_ECHT") != null) {
            echt();
            return;
        }
        HttpServer server = null;
        try {
            Path downloads = Files.createTempDirectory("handymod-downloads");
            System.setProperty("handymod.downloads", downloads.toString());
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool());
            port = server.getAddress().getPort();
            server.createContext("/", this::antworten);
            server.start();
            System.setProperty("handymod.discord.adresse", "http://127.0.0.1:" + port + "/channels/1/2");
            ctx.runOnClient(mc -> {
                WebAppDaten d = WebAppDaten.get();
                d.querBreite = 0.46f;
                d.querX = 0.5f;
                d.querY = 0.42f;
                d.miniBreite = 0.26f;
                d.miniX = d.miniY = -1;
                d.klein = d.hintergrund = d.mitteilungen = true;
                d.leiserChat = false;
                d.mikrofon = d.kamera = null;
                d.ausrichtung = WebAppDaten.Ausrichtung.AUTO;
                d.hinweisChat = 0;
                d.hinweisQuer = d.hinweisKlein = 3;
            });
            seite();
            schreiben();
            loeschen();
            fremderKasten();
            zurueck();
            sprechen();
            stream();
            menue();
            weggesteckt();
            uebertragen();
            dateien();
            links();
            hintergrund();
        } catch (Exception | AssertionError e) {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            info.accept("Discord-Test abgebrochen: " + w);
            ok("Test läuft durch", false);
        } finally {
            info.accept("Discord: letzte Meldungen: " + String.join(" | ", gemeldet.subList(Math.max(0, gemeldet.size() - 25), gemeldet.size())));
            ctx.runOnClient(mc -> {
                APP.schliessen();
                WebAppDaten.get().ausrichtung = WebAppDaten.Ausrichtung.AUTO;
            });
            System.clearProperty("handymod.discord.adresse");
            if (server != null) {
                server.stop(0);
            }
        }
    }

    // ---------------------------------------------------------------- Seite, Schreiben, Zurück

    private void seite() {
        oeffnen();
        ok("Chromium startet", warten(15 * 60, () -> ctx.computeOnClient(mc -> Browser.bereit())));
        ok("Seite öffnet sich", warten(40, () -> hat("seite=/channels/1/2") && !orte.isEmpty() && zustand().da()));
        warten(5, () -> hat("ansicht="));
        String a = zeile("ansicht=");
        ok("Tablet-Ansicht, 390 Pixel breit, mit Touchscreen (" + a + ")", a.contains("b=390 ") && a.contains("touch=5") && a.contains("Chrome/") && !a.contains("Mobile"));
        ctx.waitTicks(16);
        ctx.takeScreenshot("discord_02_seite_mit_hinweis");
        ok("Schrift ist scharf (" + schaerfe() + ")", schaerfe().startsWith("genau"));
        ctx.waitTicks(130); // Hinweis verschwindet
    }

    private void schreiben() {
        tippen("t");
        ok("Textfeld nimmt die Tastatur", warten(5, () -> ctx.computeOnClient(mc -> HandyMod.anzeige().tippt())));
        ctx.getInput().typeChars("Hallo Höhle");
        ctx.waitTicks(4);
        ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        ok("Enter schickt ab (" + zeile("gesendet=") + ")", warten(5, () -> hat("gesendet=Hallo Höhle")));
        ok("… ohne leere Zeile davor oder danach", zeile("gesendet=").equals("gesendet=Hallo Höhle"));
        gemeldet.clear();
        ctx.getInput().typeChars("eins");
        ctx.runOnClient(mc -> HandyMod.anzeige().taste(GLFW.GLFW_KEY_ENTER, GLFW.GLFW_MOD_SHIFT, false)); // simulierte Tasten kennen kein Umschalt
        ctx.waitTicks(4);
        ctx.getInput().typeChars("zwei");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        ok("Umschalt+Enter macht eine neue Zeile (" + zeile("gesendet=") + ")", warten(5, () -> hat("gesendet=eins|zwei")));
        gemeldet.clear();
        ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        ctx.waitTicks(10);
        ok("Leer wird nichts geschickt", !hat("gesendet="));
        ctx.takeScreenshot("discord_03_schreiben");
        ok("Der Cursor steht noch im Textfeld", ctx.computeOnClient(mc -> HandyMod.anzeige().tippt()));
        rechts();
        ok("Rechtsklick geht auch dann zur Kanalliste", warten(5, () -> hat("liste=auf")) && !ctx.computeOnClient(mc -> HandyMod.anzeige().tippt()));
        tippen("raum");
        warten(5, () -> hat("liste=zu"));
    }

    /** Alles, was kein Buchstabe ist. Unter Windows kam davon bis 0.22.0 nichts an. */
    private void loeschen() {
        tippen("t");
        warten(5, () -> ctx.computeOnClient(mc -> HandyMod.anzeige().tippt()));
        ctx.getInput().typeChars("abcdef");
        feld("Schreiben", "abcdef");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
        feld("Rücktaste löscht", "abcde");
        ok("Die Seite erkennt die Taste (" + zeile("taste=") + ")", zeile("taste=").equals("taste=Backspace/Backspace/8"));
        mitTaste(GLFW.GLFW_KEY_BACKSPACE, 0, true);
        mitTaste(GLFW.GLFW_KEY_BACKSPACE, 0, true);
        feld("Rücktaste gedrückt halten löscht weiter", "abc");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
        ctx.getInput().pressKey(GLFW.GLFW_KEY_DELETE);
        feld("Pfeil und Entf", "ab");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_HOME);
        ctx.getInput().typeChars("1");
        feld("Pos1", "1ab");
        mitTaste(GLFW.GLFW_KEY_A, GLFW.GLFW_MOD_CONTROL, false);
        mitTaste(GLFW.GLFW_KEY_C, GLFW.GLFW_MOD_CONTROL, false);
        ctx.getInput().pressKey(GLFW.GLFW_KEY_END);
        mitTaste(GLFW.GLFW_KEY_V, GLFW.GLFW_MOD_CONTROL, false);
        feld("Alles markieren, kopieren, einfügen", "1ab1ab");
        mitTaste(GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL, false);
        feld("Strg+Z", "1ab");
        ctx.getInput().typeChars(" wort");
        mitTaste(GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_MOD_CONTROL, false);
        feld("Strg+Rücktaste löscht ein Wort", "1ab ");
        mitTaste(GLFW.GLFW_KEY_A, GLFW.GLFW_MOD_CONTROL, false);
        ctx.getInput().typeChars("Ä€@\uD83D\uDE00");
        feld("Umlaute, Sonderzeichen und Emoji", "Ä€@\uD83D\uDE00");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
        feld("Ein Emoji ist mit einem Druck weg", "Ä€@");
        mitTaste(GLFW.GLFW_KEY_Q, GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT, false);
        ctx.getInput().typeChars("@");
        feld("AltGr schreibt und löst kein Kürzel aus", "Ä€@@");
        mitTaste(GLFW.GLFW_KEY_A, GLFW.GLFW_MOD_CONTROL, false);
        ctx.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
        feld("Alles löschen", "");
    }

    private void mitTaste(int taste, int mods, boolean gehalten) {
        ctx.runOnClient(mc -> HandyMod.anzeige().taste(taste, mods, gehalten)); // simulierte Tasten kennen kein Strg
        ctx.waitTick();
    }

    private void feld(String was, String soll) {
        boolean gut = warten(4, () -> zeile("feld=").equals("feld=" + soll));
        ok(was + " (" + zeile("feld=") + ")", gut);
    }

    /** Eine eingebettete Seite von einem anderen Anbieter, gebaut wie „Ich bin kein Roboter“. */
    private void fremderKasten() {
        gemeldet.clear();
        klick(imKasten(26, 36));
        ok("„Ich bin kein Roboter“ lässt sich anklicken (" + zeile("kasten ") + ")", warten(5, () -> hat("kasten haken=true")));
        ctx.waitTicks(8);
        ctx.takeScreenshot("discord_03b_kein_roboter");
        gemeldet.clear();
        klick(imKasten(26, 36));
        klick(imKasten(26, 36));
        ok("… auch mehrmals schnell nacheinander", warten(5, () -> gemeldet.stream().filter(m -> m.equals("kasten haken=true")).count() == 2));
        // Schiebe-Puzzle: anfassen, kurz warten, ziehen
        double[] p = imKasten(80, 18);
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(3);
        ctx.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(16);
        double[] q = imKasten(180, 18);
        for (int i = 1; i <= 6; i++) {
            ctx.getInput().setCursorPos(p[0] + (q[0] - p[0]) * i / 6, p[1]);
            ctx.waitTick();
        }
        ctx.waitTicks(2);
        ctx.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        boolean gezogen = warten(5, () -> hat("kasten puzzle="));
        ok("Schiebe-Puzzle lässt sich ziehen, auch nach kurzem Halten (" + zeile("kasten puzzle=") + ")",
                gezogen && zeile("kasten puzzle=").matches("kasten puzzle=pointerup (9[5-9]|10[0-5])"));
        // Textfeld darin
        klick(imKasten(150, 55));
        ok("Textfeld darin bekommt die Tastatur", warten(5, () -> ctx.computeOnClient(mc -> HandyMod.anzeige().tippt())));
        ctx.getInput().typeChars("abc");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
        ok("… Schreiben und Löschen (" + zeile("kasten innen=") + ")", warten(5, () -> zeile("kasten innen=").equals("kasten innen=ab")) && hat("kasten innen=abc"));
        rechts();
        ok("Rechtsklick führt auch von dort zurück", warten(5, () -> hat("liste=auf")) && !ctx.computeOnClient(mc -> HandyMod.anzeige().tippt()));
        tippen("raum");
        warten(5, () -> hat("liste=zu"));
    }

    /** Punkt in der eingebetteten Seite, in deren Pixeln. */
    private double[] imKasten(float x, float y) {
        ctx.waitTicks(6);
        for (String t : orte.split(" ")) {
            if (t.startsWith("kasten:")) {
                String[] p = t.substring(7).split(",");
                return css(Float.parseFloat(p[0]) - 150 + x, Float.parseFloat(p[1]) - 38 + y);
            }
        }
        throw new AssertionError("kasten ist nicht zu sehen: " + orte);
    }

    private void zurueck() {
        gemeldet.clear();
        double[] p = ort("n1");
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(3);
        ctx.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ok("Gedrückt halten öffnet das Menü der Nachricht", warten(5, () -> hat("menue=auf")));
        ctx.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        warten(4, () -> zustand().tiefe() == 2);
        ctx.waitTicks(4);
        ctx.takeScreenshot("discord_04_nachrichtenmenue");
        rechts();
        ok("Rechtsklick schließt es", warten(5, () -> hat("menue=zu")));
        warten(5, () -> zustand().tiefe() == 1);
        rechts();
        ok("Rechtsklick geht zur Kanalliste", warten(5, () -> hat("liste=auf")));
        warten(5, () -> zustand().tiefe() == 0);
        ctx.takeScreenshot("discord_05_kanalliste");
        rechts();
        ok("Danach zum Startbildschirm", warten(5, () -> !ctx.computeOnClient(mc -> WebApp.zeigt(HandyMod.anzeige(), APP))));
        oeffnen();
        ctx.waitTicks(10);
        tippen("raum");
        warten(5, () -> hat("liste=zu"));
    }

    // ---------------------------------------------------------------- Sprachkanal und Stream

    private void sprechen() {
        gemeldet.clear();
        tippen("mik");
        ok("Das Handy fragt, bevor Discord das Mikrofon bekommt", warten(5, () -> frage().contains("Mikrofon")) && !hat("mikro="));
        ctx.waitTicks(8);
        ctx.takeScreenshot("discord_06_mikrofon_frage");
        druecken("Nein");
        ok("„Nein“ gilt (" + zeile("mikro=") + ")", warten(5, () -> hat("mikro=NotAllowedError")));
        gemeldet.clear();
        tippen("mik");
        ok("… und wird gemerkt", warten(5, () -> hat("mikro=NotAllowedError")) && frage().isEmpty());
        ctx.runOnClient(mc -> WebAppDaten.get().mikrofon = null);
        gemeldet.clear();
        tippen("mik");
        warten(5, () -> frage().contains("Mikrofon"));
        druecken("Erlauben");
        ok("„Erlauben“ gibt es frei (" + zeile("mikro=") + ")", warten(10, () -> hat("mikro=ja")));
        ok("Verbindung steht, Stream läuft", warten(20, () -> hat("leitung=connected") && hat("stream=laeuft")));
        ok("Das Handy weiß, dass man spricht", warten(5, () -> zustand().sprache() && !zustand().stumm()));
        ok("Der Stream ist das Video, um das es geht", warten(5, () -> APP.video() != null && APP.video().strom() && APP.video().laeuft()));
        ctx.waitTicks(10);
        ctx.takeScreenshot("discord_07_stream_hochkant");
    }

    private void stream() {
        gemeldet.clear();
        tippen("voll");
        ok("Vollbild: Das Handy legt sich von selbst quer", warten(8, () -> lage() != null && lage()[2] > lage()[3] * 1.9));
        ctx.waitTicks(24);
        ok("Quer ist scharf (" + schaerfe() + ")", schaerfe().startsWith("genau"));
        float[] l = lage();
        maus(l[0] + l[2] / 2, l[1] + l[3] / 2);
        ctx.waitTicks(10);
        ctx.takeScreenshot("discord_08_vollbild_quer");
        gemeldet.clear();
        ctx.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ok("Gedrückt halten öffnet auch im Vollbild das Menü des Streams", warten(4, () -> hat("streammenue")));
        ctx.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        double[] k = knopfQuer(11, 0.32f);
        klick(k);
        ok("Drehknopf stellt den Stream hochkant, das Vollbild bleibt", warten(8, () -> lage() == null && !ctx.computeOnClient(mc -> QuerHandy.aktiv())) && APP.vollbild());
        ctx.waitTicks(20);
        mausAufHandy(0.5f, 0.5f);
        ctx.waitTicks(10);
        ctx.takeScreenshot("discord_09_vollbild_hochkant");
        klick(handy(11, 0.17f));
        ok("… und wieder quer", warten(8, () -> lage() != null));
        ctx.waitTicks(12);
        // Ziehen verschiebt weiterhin das ganze Handy
        float[] vor = lage();
        ziehen(gui(vor[0] + vor[2] / 2, vor[1] + vor[3] / 2), 90, 60);
        ok("Ziehen verschiebt das Handy", lage() != null && Math.abs(lage()[0] - vor[0]) > 5);
        rechts();
        ok("Rechtsklick beendet das Vollbild", warten(6, () -> hat("vollbild=false")) && warten(6, () -> !ctx.computeOnClient(mc -> QuerHandy.aktiv())));
        ctx.waitTicks(12);
        ctx.runOnClient(mc -> APP.ausrichtung(WebAppDaten.Ausrichtung.HOCHKANT));
        tippen("voll");
        warten(6, () -> APP.vollbild());
        ctx.waitTicks(20);
        ok("„Hochkant“ gewählt: Auch im Vollbild bleibt es stehen", APP.vollbild() && !ctx.computeOnClient(mc -> QuerHandy.aktiv()));
        rechts();
        warten(6, () -> !APP.vollbild());
        ctx.runOnClient(mc -> APP.ausrichtung(WebAppDaten.Ausrichtung.QUER));
        ok("„Quer“ gewählt: Auch der Chat liegt quer", warten(8, () -> lage() != null));
        ctx.waitTicks(24);
        ctx.takeScreenshot("discord_10_chat_quer");
        ok("Chat quer ist scharf (" + schaerfe() + ")", schaerfe().startsWith("genau"));
    }

    private void menue() {
        // quer: zwei Spalten
        klick(leiste());
        ctx.waitTicks(16);
        ctx.takeScreenshot("discord_11_menue_quer");
        ctx.runOnClient(mc -> APP.ausrichtung(WebAppDaten.Ausrichtung.AUTO));
        warten(8, () -> !ctx.computeOnClient(mc -> QuerHandy.aktiv()));
        ctx.waitTicks(20);
        ctx.takeScreenshot("discord_12_menue_hochkant");
        String modell = HandyMod.einstellungen().modell;
        for (String m : List.of("notch", "klassisch", "gross", "mini")) {
            ctx.runOnClient(mc -> HandyMod.einstellungen().modell = m);
            ctx.waitTicks(12);
            ctx.takeScreenshot("discord_12_menue_" + m);
        }
        ctx.runOnClient(mc -> {
            HandyMod.einstellungen().modell = "klassisch";
            APP.ausrichtung(WebAppDaten.Ausrichtung.QUER);
        });
        warten(8, () -> lage() != null);
        ctx.waitTicks(20);
        ctx.takeScreenshot("discord_12_menue_quer_klassisch");
        ctx.runOnClient(mc -> {
            HandyMod.einstellungen().modell = modell;
            APP.ausrichtung(WebAppDaten.Ausrichtung.AUTO);
        });
        warten(8, () -> !ctx.computeOnClient(mc -> QuerHandy.aktiv()));
        ctx.waitTicks(14);
        rechts();
        ctx.waitTicks(14);
    }

    // ---------------------------------------------------------------- Handy weg

    private void weggesteckt() {
        gemeldet.clear();
        tippen("mit"); // kommt in 2,5 Sekunden
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().schliessen();
            mc.setScreen(null);
        });
        ok("Stream läuft klein weiter", warten(6, () -> KleinesFenster.lage() != null));
        ctx.waitTicks(20);
        ok("Mitteilung kommt aufs Handy", warten(8, () -> Mitteilungen.alle().stream().anyMatch(m -> m.app().equals("Discord") && m.titel().equals("Neue Nachricht"))));
        String text = Mitteilungen.alle().stream().filter(m -> m.titel().equals("Neue Nachricht")).map(m -> m.text()).findFirst().orElse("");
        ok("… mit heilen Emojis", text.equals("Kommst du in den Testraum? \uD83D\uDE00"));
        ctx.waitTicks(6);
        ctx.takeScreenshot("discord_13_weggesteckt");
        ok("Verbindung bleibt, nichts wird angehalten", zustand().sprache() && !hat("leitung=closed") && !hat("leitung=disconnected") && APP.video() != null && APP.video().laeuft());
        // Mikrofon-Knopf im kleinen Fenster
        ctx.runOnClient(mc -> mc.setScreen(new BedienScreen(HandyMod.anzeige())));
        ctx.waitTicks(8);
        float[] k = KleinesFenster.lage();
        maus(k[0] + k[2] / 2, k[1] + k[3] / 2);
        ctx.waitTicks(6);
        ctx.takeScreenshot("discord_14_klein_bedienen");
        klick(gui(k[0] + k[2] / 2, k[1] + k[3] / 2));
        ok("Mikrofon aus dem kleinen Fenster stumm schalten", warten(5, () -> hat("ton=false")) && warten(4, () -> zustand().stumm()));
        ctx.waitTicks(4);
        ctx.takeScreenshot("discord_15_stumm");
        klick(gui(k[0] + k[2] / 2, k[1] + k[3] / 2));
        ok("… und wieder an", warten(5, () -> hat("ton=true")) && warten(4, () -> !zustand().stumm()));
        // schließen
        klick(gui(k[0] + k[2] - 8, k[1] + 8));
        ctx.waitTicks(10);
        ok("Kleines Fenster schließen lässt den Sprachkanal offen", KleinesFenster.lage() == null && zustand().sprache());
        ctx.runOnClient(mc -> mc.setScreen(null));
        ctx.waitTicks(8);
        ctx.takeScreenshot("discord_16_nur_sprachanzeige");
        // Mitteilung antippen
        ctx.runOnClient(mc -> Mitteilungen.alle().stream().filter(m -> m.app().equals("Discord")).findFirst().ifPresent(m -> m.aktion().run()));
        ok("Mitteilung antippen öffnet Discord und dort die Nachricht", warten(6, () -> hat("mitteilung=getippt")) && ctx.computeOnClient(mc -> WebApp.zeigt(HandyMod.anzeige(), APP)));
        // andere App: Pille oben links
        ctx.runOnClient(mc -> HandyMod.anzeige().home());
        bedienen();
        ctx.waitTicks(16);
        ctx.takeScreenshot("discord_17_pille_im_handy");
        klick(handyPunkt(30, 7));
        ok("Pille führt zurück zu Discord", warten(5, () -> ctx.computeOnClient(mc -> WebApp.zeigt(HandyMod.anzeige(), APP))));
        ctx.waitTicks(12);
    }

    // ---------------------------------------------------------------- Übertragen, Dateien, Links

    private void uebertragen() {
        gemeldet.clear();
        tippen("teil");
        ok("Übertragen fragt, was", warten(5, () -> frage().contains("übertragen")));
        ctx.waitTicks(8);
        ctx.takeScreenshot("discord_18_uebertragen");
        rechts();
        ok("Rechtsklick bricht ab", warten(5, () -> hat("teilt=NotAllowedError")) && frage().isEmpty());
        gemeldet.clear();
        tippen("teil");
        warten(5, () -> frage().contains("übertragen"));
        druecken("Nur Minecraft");
        int[] f = ctx.computeOnClient(mc -> new int[] {mc.getWindow().getScreenWidth(), mc.getWindow().getScreenHeight()});
        warten(12, () -> hat("teilt="));
        ok("Übertragen wird nur das Minecraft-Fenster (" + zeile("teilt=") + ", Fenster " + f[0] + "×" + f[1] + ")", passt(zeile("teilt="), f));
        warten(5, () -> !zustand().teilt());
        gemeldet.clear();
        tippen("kam");
        ok("Kamera fragt auch", warten(5, () -> frage().contains("Kamera")));
        druecken("Nein");
        ok("Kamera: Nein", warten(5, () -> hat("kamera=NotAllowedError")));
    }

    /** Gleiches Seitenverhältnis wie das Fenster, höchstens 1280×720. */
    private static boolean passt(String zeile, int[] f) {
        String[] t = zeile.replace("teilt=", "").split("x");
        try {
            double b = Integer.parseInt(t[0]);
            double h = Integer.parseInt(t[1]);
            return b <= 1280 && h <= 720 && Math.abs(b / h - f[0] / (double) f[1]) < 0.03;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void dateien() throws IOException {
        Path schuesse = ctx.computeOnClient(mc -> mc.gameDirectory.toPath().resolve("screenshots"));
        long bilder = ctx.computeOnClient(mc -> (long) WebAppDateien.eigeneBilder().size());
        info.accept("Discord: " + bilder + " eigene Bilder in " + schuesse);
        gemeldet.clear();
        tippen("datei");
        ok("Datei senden fragt, woher", warten(6, () -> frage().contains("senden")));
        ctx.waitTicks(8);
        ctx.takeScreenshot("discord_19_datei_frage");
        druecken("Handy-Galerie");
        ctx.waitTicks(60);
        ctx.takeScreenshot("discord_20_galerie");
        ok("Galerie zeigt eigene Bilder", bilder > 0 && frage().contains("Bild"));
        klick(handyPunkt(30, 60));
        ok("Bild kommt bei Discord an (" + zeile("datei=") + ")", warten(8, () -> hat("datei=")) && zeile("datei=").contains(".png:"));
        gemeldet.clear();
        tippen("datei");
        warten(6, () -> frage().contains("senden"));
        druecken("Abbrechen");
        ctx.waitTicks(10);
        ok("Abbrechen geht, und danach geht es wieder", !hat("datei=") && frage().isEmpty());
        tippen("lad");
        Path notiz = Path.of(System.getProperty("handymod.downloads"), "notiz.txt");
        ok("Download landet im Downloads-Ordner", warten(10, () -> Files.exists(notiz) && notiz.toFile().length() == 5));
        ok("… und das Handy sagt Bescheid", warten(5, () -> Mitteilungen.alle().stream().anyMatch(m -> m.titel().equals("notiz.txt"))));
        ctx.waitTicks(110); // Banner weg
    }

    private void links() {
        gemeldet.clear();
        tippen("pop");
        ok("„Eigenes Fenster“ steckt das Handy weg und zeigt den Stream klein", warten(6, () -> KleinesFenster.lage() != null) && !ctx.computeOnClient(mc -> HandyMod.anzeige().offen()));
        ok("Die Seite wurde dabei nicht neu geladen", !hat("seite="));
        oeffnen();
        ctx.waitTicks(10);
        gemeldet.clear();
        tippen("fremd");
        ok("Fremde Links gehen in den Browser des Handys", warten(6, () -> ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() instanceof BrowserSeite)));
        ok("Dort gibt es kein Mikrofon und keinen Bildschirm (" + zeile("fremd=") + ")", warten(25, () -> hat("fremd=")) && zeile("fremd=").equals("fremd=NotAllowedError NotAllowedError"));
        ok("… auch nicht für darin eingebettete Seiten (" + zeile("rahmen=") + ")", warten(10, () -> hat("rahmen=")) && gemeldet.stream().noneMatch(m -> m.equals("rahmen=ja")));
        ok("Discord bleibt dabei verbunden", zustand().sprache() && !hat("seite=/channels"));
        ctx.runOnClient(mc -> {
            Browser.startseite();
            HandyMod.anzeige().zurueck();
        });
        warten(5, () -> ctx.computeOnClient(mc -> WebApp.zeigt(HandyMod.anzeige(), APP)));
    }

    private void hintergrund() {
        ctx.runOnClient(mc -> HandyMod.anzeige().home());
        ctx.waitTicks(10);
        ok("Im Hintergrund bleibt der Tab offen", APP.tab() != null && zustand().sprache());
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.webapp.WebApps.beenden("app_discord"));
        ctx.waitTicks(6);
        ok("In der App-Übersicht weggewischt: wirklich beendet", APP.tab() == null && !APP.zustand().sprache());
        ctx.takeScreenshot("discord_21_beendet");
    }

    // ---------------------------------------------------------------- das echte Discord, bis zur Anmeldung

    private void echt() {
        oeffnen();
        warten(15 * 60, () -> ctx.computeOnClient(mc -> Browser.bereit()));
        ok("Echtes Discord: Anmeldeseite erscheint", warten(90, () -> zustand().pfad().startsWith("/login") && zustand().da()));
        ctx.waitTicks(160);
        ctx.takeScreenshot("discord_echt_1_anmelden");
        info.accept("Discord echt: " + zustand());
        double[] p = css(195, 205);
        klick(p);
        ok("Echtes Discord: Feld lässt sich antippen", warten(6, () -> ctx.computeOnClient(mc -> HandyMod.anzeige().tippt())));
        ctx.getInput().typeChars("test@example.com");
        ctx.waitTicks(10);
        ctx.takeScreenshot("discord_echt_2_tippen");
        klick(handy(84, 0.935f));
        ok("Echtes Discord: QR-Code in der PC-Ansicht, Handy quer", warten(20, () -> APP.pc() && lage() != null));
        ctx.waitTicks(300);
        ctx.takeScreenshot("discord_echt_3_qr");
        info.accept("Discord echt: " + zustand());
        ctx.getInput().scroll(6);
        ctx.waitTicks(40);
        ctx.takeScreenshot("discord_echt_4_qr_gross");
        ctx.runOnClient(mc -> APP.drehen());
        ok("Echtes Discord: zurück hochkant in der Handy-Ansicht", warten(20, () -> !APP.pc() && lage() == null));
        ctx.waitTicks(200);
        ctx.takeScreenshot("discord_echt_5_wieder_hochkant");
        ctx.runOnClient(mc -> APP.schliessen());
    }

    // ---------------------------------------------------------------- Bedienung

    private WebAppTab.Zustand zustand() {
        return APP.zustand();
    }

    private String frage() {
        return ctx.computeOnClient(mc -> APP.frage() == null ? "" : APP.frage().titel());
    }

    /** Klickt mit der echten Maus auf einen Knopf der Rückfrage. */
    private void druecken(String text) {
        double[] p = ctx.computeOnClient(mc -> {
            int i = 0;
            while (!APP.frage().knoepfe().get(i).text().equals(text)) {
                i++;
            }
            float[] m = APP.frage().knopfMitte(i);
            return umrechnen(m[0], m[1]);
        });
        klick(p);
        ctx.waitTicks(4);
    }

    private void oeffnen() {
        ctx.runOnClient(mc -> {
            HandyAnzeige h = HandyMod.anzeige();
            if (!h.offen()) {
                h.umschalten();
            }
            h.home();
            HandyIntegration.oeffnen(APP.neueSeite());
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

    /** Handy-Einheiten → Fenster-Pixel. Nur auf dem Spiel-Thread. */
    private static double[] umrechnen(float hx, float hy) {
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

    private double[] css(float x, float y) {
        return ctx.computeOnClient(mc -> {
            var f = ((WebAppSeite) HandyMod.anzeige().aktuelle()).flaeche();
            return umrechnen(f.hx(x), f.hy(y));
        });
    }

    /** Mitte eines Elements der Testseite. */
    private double[] ort(String id) {
        ctx.waitTicks(6);
        for (String t : orte.split(" ")) {
            if (t.startsWith(id + ":")) {
                String[] p = t.substring(id.length() + 1).split(",");
                return css(Float.parseFloat(p[0]), Float.parseFloat(p[1]));
            }
        }
        throw new AssertionError(id + " ist nicht zu sehen: " + orte);
    }

    private void tippen(String id) {
        klick(ort(id));
    }

    /** Bildschirm des hochkanten Handys (Modell mit Insel): x in Einheiten vom linken Rand, y als Anteil der Höhe. */
    private double[] handy(float x, float anteil) {
        return ctx.computeOnClient(mc -> umrechnen(6 + x, 6 + 378 * anteil));
    }

    private double[] handyPunkt(float x, float y) {
        return ctx.computeOnClient(mc -> umrechnen(6 + x, 6 + y));
    }

    private double[] knopfQuer(float x, float anteil) {
        return ctx.computeOnClient(mc -> umrechnen(6 + x, 6 + 168 * anteil));
    }

    /** Die drei Punkte in der Leiste unten. */
    private double[] leiste() {
        return ctx.computeOnClient(mc -> QuerHandy.lage() != null ? umrechnen(6 + 378 / 3f - 16, 6 + 168 - 5) : umrechnen(6 + 168 / 3f - 16, 6 + 378 - 5));
    }

    private void mausAufHandy(float x, float y) {
        double[] p = ctx.computeOnClient(mc -> umrechnen(6 + 168 * x, 6 + 378 * y));
        ctx.getInput().setCursorPos(p[0], p[1]);
    }

    private double[] gui(float x, float y) {
        return ctx.computeOnClient(mc -> new double[] {x * mc.getWindow().getGuiScale(), y * mc.getWindow().getGuiScale()});
    }

    private void maus(float x, float y) {
        double[] p = gui(x, y);
        ctx.getInput().setCursorPos(p[0], p[1]);
    }

    private void klick(double[] p) {
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(3);
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    private void rechts() {
        ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        ctx.waitTicks(4);
    }

    private void ziehen(double[] p, double dx, double dy) {
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(3);
        ctx.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTick();
        for (int i = 1; i <= 6; i++) {
            ctx.getInput().setCursorPos(p[0] + dx * i / 6, p[1] + dy * i / 6);
            ctx.waitTick();
        }
        ctx.waitTicks(2);
        ctx.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    private float[] lage() {
        return ctx.computeOnClient(mc -> QuerHandy.lage());
    }

    private String schaerfe() {
        return ctx.computeOnClient(mc -> {
            var v = APP.tab().browser.getTextureView();
            var f = ((WebAppSeite) HandyMod.anzeige().aktuelle()).flaeche();
            double b = umrechnen(f.hx(APP.tab().breite()), 0)[0] - umrechnen(f.hx(0), 0)[0];
            double h = umrechnen(0, f.hy(APP.tab().hoehe()))[1] - umrechnen(0, f.hy(0))[1];
            boolean gut = Math.abs(v.getWidth(0) - b) <= 3 && Math.abs(v.getHeight(0) - h) <= 3;
            return String.format(Locale.ROOT, "%s %d×%d auf %.0f×%.0f", gut ? "genau" : "ungenau", v.getWidth(0), v.getHeight(0), b, h);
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

    private boolean hat(String anfang) {
        return gemeldet.stream().anyMatch(m -> m.startsWith(anfang));
    }

    private String zeile(String anfang) {
        return gemeldet.stream().filter(m -> m.startsWith(anfang)).reduce((a, b) -> b).orElse("nichts gemeldet");
    }

    private void antworten(HttpExchange ex) throws IOException {
        try {
            String pfad = ex.getRequestURI().getPath();
            String typ = "text/html; charset=utf-8";
            String text;
            if (pfad.equals("/melde")) {
                String m = URLDecoder.decode(ex.getRequestURI().getRawQuery(), StandardCharsets.UTF_8);
                if (m.startsWith("orte=")) {
                    orte = m.substring(5);
                } else {
                    gemeldet.add(m);
                }
                typ = "text/plain";
                text = "ok";
            } else if (pfad.equals("/fremd")) {
                text = "<title>Fremde Seite</title><h1>Fremde Seite</h1><script>var M=navigator.mediaDevices,n=function(e){return e.name;},j=function(){return 'ja';};"
                        + "Promise.all([M.getUserMedia({audio:true}).then(j,n),M.getDisplayMedia({video:true}).then(j,n)]).then(function(a){fetch('/melde?fremd='+a.join('%20'));});</script>"
                        + "<iframe allow='microphone; display-capture' src='http://127.0.0.1:" + port + "/rahmen'></iframe>";
            } else if (pfad.equals("/rahmen")) { // andere Adresse als die Seite drumherum, läuft darum in einem eigenen Prozess
                text = "<script>setTimeout(function(){navigator.mediaDevices.getUserMedia({audio:true}).then(function(){return 'ja';},function(e){return e.name;})"
                        + ".then(function(a){fetch('/melde?rahmen='+a);});},300);</script>";
            } else {
                try (InputStream ein = DiscordClientTest.class.getResourceAsStream("/webapp-nachbau/" + (pfad.equals("/kasten") ? "kasten" : "chat") + ".html")) {
                    text = new String(ein.readAllBytes(), StandardCharsets.UTF_8).replace("__PORT__", String.valueOf(port));
                }
            }
            byte[] b = text.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", typ);
            ex.sendResponseHeaders(200, b.length);
            ex.getResponseBody().write(b);
        } finally {
            ex.close();
        }
    }
}
