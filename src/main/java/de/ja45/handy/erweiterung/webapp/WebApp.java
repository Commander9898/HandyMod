package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.Ffmpeg;
import de.ja45.handy.erweiterung.browser.TabFlaeche;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.erweiterung.webapp.WebAppDaten.Ausrichtung;
import java.net.URI;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Eine App, die die echte Webseite zeigt (YouTube, Twitch, Discord): ein eigener Chromium-Tab in Handy-Ansicht. Angemeldet wird
 * man auf der Seite des Anbieters; die Anmeldung speichert Chromium wie jeder Browser auf dem eigenen PC. Die HandyMod sieht
 * kein Passwort und schickt nichts davon irgendwohin.
 */
public final class WebApp {
    /** Breite der Seite in Seiten-Pixeln: Handy- und PC-Ansicht. */
    static final int CSS_HANDY = 360;
    /** Discords Kanalliste ist 375 Pixel breit. */
    private static final int CSS_CHAT = 390;
    static final int CSS_PC = 1100;
    /** So lange bleibt die App im Hintergrund offen (angehalten), danach wird der Tab geschlossen. */
    private static final long BEHALTEN_MS = 10 * 60_000L;
    /** Bei Größenänderungen mit dem Mausrad zeichnet Chromium erst neu, wenn sich so lange nichts mehr ändert. */
    private static final long RUHE_MS = 150;
    /** Mehr Bildpunkte in der Breite bringen bei Videos nichts und kosten nur Leistung. */
    private static final int MAX_PIXEL = 1920;

    public final String id;
    public final String name;
    public final String symbol;
    /** Farbe der App (Kreisel, Knöpfe) und Hintergrund ihrer Seite. */
    final int farbe;
    final int hintergrund;
    final List<String> hosts;
    final String css;
    private final String start;
    /** Auf diesen Seiten geht es um das Video – dann läuft es klein weiter, auch wenn es stumm ist. */
    private final Pattern schauen;
    /** Auf diesen Seiten wischt man von Video zu Video. */
    private final Pattern wischen;
    private final Supplier<? extends WebAppSeite> neueSeite;
    final int cssHandy;
    /** Discord: bleibt im Hintergrund verbunden, statt angehalten zu werden, und kann Mikrofon, Kamera und Dateien benutzen. */
    final boolean chat;
    /** Zusätzliches Skript für diese Seite, oder leer. */
    final String zusatz;

    private Browser.Tab tab;
    private WebAppTab seite;
    private long seit;
    /** Zeichnet und spielt der Tab gerade (im Handy oder im kleinen Fenster)? */
    private boolean aktiv;
    private long wegSeit;
    private boolean pc;
    /** Von Hand anders herum gelegt, als es sonst läge: auf normalen Seiten und (bis zum Ende des Vollbilds) im Vollbild. */
    private boolean gedreht;
    private boolean vollGedreht;
    private WebAppFrage frage;
    // zuletzt gewünschte Größe
    private int wunschB;
    private int wunschH;
    private float wunschSkala;
    private long wunschSeit;
    /** Wo das Video zuletzt im Handy zu sehen war (x, y, Breite, Höhe in GUI-Einheiten), oder null. */
    private float[] videoOrt;

    WebApp(String id, String name, int farbe, int hintergrund, String start, List<String> hosts, String css, String schauen, String wischen,
            Supplier<? extends WebAppSeite> neueSeite) {
        this(id, name, farbe, hintergrund, start, hosts, css, schauen, wischen, neueSeite, CSS_HANDY, false, "");
    }

    static WebApp chat(String id, String name, int farbe, int hintergrund, String start, List<String> hosts, String zusatz,
            Supplier<? extends WebAppSeite> neueSeite) {
        return new WebApp(id, name, farbe, hintergrund, start, hosts, "", "^$", "^$", neueSeite, CSS_CHAT, true, zusatz);
    }

