package de.ja45.handy.erweiterung.pixelgram;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.Bitmoji;
import de.ja45.handy.erweiterung.messenger.MessengerSeite;
import de.ja45.handy.erweiterung.messenger.Relay;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;

/** Die Pixelgram-App: Feed aller Posts, Neuer Post (Kamera) und das eigene Profil. */
public final class PixelgramSeite implements Seite {
    static final int NAV = 24;
    /** 0 = Feed, 1 = Profil – bleibt beim Wiederöffnen erhalten. */
    static int tab;

    private final Rollbereich feedRolle = new Rollbereich();
    private final ProfilAnsicht profil = new ProfilAnsicht(null);

    public PixelgramSeite() {
        PostKarte.menue = null; // Menü vom letzten Mal nicht mitten im Feed offen lassen
        profil.neuLaden();
    }

    @Override
    public boolean dunkleStatusleiste() {
        return true;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        z.rechteck(z.x, z.y, z.b, z.h, Farben.HINTERGRUND);
        int kopf = z.kopf("", HandyIntegration::zurueck);
        int y = z.y + kopf;
        // Titel und „+“
        Bausteine.textSkaliert(z, "§lPixelgram", z.x + 8, y, 1.4f, Farben.TEXT);
        int px = z.x + z.b - 22;
        z.rund(px, y - 1, 15, 14, 4f, Farben.TEXT);
        z.rund(px + 1.3f, y + 0.3f, 12.4f, 11.4f, 3f, Farben.HINTERGRUND);
        z.textMitte("+", px + 8, y + 2, Farben.TEXT);
        z.klickbar(px - 3, y - 4, 21, 20, PixelgramSeite::neuerPost);
        y += 16;
        int unten = z.y + z.h - NAV - 8;
        String hinweis = hinweis();
        if (hinweis != null) {
            Bausteine.absatz(z, hinweis, z.x + 10, y + 20, z.b - 20, Farben.TEXT_GRAU);
        } else if (tab == 0) {
            feed(z, y, unten);
        } else {
            profil.zeichnen(z, y, unten);
        }
        if (Pixelgram.postetGerade()) {
            String t = "Wird gepostet …";
            int pb = z.font.width(t) + 26;
            z.rund(z.x + (z.b - pb) / 2f, y + 2, pb, 15, 7.5f, 0xE8202024);
            Bausteine.laden(z, z.x + (z.b - pb) / 2 + 10, y + 9, Farben.WEISS);
            z.text(t, z.x + (z.b - pb) / 2 + 18, y + 6, Farben.WEISS);
        }
        leiste(z);
        fehlerZeigen(z);
        PostKarte.menueZeichnen(z);
    }

    /** Warum Pixelgram gerade nicht geht – oder null. */
    static String hinweis() {
        if (!Relay.angemeldet()) {
            return Relay.zustand() == Relay.Zustand.VERBINDET ? "Verbinde mit dem Server …"
                    : "Nicht mit dem HandyMod-Server verbunden. Öffne den Messenger, tippe oben links auf dein Bitmoji und dann auf "
                            + "„HandyMod-Server benutzen“ – Pixelgram läuft über denselben Server.";
        }
        if (!Relay.serverPixelgram()) {
            return "Dein HandyMod-Server ist zu alt für Pixelgram. Bitte den Relay aktualisieren (ab Version 0.14).";
        }
        return null;
    }

    private void feed(Zeichner z, int oben, int unten) {
        if (!Pixelgram.feedGeladen() && !Pixelgram.feedLaedt()) {
            Pixelgram.feedLaden();
        }
        List<Pixelgram.Post> l = Pixelgram.feed();
        int y = feedRolle.beginnen(z, oben, unten);
        if (l.isEmpty()) {
            if (Pixelgram.feedGeladen()) {
                z.textMitte("Noch keine Beiträge.", z.x + z.b / 2, y + 30, Farben.TEXT);
                z.textMitte("Sei der Erste!", z.x + z.b / 2, y + 42, Farben.TEXT_GRAU);
                int bb = 90;
                z.rund(z.x + (z.b - bb) / 2f, y + 58, bb, 18, 9f, Farben.BLAU);
                z.textMitte("Foto posten", z.x + z.b / 2, y + 63, Farben.WEISS);
                feedRolle.klickbar(z, z.x + (z.b - bb) / 2, y + 58, bb, 18, PixelgramSeite::neuerPost);
                y += 90;
            } else {
                Bausteine.laden(z, z.x + z.b / 2, y + 30, Farben.TEXT_GRAU);
                y += 60;
            }
        }
        for (Pixelgram.Post p : l) {
            y += PostKarte.zeichnen(z, feedRolle, p, z.x, y, z.b, true);
            z.rechteck(z.x, y, z.b, 1, Farben.LINIE);
            y += 5;
        }
        if (Pixelgram.feedMehr()) {
            if (feedRolle.sichtbar(y, 20)) {
                Pixelgram.mehrLaden();
            }
            Bausteine.laden(z, z.x + z.b / 2, y + 10, Farben.TEXT_GRAU);
            y += 24;
        } else if (!l.isEmpty()) {
            z.textMitte("Du bist auf dem neuesten Stand ✔", z.x + z.b / 2, y + 4, Farben.TEXT_GRAU);
            y += 18;
        }
        feedRolle.beenden(z, y);
    }

