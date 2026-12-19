package de.ja45.handy.erweiterung.werkzeuge.bauliste;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Baulisten: was für ein Projekt noch fehlt, mit Abgleich gegen das eigene Inventar. */
public final class Bauliste {
    public static final class Daten {
        public int version = 1;
        public List<Projekt> projekte = new ArrayList<>();

        Daten pruefen() {
            if (projekte == null) {
                projekte = new ArrayList<>();
            }
            projekte.removeIf(p -> p == null || p.name == null);
            for (Projekt p : projekte) {
                if (p.posten == null) {
                    p.posten = new ArrayList<>();
                }
                p.posten.removeIf(x -> x == null || x.item == null);
            }
            return this;
        }
    }

    public static final class Projekt {
        public String name;
        public List<Posten> posten = new ArrayList<>();
        public long erstellt;
    }

    public static final class Posten {
        public String item;
        public int menge;
        public boolean abgehakt;
    }

    private static JsonDatei<Daten> datei;
    private static Daten daten = new Daten();

    private Bauliste() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("bauliste.json"), Daten.class, Daten::new);
        daten = datei.laden().pruefen();
    }

    public static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    public static List<Projekt> projekte() {
        return daten.projekte;
    }

    public static Projekt neu(String name) {
        Projekt p = new Projekt();
        p.name = name;
        p.erstellt = System.currentTimeMillis();
        daten.projekte.add(0, p);
        speichern();
        return p;
    }

    public static void hinzufuegen(Projekt p, Item item, int menge) {
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        for (Posten x : p.posten) {
            if (x.item.equals(id)) {
                x.menge += menge;
                speichern();
                return;
            }
        }
        Posten x = new Posten();
        x.item = id;
        x.menge = Math.max(1, menge);
        p.posten.add(x);
        speichern();
    }

    public static Item item(Posten x) {
        Identifier id = Identifier.tryParse(x.item);
        return id == null ? Items.BARRIER : BuiltInRegistries.ITEM.getOptional(id).orElse(Items.BARRIER);
    }

    /** Wie viele davon im Inventar sind (Hauptinventar, Rüstung, zweite Hand). */
    public static int imInventar(Item item) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return 0;
        }
        int n = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** Ein Posten gilt als erledigt, wenn abgehakt oder genug im Inventar. */
    public static boolean erledigt(Posten x) {
        return x.abgehakt || imInventar(item(x)) >= x.menge;
    }

    public static float fortschritt(Projekt p) {
        if (p.posten.isEmpty()) {
            return 0f;
        }
        int fertig = 0;
        for (Posten x : p.posten) {
            if (erledigt(x)) {
                fertig++;
            }
        }
        return fertig / (float) p.posten.size();
    }

    /** „2 Stacks + 5“ bzw. „1 Shulker + 3 Stacks“ für große Mengen. */
    public static String stacks(int n, int stack) {
        if (stack <= 1 || n < stack) {
            return String.valueOf(n);
        }
        int shulker = stack * 27;
        StringBuilder sb = new StringBuilder();
        if (n >= shulker) {
            sb.append(n / shulker).append(" Sh.");
            n %= shulker;
        }
        if (n >= stack) {
            sb.append(sb.length() > 0 ? " + " : "").append(n / stack).append(" St.");
            n %= stack;
        }
        if (n > 0) {
            sb.append(sb.length() > 0 ? " + " : "").append(n);
        }
        return sb.toString();
    }
}
