package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.TabFlaeche;

/**
 * Die Maus als Finger auf der Seite: drücken, ziehen, loslassen kommen als echte Berührungen an. Darum funktionieren
 * Antippen, Rollen mit Schwung, Karussells, Doppeltipp zum Spulen und Regler wie auf einem Handy. In der PC-Ansicht (und
 * falls Chromium keine Berührungen annimmt) ist es stattdessen eine normale Maus.
 */
final class Finger {
    /** Ein Wisch zum nächsten Video: so viele Schritte in diesem Abstand. */
    private static final int WISCH_SCHRITTE = 10;
    private static final long SCHRITT_MS = 12;

    /** So lange gedrückt halten öffnet bei Discord das Menü einer Nachricht, eines Kanals oder eines Streams. */
    private static final long LANGE_MS = 480;

    private WebApp app;
    private boolean unten;
    private long seit;
    private float startX;
    private float startY;
    private boolean bewegt;
    private boolean maus;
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
        maus = a.pc() || !a.seite().verbunden();
        if (maus) {
            TabFlaeche.druecken(t, Math.round(px), Math.round(py));
        } else {
            a.seite().finger("touchStart", px, py);
        }
    }

    void bewegen(float px, float py) {
        if (!unten || Math.abs(px - x) < 0.5f && Math.abs(py - y) < 0.5f || app.tab() == null) {
            return;
        }
        x = px;
        y = py;
        bewegt |= Math.hypot(px - startX, py - startY) > 10;
        if (maus) {
            app.tab().browser.onMouseMoved(Math.round(px), Math.round(py));
        } else {
            app.seite().finger("touchMove", px, py);
        }
    }

    void loslassen() {
        ende("touchEnd");
    }

    /**
     * In jedem Bild aufrufen: Liegt der Finger lange genug still, wird daraus ein Rechtsklick. Chromium macht das am PC nicht von
     * selbst. Das Loslassen danach zählt nicht mehr als Tippen.
     *
     * @return true, wenn es gerade so weit war
     */
    boolean halten() {
        if (unten && !bewegt && app.chat && app.tab() != null && System.currentTimeMillis() - seit > LANGE_MS) {
            if (maus) {
                unten = false; // die Taste ist schon als Klick unten; erst loslassen, ohne dass es ein Klick auf dasselbe Ziel wird
                app.tab().browser.onMouseMoved(-10, -10);
                TabFlaeche.loslassen(app.tab(), -10, -10);
            } else {
                abbrechen();
            }
            TabFlaeche.rechtsklick(app.tab(), Math.round(x), Math.round(y));
            return true;
        }
        return false;
    }

    /** Doch kein Tipp: Die Seite soll nicht reagieren (z. B. weil das ganze Handy verschoben wird). */
    void abbrechen() {
        ende("touchCancel");
    }

    private void ende(String art) {
        if (!unten) {
            return;
        }
        unten = false;
        if (app.tab() == null) {
            return;
        }
        if (maus) {
            TabFlaeche.loslassen(app.tab(), Math.round(x), Math.round(y));
        } else {
            app.seite().finger(art, x, y);
        }
    }

    /**
     * Wischt von selbst über die Seite. Unabhängig von der Bildrate des Spiels: Bei wenigen großen Schritten hält die Seite
     * es für langsames Ziehen und springt zurück.
     */
    void wischen(WebApp a, float px, float von, float bis) {
        WebAppTab s = a.seite();
        if (unten || wischt || s == null || a.pc() || !s.verbunden()) {
            return;
        }
        wischt = true;
        Thread t = new Thread(() -> {
            try {
                s.finger("touchStart", px, von);
                for (int i = 1; i <= WISCH_SCHRITTE; i++) {
                    Thread.sleep(SCHRITT_MS);
                    s.finger("touchMove", px, von + (bis - von) * i / WISCH_SCHRITTE);
                }
                s.finger("touchEnd", px, bis);
            } catch (InterruptedException e) {
                s.finger("touchCancel", px, bis);
            } finally {
                wischt = false;
            }
        }, "HandyMod-Wisch");
        t.setDaemon(true);
        t.start();
    }
}
