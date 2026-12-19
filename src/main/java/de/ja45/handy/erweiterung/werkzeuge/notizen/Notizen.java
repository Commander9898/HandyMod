package de.ja45.handy.erweiterung.werkzeuge.notizen;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Notizen – auch aus einem Buch in der Hand oder dem Schild, das du anschaust. */
public final class Notizen {
    public static final class Notiz {
        public String titel;
        public String text = "";
        public long geaendert;
    }

    public static final class Daten {
        public int version = 1;
        public List<Notiz> notizen = new ArrayList<>();

        Daten pruefen() {
            if (notizen == null) {
                notizen = new ArrayList<>();
            }
            notizen.removeIf(n -> n == null);
            for (Notiz n : notizen) {
                if (n.titel == null) {
                    n.titel = "Notiz";
                }
                if (n.text == null) {
                    n.text = "";
                }
            }
            return this;
        }
    }

    private static JsonDatei<Daten> datei;
    private static Daten daten = new Daten();

    private Notizen() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("notizen.json"), Daten.class, Daten::new);
        daten = datei.laden().pruefen();
    }

    public static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    public static List<Notiz> alle() {
        daten.notizen.sort((a, b) -> Long.compare(b.geaendert, a.geaendert));
        return daten.notizen;
    }

    public static Notiz neu(String titel, String text) {
        Notiz n = new Notiz();
        n.titel = titel;
        n.text = text == null ? "" : text;
        n.geaendert = System.currentTimeMillis();
        daten.notizen.add(0, n);
        speichern();
        return n;
    }

    public static void loeschen(Notiz n) {
        daten.notizen.remove(n);
        speichern();
    }

    /** Text aus einem Buch in der Haupt- oder Zweithand, sonst null. */
    public static String ausBuch() {
        var p = Minecraft.getInstance().player;
        if (p == null) {
            return null;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(hand);
            var beschrieben = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (beschrieben != null) {
                StringBuilder sb = new StringBuilder();
                beschrieben.pages().forEach(seite -> {
                    if (sb.length() > 0) {
                        sb.append("\n\n");
                    }
                    sb.append(seite.raw().getString());
                });
                return sb.toString();
            }
            var buch = s.get(DataComponents.WRITABLE_BOOK_CONTENT);
            if (buch != null) {
                StringBuilder sb = new StringBuilder();
                buch.pages().forEach(seite -> {
                    if (sb.length() > 0) {
                        sb.append("\n\n");
                    }
                    sb.append(seite.raw());
                });
                return sb.toString();
            }
        }
        return null;
    }

    /** Text des Schildes, auf das du gerade schaust (Vorder- und Rückseite), sonst null. */
    public static String vomSchild() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.hitResult instanceof BlockHitResult bh) || mc.hitResult.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos pos = bh.getBlockPos();
        if (!(mc.level.getBlockEntity(pos) instanceof SignBlockEntity schild)) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (boolean vorne : new boolean[] {true, false}) {
            var t = vorne ? schild.getFrontText() : schild.getBackText();
            for (int i = 0; i < 4; i++) {
                String zeile = t.getMessage(i, false).getString().strip();
                if (!zeile.isEmpty()) {
                    sb.append(sb.length() > 0 ? "\n" : "").append(zeile);
                }
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }
}
