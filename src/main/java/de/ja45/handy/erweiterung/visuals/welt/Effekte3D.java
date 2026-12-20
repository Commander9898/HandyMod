package de.ja45.handy.erweiterung.visuals.welt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.ja45.handy.erweiterung.visuals.Dummy;
import de.ja45.handy.erweiterung.visuals.Kampf;
import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.BlockOutlineRenderState;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

/**
 * Alle 3D-Effekte in der Welt. Alles wird mit Tiefentest gezeichnet – also nie durch Wände (kein ESP).
 */
public final class Effekte3D {
    private record Kreis(Vec3 pos, long start) {
    }

    private record Zahl(Vec3 pos, String text, int farbe, long start, double dx, double dz) {
    }

    private static final List<Kreis> KREISE = new ArrayList<>();
    private static final List<Zahl> ZAHLEN = new ArrayList<>();
    private static final Map<Integer, ArrayDeque<Vec3>> SPUREN = new HashMap<>();

    private Effekte3D() {
    }

    public static void sprung(Vec3 pos) {
        if (KREISE.size() < 40) {
            KREISE.add(new Kreis(pos.add(0, 0.02, 0), System.currentTimeMillis()));
        }
    }

    public static void schadenszahl(Vec3 pos, float betrag, boolean krit) {
        Modul m = Visuals.modul("schaden");
        String t = m.schalter("herzen") ? String.format(Locale.GERMAN, "%.1f❤", betrag / 2f)
                : String.format(Locale.GERMAN, "%.1f", betrag);
        if (t.startsWith("0,0")) {
            return;
        }
        double w = Math.random() * Math.PI * 2;
        if (ZAHLEN.size() < 30) {
            ZAHLEN.add(new Zahl(pos, krit ? t + "!" : t, krit ? m.farbe("krit") : m.farbe("farbe"), System.currentTimeMillis(),
                    Math.cos(w) * 0.3, Math.sin(w) * 0.3));
        }
    }

