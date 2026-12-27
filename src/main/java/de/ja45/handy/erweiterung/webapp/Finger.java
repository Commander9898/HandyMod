package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.TabFlaeche;

/**
 * Die Maus als Finger auf der Seite. In der Handy-Ansicht macht Chromium selbst aus der Maus echte Berührungen, so wie in seiner
 * Geräteansicht ({@code setEmitTouchEventsForMouse}). Darum funktionieren Antippen, Rollen mit Schwung, Karussells, Doppeltipp zum
 * Spulen und Regler wie auf einem Handy. In der PC-Ansicht (und falls Chromium keine Leitung hergibt) bleibt es eine normale Maus.
 * <p>
 * Berührungen einzeln über die Leitung zu schicken reicht nicht: In eingebetteten Seiten von anderen Anbietern wird daraus nie ein
 * Klick, und das Kästchen „Ich bin kein Roboter“ ist genau so eine.
 */
final class Finger {
    /** Ein Wisch zum nächsten Video: so viele Schritte in diesem Abstand. */
    private static final int WISCH_SCHRITTE = 10;
    private static final long SCHRITT_MS = 12;
    private static final long RUHE_MS = 60;

    /** So lange gedrückt halten öffnet bei Discord das Menü einer Nachricht, eines Kanals oder eines Streams. */
    private static final long LANGE_MS = 480;

    private WebApp app;
    private boolean unten;
    private long seit;
    private float startX;
    private float startY;
    private boolean bewegt;
    private float x;
    private float y;
    private volatile boolean wischt;

    boolean unten() {
        return unten;
    }

    void druecken(WebApp a, float px, float py) {
        if (unten) {
            loslassen();
        }
        Browser.Tab t = a.tab();
        if (t == null || a.seite() == null || wischt) {
            return;
        }
        app = a;
        unten = true;
        x = startX = px;
        y = startY = py;
        seit = System.currentTimeMillis();
        bewegt = false;
        TabFlaeche.druecken(t, Math.round(px), Math.round(py));
    }

    void bewegen(float px, float py) {
        if (!unten || Math.abs(px - x) < 0.5f && Math.abs(py - y) < 0.5f || app.tab() == null) {
            return;
        }
        x = px;
        y = py;
        bewegt |= Math.hypot(px - startX, py - startY) > 10;
        app.tab().browser.onMouseMoved(Math.round(px), Math.round(py));
    }

    void loslassen() {
        if (!unten) {
            return;
        }
        unten = false;
        Browser.Tab t = app.tab();
        if (t == null) {
            return;
        }
        int zx = Math.round(x);
        int zy = Math.round(y);
        if (bewegt && !app.pc() && app.zustand().imRahmen(startX, startY)) {
            // Mit Schwung losgelassen, verschluckt Chromium in eingebetteten Seiten den nächsten Tipp. Kurz ruhen, dann gibt es keinen
            nebenher(() -> {
                Thread.sleep(RUHE_MS);
                t.browser.onMouseMoved(zx, zy);
                Thread.sleep(SCHRITT_MS);
            }, () -> TabFlaeche.loslassen(t, zx, zy));
        } else {
            TabFlaeche.loslassen(t, zx, zy);
        }
    }

    private interface Ablauf {
        void run() throws InterruptedException;
    }

    /** Eine Bewegung unabhängig von der Bildrate des Spiels; solange nimmt der Finger nichts Neues an. */
    private void nebenher(Ablauf was, Runnable danach) {
        wischt = true;
        Thread t = new Thread(() -> {
            try {
                was.run();
            } catch (InterruptedException e) {
                // dann gleich loslassen
            } finally {
                danach.run();
                wischt = false;
            }
        }, "HandyMod-Wisch");
        t.setDaemon(true);
        t.start();
    }

    /**
     * In jedem Bild aufrufen: Liegt der Finger lange genug still, wird daraus ein Rechtsklick. Chromium macht das je nach System von
     * selbst, aber unter Windows erst beim Loslassen; webapp.js lässt darum nur diesen hier durch. Das Loslassen danach zählt nicht
     * mehr als Tippen. In eingebetteten Seiten zählt Halten als Halten, manche Prüfung will es genau so.
     *
     * @return true, wenn es gerade so weit war
     */
    boolean halten() {
        if (unten && !bewegt && app.chat && System.currentTimeMillis() - seit > LANGE_MS && !app.zustand().imRahmen(x, y)) {
            abbruch(true);
            return true;
        }
        return false;
    }

    /** Doch kein Tipp: Die Seite soll nicht reagieren (z. B. weil das ganze Handy verschoben wird). */
    void abbrechen() {
        if (unten) {
            abbruch(false);
        }
    }

    private void abbruch(boolean rechtsklick) {
        unten = false;
        Browser.Tab t = app.tab();
        WebAppTab s = app.seite();
        if (t == null || s == null) {
            return;
        }
        boolean finger = !app.pc();
        if (finger) {
            s.beruehrungen(false); // bricht die Berührung ab. Bis zum Wiedereinschalten ist die Maus eine Maus
        }
        TabFlaeche.verwerfen(t);
        if (rechtsklick) {
            TabFlaeche.rechtsklick(t, Math.round(x), Math.round(y));
        }
        if (finger) {
            s.beruehrungen(true);
        }
    }

    /**
     * Wischt von selbst über die Seite. Unabhängig von der Bildrate des Spiels: Bei wenigen großen Schritten hält die Seite
     * es für langsames Ziehen und springt zurück.
     */
    void wischen(WebApp a, float px, float von, float bis) {
        WebAppTab s = a.seite();
        Browser.Tab tab = a.tab();
        if (unten || wischt || s == null || tab == null || a.pc() || !s.verbunden()) {
            return;
        }
        nebenher(() -> {
            TabFlaeche.druecken(tab, Math.round(px), Math.round(von));
            for (int i = 1; i <= WISCH_SCHRITTE; i++) {
                Thread.sleep(SCHRITT_MS);
                tab.browser.onMouseMoved(Math.round(px), Math.round(von + (bis - von) * i / WISCH_SCHRITTE));
            }
        }, () -> TabFlaeche.loslassen(tab, Math.round(px), Math.round(bis)));
    }
}
