package de.ja45.handy.erweiterung.visuals;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Trainings-Dummy: ein Spieler, den nur dein Client kennt. Schläge auf ihn werden abgefangen und lokal
 * ausgewertet (kein Paket an den Server).
 */
public final class Dummy {
    private static final UUID UUID_DUMMY = UUID.fromString("5d0f1d6a-0000-4000-8000-00000000d0d0");
    private static final int ID = -424242;
    private static RemotePlayer dummy;
    private static long letzterSchlag;
    private static int totSeit;

    private Dummy() {
    }

    public static boolean ist(Entity e) {
        return e != null && dummy != null && e == dummy;
    }

    public static RemotePlayer entity() {
        return dummy;
    }

    static void weltGewechselt() {
        dummy = null;
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel welt = mc.level;
        LocalPlayer ich = mc.player;
        Modul m = Visuals.modul("dummy");
        if (welt == null || ich == null) {
            return;
        }
        if (!m.an()) {
            entfernen(welt);
            return;
        }
        if (dummy == null || dummy.isRemoved() || dummy.level() != welt) {
            erscheinen(welt, ich);
        }
        boolean ruestung = m.schalter("ruestung");
        boolean hat = !dummy.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        if (ruestung != hat) {
            dummy.setItemSlot(EquipmentSlot.HEAD, ruestung ? new ItemStack(Items.DIAMOND_HELMET) : ItemStack.EMPTY);
            dummy.setItemSlot(EquipmentSlot.CHEST, ruestung ? new ItemStack(Items.DIAMOND_CHESTPLATE) : ItemStack.EMPTY);
            dummy.setItemSlot(EquipmentSlot.LEGS, ruestung ? new ItemStack(Items.DIAMOND_LEGGINGS) : ItemStack.EMPTY);
            dummy.setItemSlot(EquipmentSlot.FEET, ruestung ? new ItemStack(Items.DIAMOND_BOOTS) : ItemStack.EMPTY);
        }
        // zu dir schauen
        Vec3 d = ich.position().subtract(dummy.position());
        float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        dummy.setYRot(yaw);
        dummy.setYHeadRot(yaw);
        dummy.yBodyRot = yaw;
        if (dummy.isDeadOrDying()) {
            if (++totSeit > 40) {
                dummy.setHealth(dummy.getMaxHealth());
                dummy.deathTime = 0;
                totSeit = 0;
            }
        } else if (m.schalter("heilen") && System.currentTimeMillis() - letzterSchlag > 3000 && dummy.getHealth() < dummy.getMaxHealth()) {
            dummy.setHealth(dummy.getMaxHealth());
        }
    }

    private static void erscheinen(ClientLevel welt, LocalPlayer ich) {
        RemotePlayer p = new RemotePlayer(welt, new GameProfile(UUID_DUMMY, "Dummy"));
        Vec3 blick = ich.getLookAngle().multiply(1, 0, 1).normalize();
        if (blick.lengthSqr() < 0.01) {
            blick = new Vec3(0, 0, 1);
        }
        Vec3 pos = ich.position().add(blick.scale(3));
        p.setId(ID);
        p.snapTo(pos.x, pos.y, pos.z, ich.getYRot() + 180, 0);
        p.setOldPosAndRot();
        p.setHealth(p.getMaxHealth());
        welt.addEntity(p);
        dummy = p;
        totSeit = 0;
    }

    private static void entfernen(ClientLevel welt) {
        if (dummy != null) {
            welt.removeEntity(dummy.getId(), Entity.RemovalReason.DISCARDED);
            dummy = null;
        }
    }

    /** Lokaler Treffer auf den Dummy (statt Paket an den Server). */
    static void getroffen(boolean krit, Player spieler) {
        if (dummy == null || dummy.isDeadOrDying() || dummy.hurtTime > 0) {
            spieler.swing(InteractionHand.MAIN_HAND);
            spieler.resetAttackStrengthTicker();
            return;
        }
        float staerke = spieler.getAttackStrengthScale(0.5f);
        // Waffen-Schaden aus dem Item selbst (der Client kennt die Attribut-Modifikatoren nicht immer)
        double basis = spieler.getMainHandItem()
                .getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
                        net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
                .compute(Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
        basis = Math.max(basis, spieler.getAttributeValue(Attributes.ATTACK_DAMAGE));
        float schaden = (float) basis * (0.2f + staerke * staerke * 0.8f);
        if (krit) {
            schaden *= 1.5f;
        }
        if (!dummy.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) {
            schaden *= 0.4f;
        }
        schaden = Math.max(0.5f, schaden);
        dummy.setHealth(Math.max(0, dummy.getHealth() - schaden));
        dummy.hurtTime = 10;
        dummy.hurtDuration = 10;
        letzterSchlag = System.currentTimeMillis();
        ClientLevel welt = (ClientLevel) dummy.level();
        welt.playLocalSound(dummy.getX(), dummy.getY(), dummy.getZ(), krit ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_HURT,
                SoundSource.PLAYERS, 1f, 1f, false);
        spieler.swing(InteractionHand.MAIN_HAND);
        spieler.resetAttackStrengthTicker();
    }
}
