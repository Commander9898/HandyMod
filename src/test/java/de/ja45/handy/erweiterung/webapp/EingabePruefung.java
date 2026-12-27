package de.ja45.handy.erweiterung.webapp;

import com.sun.net.httpserver.HttpServer;
import de.ja45.handy.erweiterung.browser.SeitenLeitung;
import de.ja45.handy.erweiterung.browser.Tastatur;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.cef.browser.CefBrowser;
import org.lwjgl.glfw.GLFW;

/**
 * Teil des Browser-Prüfstands: Kommen Tasten, Finger und Klicks in eingebetteten fremden Seiten im echten Chromium an? Unter Windows
 * nimmt JCEF Tasten anders entgegen als unter Linux, darum lief dort bis 0.22.0 alles außer Buchstaben ins Leere.
 */
public final class EingabePruefung {
    /** Ein Tab des Prüfstands. */
    public interface Tab {
        CefBrowser cef();

        String js(String ausdruck);

        /** @param knopf 1 = links, 3 = rechts */
        void maus(int art, int x, int y, int knopf);

        /** Eine Taste so, wie MCEF sie schickt. */
        void mcefTaste(int awt);
    }

    private final Tab tab;
    private final BiConsumer<String, Boolean> pruefen;
    private final Consumer<String> log;
    private SeitenLeitung leitung;

    public EingabePruefung(Tab tab, BiConsumer<String, Boolean> pruefen, Consumer<String> log) {
        this.tab = tab;
        this.pruefen = pruefen;
        this.log = log;
    }

