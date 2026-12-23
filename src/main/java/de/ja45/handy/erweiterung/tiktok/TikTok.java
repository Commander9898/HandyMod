package de.ja45.handy.erweiterung.tiktok;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.Ffmpeg;
import de.ja45.handy.erweiterung.browser.VideoUmwandler;

/**
 * Die TikTok-App: ein eigener Chromium-Tab mit TikToks Webseite im Handyformat. Angemeldet wird man auf TikToks eigener
 * Seite; die Anmeldung speichert Chromium wie jeder Browser auf dem eigenen PC. Die HandyMod sieht kein Passwort und
 * schickt nichts davon irgendwohin.
 */
public final class TikTok {
    public static final String APP_ID = "tiktok";
    public static final String SYMBOL = "app_tiktok";
    /** So lange bleibt die App im Hintergrund offen (pausiert), danach wird der Tab geschlossen. */
    private static final int BEHALTEN = 10 * 60 * 20;
    private static final int VORRAT = 60 * 20;
    /** Erst nach so vielen Ticks ohne Bild gilt die App als verlassen. Bei Rucklern holt das Spiel bis zu 10 Ticks am Stück nach. */
    private static final int VERLASSEN = 14;

    private static Browser.Tab tab;
    private static TikTokTab seite;
    /** Ticks seit dem letzten Zeichnen. */
    private static int ohneBild;
    private static long seit;
    private static boolean sichtbar;
    private static boolean vorratWeg;

    private TikTok() {
    }

    /** Beim Öffnen der App: alles gleichzeitig vorbereiten, was TikTok braucht (beim ersten Mal wird geladen). */
    static void vorbereiten() {
        if (Browser.verfuegbar()) {
            Browser.stand();
            Ffmpeg.holen();
        }
    }

    /** Der Tab in der gewünschten Größe, oder null, solange Chromium noch startet. */
    static Browser.Tab holen(int breite, int hoehe) {
        ohneBild = 0;
        if (tab != null && tab.abgestuerzt()) {
            HandyErweiterung.LOG.warn("[HandyErweiterung] TikTok-Tab wird neu geöffnet");
            schliessen();
        }
        if (tab == null) {
            tab = Browser.tabErzeugen("about:blank", breite, hoehe);
            if (tab == null) {
                return null;
            }
            seit = System.currentTimeMillis();
            sichtbar = true;
            vorratWeg = false;
            TikTokTab s = new TikTokTab(tab.browser.getCefBrowser());
            seite = s;
            String url = TikTokTab.basis() + "/foryou?lang=" + Browser.sprache();
            Thread t = new Thread(() -> s.starten(url), "HandyMod-TikTok");
            t.setDaemon(true);
            t.start();
        } else {
            Browser.tabGroesse(tab, breite, hoehe);
        }
        return tab;
    }

    static Browser.Tab tab() {
        return tab;
    }

    static TikTokTab seite() {
        return seite;
    }

    /** Wie lange der Tab schon offen ist (für „lädt noch“). */
    static long offenSeit() {
        return tab == null ? 0 : System.currentTimeMillis() - seit;
    }

    static void neuLaden() {
        schliessen();
    }

    /** Läuft gerade ein Video mit Ton? */
    public static boolean hoerbar() {
        return tab != null && sichtbar && seite.zustand().ton();
    }

    /** Läuft jeden Tick: pausiert, sobald man die App verlässt oder das Handy einsteckt. */
    public static void tick() {
        if (tab == null) {
            return;
        }
        boolean da = ++ohneBild < VERLASSEN;
        if (da != sichtbar) {
            sichtbar = da;
            seite.pause(!da);
            tab.browser.getCefBrowser().setWindowVisibility(da); // unsichtbar zeichnet Chromium nicht
            vorratWeg = false;
        }
        if (!da && !vorratWeg && ohneBild > VORRAT) {
            vorratWeg = true;
            VideoUmwandler.vorratVerwerfen(false);
        }
        if (ohneBild > BEHALTEN) {
            schliessen();
        }
    }

    /** Tab schließen, auch wenn die App in der App-Übersicht weggewischt wird. */
    public static void schliessen() {
        if (tab != null) {
            seite.beenden();
            Browser.tabSchliessen(tab);
            tab = null;
            seite = null;
            VideoUmwandler.vorratVerwerfen(true);
        }
    }
}
