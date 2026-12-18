package de.ja45.handy.erweiterung.spiele.memory;

import de.ja45.handy.erweiterung.spiele.Bestwerte;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.Locale;
import java.util.Random;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Memory mit Minecraft-Gegenständen als Motiven. Karten antippen, Paare finden. */
public final class MemorySeite implements Seite {
    /** Motive: echte Spiel-Gegenstände, gezeichnet mit dem Item-Renderer von Minecraft. */
    private static final Item[] MOTIVE = {Items.DIAMOND, Items.EMERALD, Items.GOLDEN_APPLE, Items.APPLE, Items.REDSTONE,
            Items.ENDER_PEARL, Items.CAKE, Items.TNT, Items.BOW, Items.IRON_PICKAXE, Items.COMPASS, Items.CLOCK,
            Items.COOKIE, Items.CARROT, Items.SLIME_BALL, Items.BLAZE_ROD};
    private static final int KARTE_RUECKEN = 0xFF3A4BC9;
    private static final int KARTE_RUECKEN_HELL = 0xFF5468E0;
    private static final int KARTE_VORNE = 0xFFF2EFE6;
    private static final int KARTE_GEFUNDEN = 0xFFD9F5DF;

    private final MemorySpiel spiel = new MemorySpiel(new Random(), MOTIVE.length);
    private final ItemStack[] stapel = new ItemStack[MOTIVE.length];
    private long fertigSeit;
    private boolean rekordZuege;
    private boolean rekordZeit;

    public MemorySeite() {
        for (int i = 0; i < MOTIVE.length; i++) {
            stapel[i] = new ItemStack(MOTIVE[i]);
        }
        spiel.neuStarten(MemorySpiel.Stufe.LEICHT, System.currentTimeMillis());
    }

    private static String schluessel(MemorySpiel.Stufe s, String was) {
        return "memory." + s.name().toLowerCase(Locale.ROOT) + "." + was;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        long jetzt = System.currentTimeMillis();
        spiel.tick(jetzt);
        int y = Bausteine.seite(z, "Memory");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;

        // Stufe wählen
        MemorySpiel.Stufe[] stufen = MemorySpiel.Stufe.values();
        int segB = b / stufen.length;
        z.rund(x, y, b, 16, 8f, Farben.FLAECHE);
        for (int i = 0; i < stufen.length; i++) {
            MemorySpiel.Stufe st = stufen[i];
            boolean an = st == spiel.stufe();
            if (an) {
                z.rund(x + i * segB + 2, y + 2, segB - 4, 12, 6f, Farben.FLAECHE_HELL);
            }
            z.textMitte(st.name, x + i * segB + segB / 2, y + 4, an ? Farben.TEXT : Farben.TEXT_GRAU);
            z.klickbar(x + i * segB, y, segB, 16, () -> neu(st));
        }
        y += 22;

        // Zähler
        long sek = spiel.sekunden(jetzt);
        String zeit = String.format("%d:%02d", sek / 60, sek % 60);
        z.text("Züge " + spiel.zuege(), x + 2, y, Farben.TEXT);
        z.textMitte(zeit, x + b / 2, y, Farben.TEXT);
        int best = Bestwerte.wert(schluessel(spiel.stufe(), "zuege"));
        z.textRechts(best < 0 ? "Bestes –" : "Bestes " + best, x + b - 2, y, 0xFFFFC83D);
        y += 14;

        // Karten
        MemorySpiel.Stufe st = spiel.stufe();
        int abstand = 6;
        int kb = (b - (st.spalten - 1) * abstand) / st.spalten;
        int verfuegbar = z.y + z.h - y - 10;
        int kh = Math.min(Math.round(kb * 1.2f), (verfuegbar - (st.zeilen - 1) * abstand) / st.zeilen);
        int gesamtB = st.spalten * kb + (st.spalten - 1) * abstand;
        int sx = z.x + (z.b - gesamtB) / 2;
        for (int i = 0; i < spiel.anzahl(); i++) {
            int r = i / st.spalten;
            int c = i % st.spalten;
            int kx = sx + c * (kb + abstand);
            int ky = y + r * (kh + abstand);
            karte(z, i, kx, ky, kb, kh);
            if (!spiel.fertig()) {
                final int index = i;
                z.klickbar(kx, ky, kb, kh, () -> spiel.tippen(index, System.currentTimeMillis()));
            }
        }

        if (spiel.fertig()) {
            if (fertigSeit == 0) {
                fertigSeit = jetzt;
                rekordZuege = Bestwerte.niedriger(schluessel(st, "zuege"), spiel.zuege());
                rekordZeit = Bestwerte.niedriger(schluessel(st, "sekunden"), (int) spiel.sekunden(jetzt));
            }
            fertig(z, x, y + 20, b, jetzt);
        }
    }

