package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;

/**
 * Scrollbarer Inhaltsbereich mit weichem Nachlaufen und Scrollbalken.
 *
 * <pre>
 * int y = rolle.beginnen(z, oben);
 * ... zeichnen ab y, klickbar nur über rolle.klickbar(...) ...
 * rolle.beenden(z, yEnde);
 * </pre>
 */
public final class Rollbereich {
    private float ziel;
    private float aktuell;
    private int oben;
    private int unten;
    private int inhaltStart;
    private int maxScroll;
    private boolean ansEnde;

    public int beginnen(Zeichner z, int oben) {
        return beginnen(z, oben, z.y + z.h - 6);
    }

    /** Wie {@link #beginnen(Zeichner, int)}, aber mit eigener Unterkante (z. B. über einer Leiste unten). */
    public int beginnen(Zeichner z, int oben, int unten) {
        this.oben = oben;
        this.unten = unten;
        float faktor = 1f - (float) Math.exp(-20f * 0.016f);
        aktuell += (ziel - aktuell) * faktor;
        if (Math.abs(ziel - aktuell) < 0.3f) {
            aktuell = ziel;
        }
        z.schere(z.x, oben, z.x + z.b, unten);
        inhaltStart = oben + 4;
        return inhaltStart - Math.round(aktuell);
    }

    public void beenden(Zeichner z, int yEnde) {
        z.schereAus();
        int inhalt = yEnde + Math.round(aktuell) - inhaltStart;
        int sichtbar = unten - oben - 4;
        maxScroll = Math.max(0, inhalt - sichtbar + 6);
        if (ansEnde) {
            ansEnde = false;
            ziel = maxScroll;
            aktuell = maxScroll;
        }
        ziel = Math.max(0, Math.min(maxScroll, ziel));
        if (maxScroll > 0) {
            int leiste = Math.max(12, (int) ((float) sichtbar * sichtbar / (inhalt + 6)));
            int pos = oben + 2 + (int) ((sichtbar - leiste) * (aktuell / maxScroll));
            z.rund(z.x + z.b - 4, pos, 2, leiste, 1f, Farben.mitAlpha(Farben.TEXT_GRAU, 0x90));
        }
    }

    public boolean sichtbar(int y, int h) {
        return y + h > oben && y < unten;
    }

    /** Liegt der Bereich vollständig im sichtbaren Teil? */
    public boolean ganzSichtbar(int y, int h) {
        return y >= oben && y + h <= unten;
    }

    /** Scrollt so weit, dass der Bereich ganz zu sehen ist (y wie beim Zeichnen). */
    public void zeigen(int y, int h) {
        if (y + h > unten - 4) {
            ziel += y + h - (unten - 4);
        } else if (y < oben + 4) {
            ziel = Math.max(0, ziel - (oben + 4 - y));
        }
    }

    /** Registriert eine Klickfläche, aber nur den Teil, der gerade zu sehen ist. */
    public void klickbar(Zeichner z, int x, int y, int b, int h, Runnable aktion) {
        int y0 = Math.max(y, oben);
        int y1 = Math.min(y + h, unten);
        if (y1 > y0) {
            z.klickbar(x, y0, b, y1 - y0, aktion);
        }
    }

    public boolean ueber(Zeichner z, int x, int y, int b, int h) {
        return z.mausY >= oben && z.mausY < unten && z.ueber(x, y, b, h);
    }

    public boolean rad(double delta) {
        if (maxScroll <= 0) {
            return false;
        }
        ziel = (float) Math.max(0, Math.min(maxScroll, ziel - delta * 18));
        return true;
    }

    /** Beim nächsten Bild ganz nach unten springen (z. B. Chat mit neuer Nachricht). */
    public void nachUnten() {
        ansEnde = true;
    }

    /** Steht die Ansicht (fast) ganz unten? */
    public boolean unten() {
        return ziel >= maxScroll - 4;
    }

    public void nachOben() {
        ziel = 0;
        aktuell = 0;
    }
}
