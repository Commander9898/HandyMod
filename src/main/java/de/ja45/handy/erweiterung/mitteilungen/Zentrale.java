package de.ja45.handy.erweiterung.mitteilungen;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.musik.Musik;
import de.ja45.handy.erweiterung.musik.MusikSeite;
import de.ja45.handy.erweiterung.musik.Symbole;
import de.ja45.handy.erweiterung.taschenlampe.Taschenlampe;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.ItemZeichnen;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.mod.ui.seiten.KameraSeite;
import de.ja45.handy.mod.ui.seiten.SperrSeite;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Mitteilungszentrale (Tippen oben links/Mitte auf die Statusleiste) und Kontrollzentrum (oben rechts) wie
 * beim iPhone. Auf dem Sperrbildschirm gibt es unten Taschenlampe und Kamera.
 */
public final class Zentrale {
    public enum Ebene { KEINE, MITTEILUNGEN, KONTROLL }

    private static final DateTimeFormatter UHR = DateTimeFormatter.ofPattern("H:mm");
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN);
    private static final int LEISTE = 14;
    private static Ebene ebene = Ebene.KEINE;
    private static Ebene zuletzt = Ebene.KEINE;

    private Zentrale() {
    }

    public static Ebene ebene() {
        return ebene;
    }

    public static void oeffnen(Ebene e) {
        ebene = e;
        if (e == Ebene.MITTEILUNGEN) {
            ROLLE.nachOben();
            Mitteilungen.gelesen();
        }
    }

    public static void schliessen() {
        ebene = Ebene.KEINE;
    }

    /** Wird nach der Statusleiste gezeichnet (also über der App, unter dem Home-Balken). */
    public static void zeichnen(Zeichner z, HandyAnzeige handy) {
        boolean sperre = handy.aktuelle() instanceof SperrSeite;
        if (sperre && ebene == Ebene.KEINE) {
            sperrListe(z);
            sperrKnoepfe(z);
        }
        if (!sperre && ebene == Ebene.KEINE) {
            banner(z);
        }
        float ziel = ebene == Ebene.KEINE ? 0f : 1f;
        float t = Bausteine.animiert("zentrale", ziel, 9f);
        if (ebene != Ebene.KEINE) {
            zuletzt = ebene;
        }
        if (t > 0.01f) {
            if (zuletzt == Ebene.MITTEILUNGEN) {
                mitteilungen(z, t);
            } else {
                kontroll(z, t);
            }
        }
        // Statusleiste: links/Mitte = Mitteilungen, rechts = Kontrollzentrum
        int rechtsB = z.b / 3;
        z.klickbar(z.x, z.y, z.b - rechtsB, LEISTE, () -> oeffnen(ebene == Ebene.MITTEILUNGEN ? Ebene.KEINE : Ebene.MITTEILUNGEN));
        z.klickbar(z.x + z.b - rechtsB, z.y, rechtsB, LEISTE, () -> oeffnen(ebene == Ebene.KONTROLL ? Ebene.KEINE : Ebene.KONTROLL));
        // Ungelesen: kleiner Punkt in der Statusleiste
        if (Mitteilungen.ungelesen() > 0 && ebene != Ebene.MITTEILUNGEN) {
            z.kreis(z.x + 40, z.y + 6, 2.2f, 0xFFFF453A);
        }
        if (Taschenlampe.an()) {
            z.kreis(z.x + z.b - rechtsB - 4, z.y + 6, 2.2f, 0xFFFFD60A);
        }
        // zuletzt: grüne Anruf-Pille oben links (gewinnt gegen das Antippen der Statusleiste)
        anrufPille(z, handy);
    }

    // ------------------------------------------------------------------ Mitteilungszentrale

    private static void mitteilungen(Zeichner z, float t) {
        int versatz = Math.round((1 - t) * -z.h);
        int y0 = z.y + versatz;
        z.rechteck(z.x, y0, z.b, z.h, Bausteine.mischen(0x00000000, 0xEA101018, 1f));
        // Alles darunter abfangen, nur eigene Knöpfe wirken
        z.klickbar(z.x, z.y + LEISTE, z.b, z.h - LEISTE, () -> { });
        int x = z.x + 6;
        int b = z.b - 12;
        LocalTime jetzt = LocalTime.now();
        z.textMitte(java.time.LocalDate.now().format(DATUM), z.x + z.b / 2, y0 + 16, 0xD0FFFFFF);
        String uhr = jetzt.format(UHR);
        float skala = 2.6f;
        int ub = Math.round(z.font.width(uhr) * skala);
        Bausteine.textSkaliert(z, uhr, z.x + (z.b - ub) / 2, y0 + 30, skala, Farben.WEISS);
        int y = y0 + 58;
        if (de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.aktiv()) {
            y = anrufKarte(z, x, y, b) + 6;
        }
        // Jetzt läuft (Musik)
        if (de.ja45.handy.erweiterung.spotify.Spotify.aktiv()) {
            y = de.ja45.handy.erweiterung.spotify.SpotifyKarte.zeichnen(z, x, y, b, Zentrale::schliessen) + 6;
        }
        Musik.Lied l = Musik.aktuell();
        if (l != null) {
            y = musikKarte(z, x, y, b) + 6;
        }
        List<Mitteilungen.Mitteilung> alle = Mitteilungen.alle();
        if (alle.isEmpty()) {
            z.textMitte("Keine älteren Mitteilungen", z.x + z.b / 2, y + 10, 0x90FFFFFF);
        } else {
            z.text("Mitteilungen", x + 2, y, Farben.WEISS);
            z.textRechts("Alle löschen", x + b - 2, y, 0xC0FFFFFF);
            z.klickbar(x + b - 60, y - 3, 60, 13, Mitteilungen::alleLoeschen);
            y += 11;
            // Liste rollt mit dem Mausrad – auch die älteren sind erreichbar
            int kh = 34;
            int ry = ROLLE.beginnen(z, y, y0 + z.h - 18) - 2;
            for (Mitteilungen.Mitteilung m : alle) {
                if (ROLLE.sichtbar(ry, kh)) {
                    karte(z, m, x, ry, b, kh, ROLLE);
                }
                ry += kh + 4;
            }
            ROLLE.beenden(z, ry);
            Mitteilungen.gelesen(); // was hier zu sehen ist, gilt als gelesen – auch wenn es gerade erst kommt
        }
        // Griff unten zum Schließen
        z.rund(z.x + z.b / 2f - 18, y0 + z.h - 9, 36, 3, 1.5f, 0x90FFFFFF);
        z.klickbar(z.x, y0 + z.h - 16, z.b, 16, Zentrale::schliessen);
    }

    private static final de.ja45.handy.erweiterung.ui.Rollbereich ROLLE = new de.ja45.handy.erweiterung.ui.Rollbereich();

    /** Mausrad: Ist die Mitteilungszentrale offen, rollt sie – nicht die App darunter. */
    public static boolean rad(double delta) {
        if (ebene == Ebene.KEINE) {
            return false;
        }
        if (ebene == Ebene.MITTEILUNGEN) {
            ROLLE.rad(delta);
        }
        return true;
    }

    private static void klick(Zeichner z, de.ja45.handy.erweiterung.ui.Rollbereich r, int x, int y, int b, int h, Runnable a) {
        if (r == null) {
            z.klickbar(x, y, b, h, a);
        } else {
            r.klickbar(z, x, y, b, h, a);
        }
    }

    private static void karte(Zeichner z, Mitteilungen.Mitteilung m, int x, int y, int b, int h, de.ja45.handy.erweiterung.ui.Rollbereich r) {
        z.rund(x, y, b, h, 9f, 0xC03A3A44);
        Bausteine.icon(z, m.symbol(), x + 6, y + 6, 14);
        z.text(z.gekuerzt(m.app().toUpperCase(Locale.GERMAN), b - 60), x + 24, y + 5, 0xB0FFFFFF);
        z.textRechts(Mitteilungen.vor(m.zeit()), x + b - 14, y + 5, 0x90FFFFFF);
        z.text(z.gekuerzt(m.titel(), b - 30), x + 24, y + 15, Farben.WEISS);
        z.text(z.gekuerzt(m.text(), b - 30), x + 24, y + 24, 0xD0FFFFFF);
        klick(z, r, x, y, b - 14, h, () -> {
            schliessen();
            Mitteilungen.entfernen(m);
            if (m.aktion() != null) {
                if (HandyMod.anzeige().aktuelle() instanceof SperrSeite) {
                    HandyMod.anzeige().home();
                }
                m.aktion().run();
            }
        });
        z.text("×", x + b - 9, y + 4, 0x90FFFFFF);
        klick(z, r, x + b - 14, y, 14, 14, () -> Mitteilungen.entfernen(m));
    }

    private static int musikKarte(Zeichner z, int x, int y, int b) {
        Musik.Lied l = Musik.aktuell();
        int h = 40;
        z.rund(x, y, b, h, 9f, 0xC03A3A44);
        z.rund(x + 6, y + 6, 28, 28, 5f, 0xFF1C1C1E);
        ItemZeichnen.item(z, l.platte(), x + 10, y + 10, 20);
        z.text(z.gekuerzt(l.titel(), b - 90), x + 40, y + 9, Farben.WEISS);
        z.text(z.gekuerzt(l.kuenstler(), b - 90), x + 40, y + 20, 0xB0FFFFFF);
        float cx = x + b - 46;
        Symbole.zurueck(z, cx, y + 20, 7, Farben.WEISS);
        if (Musik.spielt()) {
            Symbole.pause(z, cx + 18, y + 20, 9, Farben.WEISS);
        } else {
            Symbole.abspielen(z, cx + 18, y + 20, 9, Farben.WEISS);
        }
        Symbole.weiter(z, cx + 36, y + 20, 7, Farben.WEISS);
        z.klickbar(x, y, b - 58, h, () -> {
            schliessen();
            MusikSeite.oeffnen();
        });
        z.klickbar((int) cx - 8, y, 16, h, Musik::zurueck);
        z.klickbar((int) cx + 10, y, 16, h, Musik::abspielenPause);
        z.klickbar((int) cx + 28, y, 16, h, Musik::weiter);
        return y + h;
    }

    // ------------------------------------------------------------------ Kontrollzentrum

    private static void kontroll(Zeichner z, float t) {
        int alpha = Math.round(0xE0 * t);
        z.rechteck(z.x, z.y, z.b, z.h, (alpha << 24) | 0x0E0E14);
        z.klickbar(z.x, z.y + LEISTE, z.b, z.h - LEISTE, Zentrale::schliessen);
        int versatz = Math.round((1 - t) * -40);
        int x = z.x + 8;
        int b = z.b - 16;
        int y = z.y + 24 + versatz;
        int luecke = 6;
        int k = (b - luecke) / 2;           // große Kachel
        int s = (k - luecke) / 2;           // kleine Kachel

        // Musik (große Kachel)
        kachel(z, x, y, k, k, 0xD02C2C34);
        Musik.Lied l = Musik.aktuell();
        if (l != null) {
            ItemZeichnen.item(z, l.platte(), x + 6, y + 6, 14);
            z.text(z.gekuerzt(l.titel(), k - 12), x + 6, y + 24, Farben.WEISS);
            z.text(z.gekuerzt(l.kuenstler(), k - 12), x + 6, y + 34, 0xA0FFFFFF);
        } else {
            z.text("Nicht", x + 6, y + 10, 0xA0FFFFFF);
            z.text("aktiv", x + 6, y + 20, 0xA0FFFFFF);
        }
        float my = y + k - 14;
        Symbole.zurueck(z, x + k / 2f - 18, my, 7, Farben.WEISS);
        if (Musik.spielt()) {
            Symbole.pause(z, x + k / 2f, my, 9, Farben.WEISS);
        } else {
            Symbole.abspielen(z, x + k / 2f, my, 9, Farben.WEISS);
        }
        Symbole.weiter(z, x + k / 2f + 18, my, 7, Farben.WEISS);
        z.klickbar(x, y, k, k - 26, () -> {
            schliessen();
            MusikSeite.oeffnen();
        });
        z.klickbar(x, (int) my - 10, k / 3, 22, Musik::zurueck);
        z.klickbar(x + k / 3, (int) my - 10, k / 3, 22, Musik::abspielenPause);
        z.klickbar(x + 2 * k / 3, (int) my - 10, k / 3, 22, Musik::weiter);

        // vier kleine Kacheln rechts
        int rx = x + k + luecke;
        kleineKachel(z, rx, y, s, Taschenlampe.an(), 0xFFFFFFFF, "Licht", Zentrale::lampeSymbol, Taschenlampe::umschalten);
        kleineKachel(z, rx + s + luecke, y, s, Mitteilungen.nichtStoeren(), 0xFF5E5CE6, "Ruhe", Zentrale::mondSymbol,
                Mitteilungen::nichtStoerenUmschalten);
        kleineKachel(z, rx, y + s + luecke, s, false, 0, "Kamera", Zentrale::kameraSymbol, () -> {
            schliessen();
            HandyIntegration.oeffnen(new KameraSeite());
        });
        kleineKachel(z, rx + s + luecke, y + s + luecke, s, false, 0, "Rechner", Zentrale::rechnerSymbol, () -> {
            schliessen();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.rechner.RechnerSeite());
        });
        y += k + luecke;

        // Lautstärke-Regler (Plattenspieler) – senkrecht wie beim iPhone, hier waagerecht für schmale Handys
        int rh = 26;
        kachel(z, x, y, b, rh, 0xD02C2C34);
        float vol = Musik.lautstaerke();
        z.rund(x + 1, y + 1, (b - 2) * vol, rh - 2, 8f, 0xE0FFFFFF);
        z.text("♪ Musik " + Math.round(vol * 100) + " %", x + 8, y + 9, vol > 0.45f ? 0xFF000000 : Farben.WEISS);
        int stufen = 20;
        for (int i = 0; i <= stufen; i++) {
            final float w = i / (float) stufen;
            z.klickbar(Math.round(x + b * w - b / (2f * stufen)), y, Math.max(1, b / stufen), rh, () -> Musik.lautstaerke(w));
        }
        y += rh + luecke + 4;
        z.textMitte("Tippe daneben zum Schließen", z.x + z.b / 2, y, 0x70FFFFFF);
    }

    private static void kachel(Zeichner z, int x, int y, int b, int h, int farbe) {
        z.rund(x, y, b, h, 10f, farbe);
    }

    private interface Symbol {
        void zeichnen(Zeichner z, float cx, float cy, int farbe);
    }

    private static void kleineKachel(Zeichner z, int x, int y, int s, boolean an, int anFarbe, String name, Symbol symbol, Runnable aktion) {
        z.rund(x, y, s, s, s / 2f, an ? anFarbe : 0xD02C2C34);
        int f = an ? (anFarbe == 0xFFFFFFFF ? 0xFF1C1C1E : Farben.WEISS) : Farben.WEISS;
        symbol.zeichnen(z, x + s / 2f, y + s / 2f - 3, f);
        z.textKleinMitte(name, x + s / 2, y + s - 9, 0.75f, an && anFarbe == 0xFFFFFFFF ? 0xFF1C1C1E : 0xC0FFFFFF);
        z.klickbar(x, y, s, s, aktion);
    }

    static void lampeSymbol(Zeichner z, float cx, float cy, int f) {
        z.rund(cx - 3, cy - 6, 6, 3, 1f, f);
        z.rund(cx - 2, cy - 3, 4, 9, 1f, f);
        z.kreis(cx, cy + 1, 0.9f, Taschenlampe.an() ? 0xFFFFD60A : 0xFF555555);
    }

    static void mondSymbol(Zeichner z, float cx, float cy, int f) {
        z.kreis(cx, cy, 5f, f);
        z.kreis(cx + 2.5f, cy - 2f, 4.3f, Mitteilungen.nichtStoeren() ? 0xFF5E5CE6 : 0xFF2C2C34);
    }

    static void kameraSymbol(Zeichner z, float cx, float cy, int f) {
        z.rund(cx - 6, cy - 3.5f, 12, 8, 2f, f);
        z.rund(cx - 2.5f, cy - 5.5f, 5, 2.5f, 1f, f);
        z.kreis(cx, cy + 0.5f, 2.3f, 0xFF2C2C34);
    }

    static void rechnerSymbol(Zeichner z, float cx, float cy, int f) {
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                z.kreis(cx - 4 + i * 4, cy - 4 + j * 4, 1.2f, i == 2 ? 0xFFFF9F0A : f);
            }
        }
    }

    // ------------------------------------------------------------------ Banner & Sperrbildschirm

    /** Grüne Pille oben, solange ein Anruf läuft und gerade eine andere Seite offen ist (wie beim iPhone). */
    private static void anrufPille(Zeichner z, HandyAnzeige handy) {
        if (!de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.aktiv()
                || handy.aktuelle() instanceof de.ja45.handy.erweiterung.messenger.AnrufSeite
                || handy.aktuelle() instanceof de.ja45.handy.erweiterung.messenger.GruppenAnrufSeite) {
            if (!de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.aktiv()) {
                de.ja45.handy.erweiterung.webapp.SprachPille.imHandy(z, handy);
            }
            return;
        }
        String t = de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.verbunden()
                ? de.ja45.handy.erweiterung.messenger.AnrufSeite.zeit(de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.dauerMs())
                : de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.klingelt() ? de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.titel() : "…";
        int w = z.font.width(t) + 20;
        // Rot, solange der eigene Bildschirm geteilt wird
        z.rund(z.x + 4, z.y + 2, w, 11, 5.5f, de.ja45.handy.erweiterung.messenger.SchirmGross.teilt() ? 0xFFFF3B30 : 0xFF30D158);
        de.ja45.handy.erweiterung.musik.Symbole.telefon(z, z.x + 11, z.y + 7.5f, 7, 0xFFFFFFFF);
        z.text(t, z.x + 18, z.y + 4, 0xFFFFFFFF);
        z.klickbar(z.x + 2, z.y, w + 4, 14, de.ja45.handy.erweiterung.messenger.AnrufRueckkehr::zurueck);
    }

    /** Karte „Laufender Anruf“ (Sperrbildschirm und Mitteilungszentrale). Liefert das Ende. */
    private static int anrufKarte(Zeichner z, int x, int y, int b) {
        String mit = de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.titel();
        String zeile = de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.zeile();
        int h = 34;
        boolean ueber = z.ueber(x, y, b, h);
        boolean teilt = de.ja45.handy.erweiterung.messenger.SchirmGross.teilt();
        z.rund(x, y, b, h, 9f, teilt ? (ueber ? 0xF0E8483C : 0xE0D92D20) : ueber ? 0xF038C060 : 0xE030A050);
        z.kreis(x + 15, y + h / 2f, 9, 0xFFFFFFFF);
        de.ja45.handy.erweiterung.musik.Symbole.telefon(z, x + 15, y + h / 2f, 9, teilt ? 0xFFD92D20 : 0xFF30A050);
        int platz = b - (teilt ? 78 : 40);
        z.text(z.gekuerzt(mit == null ? "Anruf" : mit, platz), x + 30, y + 7, Farben.WEISS);
        z.text(z.gekuerzt(teilt ? "Du teilst" : zeile, platz), x + 30, y + 19, 0xE0FFFFFF);
        z.klickbar(x, y, b, h, de.ja45.handy.erweiterung.messenger.AnrufRueckkehr::zurueck);
        if (teilt) {
            // Schnell beenden, ohne erst in den Anruf zu gehen
            z.rund(x + b - 42, y + 9, 36, 16, 8f, Farben.WEISS);
            z.textMitte("Stopp", x + b - 24, y + 13, 0xFFD92D20);
            z.klickbar(x + b - 44, y + 5, 40, 24, de.ja45.handy.erweiterung.messenger.SchirmGross::teilenBeenden);
        } else {
            z.textRechts("›", x + b - 8, y + 13, Farben.WEISS);
        }
        return y + h;
    }

    /** Banner oben, wenn eine Mitteilung eintrifft – gleitet herein und nach 4,5 s wieder hinaus. */
    private static void banner(Zeichner z) {
        Mitteilungen.Mitteilung m = Mitteilungen.banner();
        if (m == null) {
            return;
        }
        long alter = System.currentTimeMillis() - m.zeit();
        long rest = Mitteilungen.BANNER_MS - alter;
        float rein = Math.min(1f, alter / 250f);
        float raus = Math.min(1f, rest / 250f);
        float t = Math.max(0f, Math.min(rein, raus));
        t = 1 - (1 - t) * (1 - t); // weich auslaufen
        int x = z.x + 5;
        int b = z.b - 10;
        int h = 36;
        int y = Math.round(z.y + LEISTE + 3 - (1 - t) * (h + LEISTE + 10));
        z.rund(x, y + 1, b, h, 10f, 0x50000000);
        z.rund(x, y, b, h, 10f, 0xF02C2C30);
        Bausteine.icon(z, m.symbol(), x + 6, y + 6, 14);
        z.text(z.gekuerzt(m.app().toUpperCase(Locale.GERMAN), b - 60), x + 24, y + 5, 0xB0FFFFFF);
        z.textRechts("jetzt", x + b - 6, y + 5, 0x90FFFFFF);
        z.text(z.gekuerzt(m.titel(), b - 30), x + 24, y + 15, Farben.WEISS);
        z.text(z.gekuerzt(m.text(), b - 30), x + 24, y + 25, 0xD0FFFFFF);
        if (t > 0.9f) {
            z.klickbar(x, y, b, h, () -> {
                Mitteilungen.bannerWeg();
                Mitteilungen.entfernen(m);
                if (m.aktion() != null) {
                    m.aktion().run();
                }
            });
        }
    }

    /** Mitteilungen auf dem Sperrbildschirm unter der Uhr, neueste oben, wie beim iPhone. */
    private static void sperrListe(Zeichner z) {
        int x = z.x + 6;
        int b = z.b - 12;
        int y = z.y + Math.round(z.h * 0.25f);
        int unten = z.y + z.h - 52; // Platz für Taschenlampe/Kamera
        if (de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.aktiv()) {
            y = anrufKarte(z, x, y, b) + 6;
        }
        if (de.ja45.handy.erweiterung.spotify.Spotify.aktiv() && y + 56 < unten) {
            y = de.ja45.handy.erweiterung.spotify.SpotifyKarte.zeichnen(z, x, y, b, null) + 6;
        }
        if (Musik.aktuell() != null && y + 52 < unten) {
            y = musikKarte(z, x, y, b) + 6;
        }
        List<Mitteilungen.Mitteilung> alle = Mitteilungen.alle();
        int kh = 34;
        int gezeigt = 0;
        for (Mitteilungen.Mitteilung m : alle) {
            int platzFuerStapel = alle.size() - gezeigt > 1 ? 6 : 0;
            if (y + kh + platzFuerStapel > unten) {
                break;
            }
            int neu = alle.size() - gezeigt - 1;
            boolean letzte = y + 2 * kh + 4 + 6 > unten && neu > 0;
            if (letzte) {
                // gestapelt wie beim iPhone: angedeutete Karten dahinter
                z.rund(x + 10, y + kh + 3, b - 20, 5, 4f, 0x803A3A44);
                z.rund(x + 5, y + kh, b - 10, 5, 4f, 0xA03A3A44);
            }
            karte(z, m, x, y, b, kh, null);
            gezeigt++;
            y += kh + 4;
            if (letzte) {
                z.textMitte("+ " + neu + " weitere", z.x + z.b / 2, y + 4, 0xC0FFFFFF);
                z.klickbar(x, y, b, 14, () -> oeffnen(Ebene.MITTEILUNGEN));
                break;
            }
        }
    }

    private static void sperrKnoepfe(Zeichner z) {
        int r = 12;
        int y = z.y + z.h - 34;
        float lx = z.x + 22;
        float rx = z.x + z.b - 22;
        boolean an = Taschenlampe.an();
        z.kreis(lx, y, r, an ? 0xFFFFFFFF : 0x90000000);
        lampeSymbol(z, lx, y, an ? 0xFF1C1C1E : Farben.WEISS);
        z.klickbar((int) lx - r, y - r, 2 * r, 2 * r, Taschenlampe::umschalten);
        z.kreis(rx, y, r, 0x90000000);
        kameraSymbol(z, rx, y, Farben.WEISS);
        z.klickbar((int) rx - r, y - r, 2 * r, 2 * r, () -> {
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new KameraSeite());
        });
    }
}