    /** Pro Spieltick: Spuren mitschreiben. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel welt = mc.level;
        if (welt == null || mc.player == null) {
            SPUREN.clear();
            return;
        }
        Modul t = Visuals.modul("trails");
        if (!t.an()) {
            SPUREN.clear();
            return;
        }
        int laenge = t.ganz("laenge");
        boolean freunde = t.schalter("freunde");
        for (Player p : welt.players()) {
            if (p != mc.player && !(freunde && Visuals.istFreund(p.getGameProfile().name()))) {
                continue;
            }
            ArrayDeque<Vec3> d = SPUREN.computeIfAbsent(p.getId(), k -> new ArrayDeque<>());
            Vec3 pos = p.position();
            if (d.isEmpty() || d.peekLast().distanceToSqr(pos) > 0.0004) {
                d.addLast(pos);
            } else {
                d.addLast(d.peekLast());
            }
            while (d.size() > laenge) {
                d.removeFirst();
            }
            if (t.auswahl("stil") == 2 && d.size() > 2) {
                welt.addParticle(new DustParticleOptions(t.farbe("farbe") & 0xFFFFFF, 0.9f), pos.x, pos.y + t.zahl("hoehe") * 0.5, pos.z,
                        0, 0, 0);
            }
        }
        SPUREN.keySet().removeIf(id -> welt.getEntity(id) == null);
    }

    // ------------------------------------------------------------------ Zeichnen

    public static void zeichnen(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        try {
            PoseStack ps = ctx.matrices();
            MultiBufferSource quellen = ctx.consumers();
            Camera kamera = mc.gameRenderer.getMainCamera();
            Vec3 cam = kamera.position();
            float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            ps.pushPose();
            Matrix4f m = ps.last().pose();
            VertexConsumer glanz = quellen.getBuffer(RenderTypes.lightning());
            kreise(glanz, m, cam);
            spuren(glanz, m, cam, pt, mc);
            ziel(glanz, m, cam, pt, kamera);
            freundZiele(glanz, m, cam, pt, mc);
            beenden(quellen, RenderTypes.lightning());
            VertexConsumer flaeche = quellen.getBuffer(RenderTypes.debugQuads());
            hueteZeichnen(flaeche, m, cam, pt, mc);
            beenden(quellen, RenderTypes.debugQuads());
            VertexConsumer linien = quellen.getBuffer(RenderTypes.lines());
            hitboxen(linien, ps, cam, pt, mc);
            flugbahn(linien, ps, cam, mc);
            beenden(quellen, RenderTypes.lines());
            zahlen(ps, quellen, cam, kamera, mc.font);
            ps.popPose();
        } catch (RuntimeException fehler) {
            // Ein Fehler in einem Effekt darf nie das Spiel stören.
            KREISE.clear();
            ZAHLEN.clear();
        }
    }

    private static void beenden(MultiBufferSource q, RenderType typ) {
        if (q instanceof MultiBufferSource.BufferSource bs) {
            bs.endBatch(typ);
        }
    }

    private static void punkt(VertexConsumer v, Matrix4f m, double x, double y, double z, int farbe) {
        v.addVertex(m, (float) x, (float) y, (float) z).setColor(farbe);
    }

    /** Viereck in beide Richtungen (die Glanz-Pipeline blendet Rückseiten aus). */
    private static void viereck(VertexConsumer v, Matrix4f m, double[] a, double[] b, double[] c, double[] d, int fa, int fb, int fc,
            int fd) {
        punkt(v, m, a[0], a[1], a[2], fa);
        punkt(v, m, b[0], b[1], b[2], fb);
        punkt(v, m, c[0], c[1], c[2], fc);
        punkt(v, m, d[0], d[1], d[2], fd);
        punkt(v, m, d[0], d[1], d[2], fd);
        punkt(v, m, c[0], c[1], c[2], fc);
        punkt(v, m, b[0], b[1], b[2], fb);
        punkt(v, m, a[0], a[1], a[2], fa);
    }

    /** Waagerechter Ring (innen..außen) um (x,y,z) relativ zur Kamera. */
    private static void ring(VertexConsumer v, Matrix4f m, double x, double y, double z, double innen, double aussen, int fi, int fa,
            int segmente) {
        for (int i = 0; i < segmente; i++) {
            double w1 = i * Math.PI * 2 / segmente;
            double w2 = (i + 1) * Math.PI * 2 / segmente;
            double c1 = Math.cos(w1);
            double s1 = Math.sin(w1);
            double c2 = Math.cos(w2);
            double s2 = Math.sin(w2);
            viereck(v, m, new double[] {x + c1 * innen, y, z + s1 * innen}, new double[] {x + c1 * aussen, y, z + s1 * aussen},
                    new double[] {x + c2 * aussen, y, z + s2 * aussen}, new double[] {x + c2 * innen, y, z + s2 * innen}, fi, fa, fa, fi);
        }
    }