    private WebApp(String id, String name, int farbe, int hintergrund, String start, List<String> hosts, String css, String schauen, String wischen,
            Supplier<? extends WebAppSeite> neueSeite, int cssHandy, boolean chat, String zusatz) {
        this.id = id;
        this.name = name;
        this.symbol = "app_" + id;
        this.farbe = farbe;
        this.hintergrund = hintergrund;
        this.start = start;
        this.hosts = hosts;
        this.css = css;
        this.schauen = Pattern.compile(schauen);
        this.wischen = Pattern.compile(wischen);
        this.neueSeite = neueSeite;
        this.cssHandy = cssHandy;
        this.chat = chat;
        this.zusatz = zusatz;
    }

    public WebAppSeite neueSeite() {
        return neueSeite.get();
    }

    // ------------------------------------------------------------------ Adresse

    /** Nur für Tests änderbar: eine nachgebaute Seite statt der echten. */
    private String basis() {
        return System.getProperty("handymod." + id + ".adresse", start);
    }

    /** Rechner und Port der nachgebauten Seite, sonst leer. */
    String nachbau() {
        String b = basis();
        return b.equals(start) ? "" : URI.create(b).getAuthority();
    }

    /** Rechner (mit Port), dessen Seiten in dieser App Mikrofon, Kamera und Bildschirm bekommen; leer = keine. */
    String aufnahmeHost() {
        return chat ? URI.create(basis()).getAuthority() : "";
    }

    private String adresse() {
        return pc ? basis().replace("//m.", "//www.") : basis();
    }

    // ------------------------------------------------------------------ Tab

    /** Beim Öffnen der App: alles gleichzeitig vorbereiten (beim ersten Mal wird geladen). */
    static void vorbereiten() {
        if (Browser.verfuegbar()) {
            Browser.stand();
            Ffmpeg.holen(); // Livestreams kommen als H.264, das muss umgewandelt werden
        }
    }

    public Browser.Tab tab() {
        return tab;
    }

    WebAppTab seite() {
        return seite;
    }

    WebAppTab.Zustand zustand() {
        WebAppTab s = seite;
        return s == null ? WebAppTab.Zustand.LEER : s.zustand();
    }

    WebAppTab.Video video() {
        return zustand().video();
    }

    /** Wie lange der Tab schon offen ist (für „lädt noch“). */
    long offenSeit() {
        return tab == null ? 0 : System.currentTimeMillis() - seit;
    }

    /** Der Tab, passend zu einer Fläche auf dem Handy, oder null, solange Chromium noch startet. */
    Browser.Tab holen(Zeichner z, int b, int h, int css) {
        double nativ = z.nativ();
        float skala = TabFlaeche.skala((float) (Math.min(b * nativ, MAX_PIXEL) / css));
        int cssH = Math.max(1, (int) Math.ceil(css * (double) h / b - 0.01));
        if (tab != null && tab.abgestuerzt()) {
            HandyErweiterung.LOG.warn("[HandyErweiterung] {}-Tab wird neu geöffnet", name);
            schliessen();
        }
        if (tab == null) {
            tab = Browser.tabErzeugen("about:blank", css, cssH);
            if (tab == null) {
                return null;
            }
            tab.browser.getCefBrowser().setWindowlessFrameRate(60); // Streams haben 60 Bilder pro Sekunde
            Browser.tabGroesse(tab, css, cssH, skala);
            if (chat) {
                WebAppDateien.installieren(tab.browser.getCefBrowser().getClient());
            }
            seit = System.currentTimeMillis();
            aktiv = true;
            WebAppTab s = new WebAppTab(this, tab.browser.getCefBrowser(), WebAppDaten.get().laut);
            seite = s;
            String url = adresse();
            boolean alsPc = pc;
            Thread t = new Thread(() -> s.starten(url, alsPc), "HandyMod-" + name);
            t.setDaemon(true);
            t.start();
        } else {
            groesse(css, cssH, skala);
        }
        return tab;
    }

