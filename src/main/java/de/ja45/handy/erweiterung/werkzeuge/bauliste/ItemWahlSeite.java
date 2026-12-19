package de.ja45.handy.erweiterung.werkzeuge.bauliste;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.ItemZeichnen;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Item suchen und (optional) eine Menge wählen. Wird von Bauliste und Farm-Rechner benutzt. */
public final class ItemWahlSeite implements Seite {
    private final Eingabe suche = new Eingabe(32, "Item suchen, z. B. Stein");
    private final Rollbereich rolle = new Rollbereich();
    private final boolean mitMenge;
    private final BiConsumer<Item, Integer> fertig;
    private Item gewaehlt;
    private int menge = 64;
    private String letzte = null;
    private List<Item> treffer = List.of();

    public ItemWahlSeite(boolean mitMenge, BiConsumer<Item, Integer> fertig) {
        this.mitMenge = mitMenge;
        this.fertig = fertig;
        suche.fokus(true);
    }

    static List<Item> suchen(String text) {
        String t = text.trim().toLowerCase(Locale.ROOT);
        List<Item> l = new ArrayList<>();
        if (t.isEmpty()) {
            return l;
        }
        for (Item i : BuiltInRegistries.ITEM) {
            if (i == Items.AIR) {
                continue;
            }
            String name = new ItemStack(i).getHoverName().getString().toLowerCase(Locale.ROOT);
            String id = BuiltInRegistries.ITEM.getKey(i).getPath();
            if (name.contains(t) || id.contains(t.replace(' ', '_'))) {
                l.add(i);
            }
        }
        l.sort((a, b) -> {
            String na = new ItemStack(a).getHoverName().getString().toLowerCase(Locale.ROOT);
            String nb = new ItemStack(b).getHoverName().getString().toLowerCase(Locale.ROOT);
            boolean sa = na.startsWith(t);
            boolean sb = nb.startsWith(t);
            return sa != sb ? (sa ? -1 : 1) : Integer.compare(na.length(), nb.length());
        });
        return l.size() > 60 ? l.subList(0, 60) : l;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, mitMenge ? "Item hinzufügen" : "Item wählen");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        if (gewaehlt != null && mitMenge) {
            mengeWaehlen(z, x, y0, b);
            return;
        }
        suche.zeichnen(z, x, y0, b, 18);
        z.klickbar(x, y0, b, 18, () -> suche.fokus(true));
        if (!suche.text().equals(letzte)) {
            letzte = suche.text();
            treffer = suchen(letzte);
            rolle.nachOben();
        }
        int y = rolle.beginnen(z, y0 + 22);
        if (treffer.isEmpty()) {
            y = Bausteine.absatz(z, suche.text().isBlank() ? "Tippe den Namen eines Items ein." : "Nichts gefunden.", x + 4, y + 4, b - 8,
                    Farben.TEXT_GRAU);
        }
        for (Item i : treffer) {
            if (rolle.sichtbar(y, 22)) {
                Bausteine.karte(z, x, y, b, 20);
                ItemZeichnen.item(z, new ItemStack(i), x + 3, y + 2, 16);
                z.text(z.gekuerzt(new ItemStack(i).getHoverName().getString(), b - 30), x + 24, y + 6, Farben.TEXT);
                rolle.klickbar(z, x, y, b, 20, () -> waehlen(i));
            }
            y += 22;
        }
        rolle.beenden(z, y);
    }

    private void waehlen(Item i) {
        if (mitMenge) {
            gewaehlt = i;
            menge = Math.min(64, new ItemStack(i).getMaxStackSize());
            suche.fokus(false);
        } else {
            HandyIntegration.zurueck();
            fertig.accept(i, 1);
        }
    }

    private void mengeWaehlen(Zeichner z, int x, int y, int b) {
        ItemStack s = new ItemStack(gewaehlt);
        Bausteine.karte(z, x, y, b, 30);
        ItemZeichnen.item(z, s, x + 6, y + 5, 20);
        z.text(z.gekuerzt(s.getHoverName().getString(), b - 40), x + 32, y + 11, Farben.TEXT);
        y += 38;
        String t = String.valueOf(menge);
        Bausteine.textSkaliert(z, t, z.x + z.b / 2 - Math.round(z.font.width(t)), y, 2f, Farben.WEISS);
        y += 18;
        z.textMitte(Bauliste.stacks(menge, s.getMaxStackSize()), z.x + z.b / 2, y, Farben.TEXT_GRAU);
        y += 14;
        int[] schritte = {-64, -16, -1, 1, 16, 64};
        int w = (b - 5 * 3) / 6;
        for (int i = 0; i < schritte.length; i++) {
            int d = schritte[i];
            int px = x + i * (w + 3);
            Bausteine.karte(z, px, y, w, 16);
            z.textMitte((d > 0 ? "+" : "−") + Math.abs(d), px + w / 2, y + 4, Farben.TEXT);
            z.klickbar(px, y, w, 16, () -> menge = Math.max(1, Math.min(99999, menge + d)));
        }
        y += 22;
        int stack = s.getMaxStackSize();
        int[] vorgaben = {stack, stack * 9, stack * 27};
        String[] namen = {"1 Stack", "Truhenreihe", "1 Shulker"};
        int px = x;
        for (int i = 0; i < 3; i++) {
            final int v = vorgaben[i];
            px += Bausteine.pille(z, px, y, namen[i], Farben.FLAECHE, Farben.TEXT, () -> menge = v) + 4;
        }
        y += 22;
        Bausteine.karte(z, x, y, b, 18, Farben.BLAU);
        z.textMitte("Hinzufügen", x + b / 2, y + 5, Farben.WEISS);
        z.klickbar(x, y, b, 18, () -> {
            HandyIntegration.zurueck();
            fertig.accept(gewaehlt, menge);
        });
    }

    /** Für Tests. */
    public void testWaehlen(Item i, int m) {
        HandyIntegration.zurueck();
        fertig.accept(i, m);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        return suche.fokus() && suche.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return suche.fokus() && suche.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return suche.fokus();
    }

    @Override
    public void fokusLoesen() {
        suche.fokus(false);
    }
}
