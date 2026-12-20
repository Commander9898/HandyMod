package de.ja45.handy.erweiterung.visuals.hud;

import de.ja45.handy.erweiterung.visuals.Kampf;
import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/** Alle HUD-Elemente der Visuals: frei verschiebbar und skalierbar (siehe {@link HudEditor}). */
public final class VisualsHud {
    /** Verschiebbare Elemente in Zeichenreihenfolge. */
    public static final String[] ELEMENTE = {"watermark", "modulliste", "spielerinfo", "traenke", "cooldowns", "keystrokes", "ruestung",
            "inventar", "combo", "targethud"};
    private static final ArrayDeque<Long> LINKS = new ArrayDeque<>();
    private static final ArrayDeque<Long> RECHTS = new ArrayDeque<>();
    private static boolean linksAlt;
    private static boolean rechtsAlt;
    private static float hpAnzeige = -1;
    private static Entity hpFuer;

    private VisualsHud() {
    }

    // ------------------------------------------------------------------ Einstieg

    public static void zeichnen(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen instanceof HudEditor) {
            return;
        }
        klicksZaehlen(mc);
        try {
            overlays(g, mc);
            for (String id : ELEMENTE) {
                if (Visuals.an(id)) {
                    element(g, id, false);
                }
            }
        } catch (RuntimeException e) {
            // HUD darf das Spiel nie stören
        }
    }

    /** Ein Element an seinem Platz zeichnen. Liefert {x, y, b, h} in Bildschirm-Pixeln (für den Editor). */
    public static int[] element(GuiGraphics g, String id, boolean vorschau) {
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth();
        int h = g.guiHeight();
        Visuals.HudPos p = Visuals.hud(id);
        int[] groesse = groesse(id, mc, vorschau);
        if (groesse[0] <= 0) {
            return new int[] {0, 0, 0, 0};
        }
        float s = (float) p.skala;
        int bx = Math.round(groesse[0] * s);
        int bh = Math.round(groesse[1] * s);
        int x = (int) Math.round(p.x * w);
        int y = (int) Math.round(p.y * h);
        x = Math.max(0, Math.min(w - bx, x));
        y = Math.max(0, Math.min(h - bh, y));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        inhalt(g, id, mc, groesse[0], groesse[1], vorschau);
        g.pose().popMatrix();
        return new int[] {x, y, bx, bh};
    }

    // ------------------------------------------------------------------ Größen

    static int[] groesse(String id, Minecraft mc, boolean vorschau) {
        Font f = mc.font;
        LocalPlayer ich = mc.player;
        return switch (id) {
            case "watermark" -> new int[] {f.width("Visuals") + 4 + f.width(watermarkText(mc)) + 10, 16};
            case "modulliste" -> {
                List<String> l = aktiveModule();
                int b = 40;
                for (String s : l) {
                    b = Math.max(b, f.width(s) + 8);
                }
                yield new int[] {b, Math.max(10, l.size() * 10)};
            }
            case "targethud" -> {
                yield ziel(vorschau) == null ? new int[] {0, 0} : new int[] {130, 42};
            }
            case "ruestung" -> {
                boolean leer = true;
                for (EquipmentSlot sl : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    leer &= ich.getItemBySlot(sl).isEmpty();
                }
                if (leer && !vorschau) {
                    yield new int[] {0, 0};
                }
                yield Visuals.modul("ruestung").schalter("waagerecht") ? new int[] {4 * 20 + 2, 26} : new int[] {48, 4 * 18};
            }
            case "traenke" -> {
                List<MobEffectInstance> l = effekte(ich, vorschau);
                int b = 60;
                for (MobEffectInstance e : l) {
                    b = Math.max(b, f.width(effektName(e)) + f.width(" 00:00") + 22);
                }
                yield l.isEmpty() ? new int[] {0, 0} : new int[] {b, l.size() * 12 + 2};
            }
            case "cooldowns" -> {
                List<ItemStack> l = cooldowns(ich, vorschau);
                yield l.isEmpty() ? new int[] {0, 0} : new int[] {90, l.size() * 18 + 2};
            }
            case "keystrokes" -> new int[] {62, Visuals.modul("keystrokes").schalter("leertaste") ? 74 : 62};
            case "spielerinfo" -> {
                List<String> l = info(mc);
                int b = 40;
                for (String s : l) {
                    b = Math.max(b, f.width(s) + 8);
                }
                yield new int[] {b, l.size() * 10 + 4};
            }
            case "inventar" -> new int[] {9 * 18 + 4, 3 * 18 + 4};
            case "combo" -> Kampf.combo() >= 2 || vorschau ? new int[] {64, 22} : new int[] {0, 0};
            default -> new int[] {0, 0};
        };
    }

    // ------------------------------------------------------------------ Inhalt

    private static void inhalt(GuiGraphics g, String id, Minecraft mc, int b, int h, boolean vorschau) {
        Font f = mc.font;
        switch (id) {
            case "watermark" -> {
                rund(g, 0, 0, b, h, 0xB0101014);
                g.fill(0, h - 1, b, h, Visuals.thema(0));
                verlaufText(g, f, "Visuals", 5, 4);
                g.drawString(f, watermarkText(mc), 5 + f.width("Visuals") + 4, 4, 0xFFD0D0D8, false);
            }
            case "modulliste" -> {
                List<String> l = aktiveModule();
                boolean bg = Visuals.modul("modulliste").schalter("hintergrund");
                int y = 0;
                int i = 0;
                for (String s : l) {
                    int sb = f.width(s) + 6;
                    if (bg) {
                        g.fill(b - sb - 2, y, b, y + 10, 0x90101014);
                    }
                    int c = Visuals.thema(i / (float) Math.max(1, l.size()));
                    g.fill(b - 2, y, b, y + 10, c);
                    g.drawString(f, s, b - sb + 1, y + 1, c, true);
                    y += 10;
                    i++;
                }
            }
            case "targethud" -> targetHud(g, mc, b, h, vorschau);
            case "ruestung" -> ruestung(g, mc, vorschau);
            case "traenke" -> {
                rund(g, 0, 0, b, h, 0x90101014);
                int y = 2;
                for (MobEffectInstance e : effekte(mc.player, vorschau)) {
                    int farbe = e.getEffect().value().getColor() | 0xFF000000;
                    g.fill(3, y + 2, 7, y + 8, farbe);
                    g.drawString(f, effektName(e), 11, y + 1, 0xFFFFFFFF, false);
                    String zeit = e.isInfiniteDuration() ? "∞" : zeit(e.getDuration());
                    g.drawString(f, zeit, b - 3 - f.width(zeit), y + 1, e.endsWithin(200) ? 0xFFFF453A : 0xFFAAAAAA, false);
                    y += 12;
                }
            }
            case "cooldowns" -> {
                rund(g, 0, 0, b, h, 0x90101014);
                int y = 2;
                float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
                for (ItemStack s : cooldowns(mc.player, vorschau)) {
                    g.renderItem(s, 2, y);
                    float p = vorschau ? 0.6f : mc.player.getCooldowns().getCooldownPercent(s, pt);
                    rund(g, 22, y + 6, b - 26, 4, 0xFF303036);
                    rund(g, 22, y + 6, Math.max(2, Math.round((b - 26) * p)), 4, Visuals.thema(p));
                    y += 18;
                }
            }
            case "keystrokes" -> keystrokes(g, mc, f);
            case "spielerinfo" -> {
                rund(g, 0, 0, b, h, 0x90101014);
                int y = 3;
                for (String s : info(mc)) {
                    int t = s.indexOf(' ');
                    g.drawString(f, s.substring(0, t), 4, y, Visuals.thema(y / 60f), false);
                    g.drawString(f, s.substring(t), 4 + f.width(s.substring(0, t)), y, 0xFFE0E0E6, false);
                    y += 10;
                }
            }
            case "inventar" -> {
                rund(g, 0, 0, b, h, 0x90101014);
                for (int i = 0; i < 27; i++) {
                    int x = 2 + (i % 9) * 18;
                    int y = 2 + (i / 9) * 18;
                    g.fill(x, y, x + 17, y + 17, 0x40FFFFFF);
                    ItemStack s = mc.player.getInventory().getItem(9 + i);
                    if (!s.isEmpty()) {
                        g.renderItem(s, x, y);
                        g.renderItemDecorations(f, s, x, y);
                    }
                }
            }
            case "combo" -> {
                int c = vorschau ? 7 : Kampf.combo();
                float puls = 1 + 0.15f * Kampf.hitMarker();
                g.pose().pushMatrix();
                g.pose().translate(b / 2f, h / 2f);
                g.pose().scale(puls * 1.6f, puls * 1.6f);
                String zahl = String.valueOf(c);
                g.drawString(f, zahl, -f.width(zahl) - 1, -4, Visuals.thema(0), true);
                g.pose().popMatrix();
                g.drawString(f, "COMBO", b / 2 + 4, h / 2 - 3, 0xFFFFFFFF, true);
            }
            default -> {
            }
        }
    }

    private static void verlaufText(GuiGraphics g, Font f, String text, int x, int y) {
        int dx = 0;
        for (int i = 0; i < text.length(); i++) {
            String c = String.valueOf(text.charAt(i));
            g.drawString(f, c, x + dx, y, Visuals.thema(i / (float) text.length()), false);
            dx += f.width(c);
        }
    }

    private static String watermarkText(Minecraft mc) {
        Modul m = Visuals.modul("watermark");
        StringBuilder s = new StringBuilder();
        if (m.schalter("zeit")) {
            LocalTime t = LocalTime.now();
            s.append(String.format("| %02d:%02d ", t.getHour(), t.getMinute()));
        }
        if (m.schalter("fps")) {
            s.append("| ").append(mc.getFps()).append(" fps");
        }
        return s.toString().strip();
    }

    static List<String> aktiveModule() {
        Minecraft mc = Minecraft.getInstance();
        List<String> l = new ArrayList<>();
        for (Modul m : Visuals.module().values()) {
            if (m.an() && !m.id.equals("modulliste")) {
                l.add(m.name);
            }
        }
        if (Visuals.modul("modulliste").auswahl("sort") == 1) {
            l.sort(String.CASE_INSENSITIVE_ORDER);
        } else {
            l.sort(Comparator.comparingInt((String s) -> mc.font.width(s)).reversed());
        }
        return l;
    }

    private static LivingEntity ziel(boolean vorschau) {
        Entity z = Kampf.ziel();
        if (z instanceof LivingEntity le) {
            return le;
        }
        return vorschau ? Minecraft.getInstance().player : null;
    }

    private static void targetHud(GuiGraphics g, Minecraft mc, int b, int h, boolean vorschau) {
        LivingEntity z = ziel(vorschau);
        if (z == null) {
            return;
        }
        Font f = mc.font;
        Modul m = Visuals.modul("targethud");
        rund(g, 0, 0, b, h, 0xC0101014);
        // Kopf
        if (z instanceof AbstractClientPlayer p) {
            PlayerFaceRenderer.draw(g, p.getSkin(), 4, 4, 24);
        } else {
            g.fill(4, 4, 28, 28, Visuals.thema(0));
            g.drawString(f, z.getName().getString().substring(0, 1), 13, 12, 0xFFFFFFFF, true);
        }
        if (z.hurtTime > 0) {
            g.fill(4, 4, 28, 28, (z.hurtTime * 12) << 24 | 0xFF0000);
        }
        String name = z.getName().getString();
        g.drawString(f, f.plainSubstrByWidth(name, b - 36), 32, 4, 0xFFFFFFFF, false);
        // Leben (weich animiert)
        float hp = z.getHealth() + z.getAbsorptionAmount();
        float max = z.getMaxHealth() + z.getAbsorptionAmount();
        if (hpFuer != z || hpAnzeige < 0) {
            hpAnzeige = hp;
            hpFuer = z;
        }
        hpAnzeige += (hp - hpAnzeige) * 0.15f;
        float t = Math.max(0, Math.min(1, hpAnzeige / Math.max(1, max)));
        rund(g, 32, 15, b - 36, 5, 0xFF303036);
        int bb = Math.max(2, Math.round((b - 36) * t));
        for (int i = 0; i < bb; i++) {
            g.fill(32 + i, 15, 33 + i, 20, Visuals.thema(i / (float) (b - 36)));
        }
        String hpText = String.format(Locale.GERMAN, "%.1f❤", hp / 2f);
        g.drawString(f, hpText, 32, 23, 0xFFFF6B6B, false);
        String abstand = String.format(Locale.GERMAN, "%.1fm", mc.player.distanceTo(z));
        g.drawString(f, abstand, b - 4 - f.width(abstand), 23, 0xFFAAAAAA, false);
        int x = 32;
        if (m.schalter("ruestung")) {
            for (EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
                    EquipmentSlot.MAINHAND}) {
                ItemStack st = z.getItemBySlot(s);
                if (!st.isEmpty()) {
                    g.pose().pushMatrix();
                    g.pose().translate(x, 32);
                    g.pose().scale(0.55f, 0.55f);
                    g.renderItem(st, 0, 0);
                    g.pose().popMatrix();
                    x += 10;
                }
            }
        }
        if (z instanceof Player p) {
            int pops = Kampf.totems(p.getGameProfile().name());
            if (pops > 0) {
                g.drawString(f, "Totems: " + pops, 4, 32, 0xFFFFD60A, false);
            }
        }
        if (m.schalter("chance") && z != mc.player) {
            float meins = mc.player.getHealth() + mc.player.getAbsorptionAmount() + mc.player.getArmorValue() * 0.5f;
            float seins = hp + z.getArmorValue() * 0.5f;
            int chance = Math.round(100 * meins / Math.max(1, meins + seins));
            String c = chance + "%";
            g.drawString(f, c, b - 4 - f.width(c), 32, chance >= 50 ? 0xFF30D158 : 0xFFFF453A, false);
        }
    }

    private static void ruestung(GuiGraphics g, Minecraft mc, boolean vorschau) {
        Modul m = Visuals.modul("ruestung");
        boolean waagerecht = m.schalter("waagerecht");
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        ItemStack[] vor = {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
                new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS)};
        Font f = mc.font;
        for (int i = 0; i < 4; i++) {
            ItemStack s = mc.player.getItemBySlot(slots[i]);
            if (s.isEmpty() && vorschau) {
                s = vor[i];
            }
            int x = waagerecht ? i * 20 + 1 : 0;
            int y = waagerecht ? 0 : i * 18;
            if (s.isEmpty()) {
                g.fill(x + 1, y + 1, x + 16, y + 16, 0x30FFFFFF);
                continue;
            }
            g.renderItem(s, x, y);
            if (s.isDamageableItem() && m.auswahl("haltbarkeit") != 2) {
                int rest = s.getMaxDamage() - s.getDamageValue();
                float anteil = rest / (float) s.getMaxDamage();
                String t = m.auswahl("haltbarkeit") == 0 ? Math.round(anteil * 100) + "%" : String.valueOf(rest);
                int c = anteil > 0.5f ? 0xFF30D158 : anteil > 0.2f ? 0xFFFFD60A : 0xFFFF453A;
                if (waagerecht) {
                    g.pose().pushMatrix();
                    g.pose().translate(x + 9, y + 18);
                    g.pose().scale(0.75f, 0.75f);
                    g.drawString(f, t, -f.width(t) / 2, 0, c, true);
                    g.pose().popMatrix();
                } else {
                    g.drawString(f, t, x + 19, y + 4, c, true);
                }
            }
        }
    }

    private static void keystrokes(GuiGraphics g, Minecraft mc, Font f) {
        Modul m = Visuals.modul("keystrokes");
        var o = mc.options;
        taste(g, f, 21, 0, 20, 20, "W", o.keyUp.isDown());
        taste(g, f, 0, 21, 20, 20, "A", o.keyLeft.isDown());
        taste(g, f, 21, 21, 20, 20, "S", o.keyDown.isDown());
        taste(g, f, 42, 21, 20, 20, "D", o.keyRight.isDown());
        boolean cps = m.schalter("cps");
        taste(g, f, 0, 42, 30, 20, cps ? cps(LINKS) + " CPS" : "LMB", o.keyAttack.isDown());
        taste(g, f, 32, 42, 30, 20, cps ? cps(RECHTS) + " CPS" : "RMB", o.keyUse.isDown());
        if (m.schalter("leertaste")) {
            boolean an = o.keyJump.isDown();
            rund(g, 0, 64, 62, 10, an ? Visuals.alpha(Visuals.thema(0), 0.85f) : 0x90101014);
            g.fill(18, 68, 44, 69, an ? 0xFF000000 : 0xFFFFFFFF);
        }
    }

    private static void taste(GuiGraphics g, Font f, int x, int y, int b, int h, String text, boolean an) {
        rund(g, x, y, b, h, an ? Visuals.alpha(Visuals.thema(0), 0.85f) : 0x90101014);
        int tb = f.width(text);
        if (tb > b - 2) {
            g.pose().pushMatrix();
            g.pose().translate(x + b / 2f, y + h / 2f - 3);
            g.pose().scale(0.7f, 0.7f);
            g.drawString(f, text, -tb / 2, 0, an ? 0xFF000000 : 0xFFFFFFFF, false);
            g.pose().popMatrix();
        } else {
            g.drawString(f, text, x + (b - tb) / 2, y + (h - 8) / 2, an ? 0xFF000000 : 0xFFFFFFFF, false);
        }
    }

    private static void klicksZaehlen(Minecraft mc) {
        long fenster = mc.getWindow().handle();
        boolean l = GLFW.glfwGetMouseButton(fenster, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS && mc.screen == null;
        boolean r = GLFW.glfwGetMouseButton(fenster, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS && mc.screen == null;
        long jetzt = System.currentTimeMillis();
        if (l && !linksAlt) {
            LINKS.addLast(jetzt);
        }
        if (r && !rechtsAlt) {
            RECHTS.addLast(jetzt);
        }
        linksAlt = l;
        rechtsAlt = r;
    }

    private static int cps(ArrayDeque<Long> d) {
        long jetzt = System.currentTimeMillis();
        while (!d.isEmpty() && jetzt - d.peekFirst() > 1000) {
            d.removeFirst();
        }
        return d.size();
    }

    static List<String> info(Minecraft mc) {
        Modul m = Visuals.modul("spielerinfo");
        LocalPlayer p = mc.player;
        List<String> l = new ArrayList<>();
        if (m.schalter("fps")) {
            l.add("FPS " + mc.getFps());
        }
        if (m.schalter("ping")) {
            PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(p.getUUID());
            l.add("Ping " + (info == null ? "–" : info.getLatency() + " ms"));
        }
        if (m.schalter("xyz")) {
            l.add(String.format(Locale.GERMAN, "XYZ %.0f %.0f %.0f", p.getX(), p.getY(), p.getZ()));
        }
        if (m.schalter("tempo")) {
            double dx = p.getX() - p.xo;
            double dz = p.getZ() - p.zo;
            l.add(String.format(Locale.GERMAN, "Tempo %.1f m/s", Math.sqrt(dx * dx + dz * dz) * 20));
        }
        if (m.schalter("richtung")) {
            Direction d = p.getDirection();
            String n = switch (d) {
                case NORTH -> "Norden (-Z)";
                case SOUTH -> "Süden (+Z)";
                case WEST -> "Westen (-X)";
                default -> "Osten (+X)";
            };
            l.add("Richtung " + n);
        }
        if (l.isEmpty()) {
            l.add("Info –");
        }
        return l;
    }

    private static List<MobEffectInstance> effekte(LocalPlayer p, boolean vorschau) {
        List<MobEffectInstance> l = new ArrayList<>(p.getActiveEffects());
        if (l.isEmpty() && vorschau) {
            l.add(new MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 1800, 1));
            l.add(new MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH, 900, 0));
        }
        l.sort(Comparator.comparingInt(MobEffectInstance::getDuration).reversed());
        return l;
    }

    private static String effektName(MobEffectInstance e) {
        String n = e.getEffect().value().getDisplayName().getString();
        int a = e.getAmplifier();
        return a > 0 ? n + " " + (a + 1) : n;
    }

    private static String zeit(int ticks) {
        int s = ticks / 20;
        return String.format("%d:%02d", s / 60, s % 60);
    }

    private static List<ItemStack> cooldowns(LocalPlayer p, boolean vorschau) {
        List<ItemStack> l = new ArrayList<>();
        List<net.minecraft.resources.Identifier> gruppen = new ArrayList<>();
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
            if (!s.isEmpty() && p.getCooldowns().isOnCooldown(s)) {
                var gruppe = p.getCooldowns().getCooldownGroup(s);
                if (!gruppen.contains(gruppe)) {
                    gruppen.add(gruppe);
                    l.add(s);
                }
            }
        }
        if (l.isEmpty() && vorschau) {
            l.add(new ItemStack(Items.ENDER_PEARL));
        }
        return l;
    }

    // ------------------------------------------------------------------ Overlays (fest)

    private static void overlays(GuiGraphics g, Minecraft mc) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        // Low-HP-Warnung
        Modul low = Visuals.modul("lowhp");
        float hp = mc.player.getHealth();
        if (low.an() && hp > 0 && hp <= low.zahl("schwelle") * 2) {
            float staerke = 1 - hp / (float) (low.zahl("schwelle") * 2 + 0.01);
            if (low.schalter("puls")) {
                staerke *= 0.65f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 180.0);
            }
            int a = (int) (Math.max(0.15f, staerke) * 150);
            int rot = a << 24 | 0xD0101A;
            int band = Math.max(20, w / 8);
            g.fillGradient(0, 0, w, band, rot, 0);
            g.fillGradient(0, h - band, w, h, 0, rot);
            for (int i = 0; i < band; i++) {
                int c = (int) (a * (1 - i / (float) band)) << 24 | 0xD0101A;
                g.fill(i, 0, i + 1, h, c);
                g.fill(w - i - 1, 0, w - i, h, c);
            }
        }
        // Hit-Marker
        Modul hm = Visuals.modul("hitmarker");
        float t = Kampf.hitMarker();
        if (hm.an() && t > 0 && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            int c = Visuals.alpha(Kampf.hitMarkerKrit() ? hm.farbe("krit") : hm.farbe("farbe"), t);
            int s = hm.ganz("groesse");
            int cx = w / 2;
            int cy = h / 2;
            for (int i = 2; i < 2 + s; i++) {
                g.fill(cx - i - 1, cy - i - 1, cx - i + 1, cy - i + 1, c);
                g.fill(cx + i - 1, cy - i - 1, cx + i + 1, cy - i + 1, c);
                g.fill(cx - i - 1, cy + i - 1, cx - i + 1, cy + i + 1, c);
                g.fill(cx + i - 1, cy + i - 1, cx + i + 1, cy + i + 1, c);
            }
        }
    }

    /** Eigenes Fadenkreuz. Liefert false, wenn das normale gezeichnet werden soll. */
    public static boolean fadenkreuz(GuiGraphics g) {
        Modul m = Visuals.modul("fadenkreuz");
        Minecraft mc = Minecraft.getInstance();
        if (!m.an() || mc.options.hideGui) {
            return false;
        }
        if (mc.options.getCameraType() != CameraType.FIRST_PERSON || mc.getDebugOverlay().showDebugScreen()) {
            return mc.getDebugOverlay().showDebugScreen() ? false : true;
        }
        int cx = g.guiWidth() / 2;
        int cy = g.guiHeight() / 2;
        int s = m.ganz("groesse");
        int luecke = m.ganz("luecke");
        int d = m.ganz("dicke");
        int c = m.farbe("farbe");
        int lo = d / 2;
        switch (m.auswahl("stil")) {
            case 1 -> rund(g, cx - d, cy - d, d * 2 + 1, d * 2 + 1, c);
            case 2, 3 -> {
                int r = s + luecke;
                for (int i = 0; i < 64; i++) {
                    double w = i * Math.PI * 2 / 64;
                    int x = cx + (int) Math.round(Math.cos(w) * r);
                    int y = cy + (int) Math.round(Math.sin(w) * r);
                    g.fill(x - lo, y - lo, x - lo + d, y - lo + d, c);
                }
                if (m.auswahl("stil") == 3) {
                    g.fill(cx - lo, cy - lo, cx - lo + d, cy - lo + d, c);
                }
            }
            case 4 -> {
                for (int i = 0; i < s; i++) {
                    g.fill(cx - i, cy + luecke + i, cx - i + d, cy + luecke + i + d, c);
                    g.fill(cx + i, cy + luecke + i, cx + i + d, cy + luecke + i + d, c);
                }
            }
            default -> {
                g.fill(cx - lo, cy - luecke - s, cx - lo + d, cy - luecke, c);
                g.fill(cx - lo, cy + luecke + 1, cx - lo + d, cy + luecke + 1 + s, c);
                g.fill(cx - luecke - s, cy - lo, cx - luecke, cy - lo + d, c);
                g.fill(cx + luecke + 1, cy - lo, cx + luecke + 1 + s, cy - lo + d, c);
            }
        }
        if (m.schalter("dynamisch")) {
            float st = mc.player == null ? 1 : mc.player.getAttackStrengthScale(0);
            if (st < 1) {
                int b = 16;
                g.fill(cx - b / 2, cy + 10, cx + b / 2, cy + 12, 0x80000000);
                g.fill(cx - b / 2, cy + 10, cx - b / 2 + Math.round(b * st), cy + 12, c);
            }
        }
        return true;
    }

    /** Moderne Hotbar. Liefert false, wenn die normale gezeichnet werden soll. */
    public static boolean hotbar(GuiGraphics g) {
        Modul m = Visuals.modul("hotbar");
        Minecraft mc = Minecraft.getInstance();
        if (!m.an() || mc.player == null || mc.player.isSpectator()) {
            return false;
        }
        Font f = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        int x0 = w / 2 - 91;
        int y0 = h - 22;
        boolean klar = m.auswahl("stil") == 1;
        rund(g, x0, y0, 182, 22, klar ? 0x40000000 : 0xC0101014);
        int sel = mc.player.getInventory().getSelectedSlot();
        int sx = x0 + 1 + sel * 20;
        rund(g, sx, y0 + 1, 20, 20, Visuals.alpha(Visuals.thema(0), 0.5f));
        g.fill(sx + 2, y0 + 20, sx + 18, y0 + 21, Visuals.thema(0));
        for (int i = 0; i < 9; i++) {
            ItemStack s = mc.player.getInventory().getItem(i);
            int x = x0 + 3 + i * 20;
            if (!s.isEmpty()) {
                g.renderItem(mc.player, s, x, y0 + 3, i + 1);
                g.renderItemDecorations(f, s, x, y0 + 3);
            }
            if (m.schalter("zahlen")) {
                g.pose().pushMatrix();
                g.pose().translate(x - 1, y0 + 1);
                g.pose().scale(0.5f, 0.5f);
                g.drawString(f, String.valueOf(i + 1), 0, 0, 0xB0FFFFFF, false);
                g.pose().popMatrix();
            }
        }
        ItemStack neben = mc.player.getOffhandItem();
        if (!neben.isEmpty()) {
            int x = x0 - 26;
            rund(g, x, y0, 22, 22, klar ? 0x40000000 : 0xC0101014);
            g.renderItem(mc.player, neben, x + 3, y0 + 3, 10);
            g.renderItemDecorations(f, neben, x + 3, y0 + 3);
        }
        return true;
    }

    /** Abgerundetes Rechteck (Ecken 2 px). */
    public static void rund(GuiGraphics g, int x, int y, int b, int h, int farbe) {
        if (b <= 0 || h <= 0) {
            return;
        }
        if (b < 4 || h < 4) {
            g.fill(x, y, x + b, y + h, farbe);
            return;
        }
        g.fill(x + 2, y, x + b - 2, y + h, farbe);
        g.fill(x, y + 2, x + 2, y + h - 2, farbe);
        g.fill(x + b - 2, y + 2, x + b, y + h - 2, farbe);
        g.fill(x + 1, y + 1, x + 2, y + 2, farbe);
        g.fill(x + b - 2, y + 1, x + b - 1, y + 2, farbe);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, farbe);
        g.fill(x + b - 2, y + h - 2, x + b - 1, y + h - 1, farbe);
    }
}