    public void ablauf() throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.setExecutor(Executors.newCachedThreadPool());
        int port = s.getAddress().getPort();
        s.createContext("/", ex -> {
            String datei = ex.getRequestURI().getPath().equals("/kasten") ? "kasten" : "eingabe";
            try (InputStream ein = EingabePruefung.class.getResourceAsStream("/webapp-nachbau/" + datei + ".html")) {
                byte[] b = new String(ein.readAllBytes(), StandardCharsets.UTF_8).replace("__PORT__", String.valueOf(port)).getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
                ex.sendResponseHeaders(200, b.length);
                ex.getResponseBody().write(b);
            } finally {
                ex.close();
            }
        });
        s.start();
        try {
            leitung = new SeitenLeitung(tab.cef(), n -> { }, null, null);
            boolean da = leitung.verbinden(WebAppTab.skript(WebApps.DISCORD, 1), WebAppTab.ansicht(WebApps.DISCORD, false));
            pruefen.accept("Eingabe: Leitung und Handy-Ansicht", da);
            tab.cef().loadURL("http://127.0.0.1:" + port + "/eingabe");
            warten(20, "document.readyState==='complete'&&!!window.L");
            Thread.sleep(1500);
            tab.cef().setFocus(true);
            tasten();
            kasten();
            finger();
            pcAnsicht();
        } finally {
            leitung.trennen();
            s.stop(0);
        }
    }

    private void tasten() throws Exception {
        tipp(100, 37);
        warten(5, "document.activeElement.id==='f'");
        Tastatur.zeichen(tab.cef(), "abcdef");
        feld("Buchstaben", "abcdef");
        tab.js("L.length=0");
        tab.mcefTaste(KeyEvent.VK_BACK_SPACE);
        Thread.sleep(400);
        log.accept("Zum Vergleich, Rücktaste wie bis 0.22.0: Feld „" + tab.js("f.value") + "“, die Seite sieht " + tab.js("L.join()"));
        tab.js("f.value='abcdef';f.setSelectionRange(6,6)");
        druck(GLFW.GLFW_KEY_BACKSPACE, 0, null);
        feld("Rücktaste löscht", "abcde");
        druck(GLFW.GLFW_KEY_LEFT, 0, null);
        druck(GLFW.GLFW_KEY_DELETE, 0, null);
        feld("Pfeil und Entf", "abcd");
        druck(GLFW.GLFW_KEY_A, GLFW.GLFW_MOD_CONTROL, "a");
        druck(GLFW.GLFW_KEY_C, GLFW.GLFW_MOD_CONTROL, "c");
        druck(GLFW.GLFW_KEY_END, 0, null);
        druck(GLFW.GLFW_KEY_V, GLFW.GLFW_MOD_CONTROL, "v");
        feld("Markieren, kopieren, einfügen", "abcdabcd");
        druck(GLFW.GLFW_KEY_Y, GLFW.GLFW_MOD_CONTROL, "z"); // Strg+Z auf einer deutschen Tastatur
        feld("Rückgängig", "abcd");
        Tastatur.zeichen(tab.cef(), "€\uD83D\uDE00");
        feld("Sonderzeichen und Emoji", "abcd€\uD83D\uDE00");
        druck(GLFW.GLFW_KEY_BACKSPACE, 0, null);
        feld("Emoji löschen", "abcd€");
        tab.js("L.length=0");
        druck(GLFW.GLFW_KEY_ENTER, 0, null);
        pruefen.accept("Tasten: Enter schickt ab (" + tab.js("L.join()") + ")", warten(3, "L.join()==='taste=Enter/Enter/13,abgeschickt'"));
    }

    private void kasten() throws Exception {
        for (int i = 1; i <= 3; i++) {
            tab.js("L.length=0");
            tipp(40 + 26, 100 + 36);
            pruefen.accept("Eingebettete fremde Seite: „Ich bin kein Roboter“ anklicken, " + i + ". Mal", warten(4, "L.indexOf('haken=true')>=0"));
        }
        tab.js("L.length=0");
        ziehen(40 + 80, 118, 40 + 180, 118, 700, true);
        warten(4, "L.join().indexOf('puzzle=')>=0");
        pruefen.accept("… Puzzle schieben nach kurzem Halten (" + tab.js("L.join()") + ")", tab.js("L.join()").contains("puzzle=pointerup 100"));
        tipp(40 + 150, 100 + 55);
        Thread.sleep(500);
        Tastatur.zeichen(tab.cef(), "abc");
        druck(GLFW.GLFW_KEY_BACKSPACE, 0, null);
        pruefen.accept("… Textfeld darin: schreiben und löschen (" + tab.js("L[L.length-1]") + ")", warten(4, "L[L.length-1]==='innen=ab'"));
    }

    private void finger() throws Exception {
        tab.js("L.length=0");
        tipp(60, 250);
        pruefen.accept("Finger: antippen", warten(4, "L.join()==='click touch'"));
        ziehen(200, 600, 200, 400, 0, false);
        pruefen.accept("Finger: rollen mit Schwung", warten(4, "scrollY>205"));
        Thread.sleep(2500);
        tab.js("scrollTo(0,0)");
        Thread.sleep(500);
        // langes Halten auf einem Link: genau ein Menü, kein Herausziehen, kein Klick
        tab.js("L.length=0");
        maus(MouseEvent.MOUSE_PRESSED, 150, 230);
        Thread.sleep(1500);
        String vonSelbst = tab.js("L.join()");
        abbruch(true, 150, 230);
        Thread.sleep(1000);
        pruefen.accept("Finger: halten öffnet das Menü genau einmal (" + tab.js("L.join()") + ", von selbst: " + vonSelbst + ")",
                vonSelbst.isEmpty() && tab.js("L.join()").matches("(touchcancel,)?contextmenu mouse"));
        tab.js("L.length=0");
        maus(MouseEvent.MOUSE_PRESSED, 60, 250);
        Thread.sleep(100);
        abbruch(false, 0, 0);
        Thread.sleep(700);
        pruefen.accept("Finger: abbrechen löst nichts aus (" + tab.js("L.join()") + ")", tab.js("L.join()").equals("touchcancel"));
        tab.js("L.length=0");
        tipp(60, 250);
        pruefen.accept("Finger: danach geht Antippen wieder", warten(4, "L.join()==='click touch'"));
    }

    private void pcAnsicht() throws Exception {
        for (SeitenLeitung.Befehl b : WebAppTab.ansicht(WebApps.DISCORD, true)) {
            leitung.befehl(b.name(), b.werte());
        }
        Thread.sleep(500);
        tab.js("L.length=0");
        ziehen(150, 230, 200, 270, 0, false);
        Thread.sleep(500);
        String gezogen = tab.js("L.join()");
        tipp(60, 250);
        pruefen.accept("PC-Ansicht: Nach dem Ziehen an einem Link nimmt die Seite noch Klicks an (" + gezogen + ")", warten(4, "L[L.length-1]==='click mouse'"));
    }

    // ------------------------------------------------------------------ dieselben Schritte wie in Finger

    private void abbruch(boolean rechts, int x, int y) {
        leitung.befehl(beruehrung(false).name(), beruehrung(false).werte());
        maus(MouseEvent.MOUSE_MOVED, -10, -10);
        maus(MouseEvent.MOUSE_RELEASED, -10, -10);
        if (rechts) {
            tab.maus(MouseEvent.MOUSE_MOVED, x, y, 0);
            tab.maus(MouseEvent.MOUSE_PRESSED, x, y, 3);
            tab.maus(MouseEvent.MOUSE_RELEASED, x, y, 3);
        }
        leitung.befehl(beruehrung(true).name(), beruehrung(true).werte());
    }

    private static SeitenLeitung.Befehl beruehrung(boolean an) {
        return WebAppTab.ansicht(WebApps.DISCORD, !an).stream().filter(b -> b.name().contains("EmitTouch")).findFirst().orElseThrow();
    }

    private void maus(int art, int x, int y) {
        tab.maus(art, x, y, art == MouseEvent.MOUSE_MOVED ? 0 : 1);
    }

    private void tipp(int x, int y) throws InterruptedException {
        maus(MouseEvent.MOUSE_MOVED, x, y);
        maus(MouseEvent.MOUSE_PRESSED, x, y);
        Thread.sleep(60);
        maus(MouseEvent.MOUSE_RELEASED, x, y);
    }

    private void ziehen(int x, int y, int zx, int zy, int halten, boolean ruhig) throws InterruptedException {
        maus(MouseEvent.MOUSE_MOVED, x, y);
        maus(MouseEvent.MOUSE_PRESSED, x, y);
        Thread.sleep(halten);
        for (int i = 1; i <= 8; i++) {
            Thread.sleep(14);
            tab.maus(MouseEvent.MOUSE_DRAGGED, x + (zx - x) * i / 8, y + (zy - y) * i / 8, 1);
        }
        if (ruhig) { // wie Finger in eingebetteten Seiten
            Thread.sleep(60);
            tab.maus(MouseEvent.MOUSE_DRAGGED, zx, zy, 1);
            Thread.sleep(12);
        }
        maus(MouseEvent.MOUSE_RELEASED, zx, zy);
    }

    private void druck(int taste, int mods, String name) throws InterruptedException {
        Tastatur.taste(tab.cef(), taste, mods, name);
        Thread.sleep(60);
    }

    private void feld(String was, String soll) throws InterruptedException {
        StringBuilder s = new StringBuilder();
        soll.chars().forEach(c -> s.append(String.format("\\u%04x", c)));
        pruefen.accept("Tasten: " + was, warten(3, "f.value==='" + s + "'"));
    }

    private boolean warten(int sekunden, String wahr) throws InterruptedException {
        for (int i = 0; i < sekunden * 10; i++) {
            if (tab.js("String(" + wahr + ")").equals("true")) {
                return true;
            }
            Thread.sleep(100);
        }
        return false;
    }
}
