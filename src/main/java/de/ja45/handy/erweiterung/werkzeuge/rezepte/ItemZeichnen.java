package de.ja45.handy.erweiterung.werkzeuge.rezepte;

import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** Items in beliebiger Größe zeichnen; bei mehreren erlaubten Items wird durchgewechselt. */
public final class ItemZeichnen {
    private ItemZeichnen() {
    }

    public static void item(Zeichner z, ItemStack s, float x, float y, float groesse) {
        if (s == null || s.isEmpty()) {
            return;
        }
        float k = groesse / 16f;
        z.g.pose().pushMatrix();
        z.g.pose().translate(x, y);
        z.g.pose().scale(k, k);
        z.g.renderItem(s, 0, 0);
        z.g.pose().popMatrix();
    }

    /** Wechselt jede Sekunde zum nächsten möglichen Item (z. B. alle Holzbretter). */
    public static ItemStack wechselnd(List<ItemStack> moeglich) {
        if (moeglich == null || moeglich.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return moeglich.get((int) ((System.currentTimeMillis() / 1000) % moeglich.size()));
    }
}