    private static void kreise(VertexConsumer v, Matrix4f m, Vec3 cam) {
        Modul jc = Visuals.modul("jumpcircles");
        if (!jc.an()) {
            KREISE.clear();
            return;
        }
        long jetzt = System.currentTimeMillis();
        double dauer = jc.zahl("dauer") * 1000;
        double radius = jc.zahl("radius");
        float hell = jc.f("hell");
        int stil = jc.auswahl("stil");
        Iterator<Kreis> it = KREISE.iterator();
        while (it.hasNext()) {
            Kreis k = it.next();
            double t = (jetzt - k.start) / dauer;
            if (t >= 1) {
                it.remove();
                continue;
            }
            double e = 1 - Math.pow(1 - t, 3);
            float alpha = (float) (1 - t) * hell;
            int farbe = jc.farbe("farbe");
            int c = Visuals.alpha(farbe, alpha);
            int c0 = Visuals.alpha(farbe, 0);
            double r = radius * (0.25 + 0.75 * e);
            double x = k.pos.x - cam.x;
            double y = k.pos.y - cam.y;
            double z = k.pos.z - cam.z;
            switch (stil) {
                case 1 -> {
                    ring(v, m, x, y, z, r * 0.86, r, c0, c, 48);
                    ring(v, m, x, y + 0.001, z, r * 0.5, r * 0.6, c0, Visuals.alpha(Visuals.thema(0.5f), alpha), 48);
                }
                case 2 -> ring(v, m, x, y, z, 0.01, r, c0, c, 48);
                case 3 -> {
                    double breite = 0.08 + 0.25 * (1 - t);
                    ring(v, m, x, y, z, Math.max(0, r - breite), r, c0, c, 48);
                    ring(v, m, x, y + 0.001, z, r, r + breite * 0.4, c, c0, 48);
                }
                default -> ring(v, m, x, y, z, r * 0.8, r, c0, c, 48);
            }
        }
    }

    private static void spuren(VertexConsumer v, Matrix4f m, Vec3 cam, float pt, Minecraft mc) {
        Modul t = Visuals.modul("trails");
        if (!t.an() || t.auswahl("stil") == 2) {
            return;
        }
        double hoehe = t.zahl("hoehe");
        boolean linie = t.auswahl("stil") == 1;
        boolean ersteP = mc.options.getCameraType() == CameraType.FIRST_PERSON;
        for (Map.Entry<Integer, ArrayDeque<Vec3>> e : SPUREN.entrySet()) {
            Entity ent = mc.level.getEntity(e.getKey());
            if (ent == null) {
                continue;
            }
            List<Vec3> p = new ArrayList<>(e.getValue());
            p.add(ent.getPosition(pt));
            int n = p.size();
            for (int i = 0; i < n - 1; i++) {
                Vec3 a = p.get(i);
                Vec3 b = p.get(i + 1);
                if (a.distanceToSqr(b) < 1e-6) {
                    continue;
                }
                if (ent == mc.player && ersteP && b.distanceToSqr(cam.add(0, -1.6, 0)) < 0.8) {
                    continue;
                }
                float fa = (float) i / n;
                float fb = (float) (i + 1) / n;
                int ca = Visuals.alpha(Visuals.mischen(t.farbe("farbe"), Visuals.thema(fa), 0.4f), fa * 0.8f);
                int cb = Visuals.alpha(Visuals.mischen(t.farbe("farbe"), Visuals.thema(fb), 0.4f), fb * 0.8f);
                double y0 = linie ? hoehe * 0.5 - 0.03 : 0.05;
                double y1 = linie ? hoehe * 0.5 + 0.03 : hoehe;
                viereck(v, m, new double[] {a.x - cam.x, a.y + y0 - cam.y, a.z - cam.z},
                        new double[] {a.x - cam.x, a.y + y1 - cam.y, a.z - cam.z},
                        new double[] {b.x - cam.x, b.y + y1 - cam.y, b.z - cam.z},
                        new double[] {b.x - cam.x, b.y + y0 - cam.y, b.z - cam.z}, linie ? ca : Visuals.alpha(ca, 0.1f), ca, cb,
                        linie ? cb : Visuals.alpha(cb, 0.1f));
            }
        }
    }

