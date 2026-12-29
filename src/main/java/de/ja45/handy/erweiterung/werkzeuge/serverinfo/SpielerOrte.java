package de.ja45.handy.erweiterung.werkzeuge.serverinfo;

import de.ja45.handy.erweiterung.messenger.Freund;
import de.ja45.handy.erweiterung.messenger.Relay;
import de.ja45.handy.erweiterung.mixin.OrtungBlockZugriff;
import de.ja45.handy.erweiterung.mixin.OrtungChunkZugriff;
import de.ja45.handy.erweiterung.mixin.OrtungRichtungZugriff;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.waypoints.TrackedWaypoint;

/**
 * Wo die Spieler auf dem Server sind. Genommen wird nur, was der Server deinem Spiel ohnehin schickt: die Spieler in deiner Nähe und
 * die Ortungsleiste (über der Hotbar), dazu Freunde, die ihren Standort im Messenger teilen. Mehr kann kein Client wissen.
 */
public final class SpielerOrte {
    private final Map<UUID, SpielerOrt> leiste = new HashMap<>();
    private final Map<UUID, SpielerOrt> geteiltNachUuid = new HashMap<>();
    private final Map<String, SpielerOrt> geteiltNachName = new HashMap<>();
    private final Minecraft mc;
    private final String dim;

    private SpielerOrte(Minecraft mc) {
        this.mc = mc;
        dim = dimension(mc);
    }

    /** Aktueller Stand für alle Spieler. Einmal je Bild holen, dann {@link #von} für jeden Eintrag. */
    public static SpielerOrte jetzt() {
        Minecraft mc = Minecraft.getInstance();
        SpielerOrte o = new SpielerOrte(mc);
        if (mc.level == null || mc.player == null || mc.getConnection() == null) {
            return o;
        }
        mc.getConnection().getWaypointManager().forEachWaypoint(mc.player, w -> w.id().left().ifPresent(id -> {
            SpielerOrt ort = o.ausLeiste(w);
            if (ort != null) {
                o.leiste.put(id, ort);
            }
        }));
        if (Relay.angemeldet()) {
            String welt = Relay.welt();
            for (Freund f : Relay.freunde()) {
                Freund.Standort st = f.standort();
                if (f.online() && st != null && st.dim() != null && SpielerOrt.gleicherServer(welt, st.welt())) {
                    SpielerOrt ort = SpielerOrt.genau(st.x(), st.y(), st.z(), st.dim());
                    o.geteiltNachUuid.put(f.uuid(), ort);
                    o.geteiltNachName.put(f.name().toLowerCase(java.util.Locale.ROOT), ort);
                }
            }
        }
        return o;
    }

    /** Deine eigene Dimension, z. B. {@code minecraft:overworld}. */
    public static String dimension(Minecraft mc) {
        return mc.level == null ? "" : mc.level.dimension().identifier().toString();
    }

    private SpielerOrt ausLeiste(TrackedWaypoint w) {
        if (w instanceof OrtungBlockZugriff b) {
            Vec3i v = b.handyErweiterung$block();
            return SpielerOrt.genau(v.getX(), v.getY(), v.getZ(), dim);
        }
        if (w instanceof OrtungChunkZugriff c) {
            ChunkPos p = c.handyErweiterung$chunk();
            return SpielerOrt.chunk(p.x, p.z, dim);
        }
        if (w instanceof OrtungRichtungZugriff r) {
            return SpielerOrt.richtung((float) Math.toDegrees(r.handyErweiterung$winkel()), dim);
        }
        return null;
    }

    /** Das Genaueste zuerst: gesehen, geteilt, Ortungsleiste. */
    public SpielerOrt von(SpielerListe.Spieler s) {
        if (mc.level == null) {
            return SpielerOrt.UNBEKANNT;
        }
        Player p = s.ich() ? mc.player : mc.level.getPlayerByUUID(s.uuid());
        if (p != null) {
            return SpielerOrt.genau(p.getX(), p.getY(), p.getZ(), dim);
        }
        SpielerOrt l = leiste.get(s.uuid());
        if (l != null && l.art() == SpielerOrt.Art.GENAU) {
            return l;
        }
        SpielerOrt g = geteiltNachUuid.get(s.uuid());
        if (g == null) {
            g = geteiltNachName.get(s.name().toLowerCase(java.util.Locale.ROOT)); // Server ohne Mojang-Anmeldung vergeben eigene Nummern
        }
        return g != null ? g : l != null ? l : SpielerOrt.UNBEKANNT;
    }
}
