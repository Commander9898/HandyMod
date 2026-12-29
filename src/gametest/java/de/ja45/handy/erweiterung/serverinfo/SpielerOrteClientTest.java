package de.ja45.handy.erweiterung.serverinfo;

import com.mojang.authlib.GameProfile;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.werkzeuge.serverinfo.ServerInfoSeite;
import de.ja45.handy.erweiterung.werkzeuge.serverinfo.SpielerListe;
import de.ja45.handy.erweiterung.werkzeuge.serverinfo.SpielerOrt;
import de.ja45.handy.erweiterung.werkzeuge.serverinfo.SpielerOrte;
import de.ja45.handy.mod.HandyMod;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.Vec3i;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.Level;
import net.minecraft.world.waypoints.TrackedWaypoint;
import net.minecraft.world.waypoints.Waypoint;

/**
 * Koordinaten der Spieler in der Server-Info. Die anderen Spieler sind echte Spieler auf dem Server der Testwelt: Was dein Spiel über
 * sie erfährt, entscheidet derselbe Code wie auf jedem anderen Server.
 */
public final class SpielerOrteClientTest {
    private final ClientGameTestContext ctx;
    private final BiConsumer<String, Boolean> pruefen;
    private final Consumer<String> info;
    private final List<ServerPlayer> gaeste = new ArrayList<>();

    public SpielerOrteClientTest(ClientGameTestContext ctx, BiConsumer<String, Boolean> pruefen, Consumer<String> info) {
        this.ctx = ctx;
        this.pruefen = pruefen;
        this.info = info;
    }

