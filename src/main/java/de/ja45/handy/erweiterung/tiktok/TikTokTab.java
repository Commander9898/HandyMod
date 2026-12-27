package de.ja45.handy.erweiterung.tiktok;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.SeitenLeitung;
import de.ja45.handy.erweiterung.browser.VideoUmwandler;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.cef.browser.CefBrowser;

/**
 * TikToks Webseite in einem Chromium-Tab: setzt das Handy-Aussehen ein, merkt sich, was die Seite meldet, schickt Befehle
 * und lässt die nächsten Videos vorbereiten. Kennt weder Minecraft noch das Handy.
 */
final class TikTokTab {
    /** Nur für Tests änderbar: eine nachgebaute Seite statt TikTok. */
    static String basis() {
        return System.getProperty("handymod.tiktok.adresse", "https://www.tiktok.com");
    }
    /** So viele Videos nach dem aktuellen liegen bereit. TikTok fordert das nächste selbst schon an. */
    private static final int VORAUS = 3;

    /** Was die Seite zuletzt gemeldet hat. */
    record Zustand(String art, String bereich, boolean video, boolean tippt, boolean gast, boolean da, boolean dialog, boolean ton, boolean suche) {
        static final Zustand LEER = new Zustand("liste", "", false, false, false, false, false, false, false);
    }

    final VideoListe videos = new VideoListe();
    private final CefBrowser browser;
    final SeitenLeitung leitung;
    private volatile Zustand zustand = Zustand.LEER;
    private volatile boolean verbunden;
    /** Soll gerade nichts spielen (App verlassen, Handy weg oder im Voraus geladen)? */
    private boolean pausiert;
    private boolean ersteSeite = true;
    private volatile String fremd;

    TikTokTab(CefBrowser browser) {
        this.browser = browser;
        this.leitung = new SeitenLeitung(browser, this::nachricht, TikTokTab::videoliste, this::antwort);
    }

    /** Verbindet den Tab und öffnet die Adresse. Dauert einen Moment, nicht auf dem Spiel-Thread aufrufen. */
    void starten(String url) {
        VideoUmwandler.beobachter(this::angefordert);
        verbunden = leitung.verbinden(SeitenLeitung.sperre("") + skript(), List.of(DUNKEL));
        synchronized (this) {
            Browser.Tab.bildrate(browser, !pausiert);
        }
        browser.loadURL(url);
    }

    /** Dunkle Ansicht wie in der App: Uhr und Akku des Handys sind weiß und wären auf hellen Seiten nicht zu lesen. */
    private static final SeitenLeitung.Befehl DUNKEL = new SeitenLeitung.Befehl("Emulation.setEmulatedMedia",
            JsonParser.parseString("{\"features\":[{\"name\":\"prefers-color-scheme\",\"value\":\"dark\"}]}").getAsJsonObject());

    void beenden() {
        leitung.trennen();
    }

    boolean verbunden() {
        return verbunden;
    }

    Zustand zustand() {
        return zustand;
    }

    // ------------------------------------------------------------------ Seite → App

    private void nachricht(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        switch (text(o, "t")) {
            case "start" -> {
                zustand = Zustand.LEER;
                if (ersteSeite) {
                    ersteSeite = false;
                    leitung.befehl("Page.resetNavigationHistory", new JsonObject()); // „Zurück“ soll nicht auf die leere Seite davor führen
                }
                synchronized (this) {
                    if (pausiert) {
                        ruf("pause()"); // neue Seite, weiß davon noch nichts
                    }
                }
                // Den Anfang des Feeds merkt sich TikTok vom letzten Mal – der ist da, bevor die Seite geladen ist
                leitung.auswerten("/^\\/(foryou)?$/.test(location.pathname)&&localStorage.getItem('fyp-feed-cache')||''")
                        .thenAcceptAsync(this::antwort);
            }
            case "daten" -> leitung.auswerten("(document.getElementById('__UNIVERSAL_DATA_FOR_REHYDRATION__')||{}).textContent||''")
                    .thenAcceptAsync(this::antwort);
            case "zustand" -> {
                boolean vorherGast = zustand.gast();
                zustand = new Zustand(text(o, "art"), text(o, "bereich"), ja(o, "video"), ja(o, "tippt"), ja(o, "gast"), ja(o, "da"), ja(o, "dialog"),
                        ja(o, "ton"), ja(o, "suche"));
                if (vorherGast && !zustand.gast() && zustand.da()) {
                    sichern(); // gerade angemeldet
                }
                synchronized (this) {
                    // Beim Wechsel der Seite geht ein Befehl manchmal noch an die alte
                    if (ja(o, "angehalten") != pausiert) {
                        ruf(pausiert ? "pause()" : "spiel()");
                    }
                }
            }
            case "extern" -> {
                String url = text(o, "url");
                if (url.startsWith("https://") || url.startsWith("http://")) {
                    fremd = url;
                }
            }
            case "spulen" -> VideoUmwandler.eilig(text(o, "src"));
            case "haengt" -> {
                HandyErweiterung.LOG.warn("[HandyErweiterung] TikTok: Der Ton läuft, das Bild steht: {}", json);
                if (!text(o, "stufe").equals("1")) {
                    VideoUmwandler.verwerfen(text(o, "src"));
                }
            }
            default -> {
                // unbekannt
            }
        }
    }