    private void karte(Zeichner z, int i, int x, int y, int b, int h) {
        // Umdrehen: Breite geht auf 0 und wieder auf, in der Mitte wechselt die Seite
        float v = Bausteine.animiert("memory:" + i, spiel.sichtbar(i) ? 1f : 0f, 14f);
        float breite = Math.abs(2 * v - 1);
        int w = Math.max(1, Math.round(b * breite));
        int kx = x + (b - w) / 2;
        boolean vorne = v > 0.5f;
        if (!vorne) {
            z.rund(kx, y, w, h, 6f, KARTE_RUECKEN);
            z.rund(kx + 2, y + 2, Math.max(1, w - 4), h - 4, 5f, KARTE_RUECKEN_HELL);
            if (w > 12) {
                z.rund(kx + w / 2f - 5, y + h / 2f - 5, 10, 10, 2f, KARTE_RUECKEN);
                z.rund(kx + w / 2f - 3, y + h / 2f - 3, 6, 6, 1f, 0xFFFFC83D);
            }
            return;
        }
        boolean gefunden = spiel.gefunden(i);
        z.rund(kx, y, w, h, 6f, gefunden ? 0xFF8FD19E : 0xFFB8B3A6);
        z.rund(kx, y, w, h - 2, 6f, gefunden ? KARTE_GEFUNDEN : KARTE_VORNE);
        if (w > 14) {
            float skala = Math.min(2f, Math.min(w, h) / 18f) * breite;
            z.g.pose().pushMatrix();
            z.g.pose().translate(kx + w / 2f, y + h / 2f - 1);
            z.g.pose().scale(skala, skala / Math.max(0.05f, breite));
            z.g.renderItem(stapel[spiel.motiv(i)], -8, -8);
            z.g.pose().popMatrix();
        }
    }

    private void fertig(Zeichner z, int x, int y, int b, long jetzt) {
        float t = Bausteine.einblenden(fertigSeit, 400);
        int a = (int) (255 * t);
        int kh = 104;
        z.rund(x + 10, y, b - 20, kh, 12f, Farben.mitAlpha(0xFF1C1C1E, (int) (0xF0 * t)));
        int cx = x + b / 2;
        boolean rekord = rekordZuege || rekordZeit;
        mitte(z, rekord ? "Neuer Rekord!" : "Geschafft!", cx, y + 10, 1.3f, Farben.mitAlpha(rekord ? 0xFFFFC83D : Farben.WEISS, a));
        long sek = spiel.sekunden(jetzt);
        mitte(z, spiel.zuege() + " Züge", cx, y + 30, 1.6f, Farben.mitAlpha(Farben.WEISS, a));
        mitte(z, String.format("Zeit %d:%02d", sek / 60, sek % 60), cx, y + 52, 1f, Farben.mitAlpha(Farben.TEXT_GRAU, a));
        if (t > 0.6f) {
            z.knopf(cx - 45, y + 74, 90, 18, "Nochmal", Farben.BLAU, () -> neu(spiel.stufe()));
        }
    }

    private void neu(MemorySpiel.Stufe s) {
        spiel.neuStarten(s, System.currentTimeMillis());
        fertigSeit = 0;
        rekordZuege = false;
        rekordZeit = false;
    }

    private static void mitte(Zeichner z, String text, int cx, int y, float skala, int farbe) {
        int w = Math.round(z.font.width(text) * skala);
        Bausteine.textSkaliert(z, text, cx - w / 2, y, skala, farbe);
    }

    /** Für Tests. */
    public MemorySpiel spiel() {
        return spiel;
    }
}
