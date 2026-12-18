package de.ja45.handy.erweiterung.werkzeuge.uhr;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;

/** Uhr-App wie beim iPhone: Wecker, Stoppuhr, Timer. */
public final class UhrSeite implements Seite {
    private static final int ORANGE = 0xFFFF9F0A;
    private static final String[] TABS = {"Wecker", "Stoppuhr", "Timer"};
    private static int tab;
    private final Rollbereich scroll = new Rollbereich();

    public UhrSeite() {
    }

    public UhrSeite(int startTab) {
        tab = startTab;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, TABS[tab]);
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        // Reiter
        int sb = b / TABS.length;
        z.rund(x, y, b, 16, 8f, Farben.FLAECHE);
        z.rund(x + 2 + tab * sb, y + 2, sb - 4, 12, 6f, Farben.FLAECHE_HELL);
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            z.textMitte(z.gekuerzt(TABS[i], sb - 4), x + i * sb + sb / 2, y + 4, i == tab ? Farben.TEXT : Farben.TEXT_GRAU);
            z.klickbar(x + i * sb, y, sb, 16, () -> tab = t);
        }
        y += 22;
        switch (tab) {
            case 0 -> wecker(z, x, y, b);
            case 1 -> stoppuhr(z, x, y, b);
            default -> timer(z, x, y, b);
        }
    }

    // ------------------------------------------------------------------ Wecker

    private void wecker(Zeichner z, int x, int y0, int b) {
        int y = scroll.beginnen(z, y0);
        Bausteine.karte(z, x, y, b, 18, ORANGE);
        z.textMitte("+ Wecker hinzufügen", x + b / 2, y + 5, Farben.WEISS);
        scroll.klickbar(z, x, y, b, 18, () -> HandyIntegration.oeffnen(new WeckerSeite(null)));
        y += 24;
        List<Wecker> liste = Uhr.wecker();
        if (liste.isEmpty()) {
            y = Bausteine.absatz(z, "Noch keine Wecker. Ein Spielzeit-Wecker klingelt z. B. bei Sonnenuntergang (18:00 Minecraft-Zeit), "
                    + "ein Echtzeit-Wecker zur echten Uhrzeit.", x + 4, y + 2, b - 8, Farben.TEXT_GRAU);
        }
        for (Wecker w : liste) {
            int h = 34;
            Bausteine.karte(z, x, y, b, h);
            int farbe = w.an ? Farben.TEXT : Farben.TEXT_GRAU;
            Bausteine.textSkaliert(z, w.uhrzeit(), x + 8, y + 5, 1.8f, farbe);
            String art = (w.spielzeit ? "Spielzeit" : "Echte Zeit") + (w.name.isEmpty() ? "" : " · " + w.name);
            z.text(z.gekuerzt(art, b - 50), x + 8, y + 22, Farben.TEXT_GRAU);
            Bausteine.schalter(z, "wecker" + System.identityHashCode(w), x + b - 30, y + 11, w.an, true, null);
            scroll.klickbar(z, x + b - 36, y, 36, h, () -> {
                w.an = !w.an;
                Uhr.speichern();
            });
            scroll.klickbar(z, x, y, b - 36, h, () -> HandyIntegration.oeffnen(new WeckerSeite(w)));
            y += h + 4;
        }
        scroll.beenden(z, y + 4);
    }

    // ------------------------------------------------------------------ Stoppuhr

    private void stoppuhr(Zeichner z, int x, int y, int b) {
        long jetzt = System.currentTimeMillis();
        Stoppuhr s = Uhr.STOPPUHR;
        String zeit = Stoppuhr.format(s.ms(jetzt));
        float skala = Math.min(2.6f, (b - 8) / (float) z.font.width(zeit));
        int tb = Math.round(z.font.width(zeit) * skala);
        Bausteine.textSkaliert(z, zeit, x + (b - tb) / 2, y + 10, skala, Farben.WEISS);
        y += 44;
        int r = 18;
        float lx = x + 26;
        float rx = x + b - 26;
        boolean laeuft = s.laeuft();
        kreisKnopf(z, lx, y + r, r, 0xFF333336, laeuft ? "Runde" : "Zurück", Farben.WEISS,
                () -> {
                    if (Uhr.STOPPUHR.laeuft()) {
                        Uhr.STOPPUHR.runde(System.currentTimeMillis());
                    } else {
                        Uhr.STOPPUHR.zuruecksetzen();
                    }
                });
        kreisKnopf(z, rx, y + r, r, laeuft ? 0xFF4A1A17 : 0xFF0F3A1A, laeuft ? "Stopp" : "Start", laeuft ? 0xFFFF453A : 0xFF30D158,
                () -> Uhr.STOPPUHR.startStopp(System.currentTimeMillis()));
        y += 2 * r + 10;
        List<Long> runden = s.runden();
        int n = runden.size();
        long vorher = runden.stream().mapToLong(Long::longValue).sum();
        for (int i = 0; i < Math.min(n + (laeuft ? 1 : 0), 8); i++) {
            long dauer;
            String name;
            if (laeuft && i == 0) {
                dauer = s.ms(jetzt) - vorher;
                name = "Runde " + (n + 1);
            } else {
                int k = laeuft ? i - 1 : i;
                dauer = runden.get(k);
                name = "Runde " + (n - k);
            }
            Bausteine.linie(z, x, y, b);
            z.text(name, x + 4, y + 5, Farben.TEXT);
            z.textRechts(Stoppuhr.format(dauer), x + b - 4, y + 5, Farben.TEXT);
            y += 17;
        }
    }

    // ------------------------------------------------------------------ Timer

    private void timer(Zeichner z, int x, int y, int b) {
        long jetzt = System.currentTimeMillis();
        Timer t = Uhr.TIMER;
        boolean aktiv = t.laeuft() || t.pausiert();
        int r = Math.min(b / 2 - 6, 52);
        float cx = x + b / 2f;
        float cy = y + r + 4;
        // Ring aus Punkten, der beim Ablaufen schrumpft
        float anteil = aktiv ? t.rest(jetzt) / (float) Math.max(1, t.dauer()) : 1f;
        int punkte = 60;
        for (int i = 0; i < punkte; i++) {
            double w = Math.toRadians(-90 + i * 360.0 / punkte);
            boolean voll = i < Math.ceil(anteil * punkte);
            z.kreis(cx + (float) Math.cos(w) * r, cy + (float) Math.sin(w) * r, 1.6f, voll ? ORANGE : 0xFF3A3A3C);
        }
        String zeit = Timer.format(t.rest(jetzt));
        float skala = Math.min(2.2f, (2 * r - 16) / (float) z.font.width(zeit));
        int tb = Math.round(z.font.width(zeit) * skala);
        Bausteine.textSkaliert(z, zeit, Math.round(cx - tb / 2f), Math.round(cy - 4 * skala), skala, Farben.WEISS);
        if (!aktiv) {
            // Minuten/Sekunden einstellen
            long d = t.dauer();
            stepper(z, cx - r - 2, cy + r - 6, "−1m", () -> Uhr.TIMER.dauer(d - 60_000));
            stepper(z, cx + r - 22, cy + r - 6, "+1m", () -> Uhr.TIMER.dauer(d + 60_000));
            stepper(z, cx - r - 2, cy - r - 2, "−10s", () -> Uhr.TIMER.dauer(d - 10_000));
            stepper(z, cx + r - 26, cy - r - 2, "+10s", () -> Uhr.TIMER.dauer(d + 10_000));
        }
        y = Math.round(cy + r + 12);
        if (!aktiv) {
            int px = x;
            for (int min : new int[] {1, 3, 5, 10, 15, 30}) {
                String txt = min + " Min.";
                int w = Bausteine.pillenBreite(z, txt);
                if (px + w > x + b) {
                    break;
                }
                final int m = min;
                Bausteine.pille(z, px, y, txt, t.dauer() == m * 60_000L ? ORANGE : Farben.FLAECHE,
                        t.dauer() == m * 60_000L ? Farben.WEISS : Farben.TEXT, () -> Uhr.TIMER.dauer(m * 60_000L));
                px += w + 4;
            }
            y += 22;
        }
        int kr = 18;
        kreisKnopf(z, x + 26, y + kr, kr, 0xFF333336, "Abbr.", aktiv ? Farben.WEISS : Farben.TEXT_GRAU, Uhr.TIMER::abbrechen);
        boolean laeuft = t.laeuft();
        kreisKnopf(z, x + b - 26, y + kr, kr, laeuft ? 0xFF3A2A10 : 0xFF0F3A1A, laeuft ? "Pause" : t.pausiert() ? "Weiter" : "Start",
                laeuft ? ORANGE : 0xFF30D158, () -> {
                    long jetzt2 = System.currentTimeMillis();
                    if (Uhr.TIMER.laeuft()) {
                        Uhr.TIMER.pause(jetzt2);
                    } else {
                        Uhr.TIMER.start(jetzt2);
                    }
                });
    }

    private static void stepper(Zeichner z, float x, float y, String t, Runnable aktion) {
        int w = z.font.width(t) + 8;
        z.rund(x, y, w, 11, 5.5f, Farben.FLAECHE);
        z.textMitte(t, Math.round(x + w / 2f), Math.round(y + 2), Farben.TEXT_GRAU);
        z.klickbar(Math.round(x), Math.round(y) - 2, w, 15, aktion);
    }

    private static void kreisKnopf(Zeichner z, float cx, float cy, float r, int farbe, String text, int textFarbe, Runnable aktion) {
        z.kreis(cx, cy, r, farbe);
        z.kreis(cx, cy, r - 2, 0xFF000000);
        z.kreis(cx, cy, r - 3, farbe);
        z.textMitte(text, Math.round(cx), Math.round(cy - 3), textFarbe);
        z.klickbar(Math.round(cx - r), Math.round(cy - r), Math.round(2 * r), Math.round(2 * r), aktion);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return tab == 0 && scroll.rad(delta);
    }
}