    private static void ziel(VertexConsumer v, Matrix4f m, Vec3 cam, float pt, Camera kamera) {
        Modul tr = Visuals.modul("targetrender");
        Entity z = Kampf.ziel();
        if (!tr.an() || z == null || (z instanceof LivingEntity le && le.isDeadOrDying() && !Dummy.ist(z))) {
            return;
        }
        Vec3 pos = z.getPosition(pt).subtract(cam);
        double h = z.getBbHeight();
        double r = z.getBbWidth() * 0.8 * tr.zahl("groesse");
        double zeit = System.currentTimeMillis() / 1000.0 * tr.zahl("tempo");
        int farbe = tr.farbe("farbe");
        switch (tr.auswahl("stil")) {
            case 1 -> {
                for (int i = 0; i < 4; i++) {
                    double w = zeit * 2 + i * Math.PI / 2;
                    double y = pos.y + h * 0.55 + Math.sin(zeit * 3 + i) * h * 0.2;
                    kristall(v, m, pos.x + Math.cos(w) * r * 1.1, y, pos.z + Math.sin(w) * r * 1.1, 0.12 * tr.zahl("groesse"),
                            Visuals.alpha(i % 2 == 0 ? farbe : Visuals.thema(0.5f), 0.9f), zeit * 4 + i);
                }
            }
            case 2 -> {
                Vector3fc links = kamera.leftVector();
                Vector3fc oben = kamera.upVector();
                for (int s = 0; s < 3; s++) {
                    for (int k = 0; k < 10; k++) {
                        double w = zeit * 3 + s * Math.PI * 2 / 3 - k * 0.12;
                        double y = pos.y + h * 0.5 + Math.sin(zeit * 2 + s * 2 - k * 0.12) * h * 0.35;
                        double g = (0.14 - k * 0.011) * tr.zahl("groesse");
                        float a = 0.9f * (1 - k / 10f);
                        billboard(v, m, pos.x + Math.cos(w) * r, y, pos.z + Math.sin(w) * r, g, links, oben,
                                Visuals.alpha(Visuals.mischen(farbe, Visuals.thema(k / 10f), 0.3f), a));
                    }
                }
            }
            default -> {
                double y = pos.y + h * (0.5 + 0.48 * Math.sin(zeit * 2.5));
                int c = Visuals.alpha(farbe, 0.9f);
                int c0 = Visuals.alpha(farbe, 0);
                ring(v, m, pos.x, y, pos.z, r * 0.92, r, c, c, 40);
                // weicher Schweif nach unten bzw. oben (je nach Bewegungsrichtung)
                double richtung = Math.cos(zeit * 2.5) > 0 ? -1 : 1;
                for (int i = 0; i < 40; i++) {
                    double w1 = i * Math.PI * 2 / 40;
                    double w2 = (i + 1) * Math.PI * 2 / 40;
                    viereck(v, m, new double[] {pos.x + Math.cos(w1) * r, y, pos.z + Math.sin(w1) * r},
                            new double[] {pos.x + Math.cos(w1) * r, y + richtung * 0.35, pos.z + Math.sin(w1) * r},
                            new double[] {pos.x + Math.cos(w2) * r, y + richtung * 0.35, pos.z + Math.sin(w2) * r},
                            new double[] {pos.x + Math.cos(w2) * r, y, pos.z + Math.sin(w2) * r}, Visuals.alpha(farbe, 0.5f), c0, c0,
                            Visuals.alpha(farbe, 0.5f));
                }
            }
        }
    }

    private static void kristall(VertexConsumer v, Matrix4f m, double x, double y, double z, double g, int farbe, double dreh) {
        double[][] ring = new double[4][];
        for (int i = 0; i < 4; i++) {
            double w = dreh + i * Math.PI / 2;
            ring[i] = new double[] {x + Math.cos(w) * g, y, z + Math.sin(w) * g};
        }
        double[] oben = {x, y + g * 1.6, z};
        double[] unten = {x, y - g * 1.6, z};
        int hell = Visuals.mischen(farbe, 0xFFFFFFFF, 0.4f);
        for (int i = 0; i < 4; i++) {
            double[] a = ring[i];
            double[] b = ring[(i + 1) % 4];
            viereck(v, m, oben, oben, a, b, hell, hell, farbe, farbe);
            viereck(v, m, unten, unten, a, b, farbe, farbe, Visuals.alpha(farbe, 0.4f), Visuals.alpha(farbe, 0.4f));
        }
    }