    /** Ein angetippter Link, der nicht zu TikTok gehört – einmal abzuholen, oder null. */
    String fremdeAdresse() {
        String f = fremd;
        fremd = null;
        return f;
    }

    private static boolean videoliste(String url) {
        return url.startsWith(basis() + "/api/") && (url.contains("item_list") || url.contains("/search/") || url.contains("/item/"));
    }

    private void antwort(String json) {
        List<VideoListe.Video> l = VideoListe.lesen(json);
        if (l.isEmpty()) {
            return;
        }
        boolean erste = videos.anzahl() == 0;
        videos.dazu(l);
        HandyErweiterung.LOG.debug("[HandyErweiterung] TikTok: {} Videos in der Liste ({} neu gelesen)", videos.anzahl(), l.size());
        if (erste) {
            vorbereiten(videos.erste(2)); // noch bevor die Seite sie anfordert
        }
    }

    private void angefordert(String url) {
        synchronized (this) {
            if (pausiert) {
                return;
            }
        }
        vorbereiten(videos.nach(url, VORAUS));
    }

    private static void vorbereiten(List<VideoListe.Video> l) {
        l.forEach(v -> VideoUmwandler.vorbereiten(basis(), v.url(), v.adressen(), v.bitrate()));
    }

    // ------------------------------------------------------------------ App → Seite

    /** @param richtung 1 = nächstes Video, -1 = vorheriges */
    void weiter(int richtung) {
        ruf("weiter(" + richtung + ")");
    }

    void gefaellt() {
        ruf("gefaellt()");
    }

    void pausieren() {
        ruf("pausieren()");
    }

    void gehe(String ziel) {
        ruf("gehe('" + ziel + "')");
    }

    synchronized void pause(boolean an) {
        if (pausiert != an) {
            pausiert = an;
            ruf(an ? "pause()" : "spiel()");
            Browser.Tab.bildrate(browser, !an);
            if (an) {
                sichern();
            }
        }
    }

    /** Cookies sofort auf die Platte schreiben, damit die Anmeldung auch einen Absturz übersteht. */
    private static void sichern() {
        try {
            org.cef.network.CefCookieManager.getGlobalManager().flushStore(null);
        } catch (RuntimeException | LinkageError e) {
            // dann beim Beenden
        }
    }

    private void ruf(String befehl) {
        browser.executeJavaScript("window.__handyTikTok&&window.__handyTikTok." + befehl, "handymod", 0);
    }

    // ------------------------------------------------------------------ Skript

    static String skript() {
        String host = java.net.URI.create(basis()).getAuthority();
        return "if(window.top===window){window.__handyHost=" + new JsonPrimitive(host) + ";window.__handyCss=" + new JsonPrimitive(datei("app.css")) + ";}\n"
                + datei("app.js");
    }

    private static String datei(String name) {
        try (InputStream ein = TikTokTab.class.getResourceAsStream("/assets/handymod_erweiterung/tiktok/" + name)) {
            return ein == null ? "" : new String(ein.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private static String text(JsonObject o, String feld) {
        return o.get(feld) instanceof JsonPrimitive p ? p.getAsString() : "";
    }

    private static boolean ja(JsonObject o, String feld) {
        return o.get(feld) instanceof JsonPrimitive p && p.isBoolean() && p.getAsBoolean();
    }
}
