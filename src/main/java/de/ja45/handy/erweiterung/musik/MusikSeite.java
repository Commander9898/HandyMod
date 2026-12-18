package de.ja45.handy.erweiterung.musik;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.ItemZeichnen;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;

/** Musik-App im iPhone-Stil: Bibliothek mit Mini-Player unten, „Jetzt läuft“ mit großem Cover. */
public final class MusikSeite implements Seite {
    private static final int ROSA = 0xFFFA2D48;
    private final Rollbereich scroll = new Rollbereich();
    private boolean jetztLaeuft;

    public MusikSeite() {
    }

    public MusikSeite(boolean jetztLaeuft) {
        this.jetztLaeuft = jetztLaeuft && Musik.aktuell() != null;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        if (jetztLaeuft && Musik.aktuell() != null) {
            jetztLaeuft(z);
            return;
        }
        jetztLaeuft = false;
        bibliothek(z);
    }

    // ------------------------------------------------------------------ Bibliothek

    private void bibliothek(Zeichner z) {
        int y0 = Bausteine.seite(z, "Musik");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        List<Musik.Lied> lieder = Musik.bibliothek();
        boolean mini = Musik.aktuell() != null;
        int miniH = mini ? 30 : 0;
        int y = scroll.beginnen(z, y0);
        if (lieder.isEmpty()) {
            y = Bausteine.absatz(z, "Die Musik ist in einer Welt verfügbar.", x + 4, y + 4, b - 8, Farben.TEXT_GRAU);
            scroll.beenden(z, y);
            return;
        }
        // Alle abspielen / Zufall
        int kb = (b - 6) / 2;
        Bausteine.karte(z, x, y, kb, 20);
        Symbole.abspielen(z, x + kb / 2f - 18, y + 10, 7, ROSA);
        z.text("Abspielen", x + kb / 2 - 10, y + 6, ROSA);
        scroll.klickbar(z, x, y, kb, 20, () -> {
            if (Musik.zufall()) {
                Musik.zufallUmschalten();
            }
            Musik.spielen(lieder.get(0));
        });
        Bausteine.karte(z, x + kb + 6, y, kb, 20);
        Symbole.zufall(z, x + kb + 6 + kb / 2f - 20, y + 10, 8, ROSA);
        z.text("Zufällig", x + kb + 6 + kb / 2 - 10, y + 6, ROSA);
        scroll.klickbar(z, x + kb + 6, y, kb, 20, () -> {
            if (!Musik.zufall()) {
                Musik.zufallUmschalten();
            }
            Musik.spielen(lieder.get((int) (Math.random() * lieder.size())));
            jetztLaeuft = true;
        });
        y += 28;
        int h = 28;
        Musik.Lied jetzt = Musik.aktuell();
        for (int i = 0; i < lieder.size(); i++) {
            Musik.Lied l = lieder.get(i);
            int zy = y + i * h;
            if (!scroll.sichtbar(zy, h)) {
                continue;
            }
            if (scroll.ueber(z, x, zy, b, h)) {
                z.rund(x - 2, zy, b + 4, h, 6f, Farben.FLAECHE);
            }
            z.rund(x, zy + 3, 22, 22, 4f, 0xFF2A2A2E);
            ItemZeichnen.item(z, l.platte(), x + 3, zy + 6, 16);
            boolean laeuft = l == jetzt;
            z.text(z.gekuerzt(l.titel(), b - 62), x + 28, zy + 5, laeuft ? ROSA : Farben.TEXT);
            z.text(z.gekuerzt(l.kuenstler(), b - 62), x + 28, zy + 15, Farben.TEXT_GRAU);
            z.textRechts(Musik.zeit(l.laengeSek()), x + b - 2, zy + 10, Farben.TEXT_GRAU);
            if (i < lieder.size() - 1) {
                Bausteine.linie(z, x + 28, zy + h - 1, b - 28);
            }
            scroll.klickbar(z, x, zy, b, h, () -> {
                Musik.spielen(l);
                jetztLaeuft = true;
            });
        }
        y += lieder.size() * h + 6 + miniH;
        scroll.beenden(z, y);
        if (mini) {
            miniPlayer(z, z.x + 4, z.y + z.h - miniH - 12, z.b - 8, miniH);
        }
    }

    private void miniPlayer(Zeichner z, int x, int y, int b, int h) {
        Musik.Lied l = Musik.aktuell();
        z.rund(x, y, b, h, 9f, 0xF02C2C2E);
        z.rund(x + 4, y + 4, h - 8, h - 8, 4f, 0xFF1C1C1E);
        ItemZeichnen.item(z, l.platte(), x + 4 + (h - 8 - 16) / 2f, y + 4 + (h - 8 - 16) / 2f, 16);
        z.text(z.gekuerzt(l.titel(), b - h - 44), x + h + 2, y + h / 2 - 4, Farben.TEXT);
        float px = x + b - 32;
        if (Musik.spielt()) {
            Symbole.pause(z, px, y + h / 2f, 9, Farben.WEISS);
        } else {
            Symbole.abspielen(z, px, y + h / 2f, 9, Farben.WEISS);
        }
        Symbole.weiter(z, x + b - 13, y + h / 2f, 8, Farben.WEISS);
        z.klickbar(x, y, b - 44, h, () -> jetztLaeuft = true);
        z.klickbar((int) px - 8, y, 16, h, Musik::abspielenPause);
        z.klickbar(x + b - 24, y, 22, h, Musik::weiter);
    }

