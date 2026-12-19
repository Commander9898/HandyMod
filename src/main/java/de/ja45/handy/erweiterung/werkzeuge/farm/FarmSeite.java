package de.ja45.handy.erweiterung.werkzeuge.farm;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.werkzeuge.bauliste.Bauliste;
import de.ja45.handy.erweiterung.werkzeuge.bauliste.ItemWahlSeite;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.ItemZeichnen;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Farm-Rechner: Ertrag messen (Inventar oder offene Truhe), Pflanzenfarmen berechnen, eigene Rechnung. */
public final class FarmSeite implements Seite {
    private static final String[] TABS = {"Messen", "Pflanzen", "Eigene"};
    private static int tab;
    // Messung
    private static Item item;
    private static boolean truhe;
    private static int startAnzahl = -1;
    private static long startZeit;
    private static int letzteAnzahl;
    private static long letzteZeit;
    // Pflanzen
    private static FarmRechnung.Pflanze pflanze = FarmRechnung.Pflanze.ZUCKERROHR;
    private static int anzahl = 32;
    private static int randomTick = 3;
    // Eigene
    private static int proDurchlauf = 4;
    private static int sekunden = 60;

    private final Rollbereich rolle = new Rollbereich();

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "Farm-Rechner");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int sb = b / 3;
        z.rund(x, y, b, 16, 8f, Farben.FLAECHE);
        z.rund(x + 2 + tab * sb, y + 2, sb - 4, 12, 6f, Farben.FLAECHE_HELL);
        for (int i = 0; i < 3; i++) {
            final int t = i;
            z.textMitte(TABS[i], x + i * sb + sb / 2, y + 4, i == tab ? Farben.TEXT : Farben.TEXT_GRAU);
            z.klickbar(x + i * sb, y, sb, 16, () -> tab = t);
        }
        int ry = rolle.beginnen(z, y + 20);
        ry = switch (tab) {
            case 0 -> messen(z, x, ry, b);
            case 1 -> pflanzen(z, x, ry, b);
            default -> eigene(z, x, ry, b);
        };
        rolle.beenden(z, ry);
    }

    /** Anzahl des Items im Inventar oder – wenn eine Truhe/Kiste offen ist – in ihr. -1 = gerade nicht zählbar. */
    public static int zaehlen(Item i, boolean inTruhe) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || i == null) {
            return -1;
        }
        if (!inTruhe) {
            return Bauliste.imInventar(i);
        }
        if (!(mc.screen instanceof AbstractContainerScreen<?> s)) {
            return -1;
        }
        int n = 0;
        boolean fremd = false;
        for (Slot slot : s.getMenu().slots) {
            if (slot.container instanceof Inventory) {
                continue;
            }
            fremd = true;
            ItemStack st = slot.getItem();
            if (st.is(i)) {
                n += st.getCount();
            }
        }
        return fremd ? n : -1;
    }

    private int messen(Zeichner z, int x, int y, int b) {
        y = Bausteine.absatz(z, "Zählt, wie viel dazukommt: im Inventar (z. B. beim Einsammeln) oder in einer Truhe "
                + "(Truhe öffnen, das Handy geht im Inventar weiter).", x + 2, y, b - 4, Farben.TEXT_GRAU) + 4;
        Bausteine.karte(z, x, y, b, 24);
        if (item != null) {
            ItemZeichnen.item(z, new ItemStack(item), x + 4, y + 4, 16);
            z.text(z.gekuerzt(new ItemStack(item).getHoverName().getString(), b - 80), x + 24, y + 8, Farben.TEXT);
        } else {
            z.text("Item wählen …", x + 8, y + 8, Farben.BLAU);
        }
        z.klickbar(x, y, b, 24, () -> HandyIntegration.oeffnen(new ItemWahlSeite(false, (i, m) -> {
            item = i;
            startAnzahl = -1;
        })));
        y += 28;
        int hb = b / 2;
        z.rund(x, y, b, 16, 8f, Farben.FLAECHE);
        z.rund(x + 2 + (truhe ? hb : 0), y + 2, hb - 4, 12, 6f, Farben.FLAECHE_HELL);
        z.textMitte("Inventar", x + hb / 2, y + 4, truhe ? Farben.TEXT_GRAU : Farben.TEXT);
        z.textMitte("Offene Truhe", x + hb + hb / 2, y + 4, truhe ? Farben.TEXT : Farben.TEXT_GRAU);
        z.klickbar(x, y, hb, 16, () -> {
            truhe = false;
            startAnzahl = -1;
        });
        z.klickbar(x + hb, y, hb, 16, () -> {
            truhe = true;
            startAnzahl = -1;
        });
        y += 22;
        long jetzt = System.currentTimeMillis();
        int aktuell = zaehlen(item, truhe);
        if (aktuell >= 0 && startAnzahl >= 0) {
            letzteAnzahl = aktuell;
            letzteZeit = jetzt;
        }
        if (startAnzahl < 0) {
            boolean geht = item != null && aktuell >= 0;
            Bausteine.karte(z, x, y, b, 18, geht ? 0xFF30D158 : Farben.FLAECHE);
            z.textMitte(item == null ? "Erst ein Item wählen" : aktuell < 0 ? "Truhe öffnen, dann starten" : "Messung starten", x + b / 2, y + 5,
                    geht ? Farben.WEISS : Farben.TEXT_GRAU);
            if (geht) {
                z.klickbar(x, y, b, 18, () -> starten(aktuell));
            }
            return y + 24;
        }
        long dauer = Math.max(1, letzteZeit - startZeit);
        int zunahme = letzteAnzahl - startAnzahl;
        double rate = FarmRechnung.gemessenProStunde(zunahme, dauer);
        Bausteine.karte(z, x, y, b, 58);
        String r = dauer < 20_000 ? "…" : FarmRechnung.zahl(rate);
        Bausteine.textSkaliert(z, r, x + 8, y + 6, 2f, 0xFF30D158);
        z.text("Items pro Stunde", x + 8, y + 26, Farben.TEXT_GRAU);
        long s = (jetzt - startZeit) / 1000;
        z.text("+" + zunahme + " in " + s / 60 + ":" + String.format("%02d", s % 60) + (aktuell < 0 ? " (Truhe zu)" : ""), x + 8, y + 40,
                Farben.TEXT);
        y += 64;
        if (dauer >= 20_000 && item != null) {
            int st = new ItemStack(item).getMaxStackSize();
            y = Bausteine.absatz(z, "≈ " + Bauliste.stacks((int) Math.round(rate), st) + " pro Stunde · " + FarmRechnung.zahl(rate * 24)
                    + " pro Tag (24 h)", x + 2, y, b - 4, Farben.TEXT_GRAU) + 4;
        }
        Bausteine.karte(z, x, y, b, 18);
        z.textMitte("Neu starten", x + b / 2, y + 5, Farben.ROT);
        z.klickbar(x, y, b, 18, () -> startAnzahl = -1);
        return y + 24;
    }

    private static void starten(int aktuell) {
        startAnzahl = aktuell;
        letzteAnzahl = aktuell;
        startZeit = System.currentTimeMillis();
        letzteZeit = startZeit;
    }

    private int pflanzen(Zeichner z, int x, int y, int b) {
        int px = x;
        int py = y;
        for (FarmRechnung.Pflanze p : FarmRechnung.Pflanze.values()) {
            int w = Bausteine.pillenBreite(z, p.name);
            if (px + w > x + b) {
                px = x;
                py += 18;
            }
            Bausteine.pille(z, px, py, p.name, p == pflanze ? 0xFF30D158 : Farben.FLAECHE, p == pflanze ? Farben.WEISS : Farben.TEXT, () -> pflanze = p);
            px += w + 4;
        }
        y = py + 22;
        y = stepper(z, x, y, b, "Anzahl Pflanzen", anzahl, v -> anzahl = Math.max(1, Math.min(100000, v)), new int[] {-10, -1, 1, 10});
        y = stepper(z, x, y, b, "randomTickSpeed", randomTick, v -> randomTick = Math.max(0, Math.min(1000, v)), new int[] {-1, 1});
        Integer echt = echterRandomTick();
        if (echt != null && echt != randomTick) {
            z.text("In dieser Welt: " + echt + " (übernehmen)", x + 2, y, Farben.BLAU);
            z.klickbar(x, y - 2, b, 12, () -> randomTick = echt);
            y += 14;
        }
        double rate = FarmRechnung.proStunde(pflanze, anzahl, randomTick);
        Bausteine.karte(z, x, y, b, 46);
        Bausteine.textSkaliert(z, FarmRechnung.zahl(rate), x + 8, y + 6, 2f, 0xFF30D158);
        z.text(pflanze.name + " pro Stunde", x + 8, y + 26, Farben.TEXT_GRAU);
        z.text("≈ " + Bauliste.stacks((int) Math.round(rate), 64) + " · " + FarmRechnung.zahl(FarmRechnung.proStunde(pflanze, 1, randomTick))
                + " je Pflanze", x + 8, y + 35, Farben.TEXT_GRAU);
        y += 52;
        y = Bausteine.absatz(z, "Berechnet aus dem Random Tick: " + pflanze.hinweis + ". Bei laggenden Servern (unter 20 TPS) "
                + "entsprechend weniger. Nur solange der Bereich geladen ist.", x + 2, y, b - 4, Farben.TEXT_GRAU);
        return y + 6;
    }

    /** randomTickSpeed der Welt – nur im Einzelspieler bekannt. */
    private static Integer echterRandomTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() == null) {
            return null;
        }
        try {
            return mc.getSingleplayerServer().overworld().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED);
        } catch (Throwable t) {
            return null;
        }
    }

    private int eigene(Zeichner z, int x, int y, int b) {
        y = Bausteine.absatz(z, "Für jede andere Farm: Wie viele Items kommen pro Durchlauf, und wie lange dauert einer?", x + 2, y, b - 4,
                Farben.TEXT_GRAU) + 4;
        y = stepper(z, x, y, b, "Items pro Durchlauf", proDurchlauf, v -> proDurchlauf = Math.max(1, Math.min(100000, v)), new int[] {-10, -1, 1, 10});
        y = stepper(z, x, y, b, "Sekunden pro Durchlauf", sekunden, v -> sekunden = Math.max(1, Math.min(86400, v)), new int[] {-60, -5, 5, 60});
        double rate = FarmRechnung.proStunde(proDurchlauf, sekunden);
        Bausteine.karte(z, x, y, b, 46);
        Bausteine.textSkaliert(z, FarmRechnung.zahl(rate), x + 8, y + 6, 2f, 0xFF30D158);
        z.text("Items pro Stunde", x + 8, y + 26, Farben.TEXT_GRAU);
        z.text("≈ " + Bauliste.stacks((int) Math.round(rate), 64) + " · " + FarmRechnung.zahl(rate * 20 / 60) + " pro MC-Tag", x + 8, y + 35,
                Farben.TEXT_GRAU);
        return y + 52;
    }

    private static int stepper(Zeichner z, int x, int y, int b, String titel, int wert, java.util.function.IntConsumer setzen, int[] schritte) {
        Bausteine.karte(z, x, y, b, 34);
        z.text(titel, x + 6, y + 4, Farben.TEXT_GRAU);
        z.text(String.valueOf(wert), x + 6, y + 18, Farben.TEXT);
        int w = 24;
        int px = x + b - 4 - schritte.length * (w + 2);
        for (int d : schritte) {
            Bausteine.karte(z, px, y + 14, w, 15, Farben.FLAECHE_HELL);
            z.textMitte((d > 0 ? "+" : "−") + Math.abs(d), px + w / 2, y + 18, Farben.TEXT);
            z.klickbar(px, y + 14, w, 15, () -> setzen.accept(wert + d));
            px += w + 2;
        }
        return y + 38;
    }

    /** Für Tests. */
    public static void testMessung(Item i, boolean inTruhe) {
        item = i;
        truhe = inTruhe;
        int a = zaehlen(i, inTruhe);
        starten(a);
        startZeit -= 60_000; // so tun, als liefe sie schon eine Minute
    }

    public static double testRate() {
        int a = zaehlen(item, truhe);
        return FarmRechnung.gemessenProStunde(a - startAnzahl, System.currentTimeMillis() - startZeit);
    }

    public static void tab(int t) {
        tab = t;
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
