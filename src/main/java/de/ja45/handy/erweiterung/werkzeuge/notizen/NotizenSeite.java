package de.ja45.handy.erweiterung.werkzeuge.notizen;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.ui.Textfeld;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;

/** Notizen-Übersicht bzw. eine einzelne Notiz zum Bearbeiten. */
public final class NotizenSeite implements Seite {
    private static final int GELB = 0xFFFFD60A;
    private final Notizen.Notiz notiz;
    private final Rollbereich rolle = new Rollbereich();
    private final Eingabe titel = new Eingabe(40, "Titel");
    private final Textfeld feld = new Textfeld(10000, "Hier schreiben …");
    private String meldung;
    private long meldungBis;
    private boolean loeschenFrage;

    public NotizenSeite() {
        this(null);
    }

    public NotizenSeite(Notizen.Notiz notiz) {
        this.notiz = notiz;
        if (notiz != null) {
            titel.setzen(notiz.titel);
            feld.setzen(notiz.text);
            feld.fokus(notiz.text.isEmpty());
        }
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        if (notiz == null) {
            liste(z);
        } else {
            bearbeiten(z);
        }
    }

    private void liste(Zeichner z) {
        int y0 = Bausteine.seite(z, "Notizen");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        Bausteine.karte(z, x, y0, b, 18, GELB);
        z.textMitte("+ Neue Notiz", x + b / 2, y0 + 5, 0xFF1C1C1E);
        z.klickbar(x, y0, b, 18, () -> HandyIntegration.oeffnen(new NotizenSeite(Notizen.neu("Neue Notiz", ""))));
        int y = rolle.beginnen(z, y0 + 22);
        if (Notizen.alle().isEmpty()) {
            y = Bausteine.absatz(z, "Noch keine Notizen. Tipp: In einer Notiz kannst du den Text aus einem Buch in der Hand "
                    + "oder von einem Schild übernehmen.", x + 4, y + 4, b - 8, Farben.TEXT_GRAU);
        }
        for (Notizen.Notiz n : Notizen.alle()) {
            int h = 32;
            if (rolle.sichtbar(y, h)) {
                Bausteine.karte(z, x, y, b, h);
                z.text(z.gekuerzt(n.titel, b - 16), x + 8, y + 5, Farben.TEXT);
                String vorschau = n.text.replace('\n', ' ').strip();
                z.text(z.gekuerzt(vorschau.isEmpty() ? "Leer" : vorschau, b - 16), x + 8, y + 17, Farben.TEXT_GRAU);
                rolle.klickbar(z, x, y, b, h, () -> HandyIntegration.oeffnen(new NotizenSeite(n)));
            }
            y += h + 4;
        }
        rolle.beenden(z, y);
    }

    private void bearbeiten(Zeichner z) {
        int y = Bausteine.seite(z, "");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        titel.zeichnen(z, x, y - 2, b, 18);
        z.klickbar(x, y - 2, b, 18, () -> {
            titel.fokus(true);
            feld.fokus(false);
        });
        y += 20;
        int knopfH = 16;
        int fh = z.h - (y - z.y) - knopfH - 12;
        feld.zeichnen(z, x, y, b, fh);
        z.klickbar(x, y, b, fh, () -> {
            feld.fokus(true);
            titel.fokus(false);
        });
        y += fh + 4;
        int w = (b - 8) / 3;
        knopf(z, x, y, w, "Buch", () -> {
            String t = Notizen.ausBuch();
            hinweis(t == null ? "Kein Buch in der Hand." : "Buchtext übernommen.");
            if (t != null) {
                feld.anhaengen(t);
            }
        });
        knopf(z, x + w + 4, y, w, "Schild", () -> {
            String t = Notizen.vomSchild();
            hinweis(t == null ? "Schau auf ein Schild." : "Schildtext übernommen.");
            if (t != null) {
                feld.anhaengen(t);
            }
        });
        knopf(z, x + 2 * (w + 4), y, w, loeschenFrage ? "Sicher?" : "Löschen", () -> {
            if (loeschenFrage) {
                Notizen.loeschen(notiz);
                HandyIntegration.zurueck();
            } else {
                loeschenFrage = true;
            }
        });
        if (meldung != null && System.currentTimeMillis() < meldungBis) {
            int mb = z.font.width(meldung) + 12;
            z.rund(z.x + (z.b - mb) / 2f, y - 18, mb, 13, 6.5f, 0xE0000000);
            z.textMitte(meldung, z.x + z.b / 2, y - 15, GELB);
        }
        uebernehmen();
    }

    private void knopf(Zeichner z, int x, int y, int w, String t, Runnable a) {
        Bausteine.karte(z, x, y, w, 16, Farben.FLAECHE_HELL);
        z.textMitte(z.gekuerzt(t, w - 4), x + w / 2, y + 4, t.equals("Sicher?") || t.equals("Löschen") ? Farben.ROT : Farben.TEXT);
        z.klickbar(x, y, w, 16, a);
    }

    private void hinweis(String t) {
        meldung = t;
        meldungBis = System.currentTimeMillis() + 2500;
    }

    /** Änderungen sofort merken (gespeichert wird beim Verlassen bzw. alle paar Sekunden). */
    private long gespeichert;

    private void uebernehmen() {
        String t = titel.text().isBlank() ? "Notiz" : titel.text().strip();
        if (!t.equals(notiz.titel) || !feld.text().equals(notiz.text)) {
            notiz.titel = t;
            notiz.text = feld.text();
            notiz.geaendert = System.currentTimeMillis();
            if (System.currentTimeMillis() - gespeichert > 2000) {
                gespeichert = System.currentTimeMillis();
                Notizen.speichern();
            }
        }
    }

    /** Für Tests. */
    public void testText(String t) {
        feld.setzen(t);
        uebernehmen();
        Notizen.speichern();
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return notiz == null ? rolle.rad(delta) : feld.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (titel.fokus()) {
            if (taste == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || taste == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
                titel.fokus(false);
                feld.fokus(true);
                return true;
            }
            return titel.taste(taste, mods);
        }
        boolean r = feld.taste(taste, mods);
        if (r) {
            uebernehmen();
        }
        return r;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        if (titel.fokus()) {
            return titel.zeichen(zeichen);
        }
        return feld.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return titel.fokus() || feld.fokus();
    }

    @Override
    public void fokusLoesen() {
        titel.fokus(false);
        feld.fokus(false);
        if (notiz != null) {
            Notizen.speichern();
        }
    }
}
