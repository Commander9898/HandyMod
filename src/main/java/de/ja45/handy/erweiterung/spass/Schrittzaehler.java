package de.ja45.handy.erweiterung.spass;

import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.time.LocalDate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Schrittzähler: wie viele Blöcke du heute gelaufen bist (nur zu Fuß am Boden), mit Tagesziel und Wochenverlauf. */
public final class Schrittzaehler implements Seite {
    /** Ein Block entspricht etwa 1,3 Schritten. */
    static final double SCHRITTE_PRO_BLOCK = 1.3;
    private static double letzteX = Double.NaN;
    private static double letzteZ;

    private static boolean installiert() {
        var inst = ErweiterungsApps.installationen();
        return inst != null && inst.installiert("schritte");
    }

    static void tick() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !installiert()) {
            letzteX = Double.NaN;
            return;
        }
        double x = p.getX();
        double z = p.getZ();
        if (!Double.isNaN(letzteX)) {
            double d = Math.sqrt((x - letzteX) * (x - letzteX) + (z - letzteZ) * (z - letzteZ));
            boolean zuFuss = p.onGround() && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying && !p.isInWater();
            if (zuFuss && d < 1.5) { // Teleports nicht zählen
                hinzufuegen(d);
            }
        }
        letzteX = x;
        letzteZ = z;
    }

    static void hinzufuegen(double bloecke) {
        Spass.Daten d = Spass.daten();
        String h = Spass.heute();
        double vorher = d.schritte.getOrDefault(h, 0.0);
        double nachher = vorher + bloecke;
        d.schritte.put(h, nachher);
        if (vorher < d.ziel && nachher >= d.ziel) {
            Mitteilungen.hinzufuegen("Schrittzähler", "app_schritte", "Tagesziel geschafft!", d.ziel + " Blöcke gelaufen – stark!", null);
            Spass.speichern();
        }
        if (d.schritte.size() > 40) {
            d.schritte.remove(d.schritte.keySet().iterator().next());
        }
        Spass.spaeterSpeichern();
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Spass.Daten d = Spass.daten();
        int y = Bausteine.seite(z, "Schrittzähler");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        double heute = d.schritte.getOrDefault(Spass.heute(), 0.0);
        float anteil = (float) Math.min(1, heute / d.ziel);
        // Ring aus Punkten
        float r = Math.min(52, b / 2f - 8);
        float cx = z.x + z.b / 2f;
        float cy = y + r + 6;
        int n = 72;
        for (int i = 0; i < n; i++) {
            double w = Math.toRadians(-90 + i * 360.0 / n);
            z.kreis(cx + (float) Math.cos(w) * r, cy + (float) Math.sin(w) * r, 2.4f, i < anteil * n ? 0xFFFF375F : 0xFF3A3A3C);
        }
        String zahl = String.valueOf(Math.round(heute * SCHRITTE_PRO_BLOCK));
        Bausteine.textSkaliert(z, zahl, Math.round(cx - z.font.width(zahl) * 0.9f), Math.round(cy - 12), 1.8f, Farben.WEISS);
        z.textMitte("Schritte", Math.round(cx), Math.round(cy + 6), Farben.TEXT_GRAU);
        y = Math.round(cy + r + 12);
        z.textMitte(Math.round(heute) + " von " + d.ziel + " Blöcken", z.x + z.b / 2, y, Farben.TEXT);
        y += 16;
        // Ziel
        Bausteine.karte(z, x, y, b, 22);
        z.text("Tagesziel: " + d.ziel, x + 8, y + 7, Farben.TEXT);
        Bausteine.pille(z, x + b - 64, y + 3, "−", Farben.FLAECHE_HELL, Farben.TEXT, () -> {
            d.ziel = Math.max(100, d.ziel - 250);
            Spass.speichern();
        });
        Bausteine.pille(z, x + b - 32, y + 3, "+", Farben.FLAECHE_HELL, Farben.TEXT, () -> {
            d.ziel = Math.min(50000, d.ziel + 250);
            Spass.speichern();
        });
        y += 28;
        // Woche
        Bausteine.karte(z, x, y, b, 70);
        z.text("Letzte 7 Tage", x + 8, y + 5, Farben.TEXT_GRAU);
        double max = d.ziel;
        LocalDate h = LocalDate.now();
        for (int i = 0; i < 7; i++) {
            max = Math.max(max, d.schritte.getOrDefault(h.minusDays(i).toString(), 0.0));
        }
        String[] tage = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
        float sw = (b - 16) / 7f;
        for (int i = 6; i >= 0; i--) {
            LocalDate tag = h.minusDays(i);
            double v = d.schritte.getOrDefault(tag.toString(), 0.0);
            float hoehe = (float) (36 * v / max);
            float bx = x + 8 + (6 - i) * sw;
            z.rund(bx + 2, y + 54 - hoehe, sw - 4, Math.max(1, hoehe), 2f, v >= d.ziel ? 0xFFFF375F : 0xFF8E8E93);
            z.textKleinMitte(tage[tag.getDayOfWeek().getValue() - 1], Math.round(bx + sw / 2), y + 58, 0.7f, Farben.TEXT_GRAU);
        }
        y += 76;
        Bausteine.absatz(z, "Gezählt wird nur, wenn du am Boden läufst – nicht beim Fliegen, Reiten, Schwimmen oder Teleportieren.", x + 2, y,
                b - 4, Farben.TEXT_GRAU);
    }

    /** Für Tests. */
    public static double testHeute() {
        return Spass.daten().schritte.getOrDefault(Spass.heute(), 0.0);
    }
}
