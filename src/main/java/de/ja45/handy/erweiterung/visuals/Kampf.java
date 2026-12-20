package de.ja45.handy.erweiterung.visuals;

import de.ja45.handy.erweiterung.visuals.welt.Effekte3D;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.phys.Vec3;
import it.unimi.dsi.fastutil.ints.IntList;

/**
 * Kampf-Erkennung (rein lokal): wen du triffst, Krits, Combo, Kills, Schadenszahlen, Totems, Sprünge.
 * Daraus entstehen Treffer-Partikel, Sounds, Hit-Marker, Kill-Effekte und die Statistik.
 */
public final class Kampf {
    private static final RandomSource ZUFALL = RandomSource.create();

    private static Entity ziel;
    private static long zielZeit;
    private static boolean zielGezaehlt;
    private static int combo;
    private static long letzterTreffer;
    private static long hitMarkerZeit;
    private static boolean hitMarkerKrit;
    private static int eigeneHurtAlt;
    private static boolean warAmBoden = true;
    private static final Map<Integer, Float> LEBEN = new HashMap<>();
    private static final Map<Integer, Boolean> BODEN = new HashMap<>();
    private static final Map<String, Integer> TOTEMS = new HashMap<>();
    /** Wen deine Freunde zuletzt angegriffen haben: Entity-ID → Zeit. */
    private static final Map<Integer, Long> FREUND_ZIELE = new HashMap<>();
    private static final Map<Integer, Integer> SCHWUNG_ALT = new HashMap<>();
    private static ClientLevel letzteWelt;
    private static int donnerStoppen;

    private Kampf() {
    }

    // ------------------------------------------------------------------ Abfragen für HUD und Welt

    public static Entity ziel() {
        if (ziel == null || ziel.isRemoved() || System.currentTimeMillis() - zielZeit > 6000) {
            return null;
        }
        return ziel;
    }

    public static int combo() {
        return System.currentTimeMillis() - letzterTreffer > 2500 ? 0 : combo;
    }

    public static float hitMarker() {
        long seit = System.currentTimeMillis() - hitMarkerZeit;
        return seit > 300 ? 0 : 1f - seit / 300f;
    }

    public static boolean hitMarkerKrit() {
        return hitMarkerKrit;
    }

    public static int totems(String name) {
        return TOTEMS.getOrDefault(name, 0);
    }

    public static Map<Integer, Long> freundZiele() {
        return FREUND_ZIELE;
    }

    // ------------------------------------------------------------------ Ereignisse

    /** Von MultiPlayerGameMode.attack (vor dem Senden). Liefert true, wenn der Angriff lokal bleiben soll (Dummy). */
    public static boolean angriff(Player spieler, Entity e) {
        boolean dummy = Dummy.ist(e);
        if (e instanceof Player p && Visuals.istFreund(p.getGameProfile().name())) {
            return false;
        }
        boolean krit = istKrit(spieler, e);
        long jetzt = System.currentTimeMillis();
        if (ziel != e) {
            zielGezaehlt = false;
        }
        ziel = e;
        zielZeit = jetzt;
        combo = jetzt - letzterTreffer < 2500 ? combo + 1 : 1;
        letzterTreffer = jetzt;
        Visuals.Statistik s = Visuals.daten().statistik;
        s.treffer++;
        if (krit) {
            s.krits++;
        }
        s.maxCombo = Math.max(s.maxCombo, combo);
        Visuals.spaeterSpeichern();
        hitMarkerZeit = jetzt;
        hitMarkerKrit = krit;
        trefferPartikel(e, krit);
        trefferSound(krit);
        if (dummy) {
            Dummy.getroffen(krit, spieler);
            return true;
        }
        return false;
    }

    /** Vanilla-Krit-Regeln (wie Player.attack), clientseitig vorhergesagt. */
    public static boolean istKrit(Player p, Entity e) {
        return p.getAttackStrengthScale(0.5f) > 0.9f && p.fallDistance > 0 && !p.onGround() && !p.onClimbable() && !p.isInWater()
                && !p.hasEffect(MobEffects.BLINDNESS) && !p.isPassenger() && e instanceof LivingEntity && !p.isSprinting();
    }

