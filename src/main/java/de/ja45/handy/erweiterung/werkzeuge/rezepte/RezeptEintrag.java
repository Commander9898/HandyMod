package de.ja45.handy.erweiterung.werkzeuge.rezepte;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * Ein aufbereitetes Rezept zum Anzeigen.
 *
 * @param zellen Gitterzellen (Breite × Höhe), jede mit allen erlaubten Items (leer = freie Zelle)
 * @param brennstoff nur bei Öfen
 */
public record RezeptEintrag(Art art, ItemStack ergebnis, String name, int breite, int hoehe, List<List<ItemStack>> zellen,
        List<ItemStack> brennstoff, boolean herstellbar) {

    public enum Art {
        GEFORMT("Werkbank"),
        FORMLOS("Werkbank (formlos)"),
        OFEN("Ofen"),
        STEINSAEGE("Steinsäge");

        public final String name;

        Art(String name) {
            this.name = name;
        }
    }

    public int menge() {
        return Math.max(1, ergebnis.getCount());
    }
}