    /** Größe des Tabs; ändert sie sich gerade laufend (Mausrad), erst danach. */
    void groesse(int css, int cssH, float skala) {
        if (tab == null) {
            return;
        }
        long jetzt = System.currentTimeMillis();
        if (css != wunschB || cssH != wunschH || skala != wunschSkala) {
            boolean ruhig = jetzt - wunschSeit > 500;
            wunschB = css;
            wunschH = cssH;
            wunschSkala = skala;
            wunschSeit = jetzt;
            if (!ruhig) {
                return;
            }
        } else if (jetzt - wunschSeit < RUHE_MS) {
            return;
        }
        Browser.tabGroesse(tab, css, cssH, skala);
    }

    void schliessen() {
        if (KleinesFenster.app() == this) {
            KleinesFenster.aus();
        }
        if (tab != null) {
            seite.beenden();
            Browser.tabSchliessen(tab);
            tab = null;
            seite = null;
        }
        aktiv = false;
        videoOrt = null;
        gedreht = false;
        vollGedreht = false;
        pc = pc && !chat;
        frage(null);
    }

    // ------------------------------------------------------------------ Ansicht

    boolean pc() {
        return pc;
    }

    /** Vollständige Webseite wie am PC, für alles, was es in der Handy-Ansicht nicht gibt. */
    void pcUmschalten() {
        pc = !pc;
        legen(pc || chat && ausrichtung() == Ausrichtung.QUER); // breite Seiten brauchen das Handy quer
        if (tab != null && seite != null) {
            String jetzt = tab.browser.getCefBrowser().getURL();
            seite.ansichtWechseln(pc, pc ? jetzt.replace("//m.", "//www.") : jetzt.replace("//www.", "//m."));
        }
    }

    /** Wie das Handy liegen soll; nur bei Discord wählbar. */
    Ausrichtung ausrichtung() {
        return chat ? WebAppDaten.get().ausrichtung : Ausrichtung.AUTO;
    }

    void ausrichtung(Ausrichtung a) {
        WebAppDaten.get().ausrichtung = a;
        WebAppDaten.speichern();
        gedreht = false;
        vollGedreht = false;
        if (pc && a != Ausrichtung.QUER) {
            pcUmschalten(); // hochkant wäre die breite Seite unlesbar klein
        }
    }

    boolean gedreht() {
        return gedreht != (ausrichtung() == Ausrichtung.QUER);
    }

    private void legen(boolean quer) {
        gedreht = quer != (ausrichtung() == Ausrichtung.QUER);
    }

    void drehen() {
        if (vollbild()) {
            vollGedreht = !vollGedreht;
        } else if (gedreht()) {
            hochkant();
        } else {
            legen(true);
        }
    }

    private void hochkant() {
        if (pc) {
            pcUmschalten(); // hochkant wäre die breite Seite unlesbar klein
        }
        legen(false);
    }

    /** Zeigt die Seite etwas im Vollbild? */
    boolean vollbild() {
        return tab != null && tab.vollbild();
    }

    /** Liegt das Handy jetzt auf der langen Seite? Videos im Hochformat bleiben auch im Vollbild hochkant. */
    boolean quer() {
        if (tab == null || Browser.stand() != null) {
            return false;
        }
        if (vollbild()) {
            WebAppTab.Video v = video();
            return vollGedreht != switch (ausrichtung()) {
                case AUTO -> v == null || !v.hochkant();
                case HOCHKANT -> false;
                case QUER -> true;
            };
        }
        return gedreht();
    }

    /** Ein Schritt zurück wie die Zurück-Geste: Vollbild, Seite davor, quer. @return false, wenn es nichts mehr gibt */
    boolean zurueck() {
        if (tab == null) {
            return false;
        }
        if (vollbild()) {
            seite.vollbildAus();
            return true;
        }
        if (chat) {
            if (zustand().tiefe() > 0) {
                seite.zurueck(); // Menü zu, sonst zur Kanalliste
                return true;
            }
        } else if (tab.browser.getCefBrowser().canGoBack()) {
            tab.browser.getCefBrowser().goBack();
            return true;
        }
        if (gedreht() && ausrichtung() != Ausrichtung.QUER) {
            hochkant();
            return true;
        }
        return false;
    }

