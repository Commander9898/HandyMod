package de.ja45.handy.erweiterung.spass;

import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.sounds.SoundEvents;

/** Keks-Klicker: Keks antippen, Gebäude kaufen, die von selbst Kekse backen (auch während du spielst). */
public final class KeksKlicker implements Seite {
    record Gebaeude(String name, double kosten, double proSek, int farbe) {
    }

    static final Gebaeude[] GEBAEUDE = {
            new Gebaeude("Cursor", 15, 0.1, 0xFFB0BEC5),
            new Gebaeude("Oma", 100, 1, 0xFFF8BBD0),
            new Gebaeude("Weizenfarm", 1100, 8, 0xFFDCE775),
            new Gebaeude("Mine", 12000, 47, 0xFF90A4AE),
            new Gebaeude("Fabrik", 130000, 260, 0xFFFFB74D)};

    private record Plus(float x, float y, long start) {
    }

    private static final List<Plus> PLUS = new ArrayList<>();
    private static long gedrueckt;
    private final Rollbereich rolle = new Rollbereich();

    static double kosten(int i) {
        return Math.ceil(GEBAEUDE[i].kosten() * Math.pow(1.15, Spass.daten().gebaeude[i]));
    }

    static double proSekunde() {
        double s = 0;
        for (int i = 0; i < GEBAEUDE.length; i++) {
            s += GEBAEUDE[i].proSek() * Spass.daten().gebaeude[i];
        }
        return s;
    }

    /** Kekse pro Klick: 1, ab 10 Cursorn 2. */
    static int proKlick() {
        return Spass.daten().gebaeude[0] >= 10 ? 2 : 1;
    }

    private static boolean installiert() {
        var inst = ErweiterungsApps.installationen();
        return inst != null && inst.installiert("keks");
    }

    static void tick() {
        Spass.Daten d = Spass.daten();
        long jetzt = System.currentTimeMillis();
        if (d.keksZeit == 0 || !installiert()) {
            d.keksZeit = jetzt;
            return;
        }
        // Nachholen höchstens 8 Stunden
        double sek = Math.min(8 * 3600, (jetzt - d.keksZeit) / 1000.0);
        double neu = proSekunde() * sek;
        d.kekse += neu;
        d.kekseGesamt += neu;
        d.keksZeit = jetzt;
        Spass.spaeterSpeichern();
    }

    public static void klicken(float x, float y) {
        Spass.Daten d = Spass.daten();
        d.kekse += proKlick();
        d.kekseGesamt += proKlick();
        gedrueckt = System.currentTimeMillis();
        PLUS.add(new Plus(x, y, gedrueckt));
        if (PLUS.size() > 20) {
            PLUS.remove(0);
        }
        Spass.ton(SoundEvents.UI_BUTTON_CLICK, 1.6f + (float) Math.random() * 0.3f);
    }

    public static boolean kaufen(int i) {
        Spass.Daten d = Spass.daten();
        double k = kosten(i);
        if (d.kekse < k) {
            return false;
        }
        d.kekse -= k;
        d.gebaeude[i]++;
        Spass.ton(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f);
        Spass.speichern();
        return true;
    }

    static String zahl(double v) {
        if (v < 1000) {
            return v < 10 && v != Math.floor(v) ? String.format(Locale.GERMAN, "%.1f", v) : String.valueOf((long) Math.floor(v));
        }
        String[] e = {"Tsd.", "Mio.", "Mrd.", "Bio."};
        int i = -1;
        while (v >= 1000 && i < e.length - 1) {
            v /= 1000;
            i++;
        }
        return String.format(Locale.GERMAN, "%.2f %s", v, e[i]);
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Spass.Daten d = Spass.daten();
        int y0 = Bausteine.seite(z, "Keks-Klicker");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        String k = zahl(d.kekse);
        Bausteine.textSkaliert(z, k, z.x + z.b / 2 - Math.round(z.font.width(k) * 0.9f), y, 1.8f, Farben.TEXT);
        z.textMitte("Kekse · " + zahl(proSekunde()) + " pro Sekunde", z.x + z.b / 2, y + 18, Farben.TEXT_GRAU);
        y += 32;
        long t = System.currentTimeMillis();
        float druck = t - gedrueckt < 90 ? 0.9f : 1f;
        float r = Math.min(46, b / 3f) * druck;
        float cx = z.x + z.b / 2f;
        float cy = y + 48;
        z.kreis(cx, cy + 3, r, 0x50000000);
        z.kreis(cx, cy, r, 0xFFC68642);
        z.kreis(cx, cy, r * 0.86f, 0xFFD9A066);
        float[][] chips = {{-0.4f, -0.3f}, {0.3f, -0.45f}, {0.1f, 0.05f}, {-0.2f, 0.4f}, {0.45f, 0.3f}, {-0.55f, 0.1f}, {0.05f, -0.15f}};
        for (float[] c : chips) {
            z.kreis(cx + c[0] * r, cy + c[1] * r, r * 0.1f, 0xFF4E2A10);
        }
        rolle.klickbar(z, Math.round(cx - r), Math.round(cy - r), Math.round(2 * r), Math.round(2 * r), () -> klicken(z.mausX, z.mausY));
        PLUS.removeIf(p -> t - p.start() > 900);
        for (Plus p : PLUS) {
            float a = (t - p.start()) / 900f;
            z.text("+" + proKlick(), Math.round(p.x()), Math.round(p.y() - a * 28), ((int) (255 * (1 - a)) << 24) | 0xFFFFFF);
        }
        y += 104;
        y = Bausteine.abschnitt(z, "Gebäude", y);
        for (int i = 0; i < GEBAEUDE.length; i++) {
            Gebaeude g = GEBAEUDE[i];
            double kost = kosten(i);
            boolean kann = d.kekse >= kost;
            Bausteine.karte(z, x, y, b, 28);
            z.rund(x + 5, y + 5, 18, 18, 5f, g.farbe());
            z.textMitte(String.valueOf(d.gebaeude[i]), x + 14, y + 10, 0xFF1C1C1E);
            z.text(g.name() + " · +" + zahl(g.proSek()) + "/s", x + 28, y + 4, kann ? Farben.TEXT : Farben.TEXT_GRAU);
            z.text(zahl(kost) + " Kekse", x + 28, y + 15, kann ? 0xFF30D158 : Farben.ROT);
            final int idx = i;
            rolle.klickbar(z, x, y, b, 28, () -> kaufen(idx));
            y += 31;
        }
        y = Bausteine.absatz(z, "Insgesamt gebacken: " + zahl(d.kekseGesamt) + ". Ab 10 Cursorn zählt jeder Klick doppelt.", x + 2, y + 2, b - 4,
                Farben.TEXT_GRAU);
        rolle.beenden(z, y + 4);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
