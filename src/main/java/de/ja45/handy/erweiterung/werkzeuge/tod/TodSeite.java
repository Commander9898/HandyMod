package de.ja45.handy.erweiterung.werkzeuge.tod;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.werkzeuge.karte.Karte;
import de.ja45.handy.erweiterung.werkzeuge.karte.Navigation;
import de.ja45.handy.erweiterung.werkzeuge.karte.Pfeil;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;

/** Todes-App: letzter Tod groß mit Richtung, Entfernung und Despawn-Countdown, darunter ältere. */
public final class TodSeite implements Seite {
    private static final int ROT = 0xFFFF453A;
    private final Rollbereich rolle = new Rollbereich();
    private Tode.Tod loeschen;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Todes-App");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        List<Tode.Tod> tode = Tode.tode();
        int y = rolle.beginnen(z, y0);
        if (tode.isEmpty()) {
            y = Bausteine.absatz(z, "Noch kein Tod in dieser Welt. Wenn du stirbst, merkt sich das Handy den Ort und zählt, wie lange "
                    + "deine Items noch liegen.", x + 4, y + 6, b - 8, Farben.TEXT_GRAU);
            rolle.beenden(z, y);
            return;
        }
        Tode.Tod t = tode.get(0);
        y = gross(z, t, x, y, b);
        if (tode.size() > 1) {
            y = Bausteine.abschnitt(z, "Frühere", y);
            for (int i = 1; i < tode.size(); i++) {
                Tode.Tod a = tode.get(i);
                Bausteine.karte(z, x, y, b, 26);
                z.text(a.x + " / " + a.y + " / " + a.z, x + 8, y + 4, Farben.TEXT);
                z.text(Navigation.dimensionName(a.dimension) + " · " + datum(a.zeit), x + 8, y + 15, Farben.TEXT_GRAU);
                boolean frage = a == loeschen;
                z.textMitte(frage ? "✕?" : "✕", x + b - 10, y + 9, frage ? ROT : Farben.TEXT_GRAU);
                final Tode.Tod ziel = a;
                rolle.klickbar(z, x + b - 20, y, 20, 26, () -> {
                    if (frage) {
                        Tode.entfernen(ziel);
                    } else {
                        loeschen = ziel;
                    }
                });
                rolle.klickbar(z, x, y, b - 20, 26, () -> Tode.alsZiel(ziel));
                y += 30;
            }
        }
        rolle.beenden(z, y + 4);
    }

    private int gross(Zeichner z, Tode.Tod t, int x, int y, int b) {
        LocalPlayer p = Minecraft.getInstance().player;
        int h = 104;
        Bausteine.karte(z, x, y, b, h);
        z.text("Letzter Tod · " + datum(t.zeit), x + 8, y + 6, Farben.TEXT_GRAU);
        Bausteine.textSkaliert(z, t.x + "  " + t.y + "  " + t.z, x + 8, y + 18, 1.3f, Farben.TEXT);
        z.text(Navigation.dimensionName(t.dimension) + (t.level > 0 ? " · Level " + t.level : ""), x + 8, y + 32, Farben.TEXT_GRAU);
        String dim = Karte.dimension();
        if (p != null && dim.equals(t.dimension)) {
            double d = Navigation.entfernung(p.getX(), p.getZ(), t.x + 0.5, t.z + 0.5);
            float rel = Navigation.relativ(p.getYRot(), p.getX(), p.getZ(), t.x + 0.5, t.z + 0.5);
            Pfeil.zeichnen(z, x + b - 22, y + 26, 13, rel, ROT);
            z.textRechts(Navigation.entfernungText(d), x + b - 8, y + 44, Farben.TEXT);
        } else {
            z.textRechts("andere Dimension", x + b - 8, y + 44, Farben.TEXT_GRAU);
        }
        // Countdown
        int rest = Math.max(0, t.restTicks);
        boolean geladen = p != null && dim.equals(t.dimension) && Minecraft.getInstance().level.hasChunkAt(new BlockPos(t.x, t.y, t.z));
        float anteil = rest / (float) Tode.DESPAWN_TICKS;
        Bausteine.fortschritt(z, x + 8, y + 58, b - 16, 5, anteil, rest == 0 ? Farben.TEXT_GRAU : anteil < 0.25f ? ROT : 0xFFFF9F0A);
        int s = rest / 20;
        String txt = rest == 0 ? "Items sind vermutlich weg" : "Items noch ca. " + s / 60 + ":" + String.format("%02d", s % 60)
                + (geladen ? " · läuft" : " · pausiert (nicht geladen)");
        z.text(z.gekuerzt(txt, b - 16), x + 8, y + 67, rest == 0 ? Farben.TEXT_GRAU : Farben.TEXT);
        // Knöpfe
        int kb = (b - 20) / 2;
        Bausteine.karte(z, x + 8, y + 82, kb, 16, Farben.BLAU);
        z.textMitte("Als Ziel", x + 8 + kb / 2, y + 86, Farben.WEISS);
        rolle.klickbar(z, x + 8, y + 82, kb, 16, () -> Tode.alsZiel(t));
        boolean frage = t == loeschen;
        Bausteine.karte(z, x + 12 + kb, y + 82, kb, 16, frage ? ROT : Farben.FLAECHE_HELL);
        z.textMitte(frage ? "Sicher?" : "Löschen", x + 12 + kb + kb / 2, y + 86, frage ? Farben.WEISS : ROT);
        rolle.klickbar(z, x + 12 + kb, y + 82, kb, 16, () -> {
            if (frage) {
                Tode.entfernen(t);
            } else {
                loeschen = t;
            }
        });
        return y + h + 6;
    }

    private static String datum(long t) {
        return new java.text.SimpleDateFormat("dd.MM. HH:mm").format(new java.util.Date(t));
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