    private static void billboard(VertexConsumer v, Matrix4f m, double x, double y, double z, double g, Vector3fc l, Vector3fc o, int farbe) {
        double lx = l.x() * g;
        double ly = l.y() * g;
        double lz = l.z() * g;
        double ox = o.x() * g;
        double oy = o.y() * g;
        double oz = o.z() * g;
        viereck(v, m, new double[] {x - lx - ox, y - ly - oy, z - lz - oz}, new double[] {x + lx - ox, y + ly - oy, z + lz - oz},
                new double[] {x + lx + ox, y + ly + oy, z + lz + oz}, new double[] {x - lx + ox, y - ly + oy, z - lz + oz}, farbe, farbe,
                farbe, farbe);
    }

    private static void freundZiele(VertexConsumer v, Matrix4f m, Vec3 cam, float pt, Minecraft mc) {
        Modul fz = Visuals.modul("freundziel");
        if (!fz.an()) {
            return;
        }
        int farbe = fz.farbe("farbe");
        long jetzt = System.currentTimeMillis();
        for (Map.Entry<Integer, Long> e : Kampf.freundZiele().entrySet()) {
            Entity z = mc.level.getEntity(e.getKey());
            if (z == null) {
                continue;
            }
            float a = Math.max(0, 1 - (jetzt - e.getValue()) / 4000f);
            Vec3 p = z.getPosition(pt).subtract(cam);
            double r = z.getBbWidth() * 0.5;
            double y = p.y + z.getBbHeight() + 0.35 + Math.sin(jetzt / 300.0) * 0.05;
            ring(v, m, p.x, y, p.z, r * 0.6, r, Visuals.alpha(farbe, a), Visuals.alpha(farbe, a), 24);
            ring(v, m, p.x, p.y + 0.03, p.z, r * 1.1, r * 1.3, Visuals.alpha(farbe, a * 0.8f), Visuals.alpha(farbe, 0), 32);
        }
    }

    private static void hueteZeichnen(VertexConsumer v, Matrix4f m, Vec3 cam, float pt, Minecraft mc) {
        Modul h = Visuals.modul("chinahat");
        if (!h.an()) {
            return;
        }
        boolean freunde = h.schalter("freunde");
        for (Player p : mc.level.players()) {
            boolean ich = p == mc.player;
            if (ich && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
                continue;
            }
            if (!ich && !(freunde && Visuals.istFreund(p.getGameProfile().name()))) {
                continue;
            }
            if (p.isInvisible()) {
                continue;
            }
            Vec3 pos = p.getPosition(pt).subtract(cam);
            double kopf = pos.y + p.getBbHeight() + 0.02;
            double r = h.zahl("groesse");
            double spitze = kopf + h.zahl("hoehe");
            double dreh = h.schalter("drehen") ? System.currentTimeMillis() / 1000.0 : Math.toRadians(-p.getYHeadRot());
            int innen = Visuals.alpha(h.farbe("farbe1"), 0.75f);
            int n = 40;
            for (int i = 0; i < n; i++) {
                double w1 = dreh + i * Math.PI * 2 / n;
                double w2 = dreh + (i + 1) * Math.PI * 2 / n;
                int aussen = Visuals.alpha(Visuals.mischen(h.farbe("farbe2"), Visuals.thema(i / (float) n), 0.3f), 0.55f);
                double[] s = {pos.x, spitze, pos.z};
                double[] a = {pos.x + Math.cos(w1) * r, kopf, pos.z + Math.sin(w1) * r};
                double[] b = {pos.x + Math.cos(w2) * r, kopf, pos.z + Math.sin(w2) * r};
                punkt(v, m, s[0], s[1], s[2], innen);
                punkt(v, m, s[0], s[1], s[2], innen);
                punkt(v, m, a[0], a[1], a[2], aussen);
                punkt(v, m, b[0], b[1], b[2], aussen);
            }
        }
    }