    public void test(TestSingleplayerContext welt) {
        double[] ich = ctx.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ()});
        String dim = ctx.computeOnClient(SpielerOrte::dimension);
        // Sichtweite im Test: 2 Chunks. Spieler sieht man bis 32 Blöcke, den Block meldet der Server aber im ganzen zweiten Chunk.
        double emilX = (Math.floorDiv((int) Math.floor(ich[0]), 16) + 2) * 16 + 15.5;
        try {
            welt.getServer().runOnServer(s -> {
                gast(s, s.overworld(), "Anna", ich[0] + 15, ich[1], ich[2] - 15);
                gast(s, s.overworld(), "Bruno", ich[0] - 300, ich[1], ich[2]);
                gast(s, s.overworld(), "Carla", ich[0], ich[1], ich[2] + 900);
                gast(s, s.getLevel(Level.NETHER), "Dario", 40, 80, 40);
                gast(s, s.overworld(), "Emil", emilX, ich[1], ich[2] + 16);
            });
            // Der Server muss erst die Gebiete um die Spieler laden, vorher meldet er sie nicht
            warteAuf("Anna", SpielerOrt.Art.GENAU);
            warteAuf("Bruno", SpielerOrt.Art.UNGEFAEHR);
            warteAuf("Carla", SpielerOrt.Art.RICHTUNG);
            warteAuf("Emil", SpielerOrt.Art.GENAU);
            info.accept("Server-Info: Server meldet " + welt.getServer().computeOnServer(s -> s.overworld().getWaypointManager().transmitters().size()
                    + " Spieler, Positionen " + gaeste.stream().map(g -> g.getScoreboardName() + "@" + g.blockPosition().toShortString()).toList()));
            for (String n : List.of("Anna", "Bruno", "Carla", "Dario", "Emil", "Tester")) {
                info.accept("Server-Info: " + n + " = " + zeile(n));
            }
            SpielerOrt anna = ort("Anna");
            ok("Spieler in der Nähe: genaue Koordinaten", anna.art() == SpielerOrt.Art.GENAU && nah(anna.x(), ich[0] + 15) && nah(anna.z(), ich[2] - 15)
                    && nah(anna.y(), ich[1]));
            ok("… 21 m im Nordosten", zeile("Anna").endsWith("| 21 m NO"));
            SpielerOrt emil = ort("Emil");
            boolean gesehen = ctx.computeOnClient(mc -> mc.level.getPlayerByUUID(gaeste.get(4).getUUID()) != null);
            ok("Nicht mehr zu sehen, aber vom Server auf den Block genau gemeldet", !gesehen && emil.art() == SpielerOrt.Art.GENAU
                    && Math.abs(emil.x() - emilX) <= 1 && Math.abs(emil.z() - ich[2] - 16) <= 1 && Math.abs(emil.y() - ich[1]) <= 1);
            double weit = Math.hypot(emilX - ich[0], 16);
            ok("… mit richtiger Entfernung", Math.abs(emil.von(ich[0], ich[2], dim).meter() - weit) <= 1.5);
            SpielerOrt bruno = ort("Bruno");
            ok("300 Blöcke weg: ungefähr, höchstens einen halben Chunk daneben", bruno.art() == SpielerOrt.Art.UNGEFAEHR
                    && Math.abs(bruno.x() - (ich[0] - 300)) <= 8.01 && Math.abs(bruno.z() - ich[2]) <= 8.01);
            ok("… rund 300 m im Westen", zeile("Bruno").matches("≈ .*, \\?, .* \\| ≈ (29\\d|30\\d) m W"));
            ok("900 Blöcke weg: nur die Richtung", zeile("Carla").equals("Weit weg | S"));
            ok("Andere Dimension: unbekannt", ort("Dario").art() == SpielerOrt.Art.UNBEKANNT);
            ok("Du selbst: genau", ort("Tester").art() == SpielerOrt.Art.GENAU && nah(ort("Tester").x(), ich[0]) && nah(ort("Tester").z(), ich[2]));

            // Einer bewegt sich: aus „nur Richtung“ wird „genau“, ohne dass man etwas tun muss
            welt.getServer().runOnServer(s -> gaeste.get(2).teleportTo(ich[0], ich[1], ich[2] + 12));
            warteAuf("Carla", SpielerOrt.Art.GENAU);
            ctx.waitTicks(20);
            ok("Kommt jemand näher, werden seine Koordinaten genau (" + zeile("Carla") + ")", zeile("Carla").endsWith("12 m S"));
            // … und wieder weg
            welt.getServer().runOnServer(s -> gaeste.get(2).teleportTo(ich[0] + 900, ich[1], ich[2]));
            warteAuf("Carla", SpielerOrt.Art.RICHTUNG);
            ok("Geht er wieder, bleibt nur die Richtung (" + zeile("Carla") + ")", zeile("Carla").equals("Weit weg | O"));

            bilder();

            // Blockgenaue Ortung ohne sichtbaren Spieler
            UUID dario = gaeste.get(3).getUUID();
            ctx.runOnClient(mc -> mc.getConnection().getWaypointManager().trackWaypoint(TrackedWaypoint.setPosition(dario, new Waypoint.Icon(),
                    new Vec3i(-1234567, 200, 7654321))));
            ctx.waitTicks(5);
            ok("Ortung auf den Block genau (" + zeile("Dario") + ")", zeile("Dario").startsWith("-1234567, 200, 7654321 | "));
            ctx.takeScreenshot("serverinfo_orte_03_riesige_zahlen");
            modelle();
            ctx.runOnClient(mc -> mc.getConnection().getWaypointManager().untrackWaypoint(TrackedWaypoint.empty(dario)));
            // Volle Liste mit Suchfeld
            welt.getServer().runOnServer(s -> {
                for (int i = 1; i <= 8; i++) {
                    gast(s, s.overworld(), "Mitspieler_Nr_" + i, ich[0] - 3 - i, ich[1], ich[2] + 4);
                }
            });
            warteAuf("Mitspieler_Nr_8", SpielerOrt.Art.GENAU);
            ctx.waitTicks(5);
            ctx.takeScreenshot("serverinfo_orte_04_volle_liste");
        } finally {
            welt.getServer().runOnServer(s -> gaeste.forEach(g -> s.getPlayerList().remove(g)));
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
            ctx.waitTicks(10);
        }
        ok("Wer geht, verschwindet aus der Liste", ctx.computeOnClient(mc -> SpielerListe.holen().size()) == 1);
        ok("Dimension erkannt (" + dim + ")", dim.equals("minecraft:overworld"));
    }

    private void bilder() {
        ServerInfoSeite seite = new ServerInfoSeite();
        ctx.runOnClient(mc -> {
            var a = HandyMod.anzeige();
            if (!a.offen()) {
                a.umschalten();
            }
            HandyIntegration.oeffnen(seite);
            seite.listeOeffnen(true);
        });
        ctx.waitTicks(20);
        ctx.runOnClient(mc -> seite.rad(-6, HandyMod.anzeige()));
        ctx.waitTicks(15);
        ctx.takeScreenshot("serverinfo_orte_01_liste");
        ctx.runOnClient(mc -> mc.player.setYRot(90)); // nach Westen: Bruno liegt jetzt geradeaus, sein Pfeil zeigt nach oben
        ctx.waitTicks(10);
        ctx.takeScreenshot("serverinfo_orte_02_nach_westen");
    }

    /** Drei Zeilen je Spieler auf jedem Modell, dazu die kleinste und die größte Anzeige. */
    private void modelle() {
        var e = HandyMod.einstellungen();
        String modell = e.modell;
        float groesse = e.groesse;
        for (String m : de.ja45.handy.mod.ui.Gehaeuse.MODELLE) {
            ctx.runOnClient(mc -> e.modell = m);
            ctx.waitTicks(8);
            ctx.takeScreenshot("serverinfo_orte_modell_" + m);
        }
        ctx.runOnClient(mc -> e.modell = modell);
        for (float g : new float[] {de.ja45.handy.mod.ModEinstellungen.GROESSE_MIN, de.ja45.handy.mod.ModEinstellungen.GROESSE_MAX}) {
            ctx.runOnClient(mc -> e.groesse = g);
            ctx.waitTicks(8);
            ctx.takeScreenshot("serverinfo_orte_groesse_" + g);
        }
        ctx.runOnClient(mc -> e.groesse = groesse);
        ctx.waitTicks(3);
    }

    private void gast(MinecraftServer s, ServerLevel level, String name, double x, double y, double z) {
        CommonListenerCookie keks = CommonListenerCookie.createInitial(new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name), false);
        ServerPlayer p = new ServerPlayer(s, level, keks.gameProfile(), keks.clientInformation());
        Connection c = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(c);
        s.getPlayerList().placeNewPlayer(c, p, keks);
        p.doTick(); // macht sonst die echte Verbindung; vorher meldet der Server einen Spieler nicht an die Ortungsleiste
        p.teleportTo(level, x, y, z, Set.of(), 0, 0, false);
        gaeste.add(p);
    }

    /** Wartet höchstens eine Minute; ob es geklappt hat, prüft der Test danach selbst. */
    private void warteAuf(String name, SpielerOrt.Art art) {
        for (int i = 0; i < 240 && ort(name).art() != art; i++) {
            ctx.waitTicks(5);
        }
    }

    private SpielerOrt ort(String name) {
        return ctx.computeOnClient(mc -> SpielerListe.holen().stream().filter(s -> s.name().equals(name)).findFirst().map(s -> SpielerOrte.jetzt().von(s)).orElse(SpielerOrt.UNBEKANNT));
    }

    /** Was in der Liste steht: links | rechts. */
    private String zeile(String name) {
        SpielerOrt o = ort(name);
        return ctx.computeOnClient(mc -> {
            String dim = SpielerOrte.dimension(mc);
            SpielerOrt.Peilung p = o.von(mc.player.getX(), mc.player.getZ(), dim);
            return o.text(dim) + (p == null ? "" : " | " + p.text(o.art() == SpielerOrt.Art.UNGEFAEHR));
        });
    }

    private static boolean nah(double a, double b) {
        return Math.abs(a - b) < 0.2;
    }

    private void ok(String was, boolean gut) {
        pruefen.accept("Server-Info: " + was, gut);
    }
}
