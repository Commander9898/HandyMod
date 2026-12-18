package de.ja45.handy.erweiterung.permissions;

import de.ja45.handy.erweiterung.familylink.FamilyLink;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ArmorStandItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DragonEggBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wendet die Family-Link-Sperren auf DEINEN EIGENEN Client an – nur wenn du per Code zugestimmt hast,
 * nur solange du nicht pausierst und nur solange die App installiert ist.
 *
 * Hinweis: Das ist eine reine Client-Sperre. Ein Server erzwingt hier nichts; wer die Mod entfernt
 * oder pausiert, ist sofort frei. Genau so ist es gewollt.
 */
public final class Durchsetzung {
    private Durchsetzung() {
    }

    public static int sperren() {
        return FamilyLink.bereit() ? FamilyLink.dienst().wirksameSperren() : Sperrmaske.KEINE;
    }

    public static boolean erlaubt(Berechtigung b) {
        return Sperrmaske.erlaubt(sperren(), b);
    }

    /** Prüft, ob die Aktion erlaubt ist. Es wird keine Meldung über der Hotbar angezeigt. */
    public static boolean pruefen(Berechtigung b) {
        return erlaubt(b);
    }

    /**
     * Welche Berechtigung braucht ein Rechtsklick auf einen Block?
     *
     * @return die benötigte Berechtigung oder null, wenn Family Link hier nichts prüft
     */
    public static Berechtigung rechtsklickAufBlock(Level level, BlockPos pos, ItemStack inHand, boolean schleichen) {
        BlockState state = level.getBlockState(pos);
        if (!schleichen && istInteraktiv(level, pos, state)) {
            return Berechtigung.INTERAGIEREN;
        }
        if (veraendertWelt(inHand)) {
            return Berechtigung.BAUEN;
        }
        return null;
    }

    public static boolean istInteraktiv(Level level, BlockPos pos, BlockState state) {
        Block b = state.getBlock();
        if (state.getMenuProvider(level, pos) != null) {
            return true; // Truhen, Öfen, Werkbänke, Fässer, Shulker, Amboss …
        }
        return b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock
                || b instanceof ButtonBlock || b instanceof LeverBlock || b instanceof BedBlock
                || b instanceof BellBlock || b instanceof NoteBlock || b instanceof DiodeBlock
                || b instanceof JukeboxBlock || b instanceof LecternBlock || b instanceof CakeBlock
                || b instanceof ComposterBlock || b instanceof RespawnAnchorBlock || b instanceof DragonEggBlock
                || b instanceof ChiseledBookShelfBlock || b instanceof DecoratedPotBlock
                || b instanceof FlowerPotBlock || b instanceof ShelfBlock;
    }

    /** Items, die beim Rechtsklick auf einen Block die Welt verändern (platzieren, umformen, anzünden). */
    public static boolean veraendertWelt(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item i = stack.getItem();
        return i instanceof BlockItem || i instanceof BucketItem || i instanceof HoeItem || i instanceof ShovelItem
                || i instanceof AxeItem || i instanceof FlintAndSteelItem || i instanceof FireChargeItem
                || i instanceof BoneMealItem || i instanceof ArmorStandItem || i instanceof HangingEntityItem;
    }

    public static boolean istEssbar(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (stack.has(DataComponents.FOOD) || stack.has(DataComponents.CONSUMABLE));
    }
}