    private static void hitboxen(VertexConsumer v, PoseStack ps, Vec3 cam, float pt, Minecraft mc) {
        Modul h = Visuals.modul("hitboxen");
        if (!h.an()) {
            return;
        }
        double weite = h.zahl("reichweite");
        int farbe = h.farbe("farbe");
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
                continue;
            }
            if (!(e instanceof LivingEntity) || (h.schalter("nurspieler") && !(e instanceof Player)) || e.isInvisible()) {
                continue;
            }
            if (e.distanceToSqr(mc.player) > weite * weite) {
                continue;
            }
            Vec3 p = e.getPosition(pt);
            AABB box = e.getBoundingBox().move(p.subtract(e.position())).move(-cam.x, -cam.y, -cam.z);
            int c = Kampf.ziel() == e ? Visuals.thema(0) : Visuals.istFreundEntity(e) ? 0xFF30D158 : farbe;
            ShapeRenderer.renderShape(ps, v, Shapes.create(box), 0, 0, 0, c, 2f);
            if (h.schalter("blick")) {
                Vec3 auge = e.getEyePosition(pt).subtract(cam);
                Vec3 ende = auge.add(e.getViewVector(pt).scale(2));
                linie(v, ps, auge, ende, 0xFF0A84FF, 2f);
            }
        }
    }

    private static void linie(VertexConsumer v, PoseStack ps, Vec3 a, Vec3 b, int farbe, float breite) {
        Vec3 n = b.subtract(a).normalize();
        PoseStack.Pose pose = ps.last();
        v.addVertex(pose, (float) a.x, (float) a.y, (float) a.z).setColor(farbe).setNormal(pose, (float) n.x, (float) n.y, (float) n.z)
                .setLineWidth(breite);
        v.addVertex(pose, (float) b.x, (float) b.y, (float) b.z).setColor(farbe).setNormal(pose, (float) n.x, (float) n.y, (float) n.z)
                .setLineWidth(breite);
    }

    /** Flugbahn-Vorschau beim Halten einer Enderperle (nur wenn ausdrücklich eingeschaltet). */
    private static void flugbahn(VertexConsumer v, PoseStack ps, Vec3 cam, Minecraft mc) {
        Modul pm = Visuals.modul("perlen");
        LocalPlayer ich = mc.player;
        if (!pm.an() || !pm.schalter("flugbahn")
                || !(ich.getMainHandItem().is(Items.ENDER_PEARL) || ich.getOffhandItem().is(Items.ENDER_PEARL))) {
            return;
        }
        List<Vec3> bahn = Flugbahn.berechnen(ich, mc.level);
        int farbe = pm.farbe("farbe");
        for (int i = 0; i < bahn.size() - 1; i++) {
            linie(v, ps, bahn.get(i).subtract(cam), bahn.get(i + 1).subtract(cam), Visuals.alpha(farbe, 0.5f + 0.5f * i / bahn.size()), 2.5f);
        }
        if (!bahn.isEmpty()) {
            Vec3 e = bahn.get(bahn.size() - 1).subtract(cam);
            ShapeRenderer.renderShape(ps, v, Shapes.create(new AABB(e.x - 0.25, e.y, e.z - 0.25, e.x + 0.25, e.y + 0.05, e.z + 0.25)), 0, 0,
                    0, farbe, 2.5f);
        }
    }

    private static void zahlen(PoseStack ps, MultiBufferSource q, Vec3 cam, Camera kamera, Font font) {
        Modul m = Visuals.modul("schaden");
        if (!m.an()) {
            ZAHLEN.clear();
            return;
        }
        long jetzt = System.currentTimeMillis();
        double dauer = m.zahl("dauer") * 1000;
        float g = 0.025f * m.f("groesse");
        Iterator<Zahl> it = ZAHLEN.iterator();
        while (it.hasNext()) {
            Zahl z = it.next();
            double t = (jetzt - z.start) / dauer;
            if (t >= 1) {
                it.remove();
                continue;
            }
            double steigen = 0.6 * (1 - Math.pow(1 - t, 2));
            ps.pushPose();
            ps.translate(z.pos.x - cam.x + z.dx * t, z.pos.y - cam.y + steigen, z.pos.z - cam.z + z.dz * t);
            ps.mulPose(kamera.rotation());
            float s = g * (t < 0.15 ? (float) (0.6 + t / 0.15 * 0.6) : (float) (1.2 - Math.min(0.2, (t - 0.15))));
            ps.scale(s, -s, s);
            int alpha = (int) (255 * Math.min(1, (1 - t) * 3));
            int farbe = (Math.max(8, alpha) << 24) | (z.farbe & 0xFFFFFF);
            float x = -font.width(z.text) / 2f;
            font.drawInBatch(z.text, x, 0, farbe, true, ps.last().pose(), q, Font.DisplayMode.NORMAL, 0, 0xF000F0);
            ps.popPose();
        }
        if (q instanceof MultiBufferSource.BufferSource bs) {
            bs.endBatch();
        }
    }

    // ------------------------------------------------------------------ Blockrahmen

    /** Liefert false, wenn wir den Rahmen selbst gezeichnet haben (Vanilla-Rahmen aus). */
    public static boolean blockrahmen(WorldRenderContext ctx, BlockOutlineRenderState zustand) {
        Modul m = Visuals.modul("blockrahmen");
        if (!m.an()) {
            return true;
        }
        try {
            Minecraft mc = Minecraft.getInstance();
            Vec3 cam = mc.gameRenderer.getMainCamera().position();
            PoseStack ps = ctx.matrices();
            MultiBufferSource q = ctx.consumers();
            VoxelShape form = zustand.shape();
            double x = zustand.pos().getX() - cam.x;
            double y = zustand.pos().getY() - cam.y;
            double z = zustand.pos().getZ() - cam.z;
            int farbe = m.farbe("farbe");
            if (m.schalter("fuellung")) {
                VertexConsumer v = q.getBuffer(RenderTypes.debugQuads());
                Matrix4f mat = ps.last().pose();
                int c = Visuals.alpha(farbe, m.f("fuellalpha"));
                for (AABB b : form.toAabbs()) {
                    box(v, mat, b.move(x, y, z).inflate(0.002), c);
                }
                beenden(q, RenderTypes.debugQuads());
            }
            VertexConsumer l = q.getBuffer(RenderTypes.lines());
            ShapeRenderer.renderShape(ps, l, form, x, y, z, farbe, m.f("dicke"));
            beenden(q, RenderTypes.lines());
            return false;
        } catch (RuntimeException e) {
            return true;
        }
    }

    private static void box(VertexConsumer v, Matrix4f m, AABB b, int c) {
        float x0 = (float) b.minX;
        float y0 = (float) b.minY;
        float z0 = (float) b.minZ;
        float x1 = (float) b.maxX;
        float y1 = (float) b.maxY;
        float z1 = (float) b.maxZ;
        float[][] f = {
                {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0},
                {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
                {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1}};
        for (float[] s : f) {
            for (int i = 0; i < 12; i += 3) {
                v.addVertex(m, s[i], s[i + 1], s[i + 2]).setColor(c);
            }
        }
    }

    /** Für Tests. */
    public static int anzahlKreise() {
        return KREISE.size();
    }

    public static int anzahlZahlen() {
        return ZAHLEN.size();
    }

    public static int anzahlSpurpunkte() {
        int n = 0;
        for (ArrayDeque<Vec3> d : SPUREN.values()) {
            n += d.size();
        }
        return n;
    }

    static boolean getroffen(HitResult r) {
        return r instanceof BlockHitResult b && r.getType() != HitResult.Type.MISS && b.getBlockPos() != null;
    }

    static ClipContext clip(Vec3 a, Vec3 b, Entity e) {
        return new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e);
    }
}