    // ------------------------------------------------------------------ Jetzt läuft

    private void jetztLaeuft(Zeichner z) {
        Musik.Lied l = Musik.aktuell();
        // Hintergrund: dunkler Verlauf
        for (int i = 0; i < z.h; i += 4) {
            z.rechteck(z.x, z.y + i, z.b, 4, Bausteine.mischen(0xFF3A1D2B, 0xFF0B0B0F, i / (float) z.h));
        }
        int kopf = z.kopf("", () -> jetztLaeuft = false);
        int x = z.x + 12;
        int b = z.b - 24;
        int y = z.y + kopf + 4;
        // Cover: große Schallplatte, dreht sich beim Abspielen
        int cover = Math.min(b, z.h / 2 - 20);
        int cx = z.x + z.b / 2;
        z.rund(cx - cover / 2f, y, cover, cover, 10f, 0xFF1C1C1E);
        float drehung = Musik.spielt() ? (System.currentTimeMillis() % 6000) / 6000f * 360f : 0f;
        z.g.pose().pushMatrix();
        z.g.pose().translate(cx, y + cover / 2f);
        z.g.pose().rotate((float) Math.toRadians(drehung));
        float g = cover * 0.78f;
        ItemZeichnen.item(z, l.platte(), -g / 2, -g / 2, g);
        z.g.pose().popMatrix();
        y += cover + 12;
        Bausteine.textPassend(z, l.titel(), x, y, b, 1.4f, 1f, Farben.WEISS);
        z.text(z.gekuerzt(l.kuenstler(), b), x, y + 14, 0xC0FFFFFF);
        y += 30;
        // Fortschritt
        float anteil = Math.min(1f, Musik.sekunden() / Math.max(1f, l.laengeSek()));
        z.rund(x, y, b, 3, 1.5f, 0x40FFFFFF);
        z.rund(x, y, b * anteil, 3, 1.5f, 0xE0FFFFFF);
        z.kreis(x + b * anteil, y + 1.5f, Musik.spielt() ? 2.5f : 2f, Farben.WEISS);
        z.text(Musik.zeit(Musik.sekunden()), x, y + 6, 0xA0FFFFFF);
        z.textRechts("-" + Musik.zeit(l.laengeSek() - Musik.sekunden()), x + b, y + 6, 0xA0FFFFFF);
        y += 26;
        // Steuerung
        int mitte = z.x + z.b / 2;
        float gs = 14;
        Symbole.zurueck(z, mitte - 42, y + 8, gs, Farben.WEISS);
        if (Musik.spielt()) {
            Symbole.pause(z, mitte, y + 8, gs + 4, Farben.WEISS);
        } else {
            Symbole.abspielen(z, mitte, y + 8, gs + 4, Farben.WEISS);
        }
        Symbole.weiter(z, mitte + 42, y + 8, gs, Farben.WEISS);
        z.klickbar(mitte - 56, y - 4, 28, 24, Musik::zurueck);
        z.klickbar(mitte - 14, y - 4, 28, 24, Musik::abspielenPause);
        z.klickbar(mitte + 28, y - 4, 28, 24, Musik::weiter);
        y += 30;
        // Lautstärke (Plattenspieler-Regler)
        float vol = Musik.lautstaerke();
        int lx = x + 10;
        int lb = b - 20;
        z.rund(lx, y, lb, 3, 1.5f, 0x40FFFFFF);
        z.rund(lx, y, lb * vol, 3, 1.5f, 0xE0FFFFFF);
        z.kreis(lx + lb * vol, y + 1.5f, 3f, Farben.WEISS);
        z.text("-", x, y - 3, 0xA0FFFFFF);
        z.textRechts("+", x + b, y - 3, 0xA0FFFFFF);
        int schritte = 20;
        for (int i = 0; i <= schritte; i++) {
            final float wert = i / (float) schritte;
            z.klickbar(Math.round(lx + lb * wert - lb / (2f * schritte)), y - 6, Math.max(1, lb / schritte), 15, () -> Musik.lautstaerke(wert));
        }
        y += 16;
        // Zufall / Wiederholen
        Symbole.zufall(z, mitte - 30, y + 6, 10, Musik.zufall() ? ROSA : 0x90FFFFFF);
        Symbole.wiederholen(z, mitte + 30, y + 6, 10, Musik.wiederholen() ? ROSA : 0x90FFFFFF);
        z.klickbar(mitte - 42, y - 4, 24, 20, Musik::zufallUmschalten);
        z.klickbar(mitte + 18, y - 4, 24, 20, Musik::wiederholenUmschalten);
    }

    public boolean zeigtJetztLaeuft() {
        return jetztLaeuft;
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        if (jetztLaeuft) {
            Musik.lautstaerke(Musik.lautstaerke() + (float) Math.signum(delta) * 0.05f);
            return true;
        }
        return scroll.rad(delta);
    }

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    /** Öffnet die Musik-App (bei laufendem Lied direkt „Jetzt läuft“). */
    public static void oeffnen() {
        HandyIntegration.oeffnen(new MusikSeite(true));
    }
}