    /** Leiste unten: Feed | Neu | Profil. */
    private void leiste(Zeichner z) {
        int y = z.y + z.h - NAV - 8;
        z.rechteck(z.x, y, z.b, NAV + 8, Farben.HINTERGRUND);
        z.rechteck(z.x, y, z.b, 1, Farben.LINIE);
        int w = z.b / 3;
        // Feed (Haus)
        int hx = z.x + w / 2;
        int farbe = tab == 0 ? Farben.TEXT : Farben.TEXT_GRAU;
        haus(z, hx, y + 12, farbe);
        z.klickbar(z.x, y, w, NAV, () -> {
            if (tab == 0) {
                feedRolle.nachOben();
                Pixelgram.feedLaden(); // nochmal tippen = neu laden
            }
            tab = 0;
        });
        // Neu
        int nx = z.x + w + w / 2;
        z.rund(nx - 7, y + 5, 14, 14, 4f, Farben.TEXT_GRAU);
        z.rund(nx - 5.7f, y + 6.3f, 11.4f, 11.4f, 3f, Farben.HINTERGRUND);
        z.textMitte("+", nx, y + 8, Farben.TEXT_GRAU);
        z.klickbar(z.x + w, y, w, NAV, PixelgramSeite::neuerPost);
        // Profil (eigenes Bitmoji)
        int ix = z.x + 2 * w + w / 2;
        if (tab == 1) {
            z.kreis(ix, y + 12, 8.5f, Farben.TEXT);
        }
        Bitmoji.kopf(z, null, Relay.ichSkin(), ix - 7, y + 5, 14, 0);
        z.klickbar(z.x + 2 * w, y, z.b - 2 * w, NAV, () -> {
            if (tab != 1) {
                profil.neuLaden();
            }
            tab = 1;
        });
    }

    private static void haus(Zeichner z, int cx, int cy, int f) {
        for (int i = 0; i < 6; i++) {
            z.rechteck(cx - i, cy - 6 + i, 2 * i + 1, 1, f);
        }
        z.rechteck(cx - 5, cy, 11, 7, f);
        z.rechteck(cx - 1, cy + 3, 3, 4, Farben.HINTERGRUND);
    }

    /** Kamera im Post-Modus öffnen. */
    static void neuerPost() {
        if (hinweis() != null) {
            return;
        }
        HandyIntegration.oeffnen(MessengerSeite.kameraFuer(MessengerSeite.POST_MODUS));
    }

    /** Fehlermeldung des Relays kurz unten einblenden. */
    static void fehlerZeigen(Zeichner z) {
        String f = Pixelgram.fehler();
        if (f == null) {
            return;
        }
        List<net.minecraft.util.FormattedCharSequence> zeilen = z.umbrechen(f, z.b - 30);
        int h = zeilen.size() * 10 + 8;
        int y = z.y + z.h - NAV - 14 - h;
        z.rund(z.x + 8, y, z.b - 16, h, 7f, 0xF0202024);
        for (int i = 0; i < zeilen.size(); i++) {
            z.zeile(zeilen.get(i), z.x + 15, y + 5 + i * 10, 0xFFFF9F0A);
        }
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return tab == 0 ? feedRolle.rad(delta) : profil.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        return tab == 1 && profil.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return tab == 1 && profil.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return tab == 1 && profil.textAktiv();
    }

    @Override
    public void fokusLoesen() {
        profil.fokusLoesen();
    }
}