    /** Entity-Ereignis 35 = Totem verbraucht. */
    public static void totem(Entity e) {
        if (!(e instanceof Player p)) {
            return;
        }
        String name = p.getGameProfile().name();
        int n = TOTEMS.merge(name, 1, Integer::sum);
        Visuals.daten().statistik.totems++;
        Visuals.spaeterSpeichern();
        Modul m = Visuals.modul("totem");
        if (!m.an()) {
            return;
        }
        if (m.schalter("effekt")) {
            ring(e.position().add(0, 1, 0), Visuals.thema(0), 24, 0.9);
        }
        if (m.schalter("chat")) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal("§d[Visuals] §f" + name + " §7hat ein Totem verbraucht (§f" + n + "×§7)"),
                        false);
            }
        }
    }

    // ------------------------------------------------------------------ Tick

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer ich = mc.player;
        ClientLevel welt = mc.level;
        if (ich == null || welt == null) {
            return;
        }
        if (welt != letzteWelt) {
            letzteWelt = welt;
            LEBEN.clear();
            BODEN.clear();
            TOTEMS.clear();
            FREUND_ZIELE.clear();
            SCHWUNG_ALT.clear();
            ziel = null;
            combo = 0;
            Dummy.weltGewechselt();
        }
        Dummy.tick();
        if (donnerStoppen > 0 && --donnerStoppen <= 1) {
            mc.getSoundManager().stop(SoundEvents.LIGHTNING_BOLT_THUNDER.location(), null);
            mc.getSoundManager().stop(SoundEvents.LIGHTNING_BOLT_IMPACT.location(), null);
        }
        // selbst getroffen → Combo weg
        if (ich.hurtTime > eigeneHurtAlt && ich.hurtTime >= 9) {
            combo = 0;
        }
        eigeneHurtAlt = ich.hurtTime;
        // Totem: Zähler zurück, wenn ein Spieler stirbt
        long jetzt = System.currentTimeMillis();
        FREUND_ZIELE.values().removeIf(t -> jetzt - t > 4000);

        // Sprünge
        boolean amBoden = ich.onGround();
        if (warAmBoden && !amBoden && ich.getDeltaMovement().y > 0.2) {
            Visuals.daten().statistik.spruenge++;
            Visuals.spaeterSpeichern();
            if (Visuals.an("jumpcircles")) {
                Effekte3D.sprung(ich.position());
            }
        }
        warAmBoden = amBoden;

        Modul jc = Visuals.modul("jumpcircles");
        boolean andereSpruenge = jc.an() && jc.schalter("alle");
        Modul schaden = Visuals.modul("schaden");
        Entity z = ziel();
        for (Entity e : welt.entitiesForRendering()) {
            if (e == ich || e.distanceToSqr(ich) > 48 * 48) {
                continue;
            }
            if (e instanceof LivingEntity le) {
                float hp = le.getHealth();
                Float alt = LEBEN.put(e.getId(), hp);
                if (alt != null && hp < alt - 0.01f && schaden.an() && (e == z || Dummy.ist(e))) {
                    Effekte3D.schadenszahl(e.position().add(0, e.getBbHeight() + 0.2, 0), alt - hp, hitMarkerKrit && jetzt - hitMarkerZeit < 600);
                    Visuals.daten().statistik.schadenGesamt += alt - hp;
                }
            }
            if (e instanceof Player p) {
                boolean boden = p.onGround();
                Boolean b = BODEN.put(e.getId(), boden);
                if (andereSpruenge && b != null && b && !boden && p.getDeltaMovement().y > 0.2) {
                    Effekte3D.sprung(p.position());
                }
                // Freunde-Ziel: Freund schwingt und in seiner Nähe wird gerade jemand getroffen
                if (Visuals.an("freundziel") && Visuals.istFreund(p.getGameProfile().name())) {
                    int schwung = p.swingTime;
                    Integer sa = SCHWUNG_ALT.put(e.getId(), schwung);
                    if (sa != null && p.swinging && schwung <= 1) {
                        LivingEntity getroffen = wahrscheinlichesZiel(welt, p);
                        if (getroffen != null) {
                            FREUND_ZIELE.put(getroffen.getId(), jetzt);
                        }
                    }
                }
            }
            if (e instanceof ThrownEnderpearl perle) {
                Modul pm = Visuals.modul("perlen");
                if (pm.an() && pm.schalter("spur")) {
                    welt.addParticle(new DustParticleOptions(pm.farbe("farbe") & 0xFFFFFF, 1.1f), perle.getX(), perle.getY(), perle.getZ(),
                            0, 0, 0);
                }
            }
        }
        LEBEN.keySet().removeIf(id -> welt.getEntity(id) == null);

        // Kill erkennen
        if (z instanceof LivingEntity le && !zielGezaehlt && le.isDeadOrDying() && jetzt - zielZeit < 3000) {
            zielGezaehlt = true;
            Visuals.daten().statistik.kills++;
            Visuals.spaeterSpeichern();
            if (le instanceof Player p) {
                TOTEMS.remove(p.getGameProfile().name());
            }
            if (Visuals.an("killeffekt")) {
                killEffekt(welt, le);
            }
        }
        ambient(welt, ich);
    }

    /** Wen ein Freund vermutlich gerade trifft: lebendes Wesen vor ihm (≤ 4 Blöcke), das gerade Schaden bekommt. */
    private static LivingEntity wahrscheinlichesZiel(ClientLevel welt, Player freund) {
        Vec3 auge = freund.getEyePosition();
        Vec3 blick = freund.getLookAngle();
        LivingEntity bester = null;
        double besterWinkel = 0.8;
        for (Entity e : welt.entitiesForRendering()) {
            if (!(e instanceof LivingEntity le) || e == freund || e.distanceToSqr(freund) > 20) {
                continue;
            }
            Vec3 zu = e.getBoundingBox().getCenter().subtract(auge).normalize();
            double w = zu.dot(blick);
            if (w > besterWinkel && le.hurtTime > 0) {
                besterWinkel = w;
                bester = le;
            }
        }
        return bester;
    }

    // ------------------------------------------------------------------ Effekte

    private static void trefferPartikel(Entity e, boolean krit) {
        Modul m = Visuals.modul("hitpartikel");
        if (!m.an() || (m.schalter("nurkrit") && !krit)) {
            return;
        }
        ClientLevel welt = Minecraft.getInstance().level;
        if (welt == null) {
            return;
        }
        int n = m.ganz("anzahl") * (krit ? 2 : 1);
        float groesse = m.f("groesse");
        int farbe = m.farbe("farbe");
        Vec3 mitte = e.getBoundingBox().getCenter();
        double breite = e.getBbWidth() * 0.6;
        for (int i = 0; i < n; i++) {
            ParticleOptions p = switch (m.auswahl("art")) {
                case 0 -> ParticleTypes.CRIT;
                case 1 -> ParticleTypes.HEART;
                case 2 -> ParticleTypes.ELECTRIC_SPARK;
                case 4 -> ParticleTypes.SMALL_FLAME;
                case 5 -> ParticleTypes.SOUL;
                default -> new DustParticleOptions(Visuals.mischen(farbe, Visuals.thema(i / (float) n), 0.3f) & 0xFFFFFF, groesse);
            };
            double x = mitte.x + (ZUFALL.nextDouble() - 0.5) * breite * 2;
            double y = mitte.y + (ZUFALL.nextDouble() - 0.5) * e.getBbHeight();
            double z = mitte.z + (ZUFALL.nextDouble() - 0.5) * breite * 2;
            double v = 0.15 * groesse;
            welt.addParticle(p, x, y, z, (ZUFALL.nextDouble() - 0.5) * v, ZUFALL.nextDouble() * v, (ZUFALL.nextDouble() - 0.5) * v);
        }
    }

    public static SoundEvent ton(int art) {
        return switch (art) {
            case 1 -> SoundEvents.NOTE_BLOCK_BELL.value();
            case 2 -> SoundEvents.NOTE_BLOCK_BASS.value();
            case 3 -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case 4 -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case 5 -> SoundEvents.FIREWORK_ROCKET_BLAST;
            default -> SoundEvents.NOTE_BLOCK_PLING.value();
        };
    }

    private static void trefferSound(boolean krit) {
        Minecraft mc = Minecraft.getInstance();
        Modul t = Visuals.modul("treffersound");
        if (t.an()) {
            float pitch = t.schalter("zufall") ? 0.8f + ZUFALL.nextFloat() * 0.5f : 1f;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ton(t.auswahl("art")), pitch, t.f("laut")));
        }
        Modul k = Visuals.modul("kritsound");
        if (krit && k.an()) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ton(k.auswahl("art")), 1.4f, k.f("laut")));
        }
    }

    public static void killEffekt(ClientLevel welt, LivingEntity tot) {
        Modul m = Visuals.modul("killeffekt");
        Vec3 pos = tot.position();
        Minecraft mc = Minecraft.getInstance();
        switch (m.auswahl("art")) {
            case 0 -> {
                LightningBolt blitz = EntityType.LIGHTNING_BOLT.create(welt, EntitySpawnReason.TRIGGERED);
                if (blitz != null) {
                    blitz.setId(-100000 - ZUFALL.nextInt(1_000_000));
                    blitz.snapTo(pos.x, pos.y, pos.z);
                    blitz.setVisualOnly(true);
                    welt.addEntity(blitz);
                }
                if (!m.schalter("ton")) {
                    // Der Blitz spielt seinen Donner selbst (nach 1–2 Ticks) – mit „Ton aus“ stoppen wir ihn danach.
                    donnerStoppen = 4;
                }
            }
            case 1 -> {
                for (int i = 0; i < 60; i++) {
                    int c = java.awt.Color.HSBtoRGB(ZUFALL.nextFloat(), 0.8f, 1f) & 0xFFFFFF;
                    welt.addParticle(new DustParticleOptions(c, 1.3f), pos.x, pos.y + 1, pos.z, (ZUFALL.nextDouble() - 0.5) * 0.6,
                            ZUFALL.nextDouble() * 0.6, (ZUFALL.nextDouble() - 0.5) * 0.6);
                }
                if (m.schalter("ton")) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.2f, 0.7f));
                }
            }
            case 2 -> {
                for (int i = 0; i < 30; i++) {
                    welt.addParticle(i % 2 == 0 ? ParticleTypes.SOUL : ParticleTypes.SCULK_SOUL, pos.x + (ZUFALL.nextDouble() - 0.5),
                            pos.y + ZUFALL.nextDouble() * 2, pos.z + (ZUFALL.nextDouble() - 0.5), 0, 0.05 + ZUFALL.nextDouble() * 0.08, 0);
                }
                if (m.schalter("ton")) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.SOUL_ESCAPE.value(), 1f, 1f));
                }
            }
            default -> {
                int a = Visuals.thema(0) & 0xFFFFFF;
                int b = Visuals.thema(0.5f) & 0xFFFFFF;
                welt.createFireworks(pos.x, pos.y + 1.5, pos.z, 0, 0, 0,
                        List.of(new FireworkExplosion(FireworkExplosion.Shape.LARGE_BALL, IntList.of(a, b), IntList.of(0xFFFFFF), true, true)));
            }
        }
    }

    private static void ring(Vec3 mitte, int farbe, int n, double radius) {
        ClientLevel welt = Minecraft.getInstance().level;
        if (welt == null) {
            return;
        }
        for (int i = 0; i < n; i++) {
            double w = i * Math.PI * 2 / n;
            welt.addParticle(new DustParticleOptions(farbe & 0xFFFFFF, 1.2f), mitte.x + Math.cos(w) * radius, mitte.y,
                    mitte.z + Math.sin(w) * radius, Math.cos(w) * 0.05, 0.02, Math.sin(w) * 0.05);
        }
    }

    private static int ambientTakt;

    private static void ambient(ClientLevel welt, LocalPlayer ich) {
        Modul m = Visuals.modul("ambient");
        if (!m.an() || ++ambientTakt % 2 != 0) {
            return;
        }
        int menge = m.ganz("menge");
        double r = m.zahl("radius");
        for (int i = 0; i < menge; i++) {
            if (ZUFALL.nextInt(4) != 0) {
                continue;
            }
            double x = ich.getX() + (ZUFALL.nextDouble() - 0.5) * 2 * r;
            double y = ich.getY() + ZUFALL.nextDouble() * 3;
            double z = ich.getZ() + (ZUFALL.nextDouble() - 0.5) * 2 * r;
            ParticleOptions p = switch (m.auswahl("art")) {
                case 0 -> ParticleTypes.FIREFLY;
                case 1 -> ParticleTypes.SNOWFLAKE;
                case 2 -> ParticleTypes.END_ROD;
                case 3 -> ParticleTypes.SOUL_FIRE_FLAME;
                default -> new DustParticleOptions(m.farbe("farbe") & 0xFFFFFF, 0.8f);
            };
            welt.addParticle(p, x, y, z, 0, m.auswahl("art") == 1 ? -0.03 : 0.005, 0);
        }
    }

    /** Für Tests: Zähler zurück. */
    public static void testZuruecksetzen() {
        ziel = null;
        combo = 0;
        letzterTreffer = 0;
        hitMarkerZeit = 0;
        Iterator<Integer> it = LEBEN.keySet().iterator();
        while (it.hasNext()) {
            it.next();
            it.remove();
        }
    }
}
