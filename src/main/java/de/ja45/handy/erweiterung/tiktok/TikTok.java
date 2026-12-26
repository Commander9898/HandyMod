package de.ja45.handy.erweiterung.tiktok;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.Ffmpeg;
import de.ja45.handy.erweiterung.browser.TabGroesse;
import de.ja45.handy.erweiterung.browser.VideoUmwandler;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;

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
    /** Wer TikTok so lange nicht geöffnet hat, für den wird es nicht im Voraus geladen. */
    private static final long VORAB_MS = 7 * 24 * 3_600_000L;
    private static final int MAX_VERGEBLICH = 2;

    private static Browser.Tab tab;
    private static TikTokTab seite;
    private static final TabGroesse GROESSE = new TabGroesse();
    /** Im Voraus geladen und noch nicht geöffnet? */
    private static boolean vorab;
    /** So oft nacheinander wurde umsonst im Voraus geladen. */
    private static int vergeblich;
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

    /**
     * Der Tab, passend zur Fläche auf dem Handy, oder null, solange Chromium noch startet.
     *
     * @param css Breite der Seite in Seiten-Pixeln
     * @param bh  Höhe der Fläche in Handy-Einheiten
     */
    static Browser.Tab holen(Zeichner z, int css, int bh) {
        ohneBild = 0;
        vorab = false;
        vergeblich = 0;
        benutzt();
        if (tab != null && tab.abgestuerzt()) {
            HandyErweiterung.LOG.warn("[HandyErweiterung] TikTok-Tab wird neu geöffnet");
            zu();
        }
        int cssH = Math.max(1, Math.round(css * bh / (float) z.b));
        if (tab == null && !oeffnen(css, cssH, true)) {
            return null;
        }
        GROESSE.setzen(tab, css, cssH, TabGroesse.skala(z, z.b, css));
        return tab;
    }

    private static boolean oeffnen(int css, int cssH, boolean zeigen) {
        tab = Browser.tabErzeugen("about:blank", css, cssH);
        if (tab == null) {
            return false;
        }
        seit = System.currentTimeMillis();
        sichtbar = zeigen;
        vorratWeg = false;
        TikTokTab s = new TikTokTab(tab.browser.getCefBrowser());
        s.pause(!zeigen);
        seite = s;
        String url = TikTokTab.basis() + "/foryou?lang=" + Browser.sprache();
        Thread t = new Thread(() -> s.starten(url), "HandyMod-TikTok");
        t.setDaemon(true);
        t.start();
        return true;
    }

    private static void benutzt() {
        Browser.benutzt();
        long jetzt = System.currentTimeMillis();
        if (jetzt - Browser.daten().tiktok > 3_600_000) {
            Browser.daten().tiktok = jetzt;
            Browser.speichern();
        }
    }

    /**
     * Sobald das Handy in der Hand ist, lädt TikTok schon: angehalten, stumm und unsichtbar. Beim Antippen ist es dann da. Nur
     * für Leute, die TikTok zuletzt benutzt haben, und nicht mehr, wenn es mehrmals umsonst war.
     */
    private static void vorladen() {
        HandyAnzeige handy = HandyMod.anzeige();
        if (handy == null || !handy.offen() || vergeblich >= MAX_VERGEBLICH || System.currentTimeMillis() - Browser.daten().tiktok > VORAB_MS
                || !Browser.bereit() || !ErweiterungsApps.installationen().installiert(APP_ID)) {
            return;
        }
        if (oeffnen(TikTokSeite.CSS_BREITE, TikTokSeite.CSS_HOEHE, false)) {
            vorab = true;
            ohneBild = VERLASSEN;
        }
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
        zu();
    }

    /** Läuft gerade ein Video mit Ton? */
    public static boolean hoerbar() {
        return tab != null && sichtbar && seite.zustand().ton();
    }

    /** Läuft jeden Tick: pausiert, sobald man die App verlässt oder das Handy einsteckt. */
    public static void tick() {
        if (tab == null) {
            vorladen();
            return;
        }
        boolean da = ++ohneBild < VERLASSEN;
        if (da != sichtbar) {
            sichtbar = da;
            seite.pause(!da);
            vorratWeg = false;
        }
        if (!da && !vorratWeg && ohneBild > VORRAT) {
            vorratWeg = true;
            VideoUmwandler.vorratVerwerfen(false);
        }
        if (ohneBild > BEHALTEN) {
            if (vorab) {
                vergeblich++;
            }
            zu();
        }
    }

    /** In der App-Übersicht weggewischt oder deinstalliert: Bis zum nächsten Öffnen lädt auch nichts mehr im Voraus. */
    public static void schliessen() {
        vergeblich = MAX_VERGEBLICH;
        zu();
    }

    /** Nur für Tests: als wäre das Spiel neu gestartet. */
    static void wieNachNeustart() {
        vergeblich = 0;
    }

    private static void zu() {
        vorab = false;
        if (tab != null) {
            seite.beenden();
            Browser.tabSchliessen(tab);
            tab = null;
            seite = null;
            VideoUmwandler.vorratVerwerfen(true);
        }
    }
}
