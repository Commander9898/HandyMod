package de.ja45.handy.erweiterung.werkzeuge.rezepte;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;

/**
 * Liest die Rezepte aus dem Rezeptbuch des Spielers. Der Server schickt dem Client nur
 * freigeschaltete Rezepte – genau diese kann die App zeigen.
 */
public final class Rezepte {
    private static List<RezeptEintrag> cache = List.of();
    private static int cacheGroesse = -1;
    private static long cacheZeit;

    private Rezepte() {
    }

    /** Alle bekannten Rezepte, sortiert nach Name; höchstens alle 2 s neu gelesen. */
    public static List<RezeptEintrag> alle() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return List.of();
        }
        List<RecipeCollection> sammlungen = mc.player.getRecipeBook().getCollections();
        int groesse = 0;
        for (RecipeCollection c : sammlungen) {
            groesse += c.getRecipes().size();
        }
        long jetzt = System.currentTimeMillis();
        if (groesse == cacheGroesse && jetzt - cacheZeit < 2000) {
            return cache;
        }
        ContextMap kontext = SlotDisplayContext.fromLevel(mc.level);
        StackedItemContents inventar = new StackedItemContents();
        mc.player.getInventory().fillStackedContents(inventar);
        List<RezeptEintrag> liste = new ArrayList<>();
        Set<String> gesehen = new HashSet<>();
        for (RecipeCollection c : sammlungen) {
            for (RecipeDisplayEntry e : c.getRecipes()) {
                RezeptEintrag r = umwandeln(e, kontext, inventar);
                if (r != null && gesehen.add(r.name() + "|" + r.art() + "|" + e.id())) {
                    liste.add(r);
                }
            }
        }
        liste.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        cache = Collections.unmodifiableList(liste);
        cacheGroesse = groesse;
        cacheZeit = jetzt;
        return cache;
    }

    public static void neuLaden() {
        cacheGroesse = -1;
    }

    public static List<RezeptEintrag> suchen(String text) {
        String s = text.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) {
            return alle();
        }
        List<RezeptEintrag> l = new ArrayList<>();
        for (RezeptEintrag r : alle()) {
            if (r.name().toLowerCase(Locale.ROOT).contains(s)
                    || BuiltInRegistries.ITEM.getKey(r.ergebnis().getItem()).getPath().contains(s.replace(' ', '_'))) {
                l.add(r);
            }
        }
        // Treffer am Wortanfang zuerst
        l.sort((a, b) -> Boolean.compare(!a.name().toLowerCase(Locale.ROOT).startsWith(s), !b.name().toLowerCase(Locale.ROOT).startsWith(s)));
        return l;
    }

    private static RezeptEintrag umwandeln(RecipeDisplayEntry e, ContextMap k, StackedItemContents inventar) {
        RecipeDisplay d = e.display();
        boolean herstellbar = e.craftingRequirements().map(req -> inventar.canCraft(req, null)).orElse(false);
        try {
            if (d instanceof ShapedCraftingRecipeDisplay s) {
                return eintrag(RezeptEintrag.Art.GEFORMT, s.result(), s.width(), s.height(), zellen(s.ingredients(), k), List.of(), k, herstellbar);
            }
            if (d instanceof ShapelessCraftingRecipeDisplay s) {
                int n = s.ingredients().size();
                int b = n <= 1 ? 1 : n <= 4 ? 2 : 3;
                int h = (n + b - 1) / b;
                List<List<ItemStack>> z = zellen(s.ingredients(), k);
                while (z.size() < b * h) {
                    z.add(List.of());
                }
                return eintrag(RezeptEintrag.Art.FORMLOS, s.result(), b, h, z, List.of(), k, herstellbar);
            }
            if (d instanceof FurnaceRecipeDisplay f) {
                if (!f.craftingStation().resolveForFirstStack(k).is(net.minecraft.world.item.Items.FURNACE)) {
                    return null; // Räucherofen/Schmelzofen doppeln nur Ofenrezepte
                }
                return eintrag(RezeptEintrag.Art.OFEN, f.result(), 1, 1, zellen(List.of(f.ingredient()), k), f.fuel().resolveForStacks(k), k, false);
            }
            if (d instanceof StonecutterRecipeDisplay s) {
                return eintrag(RezeptEintrag.Art.STEINSAEGE, s.result(), 1, 1, zellen(List.of(s.input()), k), List.of(), k, false);
            }
        } catch (RuntimeException ex) {
            return null;
        }
        return null;
    }

    private static RezeptEintrag eintrag(RezeptEintrag.Art art, SlotDisplay ergebnis, int b, int h, List<List<ItemStack>> zellen,
            List<ItemStack> brennstoff, ContextMap k, boolean herstellbar) {
        ItemStack e = ergebnis.resolveForFirstStack(k);
        if (e.isEmpty()) {
            return null;
        }
        return new RezeptEintrag(art, e, e.getHoverName().getString(), b, h, zellen, brennstoff, herstellbar);
    }

    private static List<List<ItemStack>> zellen(List<SlotDisplay> slots, ContextMap k) {
        List<List<ItemStack>> l = new ArrayList<>();
        for (SlotDisplay s : slots) {
            l.add(s.resolveForStacks(k).stream().filter(st -> !st.isEmpty()).toList());
        }
        return l;
    }
}
