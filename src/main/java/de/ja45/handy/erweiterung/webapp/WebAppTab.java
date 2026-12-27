package de.ja45.handy.erweiterung.webapp;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.SeitenLeitung;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.cef.browser.CefBrowser;

/**
 * Die Webseite einer App in ihrem Chromium-Tab: Handy-Ansicht mit echten Berührungen, Umwandlung von Livestreams,
 * und was die Seite meldet. Kennt weder Minecraft noch das Handy.
 */
final class WebAppTab {
    /**
     * Das Video, um das es gerade geht.
     *
     * @param ort   wo das Bild auf der Seite liegt, ohne schwarze Ränder: x, y, Breite, Höhe in Seiten-Pixeln
     * @param strom kommt live von einem anderen Menschen (Stream oder Kamera in Discord), keine Datei
     */
    record Video(boolean laeuft, boolean stumm, boolean zuEnde, boolean wartet, int b, int h, float[] ort, boolean live, boolean strom) {
        boolean hochkant() {
            return b > 0 && h > b;
        }

        boolean hoerbar() {
            return laeuft && !stumm;
        }
    }

    /**
     * Was die Seite zuletzt gemeldet hat.
     *
     * @param regler Leisten zum Ziehen (Fortschritt, Lautstärke), nur im Vollbild
     * @param video  oder null
     * @param sprache mit einem Sprachkanal verbunden (nur Discord, ebenso die nächsten)
     * @param stumm   eigenes Mikrofon aus
     * @param teilt   überträgt gerade den Bildschirm
     * @param rahmen  wo eingebettete Seiten anderer Anbieter liegen, z. B. „Ich bin kein Roboter“
     * @param fremdes die Tastatur gehört gerade einer davon
     * @param tiefe   was „Zurück“ noch schließen kann: 2 = Menü oder Fenster, 1 = Chat (dahinter liegt die Kanalliste), 0 = nichts
     */
    record Zustand(String pfad, boolean daheim, boolean tippt, boolean da, List<float[]> regler, Video video, boolean sprache, boolean stumm,
            boolean teilt, int tiefe, List<float[]> rahmen, boolean fremdes) {
        static final Zustand LEER = new Zustand("", true, false, false, List.of(), null, false, true, false, 0, List.of(), false);

        boolean imRahmen(float x, float y) {
            return rahmen.stream().anyMatch(r -> x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]);
        }
    }

    private final WebApp app;
    private final CefBrowser browser;
    private final SeitenLeitung leitung;
    private volatile Zustand zustand = Zustand.LEER;
    private volatile boolean verbunden;
    private volatile String fremd;
    private volatile float laut;
    private volatile boolean ersteSeite = true;
    /** Seit wann auf eine Seite gewartet wird. */
    private volatile long leerSeit = System.currentTimeMillis();
    // Von welcher Seite die letzte Nachricht kam und ihre Nummer: ältere kommen manchmal später an
    private long seitenId;
    private int nummer;

    WebAppTab(WebApp app, CefBrowser browser, float laut) {
        this.app = app;
        this.browser = browser;
        this.laut = laut;
        this.leitung = new SeitenLeitung(browser, this::nachricht, null, null);
    }

    /** Verbindet den Tab und öffnet die Adresse. Dauert einen Moment, nicht auf dem Spiel-Thread aufrufen. */
    void starten(String url, boolean pc) {
        verbunden = leitung.verbinden(skript(app, laut), ansicht(app, pc));
        Browser.Tab.bildrate(browser, true);
        browser.loadURL(url);
    }

    void beenden() {
        leitung.trennen();
    }

    /** false, wenn Chromium die Leitung verweigert hat: Dann geht nur die Maus, keine Berührungen. */
    boolean verbunden() {
        return verbunden;
    }

    Zustand zustand() {
        return zustand;
    }

    /** Millisekunden, die schon keine Seite zu sehen ist; 0, wenn eine da ist. */
    long wartet() {
        return zustand.da() ? 0 : System.currentTimeMillis() - leerSeit;
    }

    /** Ein angetippter Link, der nicht zu dieser Seite gehört – einmal abzuholen, oder null. */
    String fremdeAdresse() {
        String f = fremd;
        fremd = null;
        return f;
    }

    // ------------------------------------------------------------------ Seite → App

    private synchronized void nachricht(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        long id = o.get("id") instanceof JsonPrimitive p && p.isNumber() ? p.getAsLong() : 0;
        if (id < seitenId && seitenId - id < 30_000) {
            return; // noch von der Seite davor (viel älter heißt: die Uhr wurde gestellt)
        }
        if (id != seitenId) {
            seitenId = id;
            nummer = 0;
            neueSeite();
        }
        int nr = ganz(o, "nr");
        boolean neuer = nr > nummer;
        nummer = Math.max(nummer, nr);
        switch (text(o, "t")) {
            case "zustand" -> {
                if (neuer) {
                    zustand = lesen(o);
                }
            }
            case "extern" -> {
                String url = text(o, "url");
                if (url.startsWith("https://") || url.startsWith("http://")) {
                    fremd = url;
                }
            }
            default -> {
                if (app.chat) {
                    ChatNachrichten.annehmen(app, this, text(o, "t"), o);
                }
            }
        }
    }

    private void neueSeite() {
        zustand = Zustand.LEER;
        if (app.chat) {
            net.minecraft.client.Minecraft.getInstance().execute(() -> app.frage(null)); // die alte Seite wartet nicht mehr auf Antwort
        }
        leerSeit = System.currentTimeMillis();
        if (ersteSeite) {
            ersteSeite = false;
            leitung.befehl("Page.resetNavigationHistory", new JsonObject()); // „Zurück“ soll nicht auf die leere Seite davor führen
        }
        laut(laut); // das Skript kennt noch die Lautstärke vom Start
        sichern(); // vielleicht gerade angemeldet
    }

    static Zustand lesen(JsonObject o) {
        Video v = null;
        if (o.get("v") instanceof JsonObject j) {
            float[] r = zahlen(j.get("r"));
            v = new Video(ja(j, "l"), ja(j, "s"), ja(j, "e"), ja(j, "w"), ganz(j, "b"), ganz(j, "h"), r.length == 4 ? r : new float[4], ja(j, "live"), ja(j, "strom"));
        }
        return new Zustand(text(o, "pfad"), ja(o, "daheim"), ja(o, "tippt"), ja(o, "da"), flaechen(o.get("regler")), v, ja(o, "sprache"), !o.has("stumm") || ja(o, "stumm"),
                ja(o, "teilt"), ganz(o, "tiefe"), flaechen(o.get("rahmen")), ja(o, "fremdes"));
    }

    private static List<float[]> flaechen(JsonElement e) {
        List<float[]> l = new ArrayList<>();
        if (e instanceof JsonArray a) {
            for (JsonElement f : a) {
                float[] r = zahlen(f);
                if (r.length == 4) {
                    l.add(r);
                }
            }
        }
        return List.copyOf(l);
    }

    // ------------------------------------------------------------------ App → Seite

    void laut(float v) {
        laut = v;
        ruf(String.format(Locale.ROOT, "laut(%.3f)", v));
    }

    void pause() {
        ruf("pause()");
    }

    void weiter() {
        ruf("weiter()");
    }

    void umschalten() {
        ruf("umschalten()");
    }

    void spulen(int sekunden) {
        ruf("spulen(" + sekunden + ")");
    }

    void vollbildAus() {
        ruf("vollbildAus()");
    }

    void insBild() {
        ruf("insBild()");
    }

    void zurueck() {
        ruf("zurueck()");
    }

    /** Antwort auf eine Rückfrage der Seite. @param a true, false oder das Fenster, das übertragen werden soll */
    void antwort(int frage, Object a) {
        ruf("antwort(" + frage + "," + new Gson().toJson(a) + ")");
    }

    /** Die Mitteilung wurde angetippt: Discord springt zur Nachricht. */
    void mitteilung(int nummer) {
        ruf("mitteilung(" + nummer + ")");
    }

    /** Taste direkt an die Seite, auch wenn sie gerade nicht zu sehen ist. @param mods 2 = Strg, 8 = Umschalt */
    void taste(String code, String key, int nummer, int mods) {
        for (String art : new String[] {"rawKeyDown", "keyUp"}) {
            JsonObject o = new JsonObject();
            o.addProperty("type", art);
            o.addProperty("modifiers", mods);
            o.addProperty("windowsVirtualKeyCode", nummer);
            o.addProperty("code", code);
            o.addProperty("key", key);
            leitung.befehl("Input.dispatchKeyEvent", o);
        }
    }

    private void ruf(String befehl) {
        browser.executeJavaScript("window.__handyApp&&window.__handyApp." + befehl, "handymod", 0);
    }

    /** Ist die Maus auf der Seite ein Finger? Beim Ausschalten bricht Chromium eine laufende Berührung ab. */
    void beruehrungen(boolean an) {
        SeitenLeitung.Befehl b = beruehrung(an);
        leitung.befehl(b.name(), b.werte());
    }

    private static SeitenLeitung.Befehl beruehrung(boolean an) {
        JsonObject o = new JsonObject();
        o.addProperty("enabled", an);
        o.addProperty("configuration", "mobile");
        return new SeitenLeitung.Befehl("Emulation.setEmitTouchEventsForMouse", o);
    }

    /** Wechselt zwischen Handy- und PC-Ansicht und öffnet dann die Adresse. */
    void ansichtWechseln(boolean pc, String url) {
        var fertig = ansicht(app, pc).stream().map(b -> leitung.befehl(b.name(), b.werte())).toArray(java.util.concurrent.CompletableFuture[]::new);
        java.util.concurrent.CompletableFuture.allOf(fertig).orTimeout(3, java.util.concurrent.TimeUnit.SECONDS).whenComplete((r, t) -> browser.loadURL(url));
    }

    /** Cookies sofort auf die Platte schreiben, damit die Anmeldung auch einen Absturz übersteht. */
    static void sichern() {
        try {
            org.cef.network.CefCookieManager.getGlobalManager().flushStore(null);
        } catch (RuntimeException | LinkageError e) {
            // dann beim Beenden
        }
    }

    // ------------------------------------------------------------------ Handy-Ansicht

    /**
     * Dieselben Schalter wie die Geräteansicht in Chrome: Die Seite hält das Fenster für ein Handy mit Touchscreen. Dass es
     * die HandyMod ist, steht dabei.
     * <p>
     * Discord schaltet Sprachkanäle und Streams in Handy-Browsern ab. Als Tablet („ohne Mobile“) zeigt es dieselbe schmale Ansicht mit
     * allem. Und als PC braucht es den Namen Chrome: Chromium nennt sich hier nur „MCEF“, was Discord für ein altes Safari hält.
     */
    static List<SeitenLeitung.Befehl> ansicht(WebApp app, boolean pc) {
        String sprache = Browser.sprache();
        JsonObject ua = new JsonObject();
        if (pc && !app.chat) {
            ua.addProperty("userAgent", ""); // leer = so, wie Chromium sich selbst nennt
        } else {
            int v = chromium();
            boolean windows = System.getProperty("os.name", "").startsWith("Windows");
            ua.addProperty("userAgent", "Mozilla/5.0 (" + (!pc ? "Linux; Android 10; K" : windows ? "Windows NT 10.0; Win64; x64" : "X11; Linux x86_64")
                    + ") AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + v + ".0.0.0 " + (app.chat ? "" : "Mobile ") + "Safari/537.36 HandyMod/" + version());
            ua.addProperty("acceptLanguage", sprache + "," + sprache.split("-")[0] + ";q=0.9,en;q=0.8");
            ua.addProperty("platform", !pc ? "Linux armv81" : windows ? "Win32" : "Linux x86_64");
            JsonObject m = new Gson().toJsonTree(Map.of("platform", !pc ? "Android" : windows ? "Windows" : "Linux", "platformVersion", pc ? "" : "10",
                    "architecture", "", "model", pc ? "" : "K", "mobile", !app.chat)).getAsJsonObject();
            JsonArray marken = new JsonArray();
            JsonObject c = new JsonObject();
            c.addProperty("brand", "Chromium");
            c.addProperty("version", String.valueOf(v));
            marken.add(c);
            m.add("brands", marken);
            ua.add("userAgentMetadata", m);
        }
        JsonObject touch = new JsonObject();
        touch.addProperty("enabled", !pc);
        if (!pc) {
            touch.addProperty("maxTouchPoints", 5);
        }
        JsonObject dunkel = JsonParser.parseString("{\"features\":[{\"name\":\"prefers-color-scheme\",\"value\":\"dark\"}]}").getAsJsonObject();
        return List.of(new SeitenLeitung.Befehl("Emulation.setUserAgentOverride", ua),
                new SeitenLeitung.Befehl("Emulation.setTouchEmulationEnabled", touch),
                beruehrung(!pc),
                new SeitenLeitung.Befehl("Emulation.setEmulatedMedia", dunkel));
    }

    private static int chromium() {
        try {
            return org.cef.CefApp.getInstance().getVersion().CHROME_VERSION_MAJOR;
        } catch (RuntimeException | LinkageError e) {
            return 146;
        }
    }

    private static String version() {
        try {
            return HandyErweiterung.version();
        } catch (RuntimeException | LinkageError e) {
            return "dev";
        }
    }

    // ------------------------------------------------------------------ Skript

    static String skript(WebApp app, float laut) {
        JsonObject e = new JsonObject();
        JsonArray hosts = new JsonArray();
        app.hosts.forEach(hosts::add);
        e.add("hosts", hosts);
        e.addProperty("probe", app.nachbau());
        e.addProperty("css", app.css);
        e.addProperty("laut", laut);
        String s = SeitenLeitung.datei("/assets/handymod_erweiterung/webapp/webapp.js").replace("__HANDY_APP__", e.toString());
        if (!app.zusatz.isEmpty()) {
            s = "(function(){" + SeitenLeitung.datei("/assets/handymod_erweiterung/webapp/" + app.zusatz) + "\n" + s + "})();";
        }
        return SeitenLeitung.sperre(app.aufnahmeHost()) + SeitenLeitung.mediensource() + "\n" + s;
    }

    private static String text(JsonObject o, String feld) {
        return o.get(feld) instanceof JsonPrimitive p ? p.getAsString() : "";
    }

    private static boolean ja(JsonObject o, String feld) {
        return o.get(feld) instanceof JsonPrimitive p && p.isBoolean() && p.getAsBoolean();
    }

    private static int ganz(JsonObject o, String feld) {
        return o.get(feld) instanceof JsonPrimitive p && p.isNumber() ? p.getAsInt() : 0;
    }

    private static float[] zahlen(JsonElement e) {
        if (!(e instanceof JsonArray a)) {
            return new float[0];
        }
        float[] r = new float[a.size()];
        for (int i = 0; i < r.length; i++) {
            r[i] = a.get(i) instanceof JsonPrimitive p && p.isNumber() ? p.getAsFloat() : 0;
        }
        return r;
    }
}