    void neuLaden() {
        if (tab != null) {
            tab.browser.getCefBrowser().reload();
        }
    }

    void startseite() {
        if (tab != null) {
            tab.browser.getCefBrowser().loadURL(adresse());
        }
    }

    boolean wischtSeite() {
        return !pc && wischen.matcher(zustand().pfad()).find();
    }

    void laut(float v) {
        if (seite != null) {
            seite.laut(v);
        }
    }

    // ------------------------------------------------------------------ Im Handy, klein oder weg

    void videoOrt(float x, float y, float b, float h) {
        videoOrt = new float[] {x, y, b, h};
    }

    float[] videoOrt() {
        return videoOrt;
    }

    boolean aktiv() {
        return aktiv;
    }

    /** Lohnt es sich, das Video klein weiterlaufen zu lassen? Vorschauen in Listen (stumm) nicht. */
    private boolean weiterSchauen() {
        WebAppTab.Video v = video();
        if (chat) {
            return v != null && v.laeuft() && v.strom(); // GIFs und Videos im Chat bleiben im Chat
        }
        return v != null && v.laeuft() && (v.hoerbar() || vollbild() || schauen.matcher(zustand().pfad()).find());
    }

    /**
     * Läuft jeden Tick.
     *
     * @param offen   zeigt das Handy gerade diese App?
     * @param pause   zeigt es die App-Übersicht? Dann bleibt alles, wie es ist.
     * @param darf    darf das Video sonst klein weiterlaufen (Welt offen, kein Anruf, keine andere Video-App)?
     */
    void tick(boolean offen, boolean pause, boolean darf) {
        if (tab == null) {
            return;
        }
        vollGedreht &= vollbild();
        if (offen) {
            if (KleinesFenster.app() == this) {
                KleinesFenster.aus();
            }
            fortsetzen();
        } else if (pause && aktiv) {
            wegSeit = 0;
        } else if (KleinesFenster.app() == this) {
            if (!darf) {
                KleinesFenster.aus();
                anhalten();
            }
        } else if (aktiv) {
            if (darf && WebAppDaten.get().klein && weiterSchauen()) {
                tab.browser.setFocus(false);
                seite.insBild();
                KleinesFenster.zeigen(this);
            } else {
                anhalten();
            }
        } else if (System.currentTimeMillis() - wegSeit > BEHALTEN_MS && !(chat && (WebAppDaten.get().hintergrund || zustand().sprache()))) {
            schliessen();
        }
    }

    private void fortsetzen() {
        if (!aktiv) {
            aktiv = true;
            tab.browser.getCefBrowser().setWindowVisibility(true);
            if (!chat) {
                seite.weiter();
            }
        }
    }

    void anhalten() {
        if (aktiv) {
            aktiv = false;
            wegSeit = System.currentTimeMillis();
            if (!chat) {
                seite.pause(); // im Sprachkanal will man weiter hören und sprechen
            }
            tab.browser.setFocus(false);
            tab.browser.getCefBrowser().setWindowVisibility(false); // unsichtbar zeichnet Chromium nicht
            WebAppTab.sichern();
        }
    }

    boolean hoerbar() {
        WebAppTab.Video v = video();
        return aktiv && v != null && (chat ? v.laeuft() && v.strom() : v.hoerbar()) && WebAppDaten.get().laut > 0;
    }

    // ------------------------------------------------------------------ Rückfragen der Seite (Mikrofon, Datei …)

    WebAppFrage frage() {
        return frage;
    }

    /** Zeigt eine Rückfrage in der App; eine noch offene gilt als abgelehnt. {@code null} schließt sie. */
    void frage(WebAppFrage neu) {
        WebAppFrage alt = frage;
        frage = neu;
        if (alt != null) {
            alt.abbrechen();
        }
    }

    static boolean zeigt(HandyAnzeige handy, WebApp app) {
        return handy.offen() && handy.aktuelle() instanceof WebAppSeite s && s.app() == app;
    }
}
