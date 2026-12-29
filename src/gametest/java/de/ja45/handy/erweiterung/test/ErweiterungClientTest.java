package de.ja45.handy.erweiterung.test;

import de.ja45.handy.erweiterung.appstore.AppInstallationen;
import de.ja45.handy.erweiterung.appstore.AppStatus;
import de.ja45.handy.erweiterung.appstore.ui.AppDetailSeite;
import de.ja45.handy.erweiterung.appstore.ui.AppStoreSeite;
import de.ja45.handy.erweiterung.familylink.Einladung;
import de.ja45.handy.erweiterung.familylink.FamilyLink;
import de.ja45.handy.erweiterung.familylink.FamilyLinkDienst;
import de.ja45.handy.erweiterung.familylink.Rolle;
import de.ja45.handy.erweiterung.familylink.Verbindung;
import de.ja45.handy.erweiterung.familylink.ui.BeitretenSeite;
import de.ja45.handy.erweiterung.familylink.ui.BerechtigungenSeite;
import de.ja45.handy.erweiterung.familylink.ui.FamilyLinkEinstellungenSeite;
import de.ja45.handy.erweiterung.familylink.ui.FamilyLinkSeite;
import de.ja45.handy.erweiterung.familylink.ui.PersonSeite;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.networking.Krypto;
import de.ja45.handy.erweiterung.permissions.Berechtigung;
import de.ja45.handy.erweiterung.permissions.Durchsetzung;
import de.ja45.handy.erweiterung.spiele.blockblast.BlockBlast;
import de.ja45.handy.erweiterung.spiele.flatterhuhn.FlatterhuhnSeite;
import de.ja45.handy.erweiterung.spiele.flatterhuhn.FlatterhuhnSpiel;
import de.ja45.handy.erweiterung.spiele.memory.MemorySeite;
import de.ja45.handy.erweiterung.spiele.memory.MemorySpiel;
import de.ja45.handy.erweiterung.spiele.minesweeper.MinesweeperSeite;
import de.ja45.handy.erweiterung.spiele.minesweeper.MinesweeperSpiel;
import de.ja45.handy.erweiterung.spiele.blockblast.BlockBlastDaten;
import de.ja45.handy.erweiterung.spiele.blockblast.BlockBlastSeite;
import de.ja45.handy.erweiterung.spiele.blockblast.BlockBlastSpiel;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.HandyAnzeige;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Echter In-Game-Test: startet Minecraft mit HandyMod + Erweiterung, erstellt eine Welt und prüft
 * AppStore, Installation, Family Link, Berechtigungen, Durchsetzung, Chatfilter und Speicherung.
 * Screenshots landen in build/run/clientGameTest/screenshots.
 *
 * Zwei echte Spieler lassen sich hier nicht starten. Die Verbindung zwischen zwei Clients ist in
 * FamilyLinkDienstTest (JUnit) mit einem simulierten Server abgedeckt. Für die Oberfläche werden
 * hier Beispiel-Verbindungen direkt angelegt.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ErweiterungClientTest implements FabricClientGameTest {
    private final List<String> ergebnisse = new ArrayList<>();
    private final List<String> fehler = new ArrayList<>();
    private final List<String> angezeigt = Collections.synchronizedList(new ArrayList<>());

    private void ergebnisZeile(String text) {
        ergebnisse.add("INFO    " + text);
    }

    private void pruefen(String name, boolean ok) {
        ergebnisse.add((ok ? "OK    " : "FEHLER") + "  " + name);
        if (!ok) {
            fehler.add(name);
        }
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            if (!overlay) {
                angezeigt.add(msg.getString());
            }
        });
        Path ordner = FabricLoader.getInstance().getConfigDir().resolve("handymod-erweiterung");
        if (System.getenv("HANDY_FLACH") != null) {
            // Nur zum Durchsehen der Bilder: Handy immer gerade und ohne Hand (die Hand-Prüfungen schlagen dann fehl).
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
                if (de.ja45.handy.erweiterung.hand.HandHalter.an()) {
                    de.ja45.handy.erweiterung.hand.HandHalter.setzen(false);
                }
            });
        }

        // Kleines Fenster und kleine Sichtweite beim Laden: auf Rechnern ohne Grafikkarte (Software-Rendering)
        // braucht sonst das Zeichnen so viel CPU, dass die Welt nicht rechtzeitig fertig wird.
        ctx.getInput().resizeWindow(320, 240);
        ctx.runOnClient(mc -> {
            mc.options.renderDistance().set(2);
            mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(15);
        });
        try (TestSingleplayerContext welt = ctx.worldBuilder().create()) {
            welt.getClientWorld().waitForChunksRender();
            // 1280×720 mit GUI-Größe 2 entspricht in GUI-Einheiten 1920×1080 mit GUI-Größe 3 (360 Einheiten hoch).
            // Unten wird zusätzlich eine schmale Variante (GUI 3 = 240 Einheiten, wie 1080p mit GUI 4) geprüft.
            ctx.getInput().resizeWindow(1280, 720);
            ctx.runOnClient(mc -> {
                mc.options.guiScale().set(2);
                mc.resizeDisplay();
            });
            ctx.waitTicks(20);
            welt.getServer().runCommand("time set day");
            welt.getServer().runCommand("weather clear");
            ctx.waitTicks(10);

            // 1) Registrierung
            pruefen("AppStore registriert", ErweiterungsApps.registry().app("appstore").isPresent());
            pruefen("Family Link registriert", ErweiterungsApps.registry().app("familylink").isPresent());
            if (System.getenv("HANDY_NUR_ADDONS") == null) {
                AddonClientTest.ohneAddons(this::pruefen);
            }
            AppInstallationen inst = ErweiterungsApps.installationen();
            pruefen("AppStore ab Werk installiert", inst.installiert("appstore"));
            pruefen("Family Link anfangs nicht installiert", !inst.installiert("familylink"));
            pruefen("Family Link inaktiv, solange nicht installiert", !FamilyLink.dienst().aktiv());

            // 2) Startbildschirm des Handys mit AppStore-Kachel
            ctx.runOnClient(mc -> {
                HandyAnzeige a = HandyMod.anzeige();
                if (!a.offen()) {
                    a.umschalten();
                }
                a.home();
            });
            ctx.waitTicks(30);
            ctx.takeScreenshot("01_startbildschirm");
            pruefen("Startbildschirm zeigt Erweiterungs-Apps (Mixin aktiv)", HandyIntegration.startseiteAktiv());

            // 2b) Alle Handy-Modelle: Bildschirm-Ecken dürfen nicht über das Gehäuse ragen
            modelleTest(ctx);
            if (System.getenv("HANDY_NUR_MODELLE") != null) {
                return;
            }
            if (System.getenv("HANDY_NUR_SEITEN") != null) {
                seitenUndWechselTest(ctx);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_VIDEO") != null) {
                videoAufnahmeTest(ctx);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_AUDIO") != null) {
                audioEinstellungenTest(ctx);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_SERVERLISTE") != null) {
                serverListeTest(ctx);
                new de.ja45.handy.erweiterung.serverinfo.SpielerOrteClientTest(ctx, this::pruefen, this::ergebnisZeile).test(welt);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_FUCHS") != null) {
                fuchsTest(ctx, welt);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_VISUALS") != null) {
                visualsTest(ctx, welt);
                if (System.getenv("HANDY_MIT_SPASS") != null) {
                    spassTest(ctx, welt);
                }
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_ZAEHLER") != null) {
                zaehlerTest(ctx);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_POPUP") != null) {
                popupTest(ctx);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_NEU15") != null) {
                neu15Test(ctx, welt);
                bericht();
                return;
            }
            if (System.getenv("HANDY_MIT_IRIS") != null) {
                shaderTest(ctx, welt);
                bericht();
                return;
            }
            if ("videos".equals(System.getenv("HANDY_NUR_WERBUNG"))) {
                new de.ja45.handy.erweiterung.webapp.WebAppsClientTest(ctx, this::pruefen, this::ergebnisZeile).werbung(welt);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_WERBUNG") != null) {
                werbung(ctx, welt);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_ADDONS") != null) {
                new AddonClientTest(ctx, this::pruefen, this::ergebnisZeile).test();
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_ANRUF") != null) {
                anruf17Test(ctx, welt);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_ARM") != null) {
                armTest(ctx, welt);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_PIXELGRAM") != null) {
                pixelgramTest(ctx);
                kameraZielUndZoomTest(ctx, welt);
                messengerKnoepfe(ctx);
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_TIKTOK") != null) {
                new de.ja45.handy.erweiterung.tiktok.TikTokClientTest(ctx, this::pruefen, this::ergebnisZeile).test();
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_DISCORD") != null) {
                var discord = new de.ja45.handy.erweiterung.webapp.DiscordClientTest(ctx, this::pruefen, this::ergebnisZeile);
                discord.laden();
                discord.test();
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_VIDEOAPPS") != null) {
                new de.ja45.handy.erweiterung.webapp.WebAppsClientTest(ctx, this::pruefen, this::ergebnisZeile).test();
                bericht();
                return;
            }
            if (System.getenv("HANDY_NUR_BROWSER") != null) {
                browserTest(ctx);
                bericht();
                return;
            }

            // 3) AppStore öffnen
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new AppStoreSeite()));
            ctx.waitTicks(15);
            ctx.takeScreenshot("02_appstore");

            // 4) Family Link herunterladen und installieren
            ctx.runOnClient(mc -> inst.herunterladen("familylink"));
            ctx.waitTicks(16);
            pruefen("Download läuft", inst.status("familylink") == AppStatus.WIRD_GELADEN);
            ctx.takeScreenshot("03_appstore_download");
            ctx.waitFor(mc -> inst.installiert("familylink"), 200);
            ctx.waitTicks(5);
            pruefen("Family Link installiert", inst.installiert("familylink"));
            pruefen("Family Link nach Installation aktiv", FamilyLink.dienst().aktiv());
            ctx.takeScreenshot("04_appstore_installiert");
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new AppDetailSeite("familylink")));
            ctx.waitTicks(10);
            ctx.takeScreenshot("05_app_details");

            // 5) Startbildschirm mit Family Link
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
            ctx.waitTicks(10);
            ctx.takeScreenshot("06_startbildschirm_mit_familylink");

            // 5b) Block Blast aus dem AppStore laden und spielen
            ctx.runOnClient(mc -> inst.herunterladen("blockblast"));
            ctx.waitFor(mc -> inst.installiert("blockblast"), 200);
            pruefen("Block Blast installiert", inst.installiert("blockblast"));
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
            ctx.waitTicks(10);
            ctx.takeScreenshot("06c_startbildschirm_mit_blockblast");
            BlockBlastSeite bb = new BlockBlastSeite();
            ctx.runOnClient(mc -> {
                BlockBlast.neuesSpiel();
                HandyIntegration.oeffnen(bb);
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("bb_01_start");
            int gesetzt = ctx.computeOnClient(mc -> {
                int n = 0;
                BlockBlastSpiel sp = BlockBlast.spiel();
                for (int zug = 0; zug < 9 && !sp.vorbei(); zug++) {
                    outer:
                    for (int i = 0; i < 3; i++) {
                        if (sp.teil(i) == null) {
                            continue;
                        }
                        for (int k = 63; k >= 0; k--) {
                            if (sp.passt(sp.teil(i).form(), k / 8, k % 8) && bb.testSetzen(i, k / 8, k % 8)) {
                                n++;
                                break outer;
                            }
                        }
                    }
                }
                return n;
            });
            pruefen("Block Blast: Teile setzen (" + gesetzt + " Züge)", gesetzt >= 6);
            pruefen("Block Blast: Punkte gezählt", BlockBlast.spiel().punkte() > 0);
            ctx.waitTicks(15);
            ctx.takeScreenshot("bb_02_gespielt");
            pruefen("Block Blast: Spielstand gespeichert",
                    lesen(ordner.resolve("blockblast.json")).contains("\"punkte\": " + BlockBlast.spiel().punkte()));
            // Linie leeren: eine Reihe bis auf ein Feld füllen und den letzten Block setzen
            ctx.runOnClient(mc -> {
                BlockBlastDaten d = new BlockBlastDaten();
                d.feld = new int[64];
                for (int i = 0; i < 7; i++) {
                    d.feld[7 * 8 + i] = 1 + i % 7;
                    d.feld[i * 8 + 7] = 1 + (i + 3) % 7;
                }
                d.angebotFormen = new String[] {"punkt", "linie3", "quadrat2"};
                d.angebotFarben = new int[] {3, 5, 6};
                d.rekord = BlockBlast.spiel().rekord();
                BlockBlast.spiel().laden(d);
            });
            boolean geleert = ctx.computeOnClient(mc -> bb.testSetzen(0, 7, 7) && BlockBlast.spiel().belegteFelder() == 0);
            pruefen("Block Blast: Zeile und Spalte gleichzeitig geleert", geleert);
            ctx.waitTicks(4);
            ctx.takeScreenshot("bb_03_linien_leeren");
            // Spielende
            ctx.runOnClient(mc -> {
                BlockBlastDaten d = new BlockBlastDaten();
                d.feld = new int[64];
                for (int k = 0; k < 64; k++) {
                    if (((k / 8) + (k % 8)) % 2 == 0) {
                        d.feld[k] = 1 + k % 7;
                    }
                }
                d.angebotFormen = new String[] {"quadrat3", "linie5", "punkt"};
                d.angebotFarben = new int[] {2, 4, 6};
                d.punkte = 1234;
                BlockBlast.spiel().laden(d);
            });
            ctx.computeOnClient(mc -> bb.testSetzen(2, 0, 1));
            pruefen("Block Blast: Spielende erkannt", BlockBlast.spiel().vorbei());
            ctx.waitTicks(20);
            ctx.takeScreenshot("bb_04_spielende");
            ctx.runOnClient(mc -> BlockBlast.neuesSpiel());

            // 5c) Flatterhuhn, Memory, Minesweeper
            ctx.runOnClient(mc -> {
                inst.herunterladen("flatterhuhn");
                inst.herunterladen("memory");
                inst.herunterladen("minesweeper");
            });
            ctx.waitFor(mc -> inst.installiert("flatterhuhn") && inst.installiert("memory") && inst.installiert("minesweeper"), 300);
            pruefen("Spiele installiert", inst.installiert("flatterhuhn") && inst.installiert("memory") && inst.installiert("minesweeper"));
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
            ctx.waitTicks(10);
            ctx.takeScreenshot("sp_00_startbildschirm_spiele");
            ctx.runOnClient(mc -> {
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.appstore.ui.AppStoreSeite());
            });
            ctx.waitTicks(8);
            ctx.takeScreenshot("sp_01_appstore_spiele");

            FlatterhuhnSeite fh = new FlatterhuhnSeite();
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(fh));
            ctx.waitTicks(10);
            ctx.takeScreenshot("fh_01_bereit");
            // Im Test laufen Ticks schneller als Echtzeit. Deshalb steuert ein Autopilot die Physik direkt.
            int fhPunkte = ctx.computeOnClient(mc -> {
                FlatterhuhnSpiel sp = fh.spiel();
                sp.tippen();
                for (int i = 0; i < 60 * 30 && sp.zustand() == FlatterhuhnSpiel.Zustand.LAEUFT && sp.punkte() < 3; i++) {
                    float ziel = FlatterhuhnSpiel.HOEHE * 0.45f;
                    for (FlatterhuhnSpiel.Saeule sa : sp.saeulen()) {
                        if (sa.x + FlatterhuhnSpiel.SAEULE_B >= FlatterhuhnSpiel.HUHN_X - FlatterhuhnSpiel.HUHN_R) {
                            ziel = sa.mitte + 12;
                            break;
                        }
                    }
                    if (sp.y() > ziel && sp.vy() > 0) {
                        sp.tippen();
                    }
                    sp.tick(1 / 60f);
                }
                sp.tippen();
                return sp.punkte();
            });
            pruefen("Flatterhuhn: Spiel läuft und zählt Säulen (" + fhPunkte + ")", fhPunkte >= 3);
            ctx.takeScreenshot("fh_02_flug");
            // Im Test laufen Ticks schneller als Echtzeit: Physik direkt weiterlaufen lassen, bis das Huhn fällt.
            ctx.runOnClient(mc -> {
                for (int i = 0; i < 2000 && fh.spiel().zustand() == FlatterhuhnSpiel.Zustand.LAEUFT; i++) {
                    fh.spiel().tick(1 / 60f);
                }
            });
            pruefen("Flatterhuhn: Absturz erkannt", fh.spiel().zustand() == FlatterhuhnSpiel.Zustand.VORBEI);
            ctx.waitTicks(25);
            ctx.takeScreenshot("fh_03_vorbei");
            pruefen("Flatterhuhn: Rekord gespeichert", lesen(ordner.resolve("spiele.json")).contains("flatterhuhn"));

            MemorySeite me = new MemorySeite();
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(me));
            ctx.waitTicks(8);
            ctx.runOnClient(mc -> {
                MemorySpiel m = me.spiel();
                long t = System.currentTimeMillis();
                int a = 0;
                int paar = -1;
                for (int i = 1; i < m.anzahl(); i++) {
                    if (m.motiv(i) == m.motiv(a)) {
                        paar = i;
                    }
                }
                m.tippen(a, t);
                m.tippen(paar, t + 1);
                int b = paar == 1 ? 2 : 1;
                int c = -1;
                for (int i = 2; i < m.anzahl(); i++) {
                    if (i != paar && i != b && m.motiv(i) != m.motiv(b)) {
                        c = i;
                        break;
                    }
                }
                m.tippen(b, t + 2);
                m.tippen(c, t + 3);
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("me_01_spiel");
            pruefen("Memory: ein Paar gefunden", me.spiel().paareGefunden() == 1);
            ctx.runOnClient(mc -> {
                MemorySpiel m = me.spiel();
                long t = System.currentTimeMillis() + 5000;
                m.tick(t);
                for (int i = 0; i < m.anzahl(); i++) {
                    if (m.gefunden(i)) {
                        continue;
                    }
                    for (int j = i + 1; j < m.anzahl(); j++) {
                        if (m.motiv(j) == m.motiv(i)) {
                            m.tippen(i, t);
                            m.tippen(j, t + 1);
                            t += 10;
                            break;
                        }
                    }
                }
            });
            pruefen("Memory: alle Paare gefunden", me.spiel().fertig());
            ctx.waitTicks(15);
            ctx.takeScreenshot("me_02_geschafft");
            pruefen("Memory: Bestwert gespeichert", lesen(ordner.resolve("spiele.json")).contains("memory.leicht.zuege"));

            MinesweeperSeite ms = new MinesweeperSeite();
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(ms));
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> ms.testTippen(4, 4, false));
            pruefen("Minesweeper: erster Tipp sicher", ms.spiel().zustand() != MinesweeperSpiel.Zustand.VERLOREN);
            ctx.runOnClient(mc -> {
                MinesweeperSpiel m = ms.spiel();
                outer:
                for (int r = 0; r < 8; r++) {
                    for (int c = 0; c < 8; c++) {
                        if (m.mine(r, c) && !m.fahne(r, c)) {
                            ms.testTippen(r, c, true);
                            break outer;
                        }
                    }
                }
            });
            ctx.waitTicks(8);
            ctx.takeScreenshot("ms_01_spiel");
            pruefen("Minesweeper: Fahne gesetzt", ms.spiel().fahnen() == 1);
            ctx.runOnClient(mc -> {
                MinesweeperSpiel m = ms.spiel();
                outer:
                for (int r = 0; r < 8; r++) {
                    for (int c = 0; c < 8; c++) {
                        if (m.mine(r, c) && !m.fahne(r, c)) {
                            ms.testTippen(r, c, false);
                            break outer;
                        }
                    }
                }
            });
            pruefen("Minesweeper: Mine = verloren", ms.spiel().zustand() == MinesweeperSpiel.Zustand.VERLOREN);
            ctx.waitTicks(15);
            ctx.takeScreenshot("ms_02_boom");

            // 5d) Werkzeuge: Karte, Rezepte, Wetter, Rechner
            ctx.runOnClient(mc -> {
                for (String id : new String[] {"karte", "rezepte", "wetter", "rechner"}) {
                    inst.herunterladen(id);
                }
            });
            ctx.waitFor(mc -> inst.installiert("karte") && inst.installiert("rezepte") && inst.installiert("wetter") && inst.installiert("rechner"), 300);
            pruefen("Werkzeuge installiert", inst.installiert("karte") && inst.installiert("rezepte") && inst.installiert("wetter")
                    && inst.installiert("rechner"));
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
            ctx.waitTicks(10);
            ctx.takeScreenshot("wz_00_startbildschirm_werkzeuge");

            // Karte
            de.ja45.handy.erweiterung.werkzeuge.karte.KarteSeite karte = new de.ja45.handy.erweiterung.werkzeuge.karte.KarteSeite();
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(karte));
            ctx.waitTicks(20);
            ctx.takeScreenshot("wz_01_karte");
            int vorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.karte.Karte.wegpunkte().size());
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.werkzeuge.karte.NeuerWegpunktSeite neu = new de.ja45.handy.erweiterung.werkzeuge.karte.NeuerWegpunktSeite();
                HandyIntegration.oeffnen(neu);
            });
            ctx.waitTicks(8);
            ctx.takeScreenshot("wz_02_neuer_wegpunkt");
            ctx.runOnClient(mc -> {
                new de.ja45.handy.erweiterung.werkzeuge.karte.NeuerWegpunktSeite().testSpeichern("Basis");
                int x = mc.player.getBlockX();
                int z = mc.player.getBlockZ();
                de.ja45.handy.erweiterung.werkzeuge.karte.Karte.hinzufuegen("Dorf", x + 120, 70, z - 60, 3);
                de.ja45.handy.erweiterung.werkzeuge.karte.Karte.hinzufuegen("Portal", x - 12, 64, z + 9, 6);
                de.ja45.handy.erweiterung.werkzeuge.karte.Karte.wegpunkte().stream().filter(w -> w.name.equals("Dorf")).findFirst()
                        .ifPresent(de.ja45.handy.erweiterung.werkzeuge.karte.Karte::zielSetzen);
                HandyIntegration.oeffnen(karte);
            });
            ctx.waitTicks(10);
            pruefen("Karte: Wegpunkte gespeichert",
                    ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.karte.Karte.wegpunkte().size()) == vorher + 3);
            pruefen("Karte: Wegpunkte in Datei", lesen(ordner.resolve("wegpunkte.json")).contains("Dorf"));
            pruefen("Karte: Ziel gesetzt",
                    ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.karte.Karte.ziel().map(w -> w.name).orElse("")).equals("Dorf"));
            ctx.takeScreenshot("wz_03_karte_mit_ziel");
            ctx.runOnClient(mc -> karte.listeZeigen(true));
            ctx.waitTicks(6);
            ctx.takeScreenshot("wz_04_wegpunkte_liste");
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.karte.WegpunktSeite(
                    de.ja45.handy.erweiterung.werkzeuge.karte.Karte.ziel().orElseThrow())));
            ctx.waitTicks(6);
            ctx.takeScreenshot("wz_05_wegpunkt_kompass");

            // Rezepte
            welt.getServer().runCommand("recipe give Tester *");
            ctx.waitTicks(40);
            int rezeptAnzahl = ctx.computeOnClient(mc -> {
                de.ja45.handy.erweiterung.werkzeuge.rezepte.Rezepte.neuLaden();
                return de.ja45.handy.erweiterung.werkzeuge.rezepte.Rezepte.alle().size();
            });
            pruefen("Rezepte: Rezeptbuch gelesen (" + rezeptAnzahl + ")", rezeptAnzahl > 300);
            de.ja45.handy.erweiterung.werkzeuge.rezepte.RezepteSeite rz = new de.ja45.handy.erweiterung.werkzeuge.rezepte.RezepteSeite();
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(rz));
            ctx.waitTicks(8);
            ctx.takeScreenshot("wz_06_rezepte");
            ctx.runOnClient(mc -> rz.testSuchen("chest"));
            ctx.waitTicks(6);
            ctx.takeScreenshot("wz_07_rezepte_suche");
            boolean truheGefunden = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.rezepte.Rezepte.suchen("chest").stream()
                    .anyMatch(r -> r.ergebnis().is(net.minecraft.world.item.Items.CHEST)));
            pruefen("Rezepte: Suche findet Truhe (chest)", truheGefunden);
            boolean fackelOk = ctx.computeOnClient(mc -> {
                var f = de.ja45.handy.erweiterung.werkzeuge.rezepte.Rezepte.alle().stream()
                        .filter(r -> r.ergebnis().is(net.minecraft.world.item.Items.TORCH)).findFirst();
                f.ifPresent(r -> {
                    de.ja45.handy.erweiterung.werkzeuge.rezepte.RezeptSeite seite = new de.ja45.handy.erweiterung.werkzeuge.rezepte.RezeptSeite(r);
                    HandyIntegration.oeffnen(seite);
                });
                return f.isPresent() && f.get().menge() == 4 && f.get().zellen().stream().filter(l -> !l.isEmpty()).count() == 2;
            });
            pruefen("Rezepte: Fackel = 2 Zutaten → 4 Stück", fackelOk);
            ctx.waitTicks(8);
            ctx.takeScreenshot("wz_08_rezept_fackel");
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.rezepte.Rezepte.alle().stream()
                    .filter(r -> r.art() == de.ja45.handy.erweiterung.werkzeuge.rezepte.RezeptEintrag.Art.OFEN
                            && r.ergebnis().is(net.minecraft.world.item.Items.IRON_INGOT)).findFirst()
                    .ifPresent(r -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.rezepte.RezeptSeite(r))));
            ctx.waitTicks(8);
            ctx.takeScreenshot("wz_09_rezept_ofen");

            // Wetter & Zeit
            welt.getServer().runCommand("time set 6000");
            welt.getServer().runCommand("weather clear");
            ctx.waitTicks(20);
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.zeit.WetterSeite()));
            ctx.waitTicks(8);
            long tick = ctx.computeOnClient(mc -> mc.level.getDayTime() % 24000);
            pruefen("Wetter: Uhrzeit vom Server (" + tick + ")", tick >= 6000 && tick < 6400);
            pruefen("Wetter: Mittag erkannt", new de.ja45.handy.erweiterung.werkzeuge.zeit.SpielZeit(tick).tageszeitName().equals("Mittag"));
            ctx.takeScreenshot("wz_10_wetter_tag");
            welt.getServer().runCommand("time set 15000");
            welt.getServer().runCommand("weather thunder");
            ctx.waitFor(mc -> mc.level.isThundering() && mc.level.getThunderLevel(1f) > 0.9f, 400);
            pruefen("Wetter: Gewitter erkannt", ctx.computeOnClient(mc -> mc.level.isThundering()));
            ctx.takeScreenshot("wz_11_wetter_nacht_gewitter");
            welt.getServer().runCommand("time set day");
            welt.getServer().runCommand("weather clear");

            // Rechner
            de.ja45.handy.erweiterung.werkzeuge.rechner.RechnerSeite re = new de.ja45.handy.erweiterung.werkzeuge.rechner.RechnerSeite();
            ctx.runOnClient(mc -> {
                HandyIntegration.oeffnen(re);
                for (String t : new String[] {"AC", "2", "7", "×", "6", "4", "+", "1", "0", "0", "="}) {
                    re.druecken(t);
                }
            });
            ctx.waitTicks(8);
            pruefen("Rechner: 27×64+100 = 1.828", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.werkzeuge.rechner.RechnerSeite.rechner().anzeige()).equals("1.828"));
            ctx.takeScreenshot("wz_12_rechner");
            ctx.runOnClient(mc -> {
                re.druecken("AC");
                for (String t : new String[] {"1", "÷", "0", "="}) {
                    re.druecken(t);
                }
            });
            pruefen("Rechner: Division durch 0 = Fehler", "Fehler".equals(re.fehler()));
            ctx.runOnClient(mc -> HandyMod.anzeige().home());

            // 5f) Kamera: Live-Sucher am Fadenkreuz, Foto, Selfie
            int[] pos = ctx.computeOnClient(mc -> new int[] {mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()});
            welt.getServer().runCommand("fill " + (pos[0] + 6) + " " + (pos[1] - 3) + " " + (pos[2] - 4) + " " + (pos[0] + 6) + " "
                    + (pos[1] + 5) + " " + (pos[2] + 4) + " minecraft:gold_block");
            welt.getServer().runCommand("time set noon");
            welt.getServer().runCommand("weather clear");
            ctx.runOnClient(mc -> {
                HandyMod.einstellungen().position = "links";
                mc.player.setYRot(-90);
                mc.player.setXRot(0);
                HandyIntegration.oeffnen(new de.ja45.handy.mod.ui.seiten.KameraSeite());
            });
            ctx.waitTicks(30);
            ctx.takeScreenshot("kamera_01_sucher");
            pruefen("Kamera: Live-Bild im Sucher", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.sucherBild() != null));
            java.nio.file.Path fotoOrdner = de.ja45.handy.mod.Kamera.ordner();
            long fotosVorher = zaehlen(fotoOrdner);
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.ausloesen());
            ctx.waitTicks(20);
            pruefen("Kamera: Foto gespeichert", zaehlen(fotoOrdner) == fotosVorher + 1);
            java.nio.file.Path foto = neuestes(fotoOrdner);
            pruefen("Kamera: Foto zeigt die Bildmitte (Goldblock)", istGold(foto));
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.setzeZoom(4));
            ctx.waitTicks(10);
            ctx.takeScreenshot("kamera_02_zoom");
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.kamera.KameraLive.setzeZoom(1);
                de.ja45.handy.erweiterung.kamera.KameraLive.umschalten();
                mc.player.setYRot(90);
            });
            ctx.waitTicks(40);
            ctx.takeScreenshot("kamera_03_selfie");
            pruefen("Kamera: Selfie-Bild da", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.sucherBild() != null));
            pruefen("Kamera: Bildschirm bleibt in Ich-Perspektive", ctx.computeOnClient(mc -> mc.options.getCameraType().isFirstPerson()));
            long fotosSelfie = zaehlen(fotoOrdner);
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.ausloesen());
            ctx.waitTicks(20);
            pruefen("Kamera: Selfie gespeichert", zaehlen(fotoOrdner) == fotosSelfie + 1);
            pruefen("Kamera: Selfie zeigt den Spieler (nicht die leere Wiese)", !istHimmelOderWiese(neuestes(fotoOrdner)));
            String altBed2 = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
            ctx.runOnClient(mc -> {
                HandyMod.einstellungen().bedienen = "umschalten";
                mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
            });
            ctx.waitTicks(20);
            ctx.takeScreenshot("kamera_04_selfie_bedienen");
            ctx.runOnClient(mc -> {
                mc.setScreen(null);
                HandyMod.einstellungen().bedienen = altBed2;
                de.ja45.handy.erweiterung.kamera.KameraLive.umschalten();
                mc.player.setYRot(-90);
                HandyMod.anzeige().home();
            });
            ctx.waitTicks(5);

            // 5h) Musik, Mitteilungszentrale, Kontrollzentrum, Taschenlampe
            ctx.runOnClient(mc -> {
                HandyMod.einstellungen().position = "links";
                if (!HandyMod.anzeige().offen()) {
                    HandyMod.anzeige().umschalten();
                }
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.musik.MusikSeite());
            });
            ctx.waitTicks(10);
            int lieder = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.musik.Musik.bibliothek().size());
            pruefen("Musik: Schallplatten-Lieder gefunden (" + lieder + ")", lieder >= 15);
            ctx.takeScreenshot("musik_01_bibliothek");
            ctx.runOnClient(mc -> {
                var l = de.ja45.handy.erweiterung.musik.Musik.bibliothek();
                de.ja45.handy.erweiterung.musik.Musik.spielen(l.stream().filter(x -> x.id().contains("cat")).findFirst().orElse(l.get(0)));
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.musik.MusikSeite(true));
            });
            ctx.waitTicks(40);
            pruefen("Musik: spielt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.musik.Musik.spielt()));
            ctx.takeScreenshot("musik_02_jetzt_laeuft");
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.musik.Musik.abspielenPause());
            ctx.waitTicks(5);
            pruefen("Musik: Pause", ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.musik.Musik.spielt()
                    && de.ja45.handy.erweiterung.musik.Musik.aktiv()));
            // Pausenmenü auf und zu: Minecraft setzt dabei alle Kanäle fort – das Lied muss pausiert bleiben
            ctx.runOnClient(mc -> mc.getSoundManager().pauseAllExcept());
            ctx.waitTicks(2);
            ctx.runOnClient(mc -> mc.getSoundManager().resume());
            ctx.waitTicks(10);
            Boolean kanal = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.musik.Musik.kanalSpielt());
            ergebnisse.add("INFO    Musik: Tonkanal vorhanden: " + (kanal != null));
            pruefen("Musik: bleibt nach Spielpause pausiert", (kanal == null || !kanal)
                    && ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.musik.Musik.spielt()));
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.musik.Musik.abspielenPause());
            ctx.waitTicks(5);
            Boolean kanal2 = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.musik.Musik.kanalSpielt());
            pruefen("Musik: läuft nach erneutem Antippen weiter", kanal2 == null || kanal2);
            pruefen("Musik: keine Hintergrundmusik dazwischen", ctx.computeOnClient(mc ->
                    mc.getMusicManager().getCurrentMusicTranslationKey() == null));

            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Nachrichten", "app_nachrichten", "Philipp070",
                        "Kommst du gleich zum Spawn?", null);
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Family Link", "app_familylink", "Family Link",
                        "Max ist jetzt mit dir verbunden.", null);
                HandyMod.anzeige().home();
                de.ja45.handy.erweiterung.mitteilungen.Zentrale.oeffnen(de.ja45.handy.erweiterung.mitteilungen.Zentrale.Ebene.MITTEILUNGEN);
            });
            ctx.waitTicks(15);
            ctx.takeScreenshot("zentrale_01_mitteilungen");
            pruefen("Mitteilungen: gespeichert", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().size()) >= 2);
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.Zentrale.oeffnen(de.ja45.handy.erweiterung.mitteilungen.Zentrale.Ebene.KONTROLL));
            ctx.waitTicks(15);
            ctx.takeScreenshot("zentrale_02_kontrollzentrum");
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.Zentrale.schliessen());

            // Taschenlampe: Blocklicht im Kegel steigt
            welt.getServer().runCommand("time set midnight");
            welt.getServer().runCommand("weather clear");
            ctx.runOnClient(mc -> {
                mc.player.setYRot(-90);
                mc.player.setXRot(10);
            });
            ctx.waitTicks(20);
            ctx.takeScreenshot("lampe_01_aus");
            int[] lichtWerte = ctx.computeOnClient(mc -> {
                net.minecraft.core.BlockPos ziel = net.minecraft.core.BlockPos.containing(mc.player.getEyePosition()
                        .add(mc.player.getViewVector(1f).scale(5)));
                int ohne = net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level, ziel);
                de.ja45.handy.erweiterung.taschenlampe.Taschenlampe.setzen(true);
                int mit = net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level, ziel);
                return new int[] {(ohne >> 4) & 0xF, (mit >> 4) & 0xF};
            });
            pruefen("Taschenlampe: Blocklicht " + lichtWerte[0] + " → " + lichtWerte[1], lichtWerte[1] > lichtWerte[0] && lichtWerte[1] >= 10);
            ctx.waitTicks(40);
            ctx.takeScreenshot("lampe_02_an");
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().oeffnen(new de.ja45.handy.mod.ui.seiten.SperrSeite());
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("lampe_03_sperrbildschirm");
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.taschenlampe.Taschenlampe.setzen(false);
                de.ja45.handy.erweiterung.musik.Musik.stoppen();
                HandyMod.anzeige().home();
            });
            welt.getServer().runCommand("time set noon");
            ctx.waitTicks(10);
            pruefen("Taschenlampe: wieder aus", ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.taschenlampe.Taschenlampe.an()));

            // 5i) Startbildschirm scrollen
            var alteZusatzApps = de.ja45.handy.mod.ui.seiten.StartSeite.zusatzApps;
            ctx.runOnClient(mc -> {
                HandyMod.einstellungen().position = "links";
                // viele Apps simulieren (so wie mit allen Apps aus dem AppStore auf einem kleinen Handy)
                de.ja45.handy.mod.ui.seiten.StartSeite.zusatzApps = () -> {
                    java.util.List<de.ja45.handy.mod.ui.seiten.StartSeite.App> l = new java.util.ArrayList<>(alteZusatzApps.get());
                    for (int i = 1; i <= 12; i++) {
                        l.add(new de.ja45.handy.mod.ui.seiten.StartSeite.App("Test " + i, "app_rechner",
                                de.ja45.handy.erweiterung.werkzeuge.rechner.RechnerSeite::new));
                    }
                    return l;
                };
                HandyMod.anzeige().home();
                de.ja45.handy.erweiterung.ui.NeueStartSeite.nachOben();
            });
            ctx.waitTicks(5);
            ctx.takeScreenshot("start_01_oben");
            int appAnzahl = ctx.computeOnClient(mc -> de.ja45.handy.mod.ui.seiten.StartSeite.apps().size());
            boolean gescrollt = ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle().rad(-10, HandyMod.anzeige()));
            ctx.waitTicks(15);
            pruefen("Startbildschirm: " + appAnzahl + " Apps auf " + ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.seitenAnzahl())
                    + " Seiten, Mausrad blättert", gescrollt && ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.scrollStand()) > 0.5f);
            ctx.takeScreenshot("start_02_unten");
            ctx.runOnClient(mc -> {
                de.ja45.handy.mod.ui.seiten.StartSeite.zusatzApps = alteZusatzApps;
                de.ja45.handy.erweiterung.ui.NeueStartSeite.nachOben();
            });

            // 5j) Apps entfernen (Bearbeiten-Modus)
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().home();
                de.ja45.handy.erweiterung.ui.NeueStartSeite.nachOben();
                de.ja45.handy.erweiterung.ui.NeueStartSeite.bearbeitenSetzen(true);
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("bearbeiten_01_wackeln");
            boolean kameraFest = ctx.computeOnClient(mc -> de.ja45.handy.mod.ui.seiten.StartSeite.apps().stream()
                    .filter(a -> a.symbol().equals("app_kamera")).noneMatch(de.ja45.handy.erweiterung.ui.NeueStartSeite::entfernbar));
            pruefen("Bearbeiten: Kamera (Systemapp) lässt sich nicht entfernen", kameraFest);
            ctx.runOnClient(mc -> de.ja45.handy.mod.ui.seiten.StartSeite.apps().stream().filter(a -> a.symbol().equals("app_rechner"))
                    .findFirst().ifPresent(de.ja45.handy.erweiterung.ui.NeueStartSeite::loeschenFragen));
            ctx.waitTicks(10);
            ctx.takeScreenshot("bearbeiten_02_frage");
            boolean entfernt = ctx.computeOnClient(mc -> de.ja45.handy.mod.ui.seiten.StartSeite.apps().stream()
                    .filter(a -> a.symbol().equals("app_rechner")).findFirst()
                    .map(de.ja45.handy.erweiterung.ui.NeueStartSeite::entfernen).orElse(false));
            ctx.waitTicks(5);
            pruefen("Bearbeiten: Rechner entfernt", entfernt && ctx.computeOnClient(mc ->
                    de.ja45.handy.mod.ui.seiten.StartSeite.apps().stream().noneMatch(a -> a.symbol().equals("app_rechner"))));
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.ui.NeueStartSeite.loeschenFragen(null);
                de.ja45.handy.erweiterung.ui.NeueStartSeite.bearbeitenSetzen(false);
                de.ja45.handy.erweiterung.integration.ErweiterungsApps.installationen().sofortInstallieren("rechner");
            });
            ctx.waitTicks(5);
            pruefen("Bearbeiten: Rechner wieder installierbar", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.integration.ErweiterungsApps.installationen().installiert("rechner")));

            // 5k) Uhr-App, Widgets, Umsortieren
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.integration.ErweiterungsApps.installationen().sofortInstallieren("uhr");
                HandyMod.anzeige().home();
                de.ja45.handy.erweiterung.ui.NeueStartSeite.nachOben();
                de.ja45.handy.erweiterung.ui.NeueStartSeite.widgetsSetzen(true);
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("widgets_01_start");
            pruefen("Uhr: App auf dem Startbildschirm", ctx.computeOnClient(mc ->
                    de.ja45.handy.mod.ui.seiten.StartSeite.apps().stream().anyMatch(a -> a.symbol().equals("app_uhr"))));
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr.TIMER.dauer(3_000);
                de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr.TIMER.start(System.currentTimeMillis());
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.uhr.UhrSeite(2));
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("uhr_01_timer");
            ctx.waitTicks(80);
            pruefen("Uhr: Timer abgelaufen → Mitteilung", ctx.computeOnClient(mc ->
                    !de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr.TIMER.laeuft()
                            && de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().stream().anyMatch(m -> m.titel().contains("Timer"))));
            ctx.runOnClient(mc -> {
                long t = System.currentTimeMillis();
                var s = de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr.STOPPUHR;
                s.zuruecksetzen();
                s.startStopp(t - 65_430);
                s.runde(t - 20_000);
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.uhr.UhrSeite(1));
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("uhr_02_stoppuhr");
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr.STOPPUHR.zuruecksetzen();
                new de.ja45.handy.erweiterung.werkzeuge.uhr.WeckerSeite(null).testSetzen(true, 18, 0);
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.uhr.UhrSeite(0));
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("uhr_03_wecker");
            pruefen("Uhr: Wecker angelegt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr.wecker().size() >= 1));
            // Spielzeit-Wecker: Zeit auf 17:59 setzen, dann auf 18:00 springen lassen
            welt.getServer().runCommand("time set 11980");
            ctx.waitTicks(20);
            welt.getServer().runCommand("time set 12010"); // kleiner Schritt vorwärts, falls der Tageszyklus steht
            ctx.waitTicks(20);
            pruefen("Uhr: Spielzeit-Wecker klingelt bei 18:00", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().stream().anyMatch(m -> m.titel().contains("18:00"))));
            welt.getServer().runCommand("time set 1000");
            ctx.runOnClient(mc -> {
                for (var w : new java.util.ArrayList<>(de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr.wecker())) {
                    de.ja45.handy.erweiterung.werkzeuge.uhr.Uhr.entfernen(w);
                }
                HandyMod.anzeige().home();
                de.ja45.handy.erweiterung.ui.NeueStartSeite.bearbeitenSetzen(true);
            });
            String erstes = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.sortiert().get(0).symbol());
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.verschieben("app_uhr", erstes));
            ctx.waitTicks(10);
            ctx.takeScreenshot("umsortieren_01");
            pruefen("Umsortieren: Uhr steht vorne", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.ui.NeueStartSeite.sortiert().get(0).symbol().equals("app_uhr")));
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.widgetsSetzen(false));
            ctx.waitTicks(5);
            ctx.takeScreenshot("widgets_02_aus");
            pruefen("Widgets: ausblendbar", ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.ui.NeueStartSeite.widgetsAn()));
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.ui.NeueStartSeite.widgetsSetzen(true);
                de.ja45.handy.erweiterung.ui.NeueStartSeite.bearbeitenSetzen(false);
            });
            ctx.waitTicks(5);

            // 5l) Mitteilungen: Banner oben und Sperrbildschirm wie beim iPhone
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alleLoeschen();
                HandyMod.anzeige().home();
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Nachrichten", "app_nachrichten", "Philipp070",
                        "Kommst du gleich zum Spawn?", null);
            });
            ctx.waitTicks(8);
            ctx.takeScreenshot("banner_01_oben");
            pruefen("Banner: erscheint bei neuer Mitteilung", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.banner() != null));
            ctx.waitTicks(110);
            pruefen("Banner: verschwindet nach ein paar Sekunden", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.banner() == null));
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Family Link", "app_familylink", "Family Link",
                        "Max ist jetzt mit dir verbunden.", null);
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Uhr", "app_uhr", "Wecker 18:00", "Spielzeit 18:00", null);
                for (int i = 1; i <= 4; i++) {
                    de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Nachrichten", "app_nachrichten", "Lena",
                            "Nachricht " + i, null);
                }
                HandyMod.anzeige().oeffnen(new de.ja45.handy.mod.ui.seiten.SperrSeite());
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("sperr_01_mitteilungen");
            pruefen("Sperrbildschirm: zeigt Mitteilungen", ctx.computeOnClient(mc ->
                    HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.mod.ui.seiten.SperrSeite
                            && de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().size() == 7));
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alleLoeschen();
                HandyMod.anzeige().home();
            });
            ctx.waitTicks(5);

            // 5m) Spotify (im Test über einen nachgebauten Spotify-MPRIS-Dienst, wenn vorhanden)
            boolean echtesMpris = System.getenv("HANDY_MPRIS") != null;
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.integration.ErweiterungsApps.installationen().sofortInstallieren("spotify");
                if (!echtesMpris) {
                    de.ja45.handy.erweiterung.spotify.Spotify.testSetzen(new de.ja45.handy.erweiterung.spotify.SpotifyStand(
                            "Numb", "Linkin Park", "Meteora", true, 185000, 62500, null, System.currentTimeMillis()));
                }
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spotify.SpotifySeite());
            });
            ctx.waitTicks(60);
            ergebnisse.add("INFO    Spotify-Quelle: " + (echtesMpris ? "MPRIS über playerctl" : "Teststand"));
            pruefen("Spotify: zeigt aktuelles Lied", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.spotify.Spotify.aktiv()
                    && "Numb".equals(de.ja45.handy.erweiterung.spotify.Spotify.stand().titel())));
            if (echtesMpris) {
                pruefen("Spotify: Cover geladen", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.spotify.Spotify.cover() != null));
            }
            ctx.takeScreenshot("spotify_01_app");
            ctx.runOnClient(mc -> HandyMod.anzeige().oeffnen(new de.ja45.handy.mod.ui.seiten.SperrSeite()));
            ctx.waitTicks(10);
            ctx.takeScreenshot("spotify_02_sperrbildschirm");
            if (echtesMpris) {
                ctx.runOnClient(mc -> de.ja45.handy.erweiterung.spotify.Spotify.weiter());
                ctx.waitTicks(60);
                pruefen("Spotify: Weiter wechselt das Lied", ctx.computeOnClient(mc ->
                        "Clocks".equals(de.ja45.handy.erweiterung.spotify.Spotify.stand().titel())));
                ctx.runOnClient(mc -> de.ja45.handy.erweiterung.spotify.Spotify.abspielenPause());
                ctx.waitTicks(60);
                pruefen("Spotify: Pause", ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.spotify.Spotify.stand().spielt()));
                ctx.takeScreenshot("spotify_03_pause");
                ctx.runOnClient(mc -> {
                    de.ja45.handy.erweiterung.spotify.Spotify.abspielenPause();
                    de.ja45.handy.erweiterung.spotify.Spotify.zurueck();
                });
            } else {
                ctx.runOnClient(mc -> de.ja45.handy.erweiterung.spotify.Spotify.testSetzen(null));
            }
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
            ctx.waitTicks(5);

            // 5n) Messenger (Snapchat-Stil) mit echtem Relay-Server und einem Test-Freund „Max“
            String relayJar = System.getenv("HANDY_RELAY_JAR");
            if (relayJar != null) {
                messengerTest(ctx, welt, relayJar);
            } else {
                ergebnisse.add("INFO    Messenger-Test übersprungen (HANDY_RELAY_JAR fehlt)");
            }

            // 5o) Neue Werkzeuge: Bauliste, Farm-Rechner, Todes-App, Notizen, Server-Info
            werkzeugeTest(ctx, welt);

            // 5o2) Pop-up-Mitteilungen oben rechts, wenn das Handy zu ist
            popupTest(ctx);

            // 5o4) Startbildschirm-Seiten und App-Übersicht
            seitenUndWechselTest(ctx);

            // 5o3) Zähler
            zaehlerTest(ctx);

            // 5o5) Visuals
            visualsTest(ctx, welt);

            // 5o6) Fuchs-Zähler
            fuchsTest(ctx, welt);

            // 5o7) Server-Info: Spielerliste
            serverListeTest(ctx);
            new de.ja45.handy.erweiterung.serverinfo.SpielerOrteClientTest(ctx, this::pruefen, this::ergebnisZeile).test(welt);

            // 5o8) Audio-Einstellungen
            audioEinstellungenTest(ctx);

            // 5p) Spaß-Apps
            spassTest(ctx, welt);

            // 5p2) Alles Neue aus 0.15.0
            neu15Test(ctx, welt);
            anruf17Test(ctx, welt);
            armTest(ctx, welt);

            // 5q) Browser; Discord muss schon da sein, wenn Chromium startet
            var discord = new de.ja45.handy.erweiterung.webapp.DiscordClientTest(ctx, this::pruefen, this::ergebnisZeile);
            discord.laden();
            browserTest(ctx);
            new de.ja45.handy.erweiterung.tiktok.TikTokClientTest(ctx, this::pruefen, this::ergebnisZeile).test();
            new de.ja45.handy.erweiterung.webapp.WebAppsClientTest(ctx, this::pruefen, this::ergebnisZeile).test();
            discord.test();

            // 5g) Handy im Inventar
            ctx.runOnClient(mc -> {
                HandyMod.einstellungen().position = "links";
                if (!HandyMod.anzeige().offen()) {
                    HandyMod.anzeige().umschalten();
                }
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.rechner.RechnerSeite());
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            });
            ctx.waitTicks(10);
            int[] lageInv = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.hand.InventarHandy.lage());
            pruefen("Inventar: Handy neben dem Inventar", lageInv != null);
            ctx.takeScreenshot("inventar_01_handy");
            if (lageInv != null) {
                int skala = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
                String seiteVorher = ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle().getClass().getSimpleName());
                ctx.getInput().setCursorPos((lageInv[0] + lageInv[2] / 2.0) * skala, (lageInv[1] + lageInv[3] / 2.0) * skala);
                ctx.getInput().pressMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                ctx.waitTicks(3);
                String nachher = ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle().getClass().getSimpleName());
                pruefen("Inventar: Maus bedient das Handy (" + seiteVorher + " → " + nachher + ")", !seiteVorher.equals(nachher));
                pruefen("Inventar bleibt offen", ctx.computeOnClient(mc -> mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen));
            }
            ctx.runOnClient(mc -> mc.setScreen(null));
            ctx.waitTicks(5);

            // 5e) Hand hält das Handy
            String altPos = ctx.computeOnClient(mc -> HandyMod.einstellungen().position);
            pruefen("Hand: standardmäßig an", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.hand.HandHalter.an()));
            ctx.runOnClient(mc -> {
                HandyMod.einstellungen().position = "links";
                mc.player.setYRot(30);
                mc.player.setXRot(10);
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("hand_01_links");
            pruefen("Hand: linke Hand zeigt kein Item, solange sie das Handy hält", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.hand.HandHalter.haeltHandy(true)));
            ctx.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 40));
            ctx.waitTicks(1);
            ctx.takeScreenshot("hand_01b_umsehen");
            pruefen("Hand: Handy liegt schräg in der Hand", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.hand.HandHalter.lage().schraeg()) > 0.9f);
            String altBedienen = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
            ctx.runOnClient(mc -> {
                HandyMod.einstellungen().bedienen = "umschalten";
                mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
            });
            ctx.waitTicks(15);
            pruefen("Hand: beim Bedienen flach", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.hand.HandHalter.lage().schraeg()) < 0.05f);
            ctx.takeScreenshot("hand_01c_bedienen");
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.rezepte.RezepteSeite()));
            ctx.waitTicks(5);
            ctx.takeScreenshot("hand_01d_bedienen_liste");
            ctx.runOnClient(mc -> {
                mc.setScreen(null);
                HandyMod.einstellungen().bedienen = altBedienen;
            });
            ctx.waitTicks(15);
            ctx.takeScreenshot("hand_01e_liste_schraeg");
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
            ctx.runOnClient(mc -> HandyMod.einstellungen().position = "rechts");
            ctx.waitTicks(15);
            ctx.takeScreenshot("hand_02_rechts");
            ctx.runOnClient(mc -> mc.player.connection.sendCommand("handyhand aus"));
            ctx.waitTicks(5);
            pruefen("Hand: /handyhand aus", !ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.hand.HandHalter.an()));
            pruefen("Hand: Einstellung gespeichert", lesen(ordner.resolve("hand.json")).contains("false"));
            ctx.takeScreenshot("hand_03_aus");
            ctx.runOnClient(mc -> {
                mc.player.connection.sendCommand("handyhand an");
                HandyMod.einstellungen().position = altPos;
            });
            ctx.waitTicks(5);
            pruefen("Hand: /handyhand an", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.hand.HandHalter.an()));

            // 6) Family Link läuft über den Messenger-Server: Relay starten und verbinden
            relayStarten(ctx);
            // Einladungscode per Befehl /fam
            boolean vorherKeinCode = FamilyLink.dienst().aktuelleEinladung().isEmpty();
            ctx.runOnClient(mc -> mc.player.connection.sendCommand("fam"));
            ctx.waitTicks(10);
            pruefen("/fam erstellt einen Code (Client-Befehl, Server sieht ihn nicht)",
                    vorherKeinCode && FamilyLink.dienst().aktuelleEinladung().isPresent());
            ctx.takeScreenshot("06b_chat_nach_fam");
            Einladung e = FamilyLink.dienst().aktuelleEinladung().orElse(null);
            pruefen("Einladungscode erzeugt", e != null && e.code().matches("[A-Z2-9]{4}-[A-Z2-9]{4}"));
            pruefen("Einladungscode zeitlich begrenzt", e != null
                    && e.ablauf() - e.erstellt() == FamilyLinkDienst.EINLADUNG_GUELTIG_MS);

            // 7) Family-Link-App öffnen (mit Code)
            ctx.runOnClient(mc -> {
                mc.gui.getChat().clearMessages(false);
                HandyIntegration.oeffnen(new FamilyLinkSeite());
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("07_familylink_code");

            // 8) Code-Eingabe-Seite
            // Tastatureingaben laufen bei der HandyMod über eigene GLFW-Callbacks, die das Test-Framework
            // nicht auslöst – deshalb werden die Felder hier direkt befüllt.
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new BeitretenSeite().vorbelegen("Anna", "K7M2-QX9P")));
            ctx.waitTicks(10);
            ctx.takeScreenshot("08_code_eingeben");
            ctx.runOnClient(mc -> HandyIntegration.zurueck());

            // 9) Beispiel-Verbindungen für die Oberfläche (zwei echte Clients: siehe JUnit-Simulation)
            ctx.runOnClient(mc -> {
                FamilyLinkDienst d = FamilyLink.dienst();
                Verbindung ben = new Verbindung("Ben_2", Rolle.VERWALTER, Krypto.neuerSchluessel(), System.currentTimeMillis());
                ben.gesperrt = Berechtigung.BAUEN.maske() | Berechtigung.RENNEN.maske();
                ben.bestaetigt = ben.gesperrt;
                Verbindung lea = new Verbindung("Lea", Rolle.VERWALTER, Krypto.neuerSchluessel(), System.currentTimeMillis());
                Verbindung mama = new Verbindung("Mama_Bauer", Rolle.MITGLIED, Krypto.neuerSchluessel(), System.currentTimeMillis());
                mama.gesperrt = Berechtigung.KAEMPFEN.maske() | Berechtigung.ABBAUEN.maske();
                d.daten().verbindungen.add(ben);
                d.daten().verbindungen.add(lea);
                d.daten().verbindungen.add(mama);
                FamilyLink.speichern();
            });
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new FamilyLinkSeite()));
            ctx.waitTicks(10);
            ctx.takeScreenshot("09_familylink_personen");

            // 10) Person öffnen
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new PersonSeite("Ben_2", Rolle.VERWALTER)));
            ctx.waitTicks(10);
            ctx.takeScreenshot("10_person");

            // 11) Berechtigungen ändern
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new BerechtigungenSeite("Ben_2", Rolle.VERWALTER)));
            ctx.waitTicks(10);
            ctx.takeScreenshot("11_berechtigungen_verwalter");
            boolean geaendert = ctx.computeOnClient(mc -> FamilyLink.dienst().berechtigungSetzen("Ben_2", Berechtigung.ESSEN, false));
            pruefen("Berechtigung ändern", geaendert);
            int maske = ctx.computeOnClient(mc -> FamilyLink.dienst().finden("Ben_2", Rolle.VERWALTER).orElseThrow().gesperrt);
            pruefen("Maske enthält Essen", (maske & Berechtigung.ESSEN.maske()) != 0);
            ctx.waitTicks(10);
            ctx.takeScreenshot("12_berechtigungen_geaendert");

            // 12) Eigene Einschränkungen (Mitglied-Sicht) + Durchsetzung
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new BerechtigungenSeite("Mama_Bauer", Rolle.MITGLIED)));
            ctx.waitTicks(10);
            ctx.takeScreenshot("13_berechtigungen_mitglied");
            pruefen("Abbauen gesperrt", !Durchsetzung.erlaubt(Berechtigung.ABBAUEN));
            pruefen("Kämpfen gesperrt", !Durchsetzung.erlaubt(Berechtigung.KAEMPFEN));
            pruefen("Bauen erlaubt", Durchsetzung.erlaubt(Berechtigung.BAUEN));

            // Abbauen wirklich blockiert?
            welt.getServer().runCommand("gamemode survival Tester");
            ctx.runOnClient(mc -> HandyMod.anzeige().schliessen());
            ctx.waitTicks(5);
            BlockPos unten = ctx.computeOnClient(mc -> mc.player.blockPosition().below());
            boolean abbauStart = ctx.computeOnClient(mc -> mc.gameMode.startDestroyBlock(unten, Direction.UP));
            pruefen("startDestroyBlock wird blockiert", !abbauStart);
            ctx.waitTicks(3);
            ctx.takeScreenshot("14_spiel_ohne_meldungen");

            // Bauen: blockieren, wenn gesperrt
            ctx.runOnClient(mc -> FamilyLink.dienst().finden("Mama_Bauer", Rolle.MITGLIED).orElseThrow().gesperrt
                    |= Berechtigung.BAUEN.maske());
            welt.getServer().runCommand("clear Tester");
            welt.getServer().runCommand("give Tester dirt 4");
            ctx.waitTicks(5);
            // Ziel: Block zwei Felder neben dem Spieler (nicht dort, wo er steht).
            BlockPos ziel = ctx.computeOnClient(mc -> mc.player.blockPosition().below().east(2));
            InteractionResult bauen = ctx.computeOnClient(mc -> {
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(ziel).add(0, 0.5, 0), Direction.UP, ziel, false);
                mc.player.getInventory().setSelectedSlot(0);
                return mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            });
            ctx.waitTicks(5);
            pruefen("Bauen wird blockiert (FAIL)", bauen == InteractionResult.FAIL);
            pruefen("Block wurde nicht gesetzt", ctx.computeOnClient(mc -> mc.level.getBlockState(ziel.above()).isAir()));

            // Pausieren hebt alles auf
            ctx.runOnClient(mc -> FamilyLink.dienst().pausieren("Mama_Bauer", true));
            pruefen("Nach Pause: Abbauen erlaubt", Durchsetzung.erlaubt(Berechtigung.ABBAUEN));
            pruefen("Nach Pause: Bauen erlaubt", Durchsetzung.erlaubt(Berechtigung.BAUEN));
            InteractionResult bauen2 = ctx.computeOnClient(mc -> {
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(ziel).add(0, 0.5, 0), Direction.UP, ziel, false);
                return mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            });
            ctx.waitTicks(10);
            pruefen("Nach Pause: Bauen klappt (" + bauen2 + ")", bauen2 != InteractionResult.FAIL);
            String serverStand = welt.getServer().computeOnServer(srv -> {
                var sp = srv.getPlayerList().getPlayers().get(0);
                return sp.position() + ", " + sp.gameMode() + ", Hand " + sp.getMainHandItem() + ", Feld " + sp.level().getBlockState(ziel.above())
                        + ", Boden " + sp.level().getBlockState(ziel) + ", Wesen " + sp.level().getEntities(sp, new net.minecraft.world.phys.AABB(ziel.above()));
            });
            pruefen("Nach Pause: Block steht (" + ziel + "; Server: " + serverStand + ")",
                    ctx.computeOnClient(mc -> mc.level.getBlockState(ziel.above()).is(Blocks.DIRT)));
            ctx.runOnClient(mc -> FamilyLink.dienst().pausieren("Mama_Bauer", false));

            // 13) Chatfilter: Family-Link-Nachrichten verschwinden, normale bleiben
            int v2 = angezeigt.size();
            welt.getServer().runCommand("tellraw Tester \"[Anna -> mir] FL1 Anna kxyz12 p1f AAAAAAAAAAAAAAAAAAAAAA\"");
            welt.getServer().runCommand("tellraw Tester \"Hallo, ganz normale Nachricht\"");
            ctx.waitTicks(10);
            List<String> neu = new ArrayList<>(angezeigt.subList(v2, angezeigt.size()));
            pruefen("Family-Link-Nachricht im Chat versteckt", neu.stream().noneMatch(s -> s.contains("FL1")));
            pruefen("Normale Nachricht sichtbar", neu.stream().anyMatch(s -> s.contains("ganz normale")));
            pruefen("Gefälschte Nachricht hat nichts verändert",
                    FamilyLink.dienst().finden("Mama_Bauer", Rolle.MITGLIED).orElseThrow().gesperrt
                            == (Berechtigung.KAEMPFEN.maske() | Berechtigung.ABBAUEN.maske() | Berechtigung.BAUEN.maske()));

            // 14) Einstellungen
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new FamilyLinkEinstellungenSeite()));
            ctx.waitTicks(10);
            ctx.takeScreenshot("15_einstellungen");

            // 14b) Schmales Handy (GUI-Größe 3 bei 720p): gleiche Seiten müssen lesbar bleiben
            ctx.runOnClient(mc -> {
                mc.options.guiScale().set(3);
                mc.resizeDisplay();
                HandyIntegration.oeffnen(new AppStoreSeite());
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("16_schmal_appstore");
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new FamilyLinkSeite()));
            ctx.waitTicks(10);
            ctx.takeScreenshot("17_schmal_familylink");
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new BerechtigungenSeite("Ben_2", Rolle.VERWALTER)));
            ctx.waitTicks(10);
            ctx.takeScreenshot("18_schmal_berechtigungen");
            ctx.runOnClient(mc -> {
                mc.options.guiScale().set(2);
                mc.resizeDisplay();
            });

            // 15) Speicherung auf der Festplatte
            ctx.runOnClient(mc -> FamilyLink.speichern());
            String apps = lesen(ordner.resolve("apps.json"));
            String fl = lesen(ordner.resolve("familylink.json"));
            pruefen("apps.json enthält familylink", apps.contains("familylink"));
            pruefen("familylink.json enthält Verbindungen", fl.contains("Ben_2") && fl.contains("Mama_Bauer"));

            // 16) Deinstallieren pausiert alles
            ctx.runOnClient(mc -> inst.deinstallieren("familylink"));
            pruefen("Deinstalliert", !inst.installiert("familylink"));
            pruefen("Nach Deinstallation nichts gesperrt", Durchsetzung.erlaubt(Berechtigung.ABBAUEN));
            ctx.runOnClient(mc -> inst.sofortInstallieren("familylink"));
            pruefen("Neu installiert: Daten noch da", FamilyLink.dienst().finden("Ben_2", Rolle.VERWALTER).isPresent());
            pruefen("Neu installiert: Sperren wieder aktiv", !Durchsetzung.erlaubt(Berechtigung.ABBAUEN));
        }

        bericht();
    }

    private void bericht() {
        StringBuilder sb = new StringBuilder("In-Game-Test HandyMod-Erweiterung\n\n");
        for (String s : ergebnisse) {
            sb.append(s).append('\n');
        }
        sb.append('\n').append(ergebnisse.size() - fehler.size()).append(" von ").append(ergebnisse.size()).append(" bestanden\n");
        try {
            Files.writeString(FabricLoader.getInstance().getGameDir().resolve("ingame-testergebnis.txt"), sb.toString());
        } catch (Exception ignored) {
            // nur Bericht
        }
        System.out.println(sb);
        if (!fehler.isEmpty()) {
            throw new AssertionError("Fehlgeschlagen: " + fehler);
        }
    }

    private static String lesen(Path p) {
        try {
            return Files.readString(p);
        } catch (Exception e) {
            return "";
        }
    }

    private static long zaehlen(java.nio.file.Path ordner) {
        try (var st = java.nio.file.Files.list(ordner)) {
            return st.filter(p -> p.toString().endsWith(".png")).count();
        } catch (Exception e) {
            return -1;
        }
    }

    private static java.nio.file.Path neuestes(java.nio.file.Path ordner) {
        try (var st = java.nio.file.Files.list(ordner)) {
            return st.filter(p -> p.toString().endsWith(".png"))
                    .max(java.util.Comparator.comparingLong(p -> p.toFile().lastModified())).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    /** Mitte des Fotos ist nur Himmel (blau) oder Gras (grün) – dann wäre das Selfie die normale Sicht. */
    private static boolean istHimmelOderWiese(java.nio.file.Path foto) {
        try {
            java.awt.image.BufferedImage b = javax.imageio.ImageIO.read(foto.toFile());
            int c = b.getRGB(b.getWidth() / 2, b.getHeight() / 2);
            int r = (c >> 16) & 255;
            int g = (c >> 8) & 255;
            int bl = c & 255;
            System.out.println("[Test] Selfie Mitte RGB " + r + "," + g + "," + bl);
            return bl > r + 20 || (g > r + 15 && g > bl + 15);
        } catch (Exception e) {
            return true;
        }
    }

    /** Mitte des Fotos ist gelb/golden. */
    private static boolean istGold(java.nio.file.Path foto) {
        if (foto == null) {
            return false;
        }
        try {
            java.awt.image.BufferedImage b = javax.imageio.ImageIO.read(foto.toFile());
            int c = b.getRGB(b.getWidth() / 2, b.getHeight() / 2);
            int r = (c >> 16) & 255;
            int g = (c >> 8) & 255;
            int bl = c & 255;
            System.out.println("[Test] Foto " + b.getWidth() + "x" + b.getHeight() + " Mitte RGB " + r + "," + g + "," + bl);
            return r > 90 && r > bl * 1.6 && g > bl * 1.4; // Gold, auch im Regen etwas dunkler
        } catch (Exception e) {
            return false;
        }
    }

    /** Pixelgram: Posts von anderen sehen, liken, kommentieren, selbst posten, Profile. */
    // ------------------------------------------------------------------ Neu in 0.15.0

    private void neu15Test(ClientGameTestContext ctx, TestSingleplayerContext welt) {
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        try {
            neu15Handy(ctx, welt);
            relayStarten(ctx);
            if (relayProzess == null) {
                pruefen("0.15 Messenger: Relay (HANDY_RELAY_JAR fehlt)", false);
            } else {
                neu15Messenger(ctx);
            }
        } catch (Exception e) {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            pruefen("0.15-Test ohne Ausnahme (" + w.toString().lines().limit(4).toList() + ")", false);
        } finally {
            ctx.runOnClient(mc -> {
                mc.setScreen(null);
                HandyMod.einstellungen().bedienen = altBed;
                if (!HandyMod.anzeige().offen()) {
                    HandyMod.anzeige().umschalten();
                }
                HandyMod.anzeige().home();
            });
            ctx.waitTicks(5);
        }
    }

    /** Zweites Handy mit der neuen Anruf-Technik: schaut zu und schickt zurück, was es von dir sieht. */
    private static final class NeuesHandy implements java.net.http.WebSocket.Listener {
        final java.util.concurrent.LinkedBlockingQueue<com.google.gson.JsonObject> ein = new java.util.concurrent.LinkedBlockingQueue<>();
        private final StringBuilder teil = new StringBuilder();
        private final java.io.ByteArrayOutputStream teilB = new java.io.ByteArrayOutputStream();
        private final java.net.http.WebSocket ws;
        private final java.util.concurrent.ExecutorService senden = java.util.concurrent.Executors.newSingleThreadExecutor();
        final java.util.concurrent.atomic.AtomicInteger wartend = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger bilder = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger ueberServer = new java.util.concurrent.atomic.AtomicInteger();
        volatile de.ja45.handy.erweiterung.messenger.leitung.Gespraech g;
        volatile int b;
        volatile int h;
        volatile int[] letztes;
        volatile boolean echo = true;

        NeuesHandy(String adresse, String name) throws Exception {
            ws = java.net.http.HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(java.net.URI.create(adresse), this)
                    .get(10, java.util.concurrent.TimeUnit.SECONDS);
            warte("hallo");
            senden("{\"t\":\"login\",\"name\":\"" + name + "\",\"protokoll\":2,\"kann\":9}");
            warte("willkommen");
            Thread t = new Thread(() -> {
                while (!ws.isOutputClosed()) {
                    senden("{\"t\":\"ping\"}"); // wie die Mod: Wer zwei Minuten still ist, den trennt der Server
                    try {
                        Thread.sleep(30_000);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }, "Ping-" + name);
            t.setDaemon(true);
            t.start();
        }

        @Override
        public java.util.concurrent.CompletionStage<?> onText(java.net.http.WebSocket w, CharSequence data, boolean last) {
            teil.append(data);
            if (last) {
                com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(teil.toString()).getAsJsonObject();
                teil.setLength(0);
                if (o.has("q")) {
                    senden("{\"t\":\"angekommen\",\"q\":[" + o.get("q").getAsLong() + "]}");
                }
                if ("signal".equals(o.get("t").getAsString()) && g != null) {
                    g.signal(o.get("von").getAsString(), o.getAsJsonObject("d"));
                } else {
                    ein.add(o);
                }
            }
            w.request(1);
            return null;
        }

        @Override
        public java.util.concurrent.CompletionStage<?> onBinary(java.net.http.WebSocket w, java.nio.ByteBuffer data, boolean last) {
            byte[] d = new byte[data.remaining()];
            data.get(d);
            teilB.writeBytes(d);
            if (last) {
                byte[] a = teilB.toByteArray();
                teilB.reset();
                int l = a[1];
                if (g != null) {
                    if (a[2 + l] == 1) {
                        ueberServer.incrementAndGet();
                    }
                    g.binaer(new String(a, 2, l), java.util.Arrays.copyOfRange(a, 2 + l, a.length));
                }
            }
            w.request(1);
            return null;
        }

        void senden(String json) {
            senden.execute(() -> ws.sendText(json, true).join());
        }

        com.google.gson.JsonObject warte(String typ) throws InterruptedException {
            long ende = System.currentTimeMillis() + 15000;
            while (System.currentTimeMillis() < ende) {
                var o = ein.poll(ende - System.currentTimeMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
                if (o != null && typ.equals(o.get("t").getAsString())) {
                    return o;
                }
            }
            return null;
        }

        /** Gespräch beginnen; ab jetzt laufend zuschauen und zurückschicken. */
        void verbinden(String id, String mit) {
            g = new de.ja45.handy.erweiterung.messenger.leitung.Gespraech(id, 1, true, new de.ja45.handy.erweiterung.messenger.leitung.Gespraech.Draht() {
                @Override
                public void signal(String an, com.google.gson.JsonObject d) {
                    var o = new com.google.gson.JsonObject();
                    o.addProperty("t", "signal");
                    o.addProperty("id", id);
                    o.addProperty("an", an);
                    o.add("d", d);
                    senden(o.toString());
                }

                @Override
                public boolean binaer(java.util.List<String> an, byte[] paket, boolean bild) {
                    var a = new java.io.ByteArrayOutputStream();
                    a.write(1);
                    a.write(0);
                    a.writeBytes(paket);
                    wartend.addAndGet(paket.length);
                    senden.execute(() -> {
                        ws.sendBinary(java.nio.ByteBuffer.wrap(a.toByteArray()), true).join();
                        wartend.addAndGet(-paket.length);
                    });
                    return true;
                }

                @Override
                public int wartend() {
                    return wartend.get();
                }
            });
            g.dazu(mit, true);
            var gespraech = g;
            Thread t = new Thread(() -> {
                while (g == gespraech) {
                    var p = gespraech.bilder(mit);
                    var neu = p == null ? null : p.neues();
                    if (neu != null) {
                        bilder.incrementAndGet();
                        b = neu.b;
                        h = neu.h;
                        letztes = neu.px.clone();
                        gespraech.gezeigt(mit, 1280);
                        if (echo) {
                            byte[] roh = new byte[neu.b * neu.h * 4];
                            for (int y = 0; y < neu.h; y++) {
                                for (int x = 0; x < neu.b; x++) {
                                    int v = neu.px[y * neu.b + x];
                                    int o = ((neu.h - 1 - y) * neu.b + x) * 4;
                                    roh[o] = (byte) v;
                                    roh[o + 1] = (byte) (v >> 8);
                                    roh[o + 2] = (byte) (v >> 16);
                                }
                            }
                            gespraech.kamerabild(roh, neu.b, neu.h, System.nanoTime() / 1_000_000);
                        }
                        p.zurueck(neu);
                    }
                    try {
                        Thread.sleep(3);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }, "Test-NeuesHandy");
            t.setDaemon(true);
            t.start();
        }

        /** Schickt ein Bild aus einer Datei (Querformat = geteilter Bildschirm) statt des Echos. */
        void zeigen(java.nio.file.Path datei) throws java.io.IOException {
            var img = javax.imageio.ImageIO.read(datei.toFile());
            byte[] roh = new byte[img.getWidth() * img.getHeight() * 4];
            for (int y = 0; y < img.getHeight(); y++) {
                for (int x = 0; x < img.getWidth(); x++) {
                    int v = img.getRGB(x, y);
                    int o = ((img.getHeight() - 1 - y) * img.getWidth() + x) * 4;
                    roh[o] = (byte) (v >> 16);
                    roh[o + 1] = (byte) (v >> 8);
                    roh[o + 2] = (byte) v;
                }
            }
            echo = false;
            var gespraech = g;
            Thread t = new Thread(() -> {
                while (g == gespraech) {
                    gespraech.kamerabild(roh.clone(), img.getWidth(), img.getHeight(), System.nanoTime() / 1_000_000);
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }, "Test-Zeigen");
            t.setDaemon(true);
            t.start();
        }

        void bildSpeichern(String name) {
            int[] px = letztes;
            if (px == null) {
                return;
            }
            var img = new java.awt.image.BufferedImage(b, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
            for (int i = 0; i < px.length; i++) {
                img.setRGB(i % b, i / b, (px[i] & 255) << 16 | px[i] & 0xFF00 | px[i] >> 16 & 255);
            }
            try {
                javax.imageio.ImageIO.write(img, "png", java.nio.file.Path.of("screenshots", name + ".png").toFile());
            } catch (java.io.IOException e) {
                // egal
            }
        }

        void ende() {
            var alt = g;
            g = null;
            if (alt != null) {
                alt.stopp();
            }
            ws.abort();
            senden.shutdownNow();
        }
    }

    /** Videoanruf in voller Qualität (0.17): direkt, über den Server, mit geschlossenem Handy. */
    private void anruf17Test(ClientGameTestContext ctx, TestSingleplayerContext welt) {
        var ton = new java.util.concurrent.atomic.AtomicInteger();
        var pegel = new java.util.concurrent.atomic.AtomicReference<>(0f);
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        NeuesHandy finn = null;
        try {
            relayStarten(ctx);
            if (relayProzess == null) {
                pruefen("0.17 Anrufe: Relay (HANDY_RELAY_JAR fehlt)", false);
                return;
            }
            de.ja45.handy.erweiterung.messenger.leitung.Strecke.testLokal = true;
            de.ja45.handy.erweiterung.messenger.leitung.Strecke.testBlockiert = false;
            int[] takt = new int[1];
            de.ja45.handy.erweiterung.messenger.ton.Ton.testMikrofon = () -> {
                short[] s = new short[960];
                for (int i = 0; i < 960; i++) {
                    s[i] = (short) (9000 * Math.sin((takt[0]++) * 2 * Math.PI * 440 / 16000));
                }
                return s;
            };
            de.ja45.handy.erweiterung.messenger.ton.Ton.testLautsprecher = b -> {
                ton.incrementAndGet();
                pegel.set(Math.max(pegel.get(), de.ja45.handy.erweiterung.messenger.ton.Ton.pegel(b)));
            };
            String ich = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.ich());
            welt.getServer().runCommand("time set noon");
            ctx.runOnClient(mc -> {
                mc.setScreen(null);
                HandyMod.einstellungen().position = "links";
                mc.player.setYRot(40);
                mc.player.setXRot(4);
                if (!HandyMod.anzeige().offen()) {
                    HandyMod.anzeige().umschalten();
                }
                HandyMod.anzeige().home();
                de.ja45.handy.erweiterung.messenger.Relay.videoQualitaet(1);
                de.ja45.handy.erweiterung.messenger.Relay.anrufDirekt(true);
            });
            finn = new NeuesHandy("ws://127.0.0.1:" + relayPort, "Finn");
            finn.senden("{\"t\":\"anfrage\",\"an\":\"" + ich + "\"}");
            ctx.waitTicks(20);
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.annehmen("Finn"));
            pruefen("0.17 Anrufe: befreundet", finn.warte("neuer_freund") != null);
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> {
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufSeite());
                de.ja45.handy.erweiterung.messenger.Anrufe.anrufen("Finn", true);
            });
            var klingelt = finn.warte("anruf");
            pruefen("0.17 Anrufe: Videoanruf klingelt bei Finn", klingelt != null && klingelt.get("video").getAsBoolean());
            String id = klingelt.get("id").getAsString();
            ctx.waitTicks(20);
            finn.senden("{\"t\":\"anruf_annehmen\",\"id\":\"" + id + "\"}");
            var verbunden = finn.warte("anruf_verbunden");
            pruefen("0.17 Anrufe: Server meldet neue Technik (" + verbunden + ")", verbunden != null && verbunden.get("kann").getAsInt() >= 8);
            finn.verbinden(id, ich);
            long t0 = System.nanoTime();
            ctx.waitTicks(100);
            boolean direkt = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.gespraech() != null
                    && de.ja45.handy.erweiterung.messenger.Anrufe.gespraech().direkt("Finn"));
            pruefen("0.17 Anrufe: direkt verbunden", direkt && finn.g.direkt(ich));
            ergebnisZeile("0.17 Anrufe: " + finn.bilder.get() + " Bilder in " + (System.nanoTime() - t0) / 1_000_000 + " ms");
            pruefen("0.17 Anrufe: Extrabild der Kamera ohne Fehler", !de.ja45.handy.erweiterung.kamera.KameraLive.testExtraKaputt());
            anrufMessen(ctx, finn, "direkt");
            ctx.takeScreenshot("anruf17_01_direkt");
            finn.bildSpeichern("anruf17_bild_direkt");
            pruefen("0.17 Anrufe: Finn sieht dich scharf (" + finn.b + "×" + finn.h + ")", finn.h >= 512);
            pruefen("0.17 Anrufe: du siehst Finn", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.gegenueberAktiv()));
            // Einzelheiten antippen
            ctx.runOnClient(mc -> HandyMod.einstellungen().bedienen = "umschalten");
            ctx.runOnClient(mc -> mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige())));
            ctx.waitTicks(10);
            float faktor = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
            float[] schild = flaechen(ctx).stream().filter(f -> Math.abs(f[3] - 15 * faktor) < 1).findFirst().orElse(null);
            if (schild != null) {
                mausKlick(ctx, schild);
                ctx.waitTicks(10);
            }
            ctx.takeScreenshot("anruf17_02_einzelheiten");
            pruefen("0.17 Anrufe: Qualitätsanzeige zeigt beim Antippen Einzelheiten", schild != null && ctx.computeOnClient(mc ->
                    HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.messenger.AnrufSeite a && a.details()));
            // Ton in beide Richtungen
            ton.set(0);
            pegel.set(0f);
            int da = 0;
            for (int i = 0; i < 100; i++) {
                short[] s = new short[960];
                for (int k = 0; k < 960; k++) {
                    s[k] = (short) (9000 * Math.sin((i * 960 + k) * 2 * Math.PI * 660 / 48000));
                }
                finn.g.mikrofon(s);
                short[] o = finn.g.ton(ich).naechster();
                if (o != null && de.ja45.handy.erweiterung.messenger.leitung.TonPuffer.pegel(o) > 0.2f) {
                    da++;
                }
                Thread.sleep(19);
                if (i % 4 == 0) {
                    ctx.waitTick();
                }
            }
            ctx.waitTicks(5);
            pruefen("0.17 Anrufe: Stimme von Finn kommt an (" + ton.get() + " Blöcke, Pegel " + pegel.get() + ")", ton.get() >= 15 && pegel.get() > 0.3f);
            pruefen("0.17 Anrufe: dein Mikrofon kommt bei Finn an (" + da + " Blöcke)", da > 40);
            // Handy zu: das Bild läuft weiter
            ctx.runOnClient(mc -> {
                mc.setScreen(null);
                HandyMod.anzeige().umschalten();
            });
            ctx.waitTicks(20);
            int vorher = finn.bilder.get();
            ctx.waitTicks(40);
            int zu = finn.bilder.get() - vorher;
            ctx.takeScreenshot("anruf17_03_handy_zu");
            pruefen("0.17 Anrufe: Kamera läuft mit geschlossenem Handy weiter (" + zu + " Bilder)", zu > 5);
            // Rückkamera
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().umschalten();
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufSeite());
                de.ja45.handy.erweiterung.messenger.Anrufe.kameraDrehen();
            });
            ctx.waitTicks(30);
            anrufMessen(ctx, finn, "Rückkamera");
            ctx.takeScreenshot("anruf17_04_rueckkamera");
            finn.bildSpeichern("anruf17_bild_rueck");
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.kameraDrehen());
            schirmTest(ctx, finn);
            // Direkter Weg fällt aus: der Server übernimmt
            finn.ueberServer.set(0);
            de.ja45.handy.erweiterung.messenger.leitung.Strecke.testBlockiert = true;
            ctx.waitTicks(110);
            vorher = finn.bilder.get();
            anrufMessen(ctx, finn, "Server");
            pruefen("0.17 Anrufe: Ausfall des direkten Wegs – der Server übernimmt (" + finn.ueberServer.get() + " Bilder über den Server)",
                    finn.ueberServer.get() > 10 && finn.bilder.get() > vorher + 5);
            ctx.takeScreenshot("anruf17_05_server");
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerEinstellungenSeite()));
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> {
                for (int i = 0; i < 40; i++) {
                    HandyMod.anzeige().aktuelle().rad(-3, HandyMod.anzeige());
                }
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("anruf17_06_einstellungen");
            // Datenbremse: Stufe 2 = kein Bild mehr über den Server
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.messenger.Relay.testDaten(2, 91);
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufSeite());
            });
            ctx.waitTicks(20);
            int b2 = finn.ueberServer.get();
            ctx.waitTicks(80);
            ctx.takeScreenshot("schirm18_06_nur_ton");
            pruefen("0.18 Datenbremse: kein Bild mehr über den Server (" + (finn.ueberServer.get() - b2) + ")", finn.ueberServer.get() == b2);
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.testDaten(0, 12));
            finn.senden("{\"t\":\"anruf_ende\",\"id\":\"" + id + "\"}");
            ctx.waitTicks(15);
            pruefen("0.17 Anrufe: aufgelegt, Kamera frei", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.gespraech() == null
                    && !de.ja45.handy.erweiterung.kamera.KameraLive.selfie()));
            String protokoll = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.AnrufProtokoll.text());
            java.nio.file.Files.writeString(java.nio.file.Path.of("anruf-protokoll.txt"), protokoll);
            pruefen("0.18 Protokoll: Verlauf da, ohne Namen und Adressen", protokoll.contains("direkt verbunden") && protokoll.contains("zurück auf den Server")
                    && protokoll.contains("Bildschirm teilen an") && !protokoll.contains("Finn") && !protokoll.contains(ich) && !protokoll.contains("127.0.0"));
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufListeSeite()));
            ctx.waitTicks(10);
            ctx.takeScreenshot("schirm18_07_anrufliste");
            finn.g.stopp();
            finn.g = null;
            de.ja45.handy.erweiterung.messenger.leitung.Strecke.testBlockiert = false;
            sprachanrufMitSchirm(ctx, finn, ich);
            gruppeMitSchirm(ctx, finn, ich);
        } catch (Exception e) {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            pruefen("0.17-Anruftest ohne Ausnahme (" + w.toString().lines().limit(5).toList() + ")", false);
        } finally {
            if (finn != null) {
                finn.ende();
            }
            de.ja45.handy.erweiterung.messenger.leitung.Strecke.testLokal = false;
            de.ja45.handy.erweiterung.messenger.leitung.Strecke.testBlockiert = false;
            de.ja45.handy.erweiterung.messenger.ton.Ton.testMikrofon = null;
            de.ja45.handy.erweiterung.messenger.ton.Ton.testLautsprecher = null;
            ctx.runOnClient(mc -> {
                mc.setScreen(null);
                HandyMod.einstellungen().bedienen = altBed;
                if (de.ja45.handy.erweiterung.messenger.Anrufe.zustand() != de.ja45.handy.erweiterung.messenger.Anrufe.Zustand.KEINER) {
                    de.ja45.handy.erweiterung.messenger.Anrufe.auflegen();
                }
                if (!HandyMod.anzeige().offen()) {
                    HandyMod.anzeige().umschalten();
                }
                HandyMod.anzeige().home();
            });
            ctx.waitTicks(10);
        }
    }

    /** Bilder für die Info-Seite: ein Freund teilt seinen Bildschirm (Dorf), du schaust zu. Prüft nebenbei den Empfang fremder Bilder. */
    private void werbung(ClientGameTestContext ctx, TestSingleplayerContext welt) {
        NeuesHandy finn = null;
        try {
            relayStarten(ctx);
            de.ja45.handy.erweiterung.messenger.leitung.Strecke.testLokal = true;
            String ich = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.ich());
            ctx.getInput().resizeWindow(1920, 1080);
            ctx.runOnClient(mc -> {
                mc.options.guiScale().set(3);
                mc.resizeDisplay();
                de.ja45.handy.erweiterung.visuals.Visuals.setzenAn("watermark", false);
                HandyMod.einstellungen().position = "rechts";
                if (HandyMod.anzeige().offen()) {
                    HandyMod.anzeige().umschalten();
                }
            });
            var server = welt.getServer();
            de.ja45.handy.erweiterung.messenger.ton.Ton.testMikrofon = () -> new short[960];
            de.ja45.handy.erweiterung.messenger.ton.Ton.testLautsprecher = b -> { };
            server.runCommand("gamerule minecraft:show_advancement_messages false");
            server.runCommand("time set 1500");
            server.runCommand("forceload add -40 -40 120 120");
            ctx.waitTicks(40);
            server.runCommand("place structure minecraft:village_plains 48 -60 48");
            ctx.waitTicks(100);
            server.runCommand("give @p minecraft:diamond_sword");
            server.runCommand("give @p minecraft:bow");
            server.runCommand("give @p minecraft:cooked_beef 32");
            server.runCommand("give @p minecraft:torch 64");
            server.runCommand("give @p minecraft:oak_planks 64");
            int[][] orte = {{14, -50, 14, 48}, {90, -52, 40, 48}, {48, -51, 100, 48}, {20, -54, 60, 50}, {60, -55, 10, 50}};
            for (int i = 0; i < orte.length; i++) {
                server.runCommand("setblock " + orte[i][0] + " " + (orte[i][1] - 1) + " " + orte[i][2] + " minecraft:barrier");
                server.runCommand("tp @p " + orte[i][0] + ".5 " + orte[i][1] + " " + orte[i][2] + ".5 facing " + orte[i][3] + " -58 " + orte[i][3]);
                ctx.waitTicks(60);
                ctx.takeScreenshot("werbung_ort" + i);
            }
            int ortFinn = Integer.parseInt(System.getenv().getOrDefault("HANDY_ORT_FINN", "0"));
            int ortIch = Integer.parseInt(System.getenv().getOrDefault("HANDY_ORT_ICH", "1"));
            server.runCommand("tp @p " + orte[ortFinn][0] + ".5 " + orte[ortFinn][1] + " " + orte[ortFinn][2] + ".5 facing " + orte[ortFinn][3] + " -58 " + orte[ortFinn][3]);
            ctx.waitTicks(80);
            java.nio.file.Path dorf = ctx.takeScreenshot("werbung_dorf");
            server.runCommand("clear @p");
            server.runCommand("give @p minecraft:iron_pickaxe");
            server.runCommand("give @p minecraft:cobblestone 40");
            server.runCommand("give @p minecraft:bread 9");
            server.runCommand("tp @p " + orte[ortIch][0] + ".5 " + orte[ortIch][1] + " " + orte[ortIch][2] + ".5 facing " + orte[ortIch][3] + " -58 " + orte[ortIch][3]);
            ctx.waitTicks(60);
            finn = new NeuesHandy("ws://127.0.0.1:" + relayPort, "Finn");
            finn.senden("{\"t\":\"anfrage\",\"an\":\"" + ich + "\"}");
            ctx.waitTicks(20);
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.annehmen("Finn"));
            finn.warte("neuer_freund");
            ctx.waitTicks(130); // Mitteilungen dazu sind wieder weg
            ctx.runOnClient(mc -> {
                mc.gui.getChat().clearMessages(true);
                HandyMod.anzeige().umschalten();
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufSeite());
                de.ja45.handy.erweiterung.messenger.Anrufe.anrufen("Finn", true);
            });
            String id = finn.warte("anruf").get("id").getAsString();
            finn.senden("{\"t\":\"anruf_annehmen\",\"id\":\"" + id + "\"}");
            finn.warte("anruf_verbunden");
            finn.verbinden(id, ich);
            // Handy zu, wenn Finn anfängt: es kommt eine Mitteilung
            ctx.runOnClient(mc -> HandyMod.anzeige().umschalten());
            ctx.waitTicks(20);
            finn.zeigen(dorf);
            for (int i = 0; i < 60 && !ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.gespraech().zeigtQuer("Finn")); i++) {
                ctx.waitTick();
            }
            ctx.waitTicks(5);
            ctx.takeScreenshot("werbung_0_mitteilung");
            pruefen("Werbung: Mitteilung, dass Finn teilt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().stream()
                    .anyMatch(m -> m.text().contains("Teilt den Bildschirm"))));
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.zurueck());
            ctx.waitTicks(80);
            ctx.takeScreenshot("werbung_1_handy");
            pruefen("Werbung: Mitteilung führt bei geschlossenem Handy zurück in den Anruf", ctx.computeOnClient(mc -> HandyMod.anzeige().offen()
                    && HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.messenger.AnrufSeite));
            pruefen("Werbung: fremder Bildschirm kommt an", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.gespraech().zeigtQuer("Finn")));
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.SchirmGross.umschalten());
            ctx.waitTicks(80);
            ctx.takeScreenshot("werbung_2_gross");
            ctx.runOnClient(mc -> HandyMod.anzeige().umschalten());
            ctx.waitTicks(60);
            ctx.takeScreenshot("werbung_3_ecke");
        } catch (Exception e) {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            pruefen("Werbung ohne Ausnahme (" + w.toString().lines().limit(5).toList() + ")", false);
        } finally {
            de.ja45.handy.erweiterung.messenger.ton.Ton.testMikrofon = null;
            de.ja45.handy.erweiterung.messenger.ton.Ton.testLautsprecher = null;
            if (finn != null) {
                finn.ende();
            }
            de.ja45.handy.erweiterung.messenger.leitung.Strecke.testLokal = false;
        }
    }

    private static void shader(ClientGameTestContext ctx, String pack) {
        ctx.runOnClient(mc -> {
            try {
                Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
                Object config = iris.getMethod("getIrisConfig").invoke(null);
                config.getClass().getMethod("setShaderPackName", String.class).invoke(config, pack);
                config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, pack != null);
                config.getClass().getMethod("save").invoke(config);
                iris.getMethod("reload").invoke(null);
            } catch (ReflectiveOperationException e) {
                e.printStackTrace();
                throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        });
        ctx.waitTicks(40);
    }

    /** Kameras, Videoanruf, Arm und Bildschirm teilen mit Iris-Shadern (nur mit HANDY_MIT_IRIS=Ordner mit Iris, Sodium und Shaderpacks). */
    private void shaderTest(ClientGameTestContext ctx, TestSingleplayerContext welt) {
        NeuesHandy finn = null;
        try {
            java.nio.file.Files.createDirectories(java.nio.file.Path.of("shaderpacks"));
            List<String> packs = new java.util.ArrayList<>();
            try (var l = java.nio.file.Files.list(java.nio.file.Path.of(System.getenv("HANDY_MIT_IRIS")))) {
                for (var f : l.filter(p -> p.toString().endsWith(".zip")).sorted().toList()) {
                    java.nio.file.Files.copy(f, java.nio.file.Path.of("shaderpacks", f.getFileName().toString()),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    packs.add(f.getFileName().toString());
                }
            }
            relayStarten(ctx);
            de.ja45.handy.erweiterung.messenger.leitung.Strecke.testLokal = true;
            String ich = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.ich());
            welt.getServer().runCommand("time set 2000");
            welt.getServer().runCommand("summon minecraft:pig ^ ^ ^5");
            welt.getServer().runCommand("setblock ~3 ~ ~3 minecraft:oak_log");
            finn = new NeuesHandy("ws://127.0.0.1:" + relayPort, "Finn");
            finn.senden("{\"t\":\"anfrage\",\"an\":\"" + ich + "\"}");
            ctx.waitTicks(20);
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.annehmen("Finn"));
            finn.warte("neuer_freund");
            packs.add(0, null); // zum Vergleich ohne Shader
            if (System.getenv("HANDY_SHADER_KLEIN") != null) {
                ctx.getInput().resizeWindow(854, 480); // schwere Packs rechnen hier sonst minutenlang
                ctx.waitTicks(10);
            }
            for (String pack : packs) {
                String n = pack == null ? "ohne" : pack.replaceAll("[^A-Za-z].*", "").toLowerCase(java.util.Locale.ROOT);
                shader(ctx, pack);
                ctx.runOnClient(mc -> {
                    mc.setScreen(null);
                    HandyMod.einstellungen().position = "rechts";
                    mc.player.setYRot(40);
                    mc.player.setXRot(4);
                    if (HandyMod.anzeige().offen()) {
                        HandyMod.anzeige().umschalten();
                    }
                });
                ctx.waitTicks(20);
                ctx.takeScreenshot("shader_" + n + "_1_normal");
                // Kamera-App: Das Extrabild darf im normalen Bild keine Spuren hinterlassen (Kantenglättung über mehrere Bilder)
                ctx.runOnClient(mc -> {
                    HandyMod.anzeige().umschalten();
                    HandyMod.anzeige().home();
                    HandyIntegration.oeffnen(new de.ja45.handy.mod.ui.seiten.KameraSeite());
                    de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(true);
                });
                ctx.waitTicks(30);
                ctx.takeScreenshot("shader_" + n + "_1b_selfie");
                ctx.runOnClient(mc -> {
                    de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(false);
                    de.ja45.handy.erweiterung.kamera.KameraLive.setzeZoom(8);
                });
                ctx.waitTicks(30);
                ctx.takeScreenshot("shader_" + n + "_1c_zoom");
                ctx.runOnClient(mc -> {
                    de.ja45.handy.erweiterung.kamera.KameraLive.setzeZoom(1);
                    HandyMod.anzeige().umschalten();
                });
                ctx.waitTicks(10);
                if (ctx.computeOnClient(mc -> mc.getFps()) < 5) {
                    ergebnisZeile("Shader " + n + ": zu langsam für einen Anruf in dieser Testumgebung");
                    continue;
                }
                ctx.runOnClient(mc -> {
                    HandyMod.anzeige().umschalten();
                    HandyMod.anzeige().home();
                    HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufSeite());
                    de.ja45.handy.erweiterung.messenger.Anrufe.anrufen("Finn", true);
                });
                String id = finn.warte("anruf").get("id").getAsString();
                finn.senden("{\"t\":\"anruf_annehmen\",\"id\":\"" + id + "\"}");
                finn.warte("anruf_verbunden");
                finn.verbinden(id, ich);
                ctx.waitTicks(60);
                anrufMessen(ctx, finn, "Shader " + n);
                ctx.takeScreenshot("shader_" + n + "_2_selfie");
                finn.bildSpeichern("shader_" + n + "_bild_selfie");
                ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.kameraDrehen());
                ctx.waitTicks(40);
                finn.bildSpeichern("shader_" + n + "_bild_rueck");
                ctx.runOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.setzeZoom(4));
                ctx.waitTicks(40);
                ctx.takeScreenshot("shader_" + n + "_3_zoom");
                finn.bildSpeichern("shader_" + n + "_bild_zoom");
                ctx.runOnClient(mc -> {
                    de.ja45.handy.erweiterung.messenger.Anrufe.kameraDrehen();
                    de.ja45.handy.erweiterung.messenger.Anrufe.bildschirmTeilen(true);
                });
                ctx.waitTicks(50);
                finn.bildSpeichern("shader_" + n + "_bild_schirm");
                pruefen("Shader " + n + ": Extrabild ohne Fehler, Bildschirm kommt an (" + finn.b + "×" + finn.h + ")",
                        !de.ja45.handy.erweiterung.kamera.KameraLive.testExtraKaputt() && finn.b > finn.h);
                finn.senden("{\"t\":\"anruf_ende\",\"id\":\"" + id + "\"}");
                ctx.waitTicks(10);
                finn.g.stopp();
                finn.g = null;
                finn.ein.clear();
                ctx.runOnClient(mc -> {
                    mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                });
                ctx.waitTicks(20);
                ctx.takeScreenshot("shader_" + n + "_4_f5");
                ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            }
        } catch (Exception e) {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            pruefen("Shader-Test ohne Ausnahme (" + w.toString().lines().limit(5).toList() + ")", false);
        } finally {
            if (finn != null) {
                finn.ende();
            }
            de.ja45.handy.erweiterung.messenger.leitung.Strecke.testLokal = false;
        }
    }

    /** Knopf in der unteren Reihe eines Videoanrufs antippen (0 = Stumm … 4 = Auflegen). */
    private void anrufKnopf(ClientGameTestContext ctx, int nr) {
        float f = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
        var l = flaechen(ctx).stream().filter(a -> Math.abs(a[2] - 28 * f) < 1 && Math.abs(a[3] - 28 * f) < 1)
                .sorted(java.util.Comparator.comparingDouble(a -> a[0])).toList();
        if (l.size() > nr) {
            mausKlick(ctx, l.get(nr));
        }
        ctx.waitTicks(4);
    }

    /** „Teilen“ in der Rückfrage bestätigen: der zuletzt gezeichnete Knopf der Karte. */
    private void teilenBestaetigen(ClientGameTestContext ctx) {
        float f = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
        var l = flaechen(ctx).stream().filter(a -> Math.abs(a[3] - 16 * f) < 1).toList();
        if (!l.isEmpty()) {
            mausKlick(ctx, l.get(l.size() - 1));
        }
        ctx.waitTicks(4);
    }

    private void bedienen(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> {
            HandyMod.einstellungen().bedienen = "umschalten";
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(15);
    }

    /** 0.18: Bildschirm teilen im laufenden Videoanruf; Finn schickt zurück, was er sieht (so ist auch die Empfangsseite dran). */
    private void schirmTest(ClientGameTestContext ctx, NeuesHandy finn) {
        ctx.runOnClient(mc -> {
            HandyMod.einstellungen().position = "rechts";
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufSeite());
        });
        bedienen(ctx);
        anrufKnopf(ctx, 3);
        ctx.takeScreenshot("schirm18_01_frage");
        pruefen("0.18 Teilen: erst nach der Rückfrage", ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.messenger.Anrufe.bildschirm()));
        teilenBestaetigen(ctx);
        pruefen("0.18 Teilen: läuft", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.bildschirm()));
        ctx.waitTicks(60);
        anrufMessen(ctx, finn, "Bildschirm");
        ctx.takeScreenshot("schirm18_02_geteilt");
        finn.bildSpeichern("schirm18_bild_handy");
        pruefen("0.18 Teilen: Finn sieht Querformat (" + finn.b + "×" + finn.h + ")", finn.b * 9 == finn.h * 16);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.SchirmGross.umschalten());
        ctx.waitTicks(40);
        ctx.takeScreenshot("schirm18_03_gross");
        ctx.runOnClient(mc -> mc.setScreen(null)); // Handy wieder schräg in der Hand
        ctx.waitTicks(20);
        ctx.takeScreenshot("schirm18_03b_gross_schraeg");
        int[] gross = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.SchirmGross.flaeche());
        int breiteGui = ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledWidth());
        pruefen("0.18 Teilen: groß neben dem schräg gehaltenen Handy (" + java.util.Arrays.toString(gross) + " von " + breiteGui + ")",
                gross != null && gross[2] > breiteGui * 0.4 && gross[0] + gross[2] < breiteGui * 0.68);
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.anzeige().umschalten();
        });
        ctx.waitTicks(20);
        ctx.takeScreenshot("schirm18_04_handy_zu");
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.messenger.SchirmGross.umschalten();
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        });
        ctx.waitTicks(40);
        finn.bildSpeichern("schirm18_bild_inventar");
        ctx.takeScreenshot("schirm18_05_inventar");
        int vorher = finn.bilder.get();
        ctx.waitTicks(40);
        pruefen("0.18 Teilen: läuft mit offenem Inventar und geschlossenem Handy weiter", finn.bilder.get() > vorher + 5);
        // Handy wieder auf: der Sperrbildschirm zeigt „Bildschirm geteilt“ mit Stopp
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.anzeige().umschalten();
        });
        bedienen(ctx);
        ctx.takeScreenshot("schirm18_05b_sperrbildschirm");
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.AnrufRueckkehr.zurueck());
        ctx.waitTicks(5);
        anrufKnopf(ctx, 3);
        ctx.waitTicks(40);
        pruefen("0.18 Teilen: beendet, Kamera wieder im Hochformat (" + finn.b + "×" + finn.h + ")",
                ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.messenger.Anrufe.bildschirm()) && finn.h > finn.b);
        ctx.runOnClient(mc -> mc.setScreen(null));
    }

    /** 0.18: Aus einem Sprachanruf heraus teilen, und Finn schaltet seine Kamera dazu. */
    private void sprachanrufMitSchirm(ClientGameTestContext ctx, NeuesHandy finn, String ich) throws Exception {
        finn.ein.clear();
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufSeite());
            de.ja45.handy.erweiterung.messenger.Anrufe.anrufen("Finn", false);
        });
        var klingelt = finn.warte("anruf");
        String id = klingelt.get("id").getAsString();
        finn.senden("{\"t\":\"anruf_annehmen\",\"id\":\"" + id + "\"}");
        finn.warte("anruf_verbunden");
        finn.verbinden(id, ich);
        ctx.waitTicks(40);
        ctx.takeScreenshot("schirm18_08_sprachanruf");
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.bildschirmTeilen(true));
        var status = finn.warte("video_status");
        ctx.waitTicks(60);
        pruefen("0.18 Sprachanruf: Bildschirm dazugeschaltet (" + finn.b + "×" + finn.h + ", " + status + ")", status != null && finn.b > finn.h
                && ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.video() && !de.ja45.handy.erweiterung.messenger.Anrufe.eigeneKamera()));
        finn.senden("{\"t\":\"video_status\",\"id\":\"" + id + "\",\"an\":true}");
        ctx.waitTicks(20);
        pruefen("0.18 Sprachanruf: Bild von Finn ist zu sehen", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.gegenueberKamera()
                && de.ja45.handy.erweiterung.messenger.Anrufe.gegenueberAktiv()));
        ctx.takeScreenshot("schirm18_09_dazugeschaltet");
        finn.senden("{\"t\":\"anruf_ende\",\"id\":\"" + id + "\"}");
        ctx.waitTicks(15);
        pruefen("0.18 Sprachanruf: aufgelegt, nichts wird mehr geteilt", ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.messenger.SchirmGross.teilt()
                && !de.ja45.handy.erweiterung.kamera.KameraLive.selfie()));
        finn.g.stopp();
        finn.g = null;
    }

    /** 0.18: Bildschirm im Gruppenanruf. */
    private void gruppeMitSchirm(ClientGameTestContext ctx, NeuesHandy finn, String ich) throws Exception {
        finn.ein.clear();
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.gruppeAnlegen("Bautrupp", List.of("Finn")));
        ctx.waitTicks(15);
        String gid = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.gruppen().stream().filter(g -> g.name().equals("Bautrupp"))
                .findFirst().orElseThrow().id());
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.messenger.GruppenAnruf.starten(gid, true);
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.GruppenAnrufSeite());
        });
        String id = finn.warte("gruppenanruf").get("id").getAsString();
        finn.senden("{\"t\":\"gruppenanruf_beitreten\",\"id\":\"" + id + "\"}");
        ctx.waitTicks(10);
        finn.verbinden(id, ich);
        finn.senden("{\"t\":\"video_status\",\"id\":\"" + id + "\",\"an\":true}");
        ctx.waitTicks(80);
        ctx.takeScreenshot("schirm18_10_gruppe_kamera");
        bedienen(ctx);
        anrufKnopf(ctx, 3);
        ctx.takeScreenshot("schirm18_11_gruppe_frage");
        teilenBestaetigen(ctx);
        ctx.waitTicks(70);
        ctx.takeScreenshot("schirm18_12_gruppe_geteilt");
        pruefen("0.18 Gruppe: Finn sieht deinen Bildschirm (" + finn.b + "×" + finn.h + ")", finn.b > finn.h
                && ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.GruppenAnruf.bildschirm()));
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.SchirmGross.umschalten());
        ctx.waitTicks(20);
        ctx.takeScreenshot("schirm18_13_gruppe_gross");
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            de.ja45.handy.erweiterung.messenger.GruppenAnruf.verlassen();
        });
        ctx.waitTicks(10);
        pruefen("0.18 Gruppe: verlassen, nichts wird mehr geteilt", ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.messenger.SchirmGross.teilt()
                && !de.ja45.handy.erweiterung.messenger.SchirmGross.an()));
    }

    private void anrufMessen(ClientGameTestContext ctx, NeuesHandy finn, String was) {
        int b0 = finn.bilder.get();
        long f0 = de.ja45.handy.erweiterung.kamera.AnrufKamera.aufnahmen();
        long t0 = System.nanoTime();
        ctx.waitTicks(80);
        double s = (System.nanoTime() - t0) / 1e9;
        String mehr = ctx.computeOnClient(mc -> {
            var g = de.ja45.handy.erweiterung.messenger.Anrufe.gespraech();
            return g == null ? "" : ", Minecraft " + mc.getFps() + " fps, erlaubt " + g.kbit("Finn") + " kbit/s, " + g.wahl() + ", " + Math.round(g.msJeMio())
                    + " ms je Mio Pixel, Vollbilder " + g.vollbilder() + ", bei dir " + de.ja45.handy.erweiterung.messenger.Anrufe.empfangFps() + " fps";
        });
        ergebnisZeile(String.format(java.util.Locale.ROOT, "Videoanruf %s: Finn sieht %.1f Bilder/s (%d×%d), Kamera %.1f/s%s", was,
                (finn.bilder.get() - b0) / s, finn.b, finn.h, (de.ja45.handy.erweiterung.kamera.AnrufKamera.aufnahmen() - f0) / s, mehr));
    }

    /** Der eigene Arm im Selfie und in der F5-Ansicht (0.16). */
    private void armTest(ClientGameTestContext ctx, TestSingleplayerContext welt) {
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        String altPos = ctx.computeOnClient(mc -> HandyMod.einstellungen().position);
        welt.getServer().runCommand("time set noon");
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.einstellungen().bedienen = "umschalten";
            HandyMod.einstellungen().position = "links";
            mc.player.setYRot(40);
            mc.player.setXRot(0);
            if (!HandyMod.anzeige().offen()) {
                HandyMod.anzeige().umschalten();
            }
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.mod.ui.seiten.KameraSeite());
            de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(true);
        });
        ctx.waitTicks(40);
        ctx.takeScreenshot("arm_01_selfie_links");
        selfieFoto(ctx, "arm_foto_01_links");
        var h = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.SelbstArm.testHaltung());
        pruefen("Selfie: Arm streckt sich zur Kamera (" + h + ")", h != null && h.dehnung() > 1.05f && h.x() < -0.9f);
        // nach dem Stehen in andere Richtungen: Kopf und Arm bleiben an der Kamera
        ctx.runOnClient(mc -> mc.player.setXRot(35));
        ctx.waitTicks(15);
        selfieFoto(ctx, "arm_foto_02_blick_runter");
        ctx.runOnClient(mc -> mc.player.setXRot(-35));
        ctx.waitTicks(15);
        selfieFoto(ctx, "arm_foto_03_blick_hoch");
        ctx.runOnClient(mc -> {
            mc.player.setXRot(0);
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("arm_04_selfie_bedienen");
        // Ziehen im Sucher
        float vorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.SelfieWinkel.seite());
        float[] knopf = flaechen(ctx).stream().max(java.util.Comparator.comparingDouble((float[] f) -> f[1] + f[3])).orElseThrow();
        double skala = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
        int[] lage = ctx.computeOnClient(mc -> {
            var z = (de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
            return new int[] {Math.round(z.handyErweiterung$ursprungX()), Math.round(z.handyErweiterung$ursprungY())};
        });
        double mx = (lage[0] + 50) * skala;
        double my = (knopf[1] - 90) * skala;
        ctx.getInput().setCursorPos(mx, my);
        ctx.waitTicks(3);
        ctx.getInput().holdMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
        for (int i = 1; i <= 6; i++) {
            ctx.getInput().setCursorPos(mx + i * 7 * skala, my - i * 4 * skala);
            ctx.waitTicks(2);
        }
        ctx.getInput().releaseMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(12);
        float nachher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.SelfieWinkel.seite());
        ctx.takeScreenshot("arm_05_gezogen");
        selfieFoto(ctx, "arm_foto_05_gezogen");
        pruefen("Selfie: Ziehen im Sucher bewegt das Handy (" + vorher + " -> " + nachher + ")", nachher > vorher + 10);
        // andere Hand, mit Rüstung und Item
        welt.getServer().runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
        welt.getServer().runCommand("item replace entity @a armor.head with minecraft:golden_helmet");
        welt.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        welt.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.anzeige().home();
        });
        ctx.waitTicks(35);
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.mod.ui.seiten.KameraSeite()));
        ctx.waitTicks(25);
        selfieFoto(ctx, "arm_foto_06_ruestung_links");
        ctx.runOnClient(mc -> HandyMod.einstellungen().position = "rechts");
        ctx.waitTicks(20);
        ctx.takeScreenshot("arm_07_rechts");
        selfieFoto(ctx, "arm_foto_07_ruestung_rechts");
        ctx.getInput().holdKey(o -> o.keyShift);
        ctx.waitTicks(15);
        selfieFoto(ctx, "arm_foto_08_schleichen");
        ctx.getInput().releaseKey(o -> o.keyShift);
        for (String r : List.of("armor.chest", "armor.head", "weapon.mainhand", "weapon.offhand")) {
            welt.getServer().runCommand("item replace entity @a " + r + " with minecraft:air");
        }
        ctx.runOnClient(mc -> {
            HandyMod.einstellungen().position = "links";
            de.ja45.handy.erweiterung.messenger.SnapKamera.zuruecksetzen();
            de.ja45.handy.erweiterung.messenger.SnapKamera.zubehoer = "zub_krone";
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(1));
        });
        ctx.waitTicks(30);
        ctx.takeScreenshot("arm_09_messenger_krone");
        // F5
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.messenger.SnapKamera.zuruecksetzen();
            de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(false);
            HandyMod.anzeige().home();
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        });
        ctx.waitTicks(25);
        ctx.takeScreenshot("arm_10_f5_hinten");
        pruefen("F5: Figur hält das Handy", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.SelbstArm.testF5()));
        // von hinten oben: der kleine Bildschirm zeigt dasselbe wie das Handy
        int fov = ctx.computeOnClient(mc -> mc.options.fov().get());
        ctx.runOnClient(mc -> {
            mc.options.fov().set(30);
            mc.player.setXRot(62);
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("arm_10b_f5_oben");
        ctx.runOnClient(mc -> {
            mc.options.fov().set(fov);
            mc.player.setXRot(0);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("arm_11_f5_vorn");
        ctx.runOnClient(mc -> HandyMod.einstellungen().position = "rechts");
        ctx.waitTicks(15);
        ctx.takeScreenshot("arm_12_f5_vorn_rechts");
        ctx.runOnClient(mc -> {
            HandyMod.einstellungen().position = "links";
            HandyMod.anzeige().umschalten();
        });
        ctx.waitTicks(20);
        ctx.takeScreenshot("arm_13_f5_ohne_handy");
        pruefen("F5: Handy weg = Arm wieder normal", !ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.SelbstArm.testF5()));
        ctx.runOnClient(mc -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            HandyMod.einstellungen().bedienen = altBed;
            HandyMod.einstellungen().position = altPos;
            HandyMod.anzeige().umschalten();
            HandyMod.anzeige().home();
        });
        ctx.waitTicks(10);
    }

    /** Macht ein Foto und legt es zu den Testbildern. */
    private void selfieFoto(ClientGameTestContext ctx, String name) {
        java.nio.file.Path ordner = de.ja45.handy.mod.Kamera.ordner();
        long n = zaehlen(ordner);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.ausloesen());
        ctx.waitTicks(20);
        boolean da = zaehlen(ordner) == n + 1;
        pruefen("Selfie-Foto " + name, da);
        if (da) {
            try {
                java.nio.file.Path ziel = java.nio.file.Path.of("screenshots", name + ".png");
                java.nio.file.Files.copy(neuestes(ordner), ziel, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException e) {
                ergebnisse.add("INFO    " + name + ": " + e);
            }
        }
    }

    private void neu15Handy(ClientGameTestContext ctx, TestSingleplayerContext welt) throws Exception {
        var inst = ErweiterungsApps.installationen();
        pruefen("Snake und 2048 sind nach dem Update von selbst da", ctx.computeOnClient(mc -> inst.installiert("snake") && inst.installiert("2048")));
        pruefen("AppStore: jede App ist in einem Abschnitt", ErweiterungsApps.registry().alle().stream().allMatch(a ->
                de.ja45.handy.erweiterung.appstore.ui.AppStoreSeite.KATEGORIEN.contains(a.kategorie())));
        ctx.runOnClient(mc -> {
            for (String id : List.of("karte", "notizen", "rezepte", "rechner")) {
                inst.sofortInstallieren(id);
            }
            HandyMod.einstellungen().bedienen = "umschalten";
            de.ja45.handy.erweiterung.mitteilungen.Zentrale.schliessen();
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg();
            if (!HandyMod.anzeige().offen()) {
                HandyMod.anzeige().umschalten();
            }
            HandyMod.anzeige().home();
            de.ja45.handy.erweiterung.ui.NeueStartSeite.nachOben();
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(20);
        ctx.takeScreenshot("neu15_01_start_mit_lupe");
        // Lupe mit der Maus: unterste kleine Fläche in Punkte-Höhe ganz links
        float[] schirm = ctx.computeOnClient(mc -> {
            var b = HandyMod.anzeige().bildschirm();
            var zg = (de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
            return new float[] {b.x(), b.y(), b.b(), b.h(), zg.handyErweiterung$faktor()};
        });
        float[] lupe = flaechen(ctx).stream().filter(f -> f[1] > schirm[1] + schirm[3] - 34 * schirm[4] && f[1] < schirm[1] + schirm[3] - 14 * schirm[4]
                && f[3] > 12 * schirm[4] && f[3] < 16 * schirm[4]).min(java.util.Comparator.comparingDouble((float[] f) -> f[0])).orElse(null);
        pruefen("Startbildschirm: Lupe gefunden", lupe != null);
        if (lupe != null) {
            mausKlick(ctx, lupe);
        }
        pruefen("Startbildschirm: Lupe öffnet die Suche", ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.ui.SuchSeite));
        ctx.waitTicks(5);
        ctx.takeScreenshot("neu15_02_suche_leer");
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.werkzeuge.notizen.Notizen.neu("Kartoffelfarm", "Kisten bei -200 / 340 aufstellen");
            int x = mc.player.getBlockX();
            int z = mc.player.getBlockZ();
            de.ja45.handy.erweiterung.werkzeuge.karte.Karte.hinzufuegen("Kartenraum", x + 80, mc.player.getBlockY(), z + 60, 2);
        });
        ctx.getInput().typeChars("kart");
        ctx.waitTicks(8);
        ctx.takeScreenshot("neu15_03_suche_kart");
        List<String> tr = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.ui.SuchSeite) HandyMod.anzeige().aktuelle()).testTreffer());
        pruefen("Suche: App, Notiz und Wegpunkt per Tastatur gefunden " + tr, tr.contains("Apps: Karte") && tr.contains("Notizen: Kartoffelfarm")
                && tr.contains("Wegpunkte: Kartenraum"));
        ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.ui.SuchSeite) HandyMod.anzeige().aktuelle()).testSuchen("3*64+5"));
        ctx.waitTicks(5);
        ctx.takeScreenshot("neu15_04_suche_rechnen");
        List<String> re = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.ui.SuchSeite) HandyMod.anzeige().aktuelle()).testTreffer());
        pruefen("Suche rechnet " + re, re.contains("Rechnen: = 197"));
        ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.ui.SuchSeite) HandyMod.anzeige().aktuelle()).testSuchen("karte"));
        ctx.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER);
        ctx.waitTicks(5);
        pruefen("Suche: Enter öffnet den ersten Treffer", ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.werkzeuge.karte.KarteSeite));

        // AppStore
        AppStoreSeite store = new AppStoreSeite();
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(store);
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("neu15_05_appstore");
        ctx.runOnClient(mc -> store.testKategorie("Spiele"));
        ctx.waitTicks(5);
        ctx.takeScreenshot("neu15_06_appstore_spiele");
        ctx.runOnClient(mc -> store.testSuchen("schlange"));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> store.testSuchen("snap"));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> store.testSuchen("wuerf"));
        ctx.waitTicks(5);
        ctx.takeScreenshot("neu15_07_appstore_suche");
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.update.NeuigkeitenSeite()));
        ctx.waitTicks(8);
        ctx.takeScreenshot("neu15_08_was_ist_neu");

        // Snake mit echter Tastatur
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spiele.snake.SnakeSeite());
        });
        ctx.waitTicks(8);
        ctx.takeScreenshot("neu15_09_snake_start");
        var snake = de.ja45.handy.erweiterung.spiele.snake.SnakeSeite.spiel();
        ctx.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_UP);
        ctx.waitTicks(12);
        pruefen("Snake: Pfeiltaste startet und lenkt", snake.richtung() == de.ja45.handy.erweiterung.spiele.snake.SnakeSpiel.Richtung.HOCH
                && snake.zustand() == de.ja45.handy.erweiterung.spiele.snake.SnakeSpiel.Zustand.LAEUFT);
        ctx.takeScreenshot("neu15_10_snake_laeuft");
        for (int i = 0; i < 200 && !snake.vorbei(); i++) {
            ctx.waitTick();
        }
        ctx.waitTicks(3);
        pruefen("Snake: gegen die Wand ist vorbei", snake.vorbei());
        ctx.takeScreenshot("neu15_11_snake_vorbei");

        // Flatterhuhn: die Leertaste kam vorher nie an
        var huhn = new FlatterhuhnSeite();
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(huhn);
        });
        ctx.waitTicks(4);
        ctx.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE);
        ctx.waitTicks(2);
        pruefen("Flatterhuhn: Leertaste fliegt los, Spieler springt nicht", huhn.spiel().zustand() != FlatterhuhnSpiel.Zustand.BEREIT
                && ctx.computeOnClient(mc -> mc.player.onGround()));

        // 2048
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spiele.zwei048.Seite2048());
        });
        ctx.waitTicks(6);
        int[] tasten = {org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT, org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT, org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN};
        for (int i = 0; i < 48; i++) {
            ctx.getInput().pressKey(tasten[i % 4]);
            ctx.waitTicks(1);
        }
        ctx.waitTicks(6);
        ctx.takeScreenshot("neu15_12_2048");
        pruefen("2048: Tasten schieben (" + de.ja45.handy.erweiterung.spiele.zwei048.Seite2048.spiel().punkte() + " Punkte) und Stand gespeichert",
                de.ja45.handy.erweiterung.spiele.zwei048.Seite2048.spiel().punkte() > 0
                        && lesen(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("handymod-erweiterung/zweitausend.json")).contains("felder"));

        // Ziel-Pfeil im Spiel, Handy zu
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            de.ja45.handy.erweiterung.werkzeuge.karte.Karte.wegpunkte().stream().filter(w -> w.name.equals("Kartenraum")).findFirst()
                    .ifPresent(de.ja45.handy.erweiterung.werkzeuge.karte.Karte::zielSetzen);
            HandyMod.anzeige().umschalten();
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("neu15_13_ziel_oben");
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.karte.Karte.zielAnzeigeWechseln());
        ctx.waitTicks(3);
        ctx.takeScreenshot("neu15_14_ziel_hotbar");
        int mitVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().size());
        int[] zielPos = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.karte.Karte.ziel().map(w -> new int[] {w.x, w.y, w.z}).orElse(null));
        double[] start = ctx.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ()});
        pruefen("Ziel: gesetzt", zielPos != null);
        welt.getServer().runCommand("tp @a " + zielPos[0] + " " + zielPos[1] + " " + zielPos[2]);
        ctx.waitTicks(10);
        pruefen("Ziel: angekommen → Mitteilung, Ziel erledigt", ctx.computeOnClient(mc ->
                de.ja45.handy.erweiterung.werkzeuge.karte.Karte.ziel().isEmpty()
                        && de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().stream().anyMatch(m -> m.titel().equals("Ziel erreicht"))));
        ctx.takeScreenshot("neu15_15_ziel_erreicht");
        welt.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @a %.3f %.3f %.3f", start[0], start[1], start[2]));
        ctx.runOnClient(mc -> {
            while (de.ja45.handy.erweiterung.werkzeuge.karte.Karte.zielAnzeige() != 1) {
                de.ja45.handy.erweiterung.werkzeuge.karte.Karte.zielAnzeigeWechseln();
            }
            HandyMod.anzeige().umschalten();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.karte.KarteSeite());
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("neu15_16_karte_einstellung");
        ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.werkzeuge.karte.KarteSeite) HandyMod.anzeige().aktuelle()).listeZeigen(true));
        ctx.waitTicks(100);
        ctx.takeScreenshot("neu15_16b_karte_liste");

        // „Was ist neu“-Mitteilung nach einem Update
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alleLoeschen();
            de.ja45.handy.erweiterung.update.Neuigkeiten.testOffen();
        });
        ctx.waitTicks(140);
        pruefen("Was ist neu: Mitteilung nach dem Update", ctx.computeOnClient(mc ->
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().stream().anyMatch(m -> m.titel().endsWith("ist da"))));

        // Stumm schalten
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg();
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.stummUmschalten("Karte");
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Karte", "app_karte", "Test", "stumm", null);
        });
        pruefen("Stumm: kein Banner, steht aber in der Liste", ctx.computeOnClient(mc ->
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.banner() == null
                        && de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().stream().anyMatch(m -> m.text().equals("stumm"))));
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.mitteilungen.MitteilungenSeite()));
        ctx.waitTicks(8);
        ctx.takeScreenshot("neu15_17_mitteilungen");
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.stummUmschalten("Karte");
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.mod.ui.seiten.EinstellungenSeite());
        });
        ctx.waitTicks(8);
        ctx.takeScreenshot("neu15_18_einstellungen");
    }

    private void neu15Messenger(ClientGameTestContext ctx) throws Exception {
        String adresse = "ws://127.0.0.1:" + relayPort;
        String ich = ctx.computeOnClient(mc -> mc.getUser().getName());
        TestFreund nele = new TestFreund(adresse, "Nele", true);
        nele.senden("{\"t\":\"anfrage\",\"an\":\"" + ich + "\"}");
        ctx.waitTicks(20);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.annehmen("Nele"));
        nele.warte("neuer_freund");
        ctx.waitTicks(10);
        pruefen("0.15 Messenger: Server kann alles Neue", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.serverNeu()));
        nele.senden("{\"t\":\"nachricht\",\"an\":\"" + ich + "\",\"id\":\"n1\",\"text\":\"Hast du noch Eisen?\"}");
        nele.senden("{\"t\":\"nachricht\",\"an\":\"" + ich + "\",\"id\":\"n2\",\"text\":\"Ich brauch einen Trichter\"}");
        ctx.waitTicks(15);
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.ChatSeite("Nele"));
        });
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> chatNele().testMenue(1));
        ctx.waitTicks(5);
        ctx.takeScreenshot("neu15_20_menue");
        // Antworten
        ctx.runOnClient(mc -> chatNele().testMenueAktion("Antworten"));
        ctx.waitTicks(4);
        ctx.takeScreenshot("neu15_21_antwort_vorschau");
        ctx.runOnClient(mc -> chatNele().testSenden("Ja, eine ganze Kiste"));
        var ant = nele.warte("nachricht");
        pruefen("Antwort: kommt mit Zitat an", ant != null && ant.has("antwort") && ant.getAsJsonObject("antwort").get("id").getAsString().equals("n1")
                && ant.getAsJsonObject("antwort").get("text").getAsString().equals("Hast du noch Eisen?"));
        // Reaktionen in beide Richtungen
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.reagieren("Nele",
                de.ja45.handy.erweiterung.messenger.Relay.chat("Nele").nachrichten.stream().filter(n -> "n2".equals(n.id)).findFirst().orElseThrow(), "daumen"));
        var rk = nele.warte("reaktion");
        pruefen("Reaktion: kommt beim Freund an", rk != null && rk.get("id").getAsString().equals("n2") && rk.get("r").getAsString().equals("daumen"));
        String antId = ant == null ? "" : ant.get("id").getAsString();
        nele.senden("{\"t\":\"reaktion\",\"an\":\"" + ich + "\",\"id\":\"" + antId + "\",\"r\":\"herz\"}");
        ctx.waitTicks(10);
        pruefen("Reaktion: vom Freund sichtbar", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.chat("Nele").nachrichten.stream()
                .anyMatch(n -> antId.equals(n.id) && n.reaktionen != null && "herz".equals(n.reaktionen.get("Nele")))));
        pruefen("Zugestellt erst nach Bestätigung", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.chat("Nele").nachrichten.stream()
                .anyMatch(n -> antId.equals(n.id) && ("zugestellt".equals(n.status) || "geoeffnet".equals(n.status)))));
        // Standort
        ctx.runOnClient(mc -> chatNele().testPlus(-1));
        ctx.waitTicks(4);
        ctx.takeScreenshot("neu15_22_plus");
        ctx.runOnClient(mc -> chatNele().testPlus(0));
        var ort = nele.warte("nachricht");
        pruefen("Standort: kommt mit Koordinaten und lesbarem Text an", ort != null && ort.has("ort") && ort.has("text"));
        nele.senden("{\"t\":\"nachricht\",\"an\":\"" + ich + "\",\"id\":\"n3\",\"text\":\"Neles Basis: 640 / 70 / -320\",\"ort\":{\"x\":640,\"y\":70,\"z\":-320,"
                + "\"dim\":\"minecraft:overworld\",\"welt\":\"x\",\"name\":\"Neles Basis\"}}");
        // löschen durch den Absender
        nele.senden("{\"t\":\"nachricht\",\"an\":\"" + ich + "\",\"id\":\"n4\",\"text\":\"ups, falscher Chat\"}");
        ctx.waitTicks(15);
        nele.senden("{\"t\":\"loeschen\",\"an\":\"" + ich + "\",\"id\":\"n4\"}");
        ctx.waitTicks(10);
        pruefen("Löschen: Freund löscht seine Nachricht", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.chat("Nele").nachrichten.stream()
                .anyMatch(n -> "n4".equals(n.id) && n.geloescht && n.text == null)));
        ctx.takeScreenshot("neu15_23_chat");
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.loeschen("Nele", de.ja45.handy.erweiterung.messenger.Relay.chat("Nele").nachrichten.stream()
                .filter(n -> antId.equals(n.id)).findFirst().orElseThrow()));
        var weg = nele.warte("geloescht");
        pruefen("Löschen: eigene Nachricht verschwindet beim Freund", weg != null && weg.get("id").getAsString().equals(antId));

        // Vier gewinnt
        ctx.runOnClient(mc -> chatNele().testPlus(1));
        ctx.waitTicks(10);
        var ein = nele.warte("nachricht", o -> o.has("spiel"));
        pruefen("Vier gewinnt: Einladung kommt an", ein != null && ein.getAsJsonObject("spiel").get("art").getAsString().equals("vier"));
        String sid = ein == null ? "" : ein.getAsJsonObject("spiel").get("sid").getAsString();
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.SpielSeite(sid)));
        ctx.waitTicks(5);
        String zuege = "";
        int[] meine = {3, 4, 5};
        int[] ihre = {3, 4, 0};
        for (int i = 0; i < 3; i++) {
            int zug = meine[i];
            boolean ok = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.messenger.SpielSeite) HandyMod.anzeige().aktuelle()).testZug(zug));
            var sp = nele.warte("spiel");
            zuege += (zuege.isEmpty() ? "" : ",") + zug;
            pruefen("Vier gewinnt: mein Zug " + (i + 1) + " kommt an", ok && sp != null && sp.getAsJsonArray("zuege").toString().equals("[" + zuege + "]"));
            zuege += "," + ihre[i];
            nele.senden("{\"t\":\"spiel\",\"an\":\"" + ich + "\",\"sid\":\"" + sid + "\",\"art\":\"vier\",\"zuege\":[" + zuege + "]}");
            ctx.waitTicks(12);
        }
        ctx.takeScreenshot("neu15_24_vier_gewinnt");
        pruefen("Vier gewinnt: nicht zweimal hintereinander ziehen", ctx.computeOnClient(mc -> {
            var sp = (de.ja45.handy.erweiterung.messenger.SpielSeite) HandyMod.anzeige().aktuelle();
            return sp.testZug(6) && !sp.testZug(6);
        }));
        ctx.waitTicks(12);
        pruefen("Vier gewinnt: vier in einer Reihe gewinnt", ctx.computeOnClient(mc -> {
            var pa = de.ja45.handy.erweiterung.messenger.Spiele.partie(sid);
            return pa != null && de.ja45.handy.erweiterung.messenger.Spiele.brett(pa).sieger() == 1;
        }));
        ctx.takeScreenshot("neu15_25_vier_gewonnen");
        // Nele lädt zu Tic-Tac-Toe ein und zieht, während das Spiel zu ist
        nele.senden("{\"t\":\"nachricht\",\"an\":\"" + ich + "\",\"id\":\"n5\",\"text\":\"Tic-Tac-Toe – spiel mit!\",\"spiel\":{\"sid\":\"tttnele00001\",\"art\":\"ttt\"}}");
        ctx.waitTicks(10);
        nele.senden("{\"t\":\"spiel\",\"an\":\"" + ich + "\",\"sid\":\"tttnele00001\",\"art\":\"ttt\",\"zuege\":[4]}");
        ctx.waitTicks(10);
        pruefen("Tic-Tac-Toe: Mitteilung „du bist dran“", ctx.computeOnClient(mc ->
                de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().stream().anyMatch(m -> m.text() != null && m.text().contains("du bist dran"))));
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg();
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.SpielSeite("tttnele00001"));
        });
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.messenger.SpielSeite) HandyMod.anzeige().aktuelle()).testZug(0));
        ctx.waitTicks(12);
        ctx.takeScreenshot("neu15_26_tictactoe");

        // Verpasster Anruf: Nele ruft an und legt auf
        ctx.runOnClient(mc -> HandyMod.anzeige().home());
        nele.senden("{\"t\":\"anruf\",\"an\":\"" + ich + "\",\"id\":\"rufnele1\"}");
        ctx.waitTicks(25);
        pruefen("Anruf klingelt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.zustand()
                != de.ja45.handy.erweiterung.messenger.Anrufe.Zustand.values()[0]));
        nele.senden("{\"t\":\"anruf_ende\",\"id\":\"rufnele1\"}");
        ctx.waitTicks(20);
        pruefen("Verpasster Anruf steht im Chat und zählt als ungelesen", ctx.computeOnClient(mc -> {
            var c = de.ja45.handy.erweiterung.messenger.Relay.chat("Nele");
            return c.ungelesen > 0 && c.nachrichten.stream().anyMatch(n -> "verpasst".equals(n.anruf));
        }));
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(0));
        });
        ctx.waitTicks(10);
        ctx.takeScreenshot("neu15_27_chatliste");
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufListeSeite()));
        ctx.waitTicks(8);
        ctx.takeScreenshot("neu15_28_anrufliste");
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.ChatSeite("Nele")));
        ctx.waitTicks(10);
        ctx.takeScreenshot("neu15_29_chat_ende");
        // Wegpunkt an Freund senden
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.werkzeuge.karte.Karte.hinzufuegen("Dorf Nord", 100, 70, -900, 4);
            var w = de.ja45.handy.erweiterung.werkzeuge.karte.Karte.wegpunkte().stream().filter(p -> p.name.equals("Dorf Nord")).findFirst().orElseThrow();
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.karte.WegpunktSeite(w));
        });
        ctx.waitTicks(8);
        ctx.takeScreenshot("neu15_30_wegpunkt");
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.OrtSendenSeite(
                de.ja45.handy.erweiterung.werkzeuge.karte.Karte.wegpunkte().stream().filter(p -> p.name.equals("Dorf Nord")).findFirst().orElseThrow())));
        ctx.waitTicks(8);
        ctx.takeScreenshot("neu15_31_senden_an");
        // Verbindungsabbruch ohne Abschied: Nachricht darf nicht verloren gehen
        nele.ws.abort();
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.schreiben("Nele", "Kommt das an?", null));
        ctx.waitTicks(20);
        TestFreund nele2 = new TestFreund(adresse, "Nele", true);
        var nach = nele2.warte("nachricht", o -> o.has("text") && "Kommt das an?".equals(o.get("text").getAsString()));
        pruefen("Nachricht nach Verbindungsabbruch kommt trotzdem an", nach != null);
        nele2.ws.abort();
    }

    private static de.ja45.handy.erweiterung.messenger.ChatSeite chatNele() {
        return (de.ja45.handy.erweiterung.messenger.ChatSeite) HandyMod.anzeige().aktuelle();
    }

    private void pixelgramTest(ClientGameTestContext ctx) {
        relayStarten(ctx);
        if (relayProzess == null) {
            pruefen("Pixelgram: Relay (HANDY_RELAY_JAR fehlt)", false);
            return;
        }
        try {
            String adresse = "ws://127.0.0.1:" + relayPort;
            pruefen("Pixelgram: App registriert", ErweiterungsApps.registry().app("pixelgram").isPresent());
            pruefen("Pixelgram: nach dem Update von selbst installiert", ctx.computeOnClient(mc -> ErweiterungsApps.installationen().installiert("pixelgram")));
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
            ctx.waitTicks(20);
            ctx.takeScreenshot("pg_00_startbildschirm");
            pruefen("Pixelgram: Relay kann Pixelgram", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.serverPixelgram()));
            TestFreund max = new TestFreund(adresse, "Max");
            TestFreund lena = new TestFreund(adresse, "Lena");
            max.senden("{\"t\":\"pg_profil_text\",\"text\":\"Baue seit 2019 Redstone-Farmen. Basis bei 1200 / -340.\"}");
            lena.senden("{\"t\":\"pg_post\",\"id\":\"lenapost0001\",\"bild\":\"" + testPng(0x2E8B57) + "\",\"text\":\"Sonnenuntergang am Spawn\"}");
            max.warte("pg_post");
            Thread.sleep(50);
            max.senden("{\"t\":\"pg_post\",\"id\":\"maxpost00001\",\"bild\":\"" + testPng(0x8B4513)
                    + "\",\"text\":\"Meine neue Basis ist endlich fertig! Hat drei Wochen gedauert, aber das Ergebnis kann sich sehen lassen.\"}");
            max.warte("pg_post", o -> o.getAsJsonObject("post").get("id").getAsString().equals("maxpost00001"));
            lena.senden("{\"t\":\"pg_kommentar\",\"id\":\"maxpost00001\",\"text\":\"Wow, richtig schön geworden!\"}");
            lena.senden("{\"t\":\"pg_like\",\"id\":\"maxpost00001\",\"an\":true}");
            max.senden("{\"t\":\"pg_kommentar\",\"id\":\"maxpost00001\",\"text\":\"Danke :)\"}");
            max.warte("pg_kommentare");
            Thread.sleep(300);
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.pixelgram.PixelgramSeite());
            });
            for (int i = 0; i < 40 && ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.pixelgram.Pixelgram.feed().size()) < 2; i++) {
                ctx.waitTicks(5);
            }
            ctx.waitTicks(30);
            pruefen("Pixelgram: Feed zeigt Posts von allen (ohne Freundschaft)",
                    ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.pixelgram.Pixelgram.feed().size()) == 2);
            ctx.takeScreenshot("pg_01_feed");
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.pixelgram.Pixelgram.liken("maxpost00001", true));
            var like = max.warte("pg_mitteilung", o -> o.get("art").getAsString().equals("like") && !o.get("von").getAsString().equals("Lena"));
            pruefen("Pixelgram: Like kommt beim Autor als Mitteilung an", like != null);
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.pixelgram.PostSeite("maxpost00001")));
            ctx.waitTicks(30);
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.pixelgram.Pixelgram.kommentieren("maxpost00001", "Mega Basis! Wo genau ist die?"));
            var kom = max.warte("pg_mitteilung", o -> o.get("art").getAsString().equals("kommentar") && o.get("text").getAsString().startsWith("Mega"));
            pruefen("Pixelgram: Kommentar kommt beim Autor an", kom != null);
            ctx.waitTicks(20);
            pruefen("Pixelgram: Beitrag zeigt alle Kommentare", ctx.computeOnClient(mc -> {
                var l = de.ja45.handy.erweiterung.pixelgram.Pixelgram.kommentare("maxpost00001");
                return l != null && l.size() == 3;
            }));
            ctx.takeScreenshot("pg_02_beitrag_kommentare");
            // selbst posten
            java.nio.file.Path foto = java.nio.file.Files.createTempFile("pg", ".png");
            java.nio.file.Files.write(foto, java.util.Base64.getDecoder().decode(testPng(0x1E90FF)));
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.pixelgram.NeuerPostSeite(foto)));
            ctx.waitTicks(20);
            ctx.takeScreenshot("pg_03_neuer_beitrag");
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.pixelgram.Pixelgram.posten(foto, "Mein erstes Pixelgram-Foto"));
            var meins = max.warte("pg_post", o -> o.getAsJsonObject("post").has("text")
                    && o.getAsJsonObject("post").get("text").getAsString().equals("Mein erstes Pixelgram-Foto"));
            pruefen("Pixelgram: eigener Post kommt bei anderen an", meins != null);
            if (meins != null) {
                String id = meins.getAsJsonObject("post").get("id").getAsString();
                max.senden("{\"t\":\"pg_like\",\"id\":\"" + id + "\",\"an\":true}");
            }
            ctx.waitTicks(20);
            String ich = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.ich());
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.pixelgram.PixelgramSeite());
            });
            ctx.waitTicks(30);
            ctx.takeScreenshot("pg_04_feed_mit_eigenem");
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.pixelgram.ProfilSeite(ich)));
            ctx.waitTicks(30);
            ctx.takeScreenshot("pg_05_eigenes_profil");
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.pixelgram.Pixelgram.beschreibungSetzen("Ich spiele am liebsten Survival mit Freunden."));
            ctx.waitTicks(20);
            pruefen("Pixelgram: eigene Beschreibung gespeichert", ctx.computeOnClient(mc -> {
                var p = de.ja45.handy.erweiterung.pixelgram.Pixelgram.profil(ich);
                return p != null && p.beschreibung().startsWith("Ich spiele");
            }));
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.pixelgram.ProfilSeite("Max")));
            ctx.waitTicks(30);
            ctx.takeScreenshot("pg_06_profil_max");
            pruefen("Pixelgram: Profil von Max mit Beschreibung", ctx.computeOnClient(mc -> {
                var p = de.ja45.handy.erweiterung.pixelgram.Pixelgram.profil("max");
                return p != null && p.beschreibung().startsWith("Baue") && p.posts().size() == 1;
            }));
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(de.ja45.handy.erweiterung.messenger.MessengerSeite.kameraFuer(
                        de.ja45.handy.erweiterung.messenger.MessengerSeite.POST_MODUS));
            });
            ctx.waitTicks(30);
            ctx.takeScreenshot("pg_07_kamera_post_modus");
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
        } catch (Exception e) {
            pruefen("Pixelgram-Test (" + e + ")", false);
        }
    }

    /** Fotografiert mit der gerade offenen Kamera und liefert den Editor. */
    private de.ja45.handy.erweiterung.messenger.SnapEditor knipsen(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.messenger.MessengerSeite) HandyMod.anzeige().aktuelle()).testAusloesen());
        for (int i = 0; i < 40; i++) {
            ctx.waitTicks(3);
            var e = ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.messenger.SnapEditor ed ? ed : null);
            if (e != null) {
                return e;
            }
        }
        throw new IllegalStateException("Editor öffnet sich nicht");
    }

    private static double goldAnteil(java.nio.file.Path p) throws Exception {
        var img = javax.imageio.ImageIO.read(p.toFile());
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int c = img.getRGB(x, y);
                if (((c >> 16) & 255) > 150 && ((c >> 8) & 255) > 110 && (c & 255) < 110 && ((c >> 16) & 255) > ((c >> 8) & 255) + 15) {
                    n++;
                }
            }
        }
        return n / (double) (img.getWidth() * img.getHeight());
    }

    /** Pixelgram-Kamera und Messenger-Kamera kommen sich nicht in die Quere; Zoom in beiden. */
    private void kameraZielUndZoomTest(ClientGameTestContext ctx, TestSingleplayerContext welt) {
        try {
            int[] pos = ctx.computeOnClient(mc -> new int[] {mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()});
            welt.getServer().runCommand("fill " + (pos[0] + 20) + " " + pos[1] + " " + (pos[2] - 1) + " " + (pos[0] + 20) + " " + (pos[1] + 2) + " "
                    + (pos[2] + 1) + " minecraft:gold_block");
            welt.getServer().runCommand("time set noon");
            // Pixelgram-Kamera öffnen und über Home verlassen …
            ctx.runOnClient(mc -> {
                mc.player.setYRot(-90);
                mc.player.setXRot(0);
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(de.ja45.handy.erweiterung.messenger.MessengerSeite.kameraFuer(
                        de.ja45.handy.erweiterung.messenger.MessengerSeite.POST_MODUS));
            });
            ctx.waitTicks(20);
            ctx.takeScreenshot("zoom_00_pixelgram_kamera");
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().home();
                // … und danach ganz normal den Messenger
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(1));
            });
            ctx.waitTicks(30);
            ctx.takeScreenshot("zoom_01_messenger_1x");
            var normal = knipsen(ctx);
            pruefen("Messenger-Foto nach Pixelgram: „Senden an“, nicht „Neuer Beitrag“", !normal.testFuerPost());
            double eins = goldAnteil(normal.testRoh());
            ctx.runOnClient(mc -> HandyIntegration.zurueck());
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.setzeZoom(4));
            ctx.waitTicks(20);
            ctx.takeScreenshot("zoom_02_messenger_4x");
            ctx.waitTick();
            ctx.takeScreenshot("zoom_03_messenger_4x_naechstes_bild");
            var nah = knipsen(ctx);
            double vier = goldAnteil(nah.testRoh());
            java.nio.file.Files.copy(nah.testRoh(), java.nio.file.Path.of("foto_4x.png"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            pruefen(String.format("Zoom 4x: Gold %.4f -> %.4f (etwa 16-fache Fläche)", eins, vier), eins > 0 && vier / eins > 11 && vier / eins < 21);
            ctx.runOnClient(mc -> HandyIntegration.zurueck());
            ctx.waitTicks(10);
            boolean rad = ctx.computeOnClient(mc -> {
                de.ja45.handy.erweiterung.kamera.KameraLive.setzeZoom(1);
                HandyMod.anzeige().aktuelle().rad(3, HandyMod.anzeige());
                float a = de.ja45.handy.erweiterung.kamera.KameraLive.zoom();
                HandyMod.anzeige().aktuelle().rad(100, HandyMod.anzeige());
                float b = de.ja45.handy.erweiterung.kamera.KameraLive.zoom();
                HandyMod.anzeige().aktuelle().rad(-200, HandyMod.anzeige());
                return a > 1.4f && a < 1.6f && b == 8f && de.ja45.handy.erweiterung.kamera.KameraLive.zoom() == 1f;
            });
            pruefen("Zoom: Mausrad stufenlos, zwischen 1x und 8x", rad);
            // Selfie mit Zoom und Zubehör
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(true);
                de.ja45.handy.erweiterung.messenger.SnapKamera.zubehoer = "zub_brille";
                de.ja45.handy.erweiterung.kamera.KameraLive.setzeZoom(2);
            });
            ctx.waitTicks(30);
            ctx.takeScreenshot("zoom_04_selfie_2x");
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(false);
                de.ja45.handy.erweiterung.messenger.SnapKamera.zuruecksetzen();
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(de.ja45.handy.erweiterung.messenger.MessengerSeite.kameraFuer(
                        de.ja45.handy.erweiterung.messenger.MessengerSeite.POST_MODUS));
            });
            ctx.waitTicks(30);
            pruefen("Pixelgram-Foto führt weiter zu „Neuer Beitrag“", knipsen(ctx).testFuerPost());
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.mod.ui.seiten.KameraSeite());
            });
            ctx.waitTicks(20);
            pruefen("Kamera-App: Mausrad zoomt", ctx.computeOnClient(mc -> {
                HandyMod.anzeige().aktuelle().rad(5, HandyMod.anzeige());
                return de.ja45.handy.erweiterung.kamera.KameraLive.zoom() > 1.8f;
            }));
            ctx.waitTicks(20);
            ctx.takeScreenshot("zoom_05_kamera_app");
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
        } catch (Exception e) {
            pruefen("Kamera-Ziel und Zoom (" + e + ")", false);
        }
    }

    /** Kleiner Test-Freund, der sich wie ein zweites Handy beim Relay anmeldet. */
    private static final class TestFreund implements java.net.http.WebSocket.Listener {
        final java.util.concurrent.LinkedBlockingQueue<com.google.gson.JsonObject> ein = new java.util.concurrent.LinkedBlockingQueue<>();
        private final StringBuilder teil = new StringBuilder();
        java.net.http.WebSocket ws;
        /** Bestätigt Ereignisse wie eine Mod ab 0.15.0. */
        private final boolean neu;

        TestFreund(String adresse, String name) throws Exception {
            this(adresse, name, false);
        }

        TestFreund(String adresse, String name, boolean neu) throws Exception {
            this.neu = neu;
            ws = java.net.http.HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(java.net.URI.create(adresse), this)
                    .get(10, java.util.concurrent.TimeUnit.SECONDS);
            warte("hallo");
            senden("{\"t\":\"login\",\"name\":\"" + name + "\",\"protokoll\":" + (neu ? "2,\"kann\":7" : "1") + "}");
            warte("willkommen");
        }

        @Override
        public java.util.concurrent.CompletionStage<?> onText(java.net.http.WebSocket w, CharSequence data, boolean last) {
            teil.append(data);
            if (last) {
                com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(teil.toString()).getAsJsonObject();
                teil.setLength(0);
                if (neu && o.has("q")) {
                    java.util.concurrent.CompletableFuture.runAsync(() -> senden("{\"t\":\"angekommen\",\"q\":[" + o.get("q").getAsLong() + "]}"));
                }
                ein.add(o);
            }
            w.request(1);
            return null;
        }

        synchronized void senden(String json) {
            ws.sendText(json, true).join();
        }

        com.google.gson.JsonObject warte(String typ, java.util.function.Predicate<com.google.gson.JsonObject> passt) throws InterruptedException {
            long ende = System.currentTimeMillis() + 15000;
            while (System.currentTimeMillis() < ende) {
                com.google.gson.JsonObject o = ein.poll(ende - System.currentTimeMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
                if (o != null && typ.equals(o.get("t").getAsString()) && passt.test(o)) {
                    return o;
                }
            }
            return null;
        }

        com.google.gson.JsonObject warte(String typ) throws InterruptedException {
            long ende = System.currentTimeMillis() + 15000;
            while (System.currentTimeMillis() < ende) {
                com.google.gson.JsonObject o = ein.poll(ende - System.currentTimeMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
                if (o != null && typ.equals(o.get("t").getAsString())) {
                    return o;
                }
            }
            return null;
        }
    }

    private static String testPng(int farbe) throws Exception {
        java.awt.image.BufferedImage b = new java.awt.image.BufferedImage(90, 160, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var g = b.createGraphics();
        g.setColor(new java.awt.Color(farbe));
        g.fillRect(0, 0, 90, 160);
        g.setColor(java.awt.Color.WHITE);
        g.fillOval(20, 50, 50, 50);
        g.dispose();
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(b, "png", out);
        return java.util.Base64.getEncoder().encodeToString(out.toByteArray());
    }

    private Process relayProzess;
    private int relayPort = 25591;

    /** Startet den Relay im Testmodus (falls HANDY_RELAY_JAR gesetzt) und verbindet das Handy. */
    private void relayStarten(ClientGameTestContext ctx) {
        String relayJar = System.getenv("HANDY_RELAY_JAR");
        if (relayJar == null || relayProzess != null) {
            return;
        }
        try {
            // Übrig gebliebene Test-Relays aus früheren Läufen beenden
            ProcessHandle.allProcesses().filter(h -> h.info().commandLine().map(c -> c.contains("handymod-relay") && c.contains("--offline"))
                    .orElse(false)).forEach(ProcessHandle::destroyForcibly);
            try (java.net.ServerSocket frei = new java.net.ServerSocket(0)) {
                relayPort = frei.getLocalPort();
            }
            java.nio.file.Path daten = java.nio.file.Files.createTempDirectory("relay");
            var pb = new ProcessBuilder(java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-jar",
                    relayJar, "--offline", "--port", String.valueOf(relayPort), "--daten", daten.toString()).redirectErrorStream(true)
                    .redirectOutput(daten.resolve("log.txt").toFile());
            pb.environment().put("HANDY_DATEN_GB", "5"); // wie bei Render
            relayProzess = pb.start();
            Thread.sleep(2500);
        } catch (Exception e) {
            pruefen("Relay startet (" + e + ")", false);
            return;
        }
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.serverSetzen("ws://127.0.0.1:" + relayPort));
        for (int i = 0; i < 40 && !ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.angemeldet()); i++) {
            ctx.waitTicks(5);
        }
        pruefen("Relay verbunden (für Family Link)", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.angemeldet()));
    }

    /**
     * Server startet ohne alte Daten neu (wie bei Render nach jedem Update): Kontakte, Gruppen und Nachrichten
     * müssen bleiben und wiederhergestellt werden, sobald die Freunde wieder online sind.
     */
    private void relayNeustartTest(ClientGameTestContext ctx, String adresse, String ich, TestFreund maxAlt) throws Exception {
        String relayJar = System.getenv("HANDY_RELAY_JAR");
        java.util.List<String[]> gruppenVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.gruppen().stream()
                .map(g -> new String[] {g.id(), g.name()}).toList());
        int nachrichtenVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.chat("Max").nachrichten.size());
        maxAlt.ws.abort();
        relayProzess.destroyForcibly();
        relayProzess.waitFor(10, java.util.concurrent.TimeUnit.SECONDS);
        java.nio.file.Path daten = java.nio.file.Files.createTempDirectory("relay-neu");
        relayProzess = new ProcessBuilder(java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-jar",
                relayJar, "--offline", "--port", String.valueOf(relayPort), "--daten", daten.toString()).redirectErrorStream(true)
                .redirectOutput(daten.resolve("log.txt").toFile()).start();
        Process neu = relayProzess;
        Runtime.getRuntime().addShutdownHook(new Thread(neu::destroy));
        Thread.sleep(2500);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.serverSetzen(adresse));
        for (int i = 0; i < 40 && !ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.angemeldet()); i++) {
            ctx.waitTicks(5);
        }
        ctx.waitTicks(10);
        boolean maxDa = ctx.computeOnClient(mc -> {
            var f = de.ja45.handy.erweiterung.messenger.Relay.freund("Max");
            return f != null && de.ja45.handy.erweiterung.messenger.Relay.wartet(f);
        });
        pruefen("Server-Neustart ohne Daten: Kontakt Max bleibt (wartet auf Max)", maxDa);
        pruefen("Server-Neustart ohne Daten: Nachrichten bleiben (" + nachrichtenVorher + ")", nachrichtenVorher > 0
                && ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.chat("Max").nachrichten.size()) == nachrichtenVorher);
        boolean gruppenDa = ctx.computeOnClient(mc -> gruppenVorher.stream().allMatch(g ->
                de.ja45.handy.erweiterung.messenger.Relay.gruppe(g[0]) != null));
        pruefen("Server-Neustart ohne Daten: " + gruppenVorher.size() + " Gruppe(n) bleiben mit derselben Id", !gruppenVorher.isEmpty() && gruppenDa);
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(0));
        });
        ctx.waitTicks(8);
        ctx.takeScreenshot("snap_30_nach_server_neustart");
        // Max kommt online und schickt seine Kopie
        TestFreund max = new TestFreund(adresse, "Max");
        String ichUuid = java.util.UUID.nameUUIDFromBytes(("OfflinePlayer:" + ich).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        String maxUuid = java.util.UUID.nameUUIDFromBytes("OfflinePlayer:Max".getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        StringBuilder gr = new StringBuilder();
        for (String[] g : gruppenVorher) {
            if (gr.length() > 0) {
                gr.append(',');
            }
            gr.append("{\"id\":\"").append(g[0]).append("\",\"name\":\"").append(g[1]).append("\",\"mitglieder\":[\"")
                    .append(ichUuid).append("\",\"").append(maxUuid).append("\"]}");
        }
        max.senden("{\"t\":\"wiederherstellen\",\"freunde\":[\"" + ichUuid + "\"],\"gruppen\":[" + gr + "]}");
        max.warte("wiederhergestellt");
        ctx.waitTicks(20);
        boolean wieder = ctx.computeOnClient(mc -> {
            var f = de.ja45.handy.erweiterung.messenger.Relay.freund("Max");
            return f != null && !de.ja45.handy.erweiterung.messenger.Relay.wartet(f) && f.online();
        });
        pruefen("Server-Neustart ohne Daten: Freundschaft mit Max ist wiederhergestellt", wieder);
        boolean maxInGruppe = ctx.computeOnClient(mc -> gruppenVorher.stream().allMatch(g -> {
            var gruppe = de.ja45.handy.erweiterung.messenger.Relay.gruppe(g[0]);
            return gruppe != null && gruppe.mitglieder().stream().anyMatch(m -> m.name().equals("Max"));
        }));
        pruefen("Server-Neustart ohne Daten: Max ist wieder in der Gruppe", maxInGruppe);
        max.senden("{\"t\":\"nachricht\",\"an\":\"" + ich + "\",\"id\":\"nachNeustart1\",\"text\":\"Wieder da!\"}");
        ctx.waitTicks(20);
        pruefen("Server-Neustart ohne Daten: neue Nachricht kommt an, alte sind noch da", ctx.computeOnClient(mc ->
                de.ja45.handy.erweiterung.messenger.Relay.chat("Max").nachrichten.size()) == nachrichtenVorher + 1);
        ctx.takeScreenshot("snap_31_wiederhergestellt");
        max.ws.abort();
    }

    private void messengerTest(ClientGameTestContext ctx, TestSingleplayerContext welt,
            String relayJar) {
        relayStarten(ctx);
        Process relay = relayProzess;
        try {
            String adresse = "ws://127.0.0.1:" + relayPort;
            String ich = ctx.computeOnClient(mc -> mc.getUser().getName());
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerEinstellungenSeite());
            });
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.messenger.MessengerEinstellungenSeite) HandyMod.anzeige().aktuelle())
                    .testVerbinden(adresse));
            for (int i = 0; i < 40 && !ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.angemeldet()); i++) {
                ctx.waitTicks(5);
            }
            pruefen("Messenger: mit Relay verbunden", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.angemeldet()));
            ctx.takeScreenshot("snap_00_einstellungen");
            TestFreund max = new TestFreund(adresse, "Max");
            max.senden("{\"t\":\"anfrage\",\"an\":\"" + ich + "\"}");
            ctx.waitTicks(20);
            pruefen("Messenger: Freundschaftsanfrage kommt an", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.messenger.Relay.anfragen().stream().anyMatch(f -> f.name().equals("Max"))));
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.FreundeSeite()));
            ctx.waitTicks(5);
            ctx.takeScreenshot("snap_01_anfrage");
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.annehmen("Max"));
            pruefen("Messenger: Freundschaft beim Test-Freund bestätigt", max.warte("neuer_freund") != null);
            ctx.waitTicks(10);
            String meineWelt = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.welt());
            double[] pos = ctx.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ()});
            max.senden("{\"t\":\"standort\",\"x\":" + (pos[0] + 14) + ",\"y\":" + pos[1] + ",\"z\":" + (pos[2] - 10)
                    + ",\"dim\":\"minecraft:overworld\",\"welt\":\"" + meineWelt + "\"}");
            max.senden("{\"t\":\"story\",\"id\":\"story0001\",\"bild\":\"" + testPng(0x2E7D32) + "\",\"text\":\"Meine neue Basis!\"}");
            max.senden("{\"t\":\"nachricht\",\"an\":\"" + ich + "\",\"id\":\"m1\",\"text\":\"Hey! Kommst du zum Spawn?\"}");
            max.senden("{\"t\":\"nachricht\",\"an\":\"" + ich + "\",\"id\":\"m2\",\"bild\":\"" + testPng(0x1565C0) + "\"}");
            ctx.waitTicks(30);
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(0));
            });
            ctx.waitTicks(20);
            ctx.takeScreenshot("snap_02_chatliste");
            pruefen("Messenger: Nachricht und Snap empfangen", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.messenger.Relay.chat("Max").nachrichten.size() == 2
                            && de.ja45.handy.erweiterung.messenger.Relay.chat("Max").nachrichten.get(1).bild != null));
            pruefen("Messenger: Story von Max sichtbar", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.messenger.Relay.storys().stream().anyMatch(st -> st.von().equals("Max"))));
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.ChatSeite("Max")));
            ctx.waitTicks(10);
            var geoeffnet = max.warte("geoeffnet");
            pruefen("Messenger: „Geöffnet“ geht an den Absender", geoeffnet != null && geoeffnet.getAsJsonArray("ids").size() == 2);
            ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.messenger.ChatSeite) HandyMod.anzeige().aktuelle()).testSenden("Bin gleich da! 🙂"));
            var bei = max.warte("nachricht");
            pruefen("Messenger: eigene Nachricht kommt beim Freund an", bei != null && bei.get("text").getAsString().startsWith("Bin gleich da"));
            if (bei != null) {
                max.senden("{\"t\":\"gelesen\",\"von\":\"" + ich + "\",\"ids\":[\"" + bei.get("id").getAsString() + "\"]}");
            }
            max.senden("{\"t\":\"tippt\",\"an\":\"" + ich + "\"}");
            ctx.waitTicks(15);
            ctx.takeScreenshot("snap_03_chat");
            pruefen("Messenger: „tippt …“ und „Geöffnet“", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.tippt("Max")
                    && "geoeffnet".equals(de.ja45.handy.erweiterung.messenger.Relay.chat("Max").nachrichten.get(2).status)));
            // Kamera: nur Filter/Zubehör – Sticker, Text, Infos erst nach dem Foto
            String altBedSnap = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
            ctx.runOnClient(mc -> {
                mc.player.setYRot(20);
                mc.player.setXRot(5);
                HandyMod.einstellungen().bedienen = "umschalten";
                de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(false);
                de.ja45.handy.erweiterung.messenger.SnapKamera.zuruecksetzen();
                de.ja45.handy.erweiterung.messenger.SnapKamera.filter = de.ja45.handy.erweiterung.messenger.Filter.NETHER;
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(1));
                mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
            });
            ctx.waitTicks(15);
            ctx.takeScreenshot("snap_04_kamera_filter");
            int werkzeugKnoepfe = ctx.computeOnClient(mc -> {
                var zg = (de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
                int n = 0;
                for (var t : zg.handyErweiterung$ziele()) {
                    if (t.b() == 20 && t.h() == 20) {
                        n++;
                    }
                }
                return n;
            });
            pruefen("Snap-Kamera: vor dem Foto keine Sticker-, Text- oder Info-Knöpfe (" + werkzeugKnoepfe + " Knopf rechts)", werkzeugKnoepfe == 1);
            int vorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.SnapKamera.galerie().size());
            ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.messenger.MessengerSeite) HandyMod.anzeige().aktuelle()).testAusloesen());
            ctx.waitTicks(40);
            pruefen("Snap: nach dem Foto öffnet sich „Bearbeiten“", ctx.computeOnClient(mc ->
                    HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.messenger.SnapEditor));
            pruefen("Snap: noch nicht fertig – nichts in der Galerie", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.messenger.SnapKamera.galerie().size() == vorher));
            snapBearbeitenTest(ctx);
            ctx.takeScreenshot("snap_05_vorschau");
            ctx.runOnClient(mc -> {
                if (HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.messenger.SnapEditor ed) {
                    ed.testSenden("Max", true);
                }
            });
            boolean unterwegs = false;
            for (int i = 0; i < 6; i++) { // auf langsamen Rechnern ist der Snap nach sechs Ticks schon weg
                ctx.waitTick();
                unterwegs |= ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.SnapVersand.zustand() == 1);
            }
            ctx.takeScreenshot("snap_05c_wird_gesendet");
            pruefen("Snap gesendet: Bearbeiten/Kamera zu, zurück in der Chatliste", ctx.computeOnClient(mc ->
                    HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.messenger.MessengerSeite
                            && de.ja45.handy.erweiterung.messenger.MessengerSeite.aktuelleSeite() == 0));
            pruefen("Snap gesendet: Kreisel „wird gesendet …“ dreht sich", unterwegs);
            var snapBeiMax = max.warte("nachricht");
            pruefen("Messenger: Snap kommt beim Freund an", snapBeiMax != null && snapBeiMax.has("bild"));
            pruefen("Messenger: eigene Story gepostet", max.warte("story") != null);
            boolean gesendetGesehen = false;
            for (int i = 0; i < 60 && !gesendetGesehen; i++) {
                ctx.waitTick();
                gesendetGesehen = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.SnapVersand.zustand() == 2);
            }
            ctx.waitTicks(2);
            ctx.takeScreenshot("snap_05d_gesendet");
            pruefen("Snap gesendet: danach „Gesendet ✓“", gesendetGesehen);
            pruefen("Messenger: fertiger Snap in der Galerie gespeichert", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.messenger.SnapKamera.galerie().size() == vorher + 1));
            // Flammen (Snapstreaks)
            pruefen("Flammen: Snap hin und zurück zählt heute als Tag (" + ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.messenger.Flammen.tage("Max")) + ")", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.messenger.Flammen.tage("Max") >= 1));
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.messenger.Flammen.testSetzen("Max", 12, 0);
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(0));
            });
            ctx.waitTicks(15);
            ctx.takeScreenshot("flamme_01_chatliste");
            pruefen("Flammen: 12 Tage am Stück", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Flammen.tage("Max") == 12));
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.messenger.Flammen.testSetzen("Max", 7, 1);
                long spaet = java.time.LocalDate.now(java.time.ZoneId.of("Europe/Berlin")).atTime(22, 30)
                        .atZone(java.time.ZoneId.of("Europe/Berlin")).toInstant().toEpochMilli();
                de.ja45.handy.erweiterung.messenger.Flammen.testUhr(spaet);
                de.ja45.handy.erweiterung.messenger.Flammen.testPruefen();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.ChatSeite("Max"));
            });
            ctx.waitTicks(15);
            ctx.takeScreenshot("flamme_02_sanduhr");
            pruefen("Flammen: um 22:30 ohne Snaps von heute läuft sie ab (Sanduhr)", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.messenger.Flammen.laeuftAb("Max")
                            && de.ja45.handy.erweiterung.messenger.Flammen.tage("Max") == 7));
            pruefen("Flammen: Mitteilung „Flamme erlischt bald“", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.alle().stream().anyMatch(m -> m.titel().contains("Flamme mit Max"))));
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg());
            ctx.waitTicks(5);
            ctx.takeScreenshot("flamme_03_chatkopf");
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.messenger.Flammen.testUhr(null);
                de.ja45.handy.erweiterung.messenger.Flammen.testSetzen("Max", 0, 0);
                HandyMod.anzeige().home();
            });
            java.nio.file.Path snap = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.SnapKamera.galerie().get(0));
            ctx.runOnClient(mc -> {
                mc.setScreen(null);
                HandyMod.einstellungen().bedienen = altBedSnap;
            });
            try {
                var img = javax.imageio.ImageIO.read(snap.toFile());
                int p = img.getRGB(img.getWidth() / 2, img.getHeight() / 4);
                int r = (p >> 16) & 255;
                int b = p & 255;
                ergebnisse.add("INFO    Snap " + img.getWidth() + "×" + img.getHeight() + ", Pixel rot " + r + " blau " + b);
                pruefen("Messenger: Nether-Filter steckt im gespeicherten Foto (rot > blau)", r > b);
                // Text-Balken unten (dunkel) und Sticker sind eingerechnet
                int t = img.getRGB(img.getWidth() / 2, Math.round(img.getHeight() * 0.68f));
                int hell = ((t >> 16) & 255) + ((t >> 8) & 255) + (t & 255);
                ergebnisse.add("INFO    Snap Textbalken-Pixel Helligkeit " + hell);
            } catch (Exception e) {
                pruefen("Messenger: Snap lesbar", false);
            }
            // Selfie mit Zubehör
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.messenger.SnapKamera.zuruecksetzen();
                de.ja45.handy.erweiterung.messenger.SnapKamera.filter = de.ja45.handy.erweiterung.messenger.Filter.UNTERWASSER;
                if (!de.ja45.handy.erweiterung.kamera.KameraLive.selfie()) {
                    de.ja45.handy.erweiterung.kamera.KameraLive.umschalten();
                }
                de.ja45.handy.erweiterung.messenger.SnapKamera.zubehoer = "zub_krone";
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(1));
            });
            ctx.waitTicks(30);
            ctx.takeScreenshot("snap_06_selfie_krone");
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.messenger.SnapKamera.zubehoer = "zub_brille";
                de.ja45.handy.erweiterung.messenger.SnapKamera.filter = de.ja45.handy.erweiterung.messenger.Filter.SW;
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("snap_07_selfie_brille");
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.kamera.KameraLive.umschalten();
                de.ja45.handy.erweiterung.messenger.SnapKamera.zuruecksetzen();
                de.ja45.handy.erweiterung.messenger.SnapKamera.filter = de.ja45.handy.erweiterung.messenger.Filter.RETRO;
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("snap_08_retro");
            // Karte mit Max
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.messenger.SnapKamera.zuruecksetzen();
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(2));
            });
            ctx.waitTicks(30);
            ctx.takeScreenshot("snap_09_karte");
            pruefen("Messenger: Max auf der Karte", ctx.computeOnClient(mc -> {
                var f = de.ja45.handy.erweiterung.messenger.Relay.freund("Max");
                return f != null && f.standort() != null;
            }));
            // Dasselbe in der Server-Info: Max ist nicht in Sicht, teilt aber seinen Standort
            var maxOrt = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.serverinfo.SpielerOrte.jetzt()
                    .von(new de.ja45.handy.erweiterung.werkzeuge.serverinfo.SpielerListe.Spieler("Max", java.util.UUID.randomUUID(), 0, "", false)));
            var maxStand = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.freund("Max").standort());
            pruefen("Server-Info: Freund mit geteiltem Standort steht genau in der Liste (" + maxOrt.text("minecraft:overworld") + ")",
                    maxOrt.art() == de.ja45.handy.erweiterung.werkzeuge.serverinfo.SpielerOrt.Art.GENAU && maxOrt.x() == maxStand.x()
                            && maxOrt.z() == maxStand.z());
            // eigener Standort geht nur nach Freigabe raus
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.standortTeilen(true));
            ctx.waitTicks(10); // Standort geht im nächsten Spieltick raus
            var st = max.warte("standort");
            pruefen("Messenger: eigener Standort nach Freigabe beim Freund", st != null && !st.has("aus"));
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.geist(true));
            var aus = max.warte("standort");
            pruefen("Messenger: Geistmodus versteckt den Standort", aus != null && aus.has("aus"));
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.messenger.Relay.geist(false);
                de.ja45.handy.erweiterung.messenger.Relay.standortTeilen(false);
            });
            // Story ansehen
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.StorySeite("Max")));
            ctx.waitTicks(30);
            ctx.takeScreenshot("snap_10_story");
            var gesehen = max.warte("story");
            pruefen("Messenger: Story-Zuschauer gemeldet", gesehen != null && gesehen.getAsJsonArray("gesehen").size() == 1);
            ctx.runOnClient(mc -> {
                HandyMod.anzeige().home();
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.GalerieSeite());
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("snap_11_galerie");
            ctx.runOnClient(mc -> HandyMod.anzeige().home());
            ctx.waitTicks(5);
            ctx.takeScreenshot("snap_12_startbildschirm");
            pruefen("Messenger: ersetzt die Nachrichten-App", ctx.computeOnClient(mc ->
                    de.ja45.handy.erweiterung.ui.NeueStartSeite.sortiert().stream().anyMatch(a -> a.symbol().equals("app_messenger"))));
            // Gruppen, Sprachnachrichten, Anrufe
            messengerExtras(ctx, adresse, ich, max);
            // Family Link geht über den Relay statt /msg
            pruefen("Family Link: eigener Name kommt vom Messenger-Server", ich.equals(ctx.computeOnClient(mc ->
                    new de.ja45.handy.erweiterung.networking.RelayTransport().meinName())));
            ctx.runOnClient(mc -> new de.ja45.handy.erweiterung.networking.RelayTransport().senden("Max", "§fl-test"));
            ctx.waitTicks(5);
            var fl = max.warte("fl");
            pruefen("Family Link: Protokollzeile kommt über den Relay an", fl != null && fl.get("zeile").getAsString().equals("§fl-test")
                    && fl.get("von").getAsString().equals(ich));
            messengerKnoepfe(ctx);
            relayNeustartTest(ctx, adresse, ich, max);
        } catch (Exception e) {
            pruefen("Messenger-Test ohne Ausnahme (" + e + ")", false);
        } finally {
            // Relay läuft weiter – Family Link braucht ihn danach noch; der Prozess endet mit dem Test
            if (relay != null) {
                Runtime.getRuntime().addShutdownHook(new Thread(relay::destroy));
            }
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.serverSetzen("ws://127.0.0.1:" + relayPort));
        }
    }

    private void werkzeugeTest(ClientGameTestContext ctx, TestSingleplayerContext welt) {
        ctx.runOnClient(mc -> {
            for (String a : new String[] {"bauliste", "farm", "tod", "notizen", "serverinfo"}) {
                de.ja45.handy.erweiterung.integration.ErweiterungsApps.installationen().sofortInstallieren(a);
            }
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.bauliste.BaulisteSeite());
        });
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.werkzeuge.bauliste.BaulisteSeite) HandyMod.anzeige().aktuelle()).testAnlegen("Burg"));
        ctx.runOnClient(mc -> {
            var p = de.ja45.handy.erweiterung.werkzeuge.bauliste.Bauliste.projekte().get(0);
            de.ja45.handy.erweiterung.werkzeuge.bauliste.Bauliste.hinzufuegen(p, net.minecraft.world.item.Items.STONE_BRICKS, 640);
            de.ja45.handy.erweiterung.werkzeuge.bauliste.Bauliste.hinzufuegen(p, net.minecraft.world.item.Items.OAK_LOG, 32);
            de.ja45.handy.erweiterung.werkzeuge.bauliste.Bauliste.hinzufuegen(p, net.minecraft.world.item.Items.GLASS, 10);
        });
        welt.getServer().runCommand("give @a minecraft:glass 12");
        welt.getServer().runCommand("give @a minecraft:oak_log 5");
        ctx.waitTicks(10);
        ctx.takeScreenshot("werkzeug_01_bauliste");
        pruefen("Bauliste: Glas im Inventar wird automatisch abgehakt", ctx.computeOnClient(mc -> {
            var p = de.ja45.handy.erweiterung.werkzeuge.bauliste.Bauliste.projekte().get(0);
            return de.ja45.handy.erweiterung.werkzeuge.bauliste.Bauliste.erledigt(p.posten.get(2))
                    && !de.ja45.handy.erweiterung.werkzeuge.bauliste.Bauliste.erledigt(p.posten.get(1));
        }));
        // Farm-Rechner: Messung über das Inventar
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.werkzeuge.farm.FarmSeite.testMessung(net.minecraft.world.item.Items.SUGAR_CANE, false);
            de.ja45.handy.erweiterung.werkzeuge.farm.FarmSeite.tab(0);
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.farm.FarmSeite());
        });
        welt.getServer().runCommand("give @a minecraft:sugar_cane 5");
        ctx.waitTicks(10);
        ctx.takeScreenshot("werkzeug_02_farm_messen");
        double rate = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.farm.FarmSeite.testRate());
        pruefen("Farm-Rechner: Messung (5 in 1 Min ≈ 300/h, gemessen " + Math.round(rate) + ")", rate > 250 && rate < 310);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.farm.FarmSeite.tab(1));
        ctx.waitTicks(5);
        ctx.takeScreenshot("werkzeug_03_farm_pflanzen");
        // Todes-App
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.werkzeuge.tod.Tode.testMerken();
            mc.player.setYRot(mc.player.getYRot() + 120);
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.tod.TodSeite());
        });
        ctx.waitTicks(40);
        ctx.takeScreenshot("werkzeug_04_tod");
        pruefen("Todes-App: Tod gespeichert, Timer läuft (Bereich geladen)", ctx.computeOnClient(mc -> {
            var l = de.ja45.handy.erweiterung.werkzeuge.tod.Tode.tode();
            return !l.isEmpty() && l.get(0).restTicks < de.ja45.handy.erweiterung.werkzeuge.tod.Tode.DESPAWN_TICKS;
        }));
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.tod.Tode.alsZiel(de.ja45.handy.erweiterung.werkzeuge.tod.Tode.tode().get(0)));
        pruefen("Todes-App: als Ziel auf der Karte", ctx.computeOnClient(mc ->
                de.ja45.handy.erweiterung.werkzeuge.karte.Karte.ziel().map(w -> w.name.startsWith("Tod")).orElse(false)));
        // Notizen mit Buch
        int altSlot = ctx.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
        welt.getServer().runCommand("item replace entity @a hotbar.8 with minecraft:writable_book[writable_book_content={pages:[\"Bauplan: Turm 20 hoch\",\"Fenster: Glas\"]}]");
        ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(8));
        ctx.waitTicks(5);
        String buch = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.notizen.Notizen.ausBuch());
        pruefen("Notizen: Text aus dem Buch in der Hand", buch != null && buch.contains("Turm 20 hoch") && buch.contains("Fenster"));
        ctx.runOnClient(mc -> {
            var n = de.ja45.handy.erweiterung.werkzeuge.notizen.Notizen.neu("Turm", "");
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.notizen.NotizenSeite(n));
        });
        ctx.waitTicks(3);
        ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.werkzeuge.notizen.NotizenSeite) HandyMod.anzeige().aktuelle())
                .testText("Einkaufsliste:\n- 3 Stacks Stein\n- Glas für die Fenster\n\n" + buch));
        ctx.waitTicks(5);
        ctx.takeScreenshot("werkzeug_05_notizen");
        pruefen("Notizen: gespeichert", ctx.computeOnClient(mc ->
                de.ja45.handy.erweiterung.werkzeuge.notizen.Notizen.alle().get(0).text.contains("Glas für die Fenster")));
        // Server-Info
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.serverinfo.ServerInfoSeite()));
        ctx.waitTicks(60);
        ctx.takeScreenshot("werkzeug_06_serverinfo");
        pruefen("Server-Info: TPS bekannt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.serverinfo.ServerInfo.tps() > 0));
        pruefen("Server-Info: TPS-Schätzung aus Zeitpaketen (20 Ticks/s)", Math.abs(
                de.ja45.handy.erweiterung.werkzeuge.serverinfo.ServerInfo.testTps(new long[][] {{0, 0}, {20, 1_000_000_000L}, {40, 2_000_000_000L}}) - 20) < 0.01);
        welt.getServer().runCommand("clear @a minecraft:glass");
        welt.getServer().runCommand("clear @a minecraft:oak_log");
        welt.getServer().runCommand("clear @a minecraft:sugar_cane");
        welt.getServer().runCommand("clear @a minecraft:writable_book");
        ctx.runOnClient(mc -> {
            mc.player.getInventory().setSelectedSlot(altSlot);
            HandyMod.anzeige().home();
        });
        ctx.waitTicks(5);
    }

    private static String sinusAdpcm(double hz, int bloecke) {
        var k = new de.ja45.handy.erweiterung.messenger.ton.Adpcm();
        var out = new java.io.ByteArrayOutputStream();
        int n = 0;
        for (int b = 0; b < bloecke; b++) {
            short[] s = new short[960];
            for (int i = 0; i < 960; i++, n++) {
                s[i] = (short) (Math.sin(n * 2 * Math.PI * hz / 16000) * 9000);
            }
            out.writeBytes(k.kodieren(s, 960));
        }
        return java.util.Base64.getEncoder().encodeToString(out.toByteArray());
    }

    /** Während eines Anrufs: über Pille, Sperrbildschirm und Mitteilungszentrale zurück in die Anruf-Ansicht. */
    private void anrufZurueckTest(ClientGameTestContext ctx) {
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        // Ansicht wie im echten Gebrauch: Messenger › Anruf
        Object anruf = ctx.computeOnClient(mc -> {
            var a = HandyMod.anzeige();
            a.home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite());
            var s = new de.ja45.handy.erweiterung.messenger.AnrufSeite();
            HandyIntegration.oeffnen(s);
            HandyMod.einstellungen().bedienen = "umschalten";
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(a));
            return s;
        });
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg();
        });
        ctx.waitTicks(5);
        float faktor = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
        // 1) grüne Pille oben links
        float[] pille = flaechen(ctx).stream().filter(t -> Math.abs(t[3] - 14 * faktor) < 1 && t[2] < 70 * faktor)
                .min(java.util.Comparator.comparingDouble((float[] t) -> t[0])).orElse(null);
        if (pille != null) {
            mausKlick(ctx, pille);
        }
        ctx.waitTicks(3);
        boolean pilleOk = ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() == anruf);
        boolean messengerDarunter = ctx.computeOnClient(mc -> {
            var d = ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$stapel();
            return d.stream().anyMatch(x -> x instanceof de.ja45.handy.erweiterung.messenger.MessengerSeite);
        });
        pruefen("Anruf: grüne Pille führt zurück in die Anruf-Ansicht", pille != null && pilleOk);
        pruefen("Anruf: Ansicht wie vorher (Messenger darunter, Zurück funktioniert)", messengerDarunter);
        // 2) Handy zu und wieder auf → Sperrbildschirm mit Anruf-Karte
        ctx.runOnClient(mc -> {
            var a = HandyMod.anzeige();
            a.umschalten();
            a.umschalten();
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(a));
        });
        ctx.waitTicks(8);
        boolean sperre = ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.mod.ui.seiten.SperrSeite);
        ctx.takeScreenshot("snap_17b_anruf_sperrbildschirm");
        float[] karte = flaechen(ctx).stream().filter(t -> Math.abs(t[3] - 34 * faktor) < 1)
                .min(java.util.Comparator.comparingDouble((float[] t) -> t[1])).orElse(null);
        if (karte != null) {
            mausKlick(ctx, karte);
        }
        ctx.waitTicks(3);
        pruefen("Anruf: Sperrbildschirm zeigt den Anruf, Antippen führt zurück", sperre && karte != null
                && ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() == anruf));
        // 3) Mitteilungszentrale
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            de.ja45.handy.erweiterung.mitteilungen.Zentrale.oeffnen(de.ja45.handy.erweiterung.mitteilungen.Zentrale.Ebene.MITTEILUNGEN);
        });
        ctx.waitTicks(12);
        ctx.takeScreenshot("snap_17c_anruf_mitteilungen");
        float[] karte2 = flaechen(ctx).stream().filter(t -> Math.abs(t[3] - 34 * faktor) < 1)
                .min(java.util.Comparator.comparingDouble((float[] t) -> t[1])).orElse(null);
        if (karte2 != null) {
            mausKlick(ctx, karte2);
        }
        ctx.waitTicks(3);
        pruefen("Anruf: Mitteilungszentrale zeigt den Anruf, Antippen führt zurück", karte2 != null
                && ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() == anruf
                        && de.ja45.handy.erweiterung.mitteilungen.Zentrale.ebene() == de.ja45.handy.erweiterung.mitteilungen.Zentrale.Ebene.KEINE));
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.einstellungen().bedienen = altBed;
        });
        ctx.waitTicks(2);
    }

    /** Im FaceTime-Anruf: kleines Bild antippen tauscht groß/klein, nochmal tippen tauscht zurück. */
    private void tauschTest(ClientGameTestContext ctx) {
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        var seite = ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle());
        ctx.runOnClient(mc -> {
            HandyMod.einstellungen().bedienen = "umschalten";
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(5);
        float faktor = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
        float[] klein = flaechen(ctx).stream().filter(t -> t[2] < 70 * faktor && t[3] / t[2] > 1.55f && t[3] / t[2] < 2.0f)
                .min(java.util.Comparator.comparingDouble((float[] t) -> t[1])).orElse(null);
        if (klein != null) {
            mausKlick(ctx, klein);
        }
        ctx.waitTicks(5);
        boolean getauscht = seite instanceof de.ja45.handy.erweiterung.messenger.AnrufSeite a && a.getauscht();
        ctx.takeScreenshot("snap_19c_facetime_getauscht");
        pruefen("FaceTime: kleines Bild antippen macht dich groß", klein != null && getauscht);
        if (klein != null) {
            mausKlick(ctx, klein);
        }
        ctx.waitTicks(3);
        pruefen("FaceTime: nochmal antippen tauscht zurück", seite instanceof de.ja45.handy.erweiterung.messenger.AnrufSeite a2 && !a2.getauscht());
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.einstellungen().bedienen = altBed;
        });
        ctx.waitTicks(2);
    }

    private static String adpcmBlock(int hz, float lautstaerke) {
        short[] s = new short[960];
        for (int i = 0; i < 960; i++) {
            s[i] = (short) (Math.sin(i * 2 * Math.PI * hz / 16000) * 9000 * lautstaerke);
        }
        return java.util.Base64.getEncoder().encodeToString(new de.ja45.handy.erweiterung.messenger.ton.Adpcm().kodieren(s, 960));
    }

    /** Gruppenanruf mit Max und Lena: Klingeln, Annehmen per Maus, Stimmen gemischt, Videokacheln, Fokus, Stumm, Lautstärke, Beitreten. */
    private void gruppenAnrufTest(ClientGameTestContext ctx, String ich, TestFreund max, TestFreund lena, String gid) throws Exception {
        java.util.concurrent.atomic.AtomicInteger bl = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicReference<Float> pg = new java.util.concurrent.atomic.AtomicReference<>(0f);
        de.ja45.handy.erweiterung.messenger.ton.Ton.testLautsprecher = blk -> {
            bl.incrementAndGet();
            pg.set(Math.max(pg.get(), de.ja45.handy.erweiterung.messenger.ton.Ton.pegel(blk)));
        };
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            HandyMod.einstellungen().bedienen = "umschalten";
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        max.senden("{\"t\":\"gruppenanruf_start\",\"gruppe\":\"" + gid + "\",\"id\":\"grpanruf01\",\"video\":true}");
        ctx.waitTicks(20);
        boolean klingelt = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.GruppenAnruf.zustand()
                == de.ja45.handy.erweiterung.messenger.GruppenAnruf.Zustand.KLINGELT
                && "Bauteam".equals(de.ja45.handy.erweiterung.messenger.GruppenAnruf.gruppenName())
                && "Max".equals(de.ja45.handy.erweiterung.messenger.GruppenAnruf.von()));
        pruefen("Gruppenanruf: klingelt bei dir (Bauteam, von Max)", klingelt);
        ctx.runOnClient(mc -> {
            if (!(HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.messenger.GruppenAnrufSeite)) {
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.GruppenAnrufSeite());
            }
        });
        ctx.waitTicks(5);
        ctx.takeScreenshot("grp_01_klingelt");
        float faktor = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
        float[] annehmen = flaechen(ctx).stream().filter(t -> Math.abs(t[2] - 32 * faktor) < 1 && Math.abs(t[3] - 32 * faktor) < 1)
                .max(java.util.Comparator.comparingDouble((float[] t) -> t[0])).orElse(null);
        if (annehmen != null) {
            mausKlick(ctx, annehmen);
        }
        ctx.waitTicks(10);
        pruefen("Gruppenanruf: per Maus angenommen", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.GruppenAnruf.zustand()
                == de.ja45.handy.erweiterung.messenger.GruppenAnruf.Zustand.VERBUNDEN));
        var st2 = max.warte("gruppenanruf_stand", o -> o.getAsJsonArray("teilnehmer").size() == 2);
        pruefen("Gruppenanruf: Server meldet 2 Teilnehmer", st2 != null);
        lena.senden("{\"t\":\"gruppenanruf_beitreten\",\"id\":\"grpanruf01\"}");
        ctx.waitTicks(10);
        String blau = de.ja45.handy.erweiterung.messenger.Video.testbild(0xFF2A6BE0);
        String gruen = de.ja45.handy.erweiterung.messenger.Video.testbild(0xFF30C060);
        String tonMax = adpcmBlock(440, 1f);
        String tonLena = adpcmBlock(660, 1f);
        bl.set(0);
        pg.set(0f);
        for (int i = 0; i < 25; i++) {
            max.senden("{\"t\":\"audio\",\"id\":\"grpanruf01\",\"d\":\"" + tonMax + "\"}");
            lena.senden("{\"t\":\"audio\",\"id\":\"grpanruf01\",\"d\":\"" + tonLena + "\"}");
            if (i % 3 == 0) {
                max.senden("{\"t\":\"video\",\"id\":\"grpanruf01\",\"d\":\"" + blau + "\"}");
                lena.senden("{\"t\":\"video\",\"id\":\"grpanruf01\",\"d\":\"" + gruen + "\"}");
            }
            Thread.sleep(55);
            ctx.waitTick();
        }
        ctx.waitTicks(10);
        ergebnisZeile("Gruppenanruf: " + bl.get() + " gemischte Blöcke abgespielt, Spitzenpegel " + String.format("%.2f", pg.get()));
        pruefen("Gruppenanruf: Stimmen von Max und Lena werden gemischt abgespielt", bl.get() >= 10 && pg.get() > 0.3f);
        pruefen("Gruppenanruf: 2 andere Teilnehmer", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.GruppenAnruf.andere().size()) == 2);
        pruefen("Gruppenanruf: Videobilder von Max und Lena kommen an", ctx.computeOnClient(mc -> {
            var a = de.ja45.handy.erweiterung.messenger.GruppenAnruf.kanal("Max");
            var b = de.ja45.handy.erweiterung.messenger.GruppenAnruf.kanal("Lena");
            return a != null && a.aktiv() && b != null && b.aktiv();
        }));
        var meinTon = max.warte("audio", o -> o.has("von") && ich.equals(o.get("von").getAsString()));
        pruefen("Gruppenanruf: dein Mikrofon geht an die anderen", meinTon != null);
        var meinBild = lena.warte("video", o -> o.has("von") && ich.equals(o.get("von").getAsString()));
        pruefen("Gruppenanruf: dein Kamerabild geht an die anderen", meinBild != null);
        lena.senden("{\"t\":\"gruppenanruf_stumm\",\"id\":\"grpanruf01\",\"an\":true}");
        for (int i = 0; i < 6; i++) {
            max.senden("{\"t\":\"video\",\"id\":\"grpanruf01\",\"d\":\"" + blau + "\"}");
            lena.senden("{\"t\":\"video\",\"id\":\"grpanruf01\",\"d\":\"" + gruen + "\"}");
            ctx.waitTicks(4);
        }
        pruefen("Gruppenanruf: Lena ist stumm (wird angezeigt)", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.GruppenAnruf.andere()
                .stream().anyMatch(t -> t.name().equals("Lena") && t.stumm())));
        ctx.takeScreenshot("grp_02_raster");
        // Max antippen → groß
        var seite = ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle());
        java.util.List<float[]> kacheln = flaechen(ctx).stream().filter(t -> t[3] > 60 * faktor && t[2] > 40 * faktor)
                .sorted(java.util.Comparator.comparingDouble((float[] t) -> t[1]).thenComparingDouble(t -> t[0])).toList();
        if (kacheln.size() >= 2) {
            mausKlick(ctx, kacheln.get(1));
        }
        for (int i = 0; i < 4; i++) {
            max.senden("{\"t\":\"video\",\"id\":\"grpanruf01\",\"d\":\"" + blau + "\"}");
            ctx.waitTicks(4);
        }
        String fokus = seite instanceof de.ja45.handy.erweiterung.messenger.GruppenAnrufSeite gs ? gs.fokus() : null;
        ctx.takeScreenshot("grp_03_fokus");
        pruefen("Gruppenanruf: Kachel antippen holt sie groß (" + fokus + ", " + kacheln.size() + " Kacheln)", fokus != null && !fokus.isEmpty());
        // Lautstärke pro Spieler: Max auf 0 % → nur noch Stille von Max
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.spielerSetzen("Max", 0));
        ctx.waitTicks(10);
        pg.set(0f);
        for (int i = 0; i < 12; i++) {
            max.senden("{\"t\":\"audio\",\"id\":\"grpanruf01\",\"d\":\"" + tonMax + "\"}");
            Thread.sleep(55);
            ctx.waitTick();
        }
        ctx.waitTicks(8);
        float leise = pg.get();
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.spielerSetzen("Max", 100));
        pruefen("Gruppenanruf: Max auf 0 % ist bei dir stumm (Pegel " + String.format("%.3f", leise) + ")", leise < 0.02f);
        // Kamera aus wird gemeldet
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.GruppenAnruf.kameraUmschalten());
        var kAus = max.warte("gruppenanruf_stand", o -> {
            for (var e : o.getAsJsonArray("teilnehmer")) {
                var p = e.getAsJsonObject();
                if (p.get("name").getAsString().equals(ich) && !p.get("kamera").getAsBoolean()) {
                    return true;
                }
            }
            return false;
        });
        pruefen("Gruppenanruf: deine Kamera aus wird allen gemeldet", kAus != null);
        // Verlassen → Max und Lena bleiben drin; im Gruppenchat „Beitreten“
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.GruppenAnruf.verlassen());
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.ChatSeite("#" + gid)));
        ctx.waitTicks(10);
        ctx.takeScreenshot("grp_04_beitreten");
        boolean banner = ctx.computeOnClient(mc -> {
            var l = de.ja45.handy.erweiterung.messenger.GruppenAnruf.laufend(gid);
            return l != null && l.teilnehmer().size() == 2 && !de.ja45.handy.erweiterung.messenger.GruppenAnruf.aktiv();
        });
        pruefen("Gruppenanruf: nach dem Verlassen läuft er für die anderen weiter (Beitreten im Chat)", banner);
        float maxB = (float) flaechen(ctx).stream().mapToDouble(t -> t[2]).max().orElse(0);
        float[] beitreten = flaechen(ctx).stream().filter(t -> Math.abs(t[3] - 22 * faktor) < 1 && t[2] >= maxB - 1)
                .min(java.util.Comparator.comparingDouble((float[] t) -> t[1])).orElse(null);
        if (beitreten != null) {
            mausKlick(ctx, beitreten);
        }
        ctx.waitTicks(10);
        pruefen("Gruppenanruf: „Beitreten“ im Gruppenchat per Maus", beitreten != null && ctx.computeOnClient(mc ->
                de.ja45.handy.erweiterung.messenger.GruppenAnruf.zustand() == de.ja45.handy.erweiterung.messenger.GruppenAnruf.Zustand.VERBUNDEN));
        pruefen("Gruppenanruf: wieder 3 Teilnehmer", max.warte("gruppenanruf_stand", o -> o.getAsJsonArray("teilnehmer").size() == 3) != null);
        // Alle gehen → Anruf vorbei
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.GruppenAnruf.verlassen());
        max.senden("{\"t\":\"gruppenanruf_verlassen\",\"id\":\"grpanruf01\"}");
        lena.senden("{\"t\":\"gruppenanruf_verlassen\",\"id\":\"grpanruf01\"}");
        ctx.waitTicks(15);
        pruefen("Gruppenanruf: vorbei, wenn alle weg sind", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.GruppenAnruf.laufend(gid) == null
                && !de.ja45.handy.erweiterung.messenger.GruppenAnruf.aktiv()));
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.einstellungen().bedienen = altBed;
            HandyMod.anzeige().home();
        });
        ctx.waitTicks(3);
    }

    /** Handy-Einstellungen › Audio & Mikrofon: Zeile da, Mikrofon testen, Mikrofon-Lautstärke wirkt. */
    private void audioEinstellungenTest(ClientGameTestContext ctx) {
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        de.ja45.handy.erweiterung.messenger.ton.Ton.testMikrofon = () -> {
            short[] s = new short[960];
            for (int i = 0; i < 960; i++) {
                s[i] = (short) (Math.sin(i * 2 * Math.PI * 300 / 16000) * 4000);
            }
            return s;
        };
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg();
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.mod.ui.seiten.EinstellungenSeite());
            HandyMod.einstellungen().bedienen = "umschalten";
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(10);
        ctx.takeScreenshot("audio_01_einstellungen");
        // Zeilen der Einstellungen von oben nach unten: „Audio & Mikrofon“ ist die nach „Töne“
        float faktor = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
        boolean geoeffnet = false;
        for (float[] t : flaechen(ctx).stream().filter(t -> t[2] > 120 * faktor && t[3] > 12 * faktor && t[3] < 30 * faktor)
                .sorted(java.util.Comparator.comparingDouble((float[] t) -> -t[1])).toList()) {
            mausKlick(ctx, t);
            ctx.waitTicks(3);
            if (ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.messenger.ton.AudioSeite)) {
                geoeffnet = true;
                break;
            }
            ctx.runOnClient(mc -> {
                if (!(HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.mod.ui.seiten.EinstellungenSeite)) {
                    HandyMod.anzeige().zurueck();
                }
            });
            ctx.waitTicks(2);
        }
        pruefen("Audio: Zeile „Audio & Mikrofon“ in den Handy-Einstellungen öffnet die Seite", geoeffnet);
        if (!geoeffnet) {
            ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.ton.AudioSeite()));
            ctx.waitTicks(3);
        }
        // „Mikrofon testen“ = erster Schalter
        float[] schalter = flaechen(ctx).stream().filter(t -> Math.abs(t[2] - 32 * faktor) < 1 && Math.abs(t[3] - 22 * faktor) < 1)
                .min(java.util.Comparator.comparingDouble((float[] t) -> t[1])).orElse(null);
        if (schalter != null) {
            mausKlick(ctx, schalter);
        }
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.daten().mikrofonProzent = 100);
        ctx.waitTicks(10);
        float normal = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.ton.MikrofonTest.pegel());
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.daten().mikrofonProzent = 200);
        ctx.waitTicks(10);
        float laut = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.ton.MikrofonTest.pegel());
        ctx.takeScreenshot("audio_02_seite");
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.daten().mikrofonProzent = 100);
        ergebnisZeile("Audio: Mikrofon-Pegel 100 % = " + String.format("%.2f", normal) + ", 200 % = " + String.format("%.2f", laut));
        pruefen("Audio: „Mikrofon testen“ per Maus zeigt Pegel", schalter != null && normal > 0.1f);
        pruefen("Audio: Mikrofon-Lautstärke 200 % macht lauter", laut > normal * 1.6f);
        int geraete = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.mikrofone().size()
                + de.ja45.handy.erweiterung.messenger.ton.TonEinstellungen.ausgaben().size());
        ergebnisZeile("Audio: " + geraete + " Audiogeräte im Test-System gefunden (ohne Soundkarte meist 0)");
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.einstellungen().bedienen = altBed;
            HandyMod.anzeige().home();
        });
        ctx.waitTicks(15);
        pruefen("Audio: Mikrofontest stoppt, wenn die Seite zu ist", !ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.ton.MikrofonTest.laeuft()));
        de.ja45.handy.erweiterung.messenger.ton.Ton.testMikrofon = null;
    }

    private void messengerExtras(ClientGameTestContext ctx, String adresse, String ich, TestFreund max) throws Exception {
        TestFreund lena = new TestFreund(adresse, "Lena");
        lena.senden("{\"t\":\"anfrage\",\"an\":\"" + ich + "\"}");
        ctx.waitTicks(20);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Relay.annehmen("Lena"));
        ctx.waitTicks(20);
        // Gruppe anlegen
        ctx.runOnClient(mc -> new de.ja45.handy.erweiterung.messenger.GruppenSeite(null).testAnlegen("Bauteam", java.util.List.of("Max", "Lena")));
        ctx.waitTicks(20);
        var gl = max.warte("gruppen");
        pruefen("Gruppe: angelegt und beim Freund angekommen", gl != null && gl.getAsJsonArray("liste").size() == 1);
        String gid = gl == null ? "" : gl.getAsJsonArray("liste").get(0).getAsJsonObject().get("id").getAsString();
        lena.senden("{\"t\":\"nachricht\",\"gruppe\":\"" + gid + "\",\"id\":\"lg1\",\"text\":\"Ich bring Holz mit!\"}");
        max.senden("{\"t\":\"nachricht\",\"gruppe\":\"" + gid + "\",\"id\":\"mg1\",\"text\":\"Treffpunkt am Spawn\"}");
        // Sprachnachricht von Max (2 Sekunden Ton)
        max.senden("{\"t\":\"nachricht\",\"an\":\"" + ich + "\",\"id\":\"mv1\",\"audio\":\"" + sinusAdpcm(440, 33) + "\",\"dauer\":1980}");
        ctx.waitTicks(30);
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.ChatSeite("#" + gid));
        });
        lena.senden("{\"t\":\"tippt\",\"gruppe\":\"" + gid + "\"}");
        ctx.waitTicks(15);
        ctx.runOnClient(mc -> ((de.ja45.handy.erweiterung.messenger.ChatSeite) HandyMod.anzeige().aktuelle()).testSenden("Super, bis gleich!"));
        ctx.waitTicks(10);
        ctx.takeScreenshot("snap_13_gruppe");
        pruefen("Gruppe: Nachrichten von beiden Freunden", ctx.computeOnClient(mc ->
                de.ja45.handy.erweiterung.messenger.Relay.chat("#" + gid).nachrichten.size() == 3));
        java.util.function.Predicate<com.google.gson.JsonObject> meine = o -> o.has("text") && "Super, bis gleich!".equals(o.get("text").getAsString());
        pruefen("Gruppe: eigene Nachricht kommt bei allen an", lena.warte("nachricht", meine) != null && max.warte("nachricht", meine) != null);
        // Sprachnachricht abspielen (Test-Lautsprecher)
        java.util.concurrent.atomic.AtomicInteger bloecke = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicReference<Float> pegel = new java.util.concurrent.atomic.AtomicReference<>(0f);
        de.ja45.handy.erweiterung.messenger.ton.Ton.testLautsprecher = blk -> {
            bloecke.incrementAndGet();
            pegel.set(Math.max(pegel.get(), de.ja45.handy.erweiterung.messenger.ton.Ton.pegel(blk)));
        };
        de.ja45.handy.erweiterung.messenger.ton.Ton.testMikrofon = () -> {
            short[] s = new short[960];
            for (int i = 0; i < 960; i++) {
                s[i] = (short) (Math.sin(i * 2 * Math.PI * 300 / 16000) * 7000);
            }
            return s;
        };
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.ChatSeite("Max")));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> {
            var c = de.ja45.handy.erweiterung.messenger.Relay.chat("Max");
            var n = c.nachrichten.stream().filter(x -> x.audio != null).findFirst().orElse(null);
            if (n != null) {
                de.ja45.handy.erweiterung.messenger.Sprachnachrichten.abspielen(n.id,
                        de.ja45.handy.erweiterung.messenger.Relay.ordner().resolve("audio").resolve(n.audio));
            }
        });
        ctx.waitTicks(12);
        ctx.takeScreenshot("snap_14_sprachnachricht");
        ctx.waitTicks(50);
        pruefen("Sprachnachricht: empfangen und abgespielt (" + bloecke.get() + " Blöcke, Pegel " + String.format("%.2f", pegel.get()) + ")",
                bloecke.get() >= 30 && pegel.get() > 0.3f);
        // eigene Sprachnachricht senden
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Sprachnachrichten.testSenden("Max",
                java.util.Base64.getDecoder().decode(sinusAdpcm(500, 17))));
        var sprache = max.warte("nachricht", o -> o.has("audio"));
        pruefen("Sprachnachricht: eigene kommt beim Freund an", sprache != null && sprache.has("audio") && sprache.get("dauer").getAsLong() > 900);
        // Anruf: Max ruft an
        max.senden("{\"t\":\"anruf\",\"an\":\"" + ich + "\",\"id\":\"anruf123\"}");
        ctx.waitTicks(15);
        pruefen("Anruf: klingelt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.zustand()
                == de.ja45.handy.erweiterung.messenger.Anrufe.Zustand.KLINGELT));
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufSeite()));
        ctx.waitTicks(5);
        ctx.takeScreenshot("snap_15_anruf_eingehend");
        bloecke.set(0);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.annehmen());
        ctx.waitTicks(10);
        pruefen("Anruf: verbunden", max.warte("anruf_verbunden") != null && ctx.computeOnClient(mc ->
                de.ja45.handy.erweiterung.messenger.Anrufe.zustand() == de.ja45.handy.erweiterung.messenger.Anrufe.Zustand.VERBUNDEN));
        // Max spricht: 1 Sekunde Ton in Blöcken
        String[] teile = new String[17];
        var k = new de.ja45.handy.erweiterung.messenger.ton.Adpcm();
        for (int b = 0; b < teile.length; b++) {
            short[] s = new short[960];
            for (int i = 0; i < 960; i++) {
                s[i] = (short) (Math.sin((b * 960 + i) * 2 * Math.PI * 440 / 16000) * 9000);
            }
            teile[b] = java.util.Base64.getEncoder().encodeToString(k.kodieren(s, 960));
        }
        for (String t : teile) {
            max.senden("{\"t\":\"audio\",\"id\":\"anruf123\",\"d\":\"" + t + "\"}");
            Thread.sleep(55);
        }
        ctx.waitTicks(30);
        ctx.takeScreenshot("snap_16_anruf_verbunden");
        pruefen("Anruf: Stimme vom Freund kommt an (" + bloecke.get() + " Blöcke)", bloecke.get() >= 10);
        var vonMir = max.warte("audio");
        pruefen("Anruf: eigenes Mikrofon geht zum Freund", vonMir != null && vonMir.get("d").getAsString().length() > 400);
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
        });
        ctx.waitTicks(5);
        ctx.takeScreenshot("snap_17_anruf_pille");
        anrufZurueckTest(ctx);
        max.senden("{\"t\":\"anruf_ende\",\"id\":\"anruf123\"}");
        ctx.waitTicks(15);
        pruefen("Anruf: aufgelegt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.zustand()
                == de.ja45.handy.erweiterung.messenger.Anrufe.Zustand.KEINER));
        // FaceTime: Max ruft per Video an
        max.senden("{\"t\":\"anruf\",\"an\":\"" + ich + "\",\"id\":\"video123\",\"video\":true}");
        ctx.waitTicks(15);
        pruefen("FaceTime: Videoanruf klingelt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.video()
                && de.ja45.handy.erweiterung.messenger.Anrufe.zustand() == de.ja45.handy.erweiterung.messenger.Anrufe.Zustand.KLINGELT));
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.AnrufSeite()));
        ctx.waitTicks(5);
        ctx.takeScreenshot("snap_18_facetime_klingelt");
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.annehmen());
        ctx.waitTicks(10);
        String rot = de.ja45.handy.erweiterung.messenger.Video.testbild(0xFFE0302A);
        // wie im echten Anruf: laufend Bilder, während das Spiel weiterläuft
        for (int i = 0; i < 10; i++) {
            max.senden("{\"t\":\"video\",\"id\":\"video123\",\"d\":\"" + rot + "\"}");
            ctx.waitTicks(4);
        }
        ctx.takeScreenshot("snap_19_facetime_verbunden");
        pruefen("FaceTime: Bild vom Freund kommt an (" + de.ja45.handy.erweiterung.messenger.Video.bilderEmpfangen() + ")",
                de.ja45.handy.erweiterung.messenger.Video.bilderEmpfangen() >= 3);
        var vonMirBild = max.warte("video");
        int mitte = vonMirBild == null ? 0 : de.ja45.handy.erweiterung.messenger.Video.testMitte(vonMirBild.get("d").getAsString());
        pruefen("FaceTime: eigenes Kamerabild geht als JPEG zum Freund (Mitte #" + Integer.toHexString(mitte) + ")",
                vonMirBild != null && (mitte & 0xFFFFFF) != 0);
        int[] groesse = vonMirBild == null ? new int[2] : de.ja45.handy.erweiterung.messenger.Video.testGroesse(vonMirBild.get("d").getAsString());
        pruefen("FaceTime: Bildgröße „Normal“ 270×480 (" + groesse[0] + "×" + groesse[1] + ")", groesse[0] == 270 && groesse[1] == 480);
        // eigene Bilder pro Sekunde: in 3 s Spielzeit
        long vorher = de.ja45.handy.erweiterung.messenger.Video.bilderGesendet();
        ctx.waitTicks(60);
        long proSek = (de.ja45.handy.erweiterung.messenger.Video.bilderGesendet() - vorher) / 3;
        ergebnisZeile("FaceTime: gesendet " + proSek + " Bilder/s (Software-Grafik im Test), verworfen "
                + de.ja45.handy.erweiterung.messenger.Video.bilderVerworfen());
        ctx.takeScreenshot("snap_19b_facetime_eigenes_bild");
        pruefen("FaceTime: eigenes Bild ist Selfie-Kamera", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.selfie()));
        tauschTest(ctx);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.kameraUmschalten());
        var status = max.warte("video_status");
        pruefen("FaceTime: Kamera aus wird dem Freund gemeldet", status != null && !status.get("an").getAsBoolean());
        max.senden("{\"t\":\"video_status\",\"id\":\"video123\",\"an\":false}");
        ctx.waitTicks(15);
        ctx.takeScreenshot("snap_20_facetime_kamera_aus");
        pruefen("FaceTime: Kamera des Freundes aus wird angezeigt", ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.messenger.Anrufe.gegenueberKamera()));
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Anrufe.auflegen());
        var ende = max.warte("anruf_ende");
        pruefen("FaceTime: Auflegen", ende != null);
        ctx.waitTicks(5);
        pruefen("FaceTime: danach wieder normale Kamera (keine Selfie-Reste)", ctx.computeOnClient(mc ->
                !de.ja45.handy.erweiterung.kamera.KameraLive.selfie()));
        // Messenger-Leiste über dem Home-Balken
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(1)));
        ctx.waitTicks(10);
        ctx.takeScreenshot("snap_21_leiste_unten");
        gruppenAnrufTest(ctx, ich, max, lena, gid);
        de.ja45.handy.erweiterung.messenger.ton.Ton.testMikrofon = null;
        de.ja45.handy.erweiterung.messenger.ton.Ton.testLautsprecher = null;
        lena.ws.abort();
    }

    private void spassTest(ClientGameTestContext ctx, TestSingleplayerContext welt) {
        String[] ids = {"soundboard", "wuerfel", "orakel", "haustier", "keks", "radar", "schritte"};
        ctx.runOnClient(mc -> {
            for (String a : ids) {
                de.ja45.handy.erweiterung.integration.ErweiterungsApps.installationen().sofortInstallieren(a);
            }
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spass.SoundboardSeite());
        });
        ctx.waitTicks(5);
        ctx.takeScreenshot("spass_01_soundboard");
        int[] w = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.spass.WuerfelSeite.testWerfen(false).clone());
        pruefen("Würfel: Werte 1 bis 6", w[0] >= 1 && w[0] <= 6 && w[1] >= 1 && w[1] <= 6);
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spass.WuerfelSeite()));
        ctx.waitTicks(20);
        ctx.takeScreenshot("spass_02_wuerfel");
        String antwort = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.spass.OrakelSeite.testFragen());
        pruefen("Orakel: antwortet", antwort != null && !antwort.isEmpty());
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spass.OrakelSeite()));
        ctx.waitTicks(25);
        ctx.takeScreenshot("spass_03_orakel");
        double vorher = ctx.computeOnClient(mc -> {
            de.ja45.handy.erweiterung.spass.Spass.daten().hunger = 30;
            return de.ja45.handy.erweiterung.spass.Spass.daten().hunger;
        });
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.spass.Haustier.fuettern();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spass.Haustier());
        });
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.spass.Haustier.streicheln(mc.getWindow().getGuiScaledWidth() / 4f, 120));
        ctx.waitTicks(6);
        ctx.takeScreenshot("spass_04_haustier");
        pruefen("Haustier: Füttern macht satt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.spass.Spass.daten().hunger) > vorher + 20);
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.spass.Spass.daten().kekse = 200;
            for (int i = 0; i < 5; i++) {
                de.ja45.handy.erweiterung.spass.KeksKlicker.klicken(100, 100);
            }
            de.ja45.handy.erweiterung.spass.KeksKlicker.kaufen(1);
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spass.KeksKlicker());
        });
        ctx.waitTicks(40);
        ctx.takeScreenshot("spass_05_keks");
        pruefen("Keks-Klicker: Oma gekauft, backt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.spass.Spass.daten().gebaeude[1] == 1
                && de.ja45.handy.erweiterung.spass.Spass.daten().kekse > 105));
        welt.getServer().runCommand("summon minecraft:zombie ~6 ~ ~3 {NoAI:1b,PersistenceRequired:1b}");
        welt.getServer().runCommand("summon minecraft:pig ~-5 ~ ~-4 {NoAI:1b}");
        ctx.waitTicks(20);
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spass.MobRadar()));
        ctx.waitTicks(10);
        ctx.takeScreenshot("spass_06_radar");
        pruefen("Mob-Radar: Zombie und Schwein gefunden", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.spass.MobRadar.testAnzahl(32)) >= 2);
        welt.getServer().runCommand("kill @e[type=minecraft:zombie]");
        welt.getServer().runCommand("kill @e[type=minecraft:pig]");
        double vorSchritte = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.spass.Schrittzaehler.testHeute());
        for (int i = 0; i < 20; i++) {
            ctx.runOnClient(mc -> mc.player.setPos(mc.player.getX() + 0.3, mc.player.getY(), mc.player.getZ()));
            ctx.waitTick();
        }
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.spass.Schrittzaehler()));
        ctx.waitTicks(5);
        ctx.takeScreenshot("spass_07_schritte");
        double nachSchritte = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.spass.Schrittzaehler.testHeute());
        pruefen("Schrittzähler: zählt gelaufene Blöcke (+" + String.format("%.1f", nachSchritte - vorSchritte) + ")", nachSchritte - vorSchritte > 4);
        ctx.runOnClient(mc -> HandyMod.anzeige().home());
        ctx.waitTicks(5);
    }

    private void modelleTest(ClientGameTestContext ctx) {
        String altModell = ctx.computeOnClient(mc -> HandyMod.einstellungen().modell);
        for (String m : de.ja45.handy.mod.ui.Gehaeuse.MODELLE) {
            ctx.runOnClient(mc -> {
                HandyMod.einstellungen().modell = m;
                HandyMod.einstellungen().position = "links";
                mc.player.setYRot(30);
                mc.player.setXRot(10);
                HandyMod.anzeige().home();
            });
            ctx.waitTicks(12);
            ctx.takeScreenshot("modell_" + m);
        }
        ctx.runOnClient(mc -> HandyMod.einstellungen().modell = altModell);
        ctx.waitTicks(5);
    }

    // ------------------------------------------------------------------ Knöpfe mit echter Maus prüfen

    /** Alle Tippflächen der aktuellen Seite in GUI-Koordinaten {x, y, b, h}. */
    private static List<float[]> flaechen(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> {
            var z = (de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
            float ux = z.handyErweiterung$ursprungX();
            float uy = z.handyErweiterung$ursprungY();
            float f = z.handyErweiterung$faktor();
            List<float[]> l = new java.util.ArrayList<>();
            for (var t : z.handyErweiterung$ziele()) {
                l.add(new float[] {ux + t.x() * f, uy + t.y() * f, t.b() * f, t.h() * f});
            }
            return l;
        });
    }

    /** Ein Fingerabdruck des sichtbaren Zustands: Seite, Kamera, Tippflächen. */
    private static String zustand(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> {
            var a = HandyMod.anzeige();
            StringBuilder sb = new StringBuilder(a.aktuelle() == null ? "-" : a.aktuelle().getClass().getSimpleName());
            sb.append('|').append(de.ja45.handy.erweiterung.kamera.KameraLive.selfie());
            sb.append('|').append(de.ja45.handy.erweiterung.messenger.MessengerSeite.aktuelleSeite());
            sb.append('|').append(de.ja45.handy.erweiterung.messenger.SnapKamera.filter);
            sb.append('|').append(de.ja45.handy.erweiterung.messenger.SnapKamera.zustandsText());
            if (a.aktuelle() instanceof de.ja45.handy.erweiterung.messenger.MessengerSeite m) {
                sb.append('|').append(m.testWerkzeug());
            }
            var z = (de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) a;
            for (var t : z.handyErweiterung$ziele()) {
                sb.append(';').append(t.x()).append(',').append(t.y()).append(',').append(t.b());
            }
            return sb.toString();
        });
    }

    /** Bearbeiten nach dem Foto: Sticker per Maus einfügen, verschieben, vergrößern, löschen. */
    private void snapBearbeitenTest(ClientGameTestContext ctx) {
        if (ctx.computeOnClient(mc -> editor()) == null) {
            pruefen("Bearbeiten: Seite offen", false);
            return;
        }
        // ☺ (zweiter runder Knopf rechts) per Maus, dann den ersten Sticker
        float fk = faktor(ctx);
        List<float[]> runde = flaechen(ctx).stream().filter(f -> Math.abs(f[2] - f[3]) < 0.5f && Math.abs(f[2] - 20 * fk) < 1).toList();
        double rechts = runde.stream().mapToDouble(f -> f[0]).max().orElse(0);
        List<float[]> knoepfe = runde.stream().filter(f -> f[0] > rechts - 1)
                .sorted(java.util.Comparator.comparingDouble((float[] f) -> f[1])).toList();
        ergebnisZeile("Bearbeiten: " + knoepfe.size() + " Werkzeug-Knöpfe");
        pruefen("Bearbeiten: Werkzeuge T, Sticker, Infos da", knoepfe.size() >= 3);
        if (knoepfe.size() >= 3) {
            mausKlick(ctx, knoepfe.get(1));
            ctx.waitTicks(3);
            float[] st = flaechen(ctx).stream().filter(f -> Math.abs(f[2] - 22 * fk) < 1 && Math.abs(f[3] - 22 * fk) < 1)
                    .min(java.util.Comparator.comparingDouble((float[] f) -> f[1] * 10000 + f[0])).orElse(null);
            if (st != null) {
                mausKlick(ctx, st);
                ctx.waitTicks(3);
            }
        }
        pruefen("Bearbeiten: Sticker per Maus eingefügt", ctx.computeOnClient(mc -> editor().testElemente().size() == 1
                && editor().testElemente().get(0).art == de.ja45.handy.erweiterung.messenger.SnapKamera.Art.STICKER));
        ctx.runOnClient(mc -> {
            var e = editor();
            e.testHinzufuegen(new de.ja45.handy.erweiterung.messenger.SnapKamera.Element(
                    de.ja45.handy.erweiterung.messenger.SnapKamera.Art.TEXT, "Grüße aus der Welt", 0.5f, 0.68f));
            e.testHinzufuegen(new de.ja45.handy.erweiterung.messenger.SnapKamera.Element(
                    de.ja45.handy.erweiterung.messenger.SnapKamera.Art.UHR, de.ja45.handy.erweiterung.messenger.SnapKamera.uhrzeitText(), 0.25f, 0.12f));
            e.testHinzufuegen(new de.ja45.handy.erweiterung.messenger.SnapKamera.Element(
                    de.ja45.handy.erweiterung.messenger.SnapKamera.Art.KOORD, de.ja45.handy.erweiterung.messenger.SnapKamera.koordinatenText(), 0.5f, 0.22f));
        });
        ctx.waitTicks(3);
        ctx.takeScreenshot("snap_05a_bearbeiten");
        var sticker = ctx.computeOnClient(mc -> editor().testElemente().get(0));
        // verschieben
        float xVor = sticker.x;
        float yVor = sticker.y;
        float[] r = ctx.computeOnClient(mc -> editor().testRahmen(sticker));
        ziehen(ctx, r[0] + r[2] / 2, r[1] + r[3] / 2, -40, 30);
        pruefen("Bearbeiten: Sticker mit der Maus verschoben (" + String.format("%.2f,%.2f → %.2f,%.2f", xVor, yVor, sticker.x, sticker.y) + ")",
                sticker.x < xVor - 0.1f && sticker.y > yVor + 0.03f);
        // auswählen ist er jetzt: Griff unten rechts zieht größer
        ctx.waitTicks(2);
        float gVor = sticker.groesse;
        r = ctx.computeOnClient(mc -> editor().testRahmen(sticker));
        ctx.takeScreenshot("snap_05b_ausgewaehlt");
        ziehen(ctx, r[0] + r[2], r[1] + r[3], 30, 30);
        pruefen("Bearbeiten: Sticker am Griff vergrößert (" + String.format("%.2f → %.2f", gVor, sticker.groesse) + ")", sticker.groesse > gVor * 1.3f);
        float gGross = sticker.groesse;
        ctx.runOnClient(mc -> editor().rad(-3, HandyMod.anzeige()));
        pruefen("Bearbeiten: Mausrad macht kleiner", sticker.groesse < gGross * 0.8f);
        // Koordinaten auf den Mülleimer ziehen
        var koord = ctx.computeOnClient(mc -> editor().testElemente().stream()
                .filter(e -> e.art == de.ja45.handy.erweiterung.messenger.SnapKamera.Art.KOORD).findFirst().orElse(null));
        if (koord != null) {
            float[] rk = ctx.computeOnClient(mc -> editor().testRahmen(koord));
            int[] m = ctx.computeOnClient(mc -> editor().testMuell());
            float sx = rk[0] + rk[2] / 2;
            float sy = rk[1] + rk[3] / 2;
            ziehen(ctx, sx, sy, m[0] - sx, m[1] - sy);
        }
        pruefen("Bearbeiten: auf den Mülleimer ziehen löscht", ctx.computeOnClient(mc -> !editor().testElemente().contains(koord)));
        // Uhrzeit antippen und mit × löschen
        var uhr = ctx.computeOnClient(mc -> editor().testElemente().stream()
                .filter(e -> e.art == de.ja45.handy.erweiterung.messenger.SnapKamera.Art.UHR).findFirst().orElse(null));
        if (uhr != null) {
            float[] ru = ctx.computeOnClient(mc -> editor().testRahmen(uhr));
            mausKlick(ctx, gui(ctx, ru[0] + ru[2] / 2, ru[1] + ru[3] / 2));
            ctx.waitTicks(3);
            ru = ctx.computeOnClient(mc -> editor().testRahmen(uhr));
            mausKlick(ctx, gui(ctx, ru[0], ru[1]));
            ctx.waitTicks(3);
        }
        pruefen("Bearbeiten: × am Element löscht", ctx.computeOnClient(mc -> !editor().testElemente().contains(uhr)));
        pruefen("Bearbeiten: Sticker und Text bleiben", ctx.computeOnClient(mc -> editor().testElemente().size() == 2));
    }

    private static de.ja45.handy.erweiterung.messenger.SnapEditor editor() {
        return HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.messenger.SnapEditor e ? e : null;
    }

    private static float faktor(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
    }

    /** Punkt in Handy-Einheiten als winzige GUI-Fläche für {@link #mausKlick}. */
    private static float[] gui(ClientGameTestContext ctx, float hx, float hy) {
        return ctx.computeOnClient(mc -> {
            var z = (de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
            float f = z.handyErweiterung$faktor();
            return new float[] {z.handyErweiterung$ursprungX() + hx * f, z.handyErweiterung$ursprungY() + hy * f, 0, 0};
        });
    }

    /** Mit gedrückter Maus von (hx, hy) um (dx, dy) Handy-Einheiten ziehen. */
    private static void ziehen(ClientGameTestContext ctx, float hx, float hy, float dx, float dy) {
        float[] start = gui(ctx, hx, hy);
        float f = faktor(ctx);
        double skala = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
        ctx.getInput().setCursorPos(start[0] * skala, start[1] * skala);
        ctx.waitTick();
        ctx.getInput().holdMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTick();
        int schritte = 10;
        for (int i = 0; i < schritte; i++) {
            ctx.getInput().moveCursor(dx * f * skala / schritte, dy * f * skala / schritte);
            ctx.waitTick();
        }
        ctx.waitTick();
        ctx.getInput().releaseMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    /** Klickt mit der echten (simulierten) Maus in der Mitte der Fläche. */
    private static void mausKlick(ClientGameTestContext ctx, float[] f) {
        double skala = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
        ctx.getInput().setCursorPos((f[0] + f[2] / 2.0) * skala, (f[1] + f[3] / 2.0) * skala);
        ctx.waitTick();
        ctx.getInput().pressMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ctx.waitTicks(4);
    }

    private void seitenKnoepfe(ClientGameTestContext ctx, String name, java.util.function.Supplier<de.ja45.handy.mod.ui.Seite> neu) {
        Runnable oeffnen = () -> ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(false);
            de.ja45.handy.erweiterung.messenger.SnapKamera.zuruecksetzen();
            de.ja45.handy.erweiterung.mitteilungen.Zentrale.schliessen();
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(neu.get());
            if (!(mc.screen instanceof de.ja45.handy.mod.ui.BedienScreen)) {
                mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
            }
        });
        oeffnen.run();
        ctx.waitTicks(15);
        List<float[]> alle = flaechen(ctx);
        int tot = 0;
        StringBuilder tote = new StringBuilder();
        for (int i = 0; i < alle.size(); i++) {
            oeffnen.run();
            ctx.waitTicks(8);
            List<float[]> jetzt = flaechen(ctx);
            if (i >= jetzt.size()) {
                break;
            }
            float[] f = jetzt.get(i);
            String vorher = zustand(ctx);
            mausKlick(ctx, f);
            String nachher = zustand(ctx);
            if (vorher.equals(nachher)) {
                tot++;
                tote.append(String.format(" #%d(%.0f,%.0f %.0fx%.0f)", i, f[0], f[1], f[2], f[3]));
                ctx.takeScreenshot("knopf_tot_" + name + "_" + i);
            }
        }
        ergebnisZeile("Knöpfe " + name + ": " + alle.size() + " Flächen, ohne Wirkung:" + (tot == 0 ? " keine" : tote.toString()));
        ctx.runOnClient(mc -> mc.setScreen(null));
    }

    private void messengerKnoepfe(ClientGameTestContext ctx) {
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        ctx.runOnClient(mc -> HandyMod.einstellungen().bedienen = "umschalten");
        // gezielt: Kamera drehen mit der Maus
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(false);
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.messenger.MessengerSeite(1));
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(15);
        float[] dreh = flaechen(ctx).stream().filter(f -> Math.abs(f[2] - f[3]) < 0.5f)
                .max(java.util.Comparator.comparingDouble((float[] f) -> f[0]).thenComparingDouble(f -> -f[1])).orElse(null);
        if (dreh != null) {
            mausKlick(ctx, dreh);
            ctx.waitTicks(10);
            ctx.takeScreenshot("knopf_kamera_gedreht");
            pruefen("Messenger: Kamera drehen per Mausklick", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.selfie()));
            mausKlick(ctx, dreh);
            pruefen("Messenger: Kamera zurückdrehen per Mausklick", !ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.selfie()));
        } else {
            pruefen("Messenger: Kamera-drehen-Knopf gefunden", false);
        }
        ctx.runOnClient(mc -> mc.setScreen(null));
        // sofort nach dem Öffnen klicken, solange das Handy noch schräg in der Hand liegt
        if (dreh != null) {
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(false);
                HandyMod.einstellungen().position = "links";
                mc.player.setYRot(30);
            });
            ctx.waitTicks(20);
            ctx.runOnClient(mc -> mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige())));
            ctx.waitTick();
            float schraeg = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.hand.HandHalter.lage().schraeg());
            double[] sicht = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.hand.HandHalter.sichtbarePosition(dreh[0] + dreh[2] / 2.0, dreh[1] + dreh[3] / 2.0));
            ctx.takeScreenshot("knopf_kamera_schraeg");
            double skalaS = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
            ctx.getInput().setCursorPos(sicht[0] * skalaS, sicht[1] * skalaS);
            ctx.getInput().pressMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
            ctx.waitTicks(4);
            pruefen("Messenger: Kamera drehen trifft auch, solange das Handy noch schräg liegt (schräg " + String.format("%.2f", schraeg) + ")",
                    ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.selfie()));
            ctx.runOnClient(mc -> {
                mc.setScreen(null);
                de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(false);
            });
            ctx.waitTicks(5);
        }
        seitenKnoepfe(ctx, "kamera", () -> new de.ja45.handy.erweiterung.messenger.MessengerSeite(1));
        seitenKnoepfe(ctx, "chats", () -> new de.ja45.handy.erweiterung.messenger.MessengerSeite(0));
        seitenKnoepfe(ctx, "karte", () -> new de.ja45.handy.erweiterung.messenger.MessengerSeite(2));
        seitenKnoepfe(ctx, "chat_max", () -> new de.ja45.handy.erweiterung.messenger.ChatSeite("Max"));
        seitenKnoepfe(ctx, "freunde", de.ja45.handy.erweiterung.messenger.FreundeSeite::new);
        seitenKnoepfe(ctx, "einstellungen", de.ja45.handy.erweiterung.messenger.MessengerEinstellungenSeite::new);
        seitenKnoepfe(ctx, "galerie", de.ja45.handy.erweiterung.messenger.GalerieSeite::new);
        ctx.runOnClient(mc -> {
            HandyMod.einstellungen().bedienen = altBed;
            de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(false);
            HandyMod.anzeige().home();
        });
    }

    // ------------------------------------------------------------------ Browser

    private static java.nio.file.Path h264Video;

    /** Ein kurzes H.264/AAC-Testvideo (Hochformat, wie TikTok), mit dem ffmpeg des Systems erzeugt. */
    private static synchronized java.nio.file.Path h264Testvideo() throws java.io.IOException {
        if (h264Video == null) {
            h264Video = testvideo("360x640", "-movflags", "+faststart");
        }
        return h264Video;
    }

    /** Sechs Sekunden H.264/AAC. */
    private static java.nio.file.Path testvideo(String groesse, String... art) throws java.io.IOException {
        java.nio.file.Path p = java.nio.file.Files.createTempFile("handytest", ".mp4");
        java.util.List<String> l = new java.util.ArrayList<>(java.util.List.of("ffmpeg", "-y", "-hide_banner", "-loglevel", "error", "-f", "lavfi", "-i",
                "testsrc2=size=" + groesse + ":rate=30", "-f", "lavfi", "-i", "sine=frequency=440", "-t", "6", "-c:v", "libx264", "-pix_fmt", "yuv420p",
                "-c:a", "aac"));
        l.addAll(java.util.List.of(art));
        l.add(p.toString());
        try {
            Process pr = new ProcessBuilder(l).redirectErrorStream(true).start();
            pr.getInputStream().readAllBytes();
            pr.waitFor();
        } catch (InterruptedException e) {
            throw new java.io.IOException(e);
        }
        return p;
    }

    private void browserTest(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> {
            ErweiterungsApps.installationen().sofortInstallieren("browser");
            de.ja45.handy.erweiterung.browser.Browser.startseite();
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.browser.BrowserSeite());
        });
        ctx.waitTicks(10);
        ctx.takeScreenshot("browser_01_start");
        pruefen("Browser: App registriert und installiert", ErweiterungsApps.installationen().installiert("browser"));
        boolean mcef = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.verfuegbar());
        if (!mcef) {
            ergebnisZeile("Browser: MCEF im Test nicht geladen – nur die Oberfläche geprüft (mit HANDY_MIT_MCEF=1 auch Chromium)");
            return;
        }
        com.sun.net.httpserver.HttpServer server = null;
        try {
            server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", ex -> {
                String pfad = ex.getRequestURI().toString();
                String html;
                if (pfad.startsWith("/geklickt")) {
                    html = "<html><head><title>Geklickt</title></head><body style='background:#30d158;font:40px sans-serif'>"
                            + "<form action='/gesucht'><input name='q' autofocus style='font-size:40px;width:90%'></form></body></html>";
                } else if (pfad.startsWith("/regler")) {
                    html = "<html><head><meta name=viewport content='width=device-width'></head><body style='margin:0;height:4000px;background:linear-gradient(#fff,#888)'>"
                            + "<input id=r type=range value=0 style='position:absolute;left:0;top:15px;width:390px;height:30px;margin:0'>"
                            + "<iframe src='http://localhost:" + ((java.net.InetSocketAddress) ex.getLocalAddress()).getPort()
                            + "/kasten' style='position:absolute;left:40px;top:100px;width:300px;height:76px;border:0'></iframe><script>"
                            + "document.getElementById('r').onchange=function(){location='/ergebnis?regler='+this.value+'&y='+Math.round(scrollY);};"
                            + "onscroll=function(){if(scrollY>80){location='/ergebnis?gerollt';}};onmessage=function(e){location='/ergebnis?'+e.data;};</script></body></html>";
                } else if (pfad.startsWith("/kasten")) {
                    html = new String(ErweiterungClientTest.class.getResourceAsStream("/webapp-nachbau/kasten.html").readAllBytes(),
                            java.nio.charset.StandardCharsets.UTF_8);
                } else if (pfad.startsWith("/fremd")) {
                    // Seite von 127.0.0.1 versucht, eine Antwort von localhost (anderer Ursprung, ohne CORS) zu lesen
                    int port = ((java.net.InetSocketAddress) ex.getLocalAddress()).getPort();
                    html = "<html><body><script>fetch('http://localhost:" + port + "/geheim').then(r=>r.text())"
                            + ".then(t=>location='/ergebnis?gelesen='+encodeURIComponent(t))"
                            + ".catch(()=>location='/ergebnis?blockiert');</script></body></html>";
                } else if (pfad.startsWith("/h264.mp4")) {
                    // echtes H.264/AAC-Video (wie bei TikTok)
                    byte[] v = java.nio.file.Files.readAllBytes(h264Testvideo());
                    ex.getResponseHeaders().add("Content-Type", "video/mp4");
                    ex.sendResponseHeaders(200, v.length);
                    ex.getResponseBody().write(v);
                    ex.close();
                    return;
                } else if (pfad.startsWith("/strom.mp4")) {
                    // ein Livestream in Stücken zu zwei Sekunden: erst das Bild, dann der Ton dazu
                    byte[] v = java.nio.file.Files.readAllBytes(testvideo("640x360", "-g", "60", "-keyint_min", "60", "-sc_threshold", "0", "-movflags",
                            "+frag_keyframe+empty_moov+default_base_moof+delay_moov"));
                    ex.getResponseHeaders().add("Content-Type", "video/mp4");
                    ex.sendResponseHeaders(200, v.length);
                    ex.getResponseBody().write(v);
                    ex.close();
                    return;
                } else if (pfad.startsWith("/livestream")) {
                    html = new String(ErweiterungClientTest.class.getResourceAsStream("/browser-nachbau/strom.html").readAllBytes(),
                            java.nio.charset.StandardCharsets.UTF_8);
                } else if (pfad.startsWith("/video")) {
                    html = "<html><body style='margin:0;background:#000'><video id=v src='/h264.mp4' autoplay muted loop playsinline "
                            + "style='width:100%'></video><script>var v=document.getElementById('v');"
                            + "function cpt(){return v.canPlayType('video/mp4; codecs=\\\"avc1.42E01E\\\"');}"
                            + "v.addEventListener('error',function(){location='/ergebnis?fehler='+(v.error?v.error.code:'?')+'&cpt='+cpt();});"
                            + "setInterval(function(){if(v.currentTime>1.5){location='/ergebnis?spielt='+v.currentTime.toFixed(1)"
                            + "+'&b='+v.videoWidth+'&cpt='+cpt();}},300);</script></body></html>";
                } else if (pfad.startsWith("/codecs")) {
                    html = "<html><body><script>var v=document.createElement('video');function k(t){return (v.canPlayType(t)||'nein')+'/'+"
                            + "(window.MediaSource&&MediaSource.isTypeSupported(t)?'mse':'-');}"
                            + "location='/ergebnis?h264='+k('video/mp4; codecs=\\\"avc1.640028\\\"')+'&aac='+k('audio/mp4; codecs=\\\"mp4a.40.2\\\"')"
                            + "+'&hevc='+k('video/mp4; codecs=\\\"hvc1.1.6.L93.B0\\\"')+'&vp9='+k('video/webm; codecs=\\\"vp9\\\"')"
                            + "+'&av1='+k('video/mp4; codecs=\\\"av01.0.05M.08\\\"')+'&opus='+k('audio/webm; codecs=\\\"opus\\\"');</script></body></html>";
                } else if (pfad.startsWith("/geheim")) {
                    html = "GEHEIM";
                } else if (pfad.startsWith("/ergebnis")) {
                    html = "<html><body>" + pfad.replace("<", "") + "</body></html>";
                } else if (pfad.startsWith("/gesucht")) {
                    html = "<html><body style='background:#0a84ff;color:white;font:40px sans-serif'>Gesucht: "
                            + pfad.replace("<", "") + "</body></html>";
                } else {
                    html = "<html><head><title>HandyMod Test</title></head><body style='margin:0'>"
                            + "<a href='/geklickt' style='display:block;height:100vh;background:#ff375f;color:white;font:48px sans-serif;"
                            + "text-align:center;padding-top:40vh'>Tipp mich</a></body></html>";
                }
                byte[] b = html.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
                ex.sendResponseHeaders(200, b.length);
                ex.getResponseBody().write(b);
                ex.close();
            });
            server.start();
            String basis = "http://127.0.0.1:" + server.getAddress().getPort();
            ctx.runOnClient(mc -> {
                de.ja45.handy.erweiterung.browser.Browser.oeffnen(basis + "/");
                HandyMod.einstellungen().bedienen = "umschalten";
                mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
            });
            // Chromium herunterladen und starten (beim ersten Mal kann das dauern)
            long bis = System.currentTimeMillis() + 15 * 60_000L;
            String stand = "";
            while (System.currentTimeMillis() < bis) {
                ctx.waitTicks(20);
                stand = ctx.computeOnClient(mc -> String.valueOf(de.ja45.handy.erweiterung.browser.Browser.stand()));
                if ("null".equals(stand) || ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.fehlgeschlagen())) {
                    break;
                }
            }
            ctx.takeScreenshot("browser_02_einrichten");
            boolean bereit = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.bereit());
            ergebnisZeile("Browser: Chromium-Stand: " + stand);
            pruefen("Browser: Chromium startet", bereit);
            if (!bereit) {
                return;
            }
            ctx.waitTicks(100);
            ctx.takeScreenshot("browser_03_seite");
            pruefen("Browser: lokale Seite geladen", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse()).startsWith(basis));
            // Tippen auf die Seite (Mitte des Inhalts)
            // bildschirm() liegt schon in GUI-Koordinaten
            float[] mitte = ctx.computeOnClient(mc -> {
                var bild = HandyMod.anzeige().bildschirm();
                return new float[] {bild.x() + bild.b() / 2f, bild.y() + bild.h() / 2f, 0, 0};
            });
            mausKlick(ctx, mitte);
            ctx.waitTicks(60);
            ctx.takeScreenshot("browser_04_geklickt");
            String nachKlick = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse());
            pruefen("Browser: Tippen auf einen Link öffnet ihn (" + nachKlick + ")", nachKlick.endsWith("/geklickt"));
            // Tippen ins Eingabefeld (oben auf der Seite) und Text schreiben
            float[] feld = ctx.computeOnClient(mc -> {
                var z = (de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
                var bild = HandyMod.anzeige().bildschirm();
                return new float[] {bild.x() + bild.b() / 3f, bild.y() + (16 + 9) * z.handyErweiterung$faktor(), 0, 0};
            });
            mausKlick(ctx, feld);
            ctx.getInput().typeChars("halloxy");
            ctx.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE);
            ctx.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE);
            ctx.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER);
            ctx.waitTicks(60);
            ctx.takeScreenshot("browser_05_getippt");
            String nachTippen = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse());
            pruefen("Browser: Tastatur schreibt in die Webseite, Rücktaste löscht (" + nachTippen + ")", nachTippen.endsWith("q=hallo"));
            // Schieberegler ziehen, daneben rollt dieselbe Bewegung die Seite; und ein Kästchen in einer eingebetteten fremden Seite
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.oeffnen(basis + "/regler"));
            ctx.waitTicks(60);
            var schirm = ctx.computeOnClient(mc -> HandyMod.anzeige().bildschirm());
            float ff = faktor(ctx);
            ziehen(ctx, 6 + 168 * 0.12f, 6 + 16 + 30 * 168 / 390f, 80, 0);
            ctx.waitTicks(20);
            String regler = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse());
            pruefen("Browser: Schieberegler lässt sich ziehen (" + regler + ")", regler.matches(".*/ergebnis\\?regler=[4-9]\\d&y=0"));
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.oeffnen(basis + "/regler"));
            ctx.waitTicks(60);
            ziehen(ctx, 6 + 84, 6 + 250, 0, -120);
            ctx.waitTicks(30);
            String gerollt = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse());
            pruefen("Browser: Ziehen daneben rollt die Seite (" + gerollt + ")", gerollt.contains("/ergebnis?gerollt"));
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.oeffnen(basis + "/regler"));
            ctx.waitTicks(60);
            ctx.takeScreenshot("browser_05b_regler");
            mausKlick(ctx, new float[] {schirm.x() + schirm.b() * (40 + 26) / 390f, schirm.y() + (16 + (100 + 36) * 168 / 390f) * ff, 0, 0});
            ctx.waitTicks(20);
            String haken = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse());
            pruefen("Browser: „Ich bin kein Roboter“ lässt sich anklicken (" + haken + ")", haken.endsWith("/ergebnis?haken=true"));
            // Welche Video-Codecs kann dieses Chromium?
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.oeffnen(basis + "/codecs"));
            ctx.waitTicks(60);
            ergebnisZeile("Browser-Codecs: " + ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse()));
            // H.264-Video wie bei TikTok: wird umgewandelt und spielt
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.oeffnen(basis + "/video"));
            String videoErgebnis = "";
            for (int i = 0; i < 60; i++) {
                ctx.waitTicks(10);
                if (i == 3) {
                    ctx.takeScreenshot("browser_08_video_umwandeln");
                }
                videoErgebnis = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse());
                if (videoErgebnis.contains("/ergebnis")) {
                    break;
                }
            }
            pruefen("Browser: H.264-Video spielt nach Umwandlung (" + videoErgebnis + ")", videoErgebnis.contains("spielt="));
            pruefen("Browser: Seite glaubt, MP4/H.264 geht (" + videoErgebnis + ")", videoErgebnis.contains("cpt=probably"));
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.oeffnen(basis + "/video"));
            ctx.waitTicks(40);
            ctx.takeScreenshot("browser_09_video_spielt");
            // Livestream wie in Mediatheken: Der Player bekommt Stücke und sieht nach jedem im Puffer nach, ob es da ist
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.oeffnen(basis + "/livestream"));
            String strom = "";
            for (int i = 0; i < 80 && !strom.contains("/ergebnis?stuecke"); i++) {
                ctx.waitTicks(10);
                if (i == 2) {
                    ctx.takeScreenshot("browser_10_livestream");
                }
                strom = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse());
            }
            pruefen("Browser: Livestream in Stücken spielt (" + strom + ")", strom.contains("stuecke=3&") && !strom.contains("start=0.00"));
            pruefen("Browser: kein Stück muss doppelt geladen werden", strom.contains("nochmal=0&"));
            pruefen("Browser: Livestream kommt ohne Lücke bis zum Ende an", strom.matches(".*&puffer=0\\.0\\d-(5\\.9|6\\.0)\\d&stuecke_im_puffer=1"));
            // Sicherheit: fremde Seiten dürfen keine Daten anderer Seiten lesen (Same-Origin bleibt an)
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.oeffnen(basis + "/fremd"));
            ctx.waitTicks(80);
            String sicher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse());
            pruefen("Browser: Same-Origin-Schutz aktiv (" + sicher + ")", sicher.contains("blockiert"));
            // Adressleiste unten antippen, Adresse tippen, Enter
            float[] leiste = ctx.computeOnClient(mc -> {
                var z = (de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
                var bild = HandyMod.anzeige().bildschirm();
                return new float[] {bild.x() + bild.b() / 2f, bild.y() + bild.h() - (44 - 11) * z.handyErweiterung$faktor(), 0, 0};
            });
            mausKlick(ctx, leiste);
            ctx.waitTicks(3);
            ctx.takeScreenshot("browser_06_adressleiste");
            ctx.runOnClient(mc -> {
                // vorhandenen Text löschen
                for (int i = 0; i < 80; i++) {
                    HandyMod.anzeige().taste(org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE, 0, true);
                }
            });
            ctx.getInput().typeChars("127.0.0.1:" + server.getAddress().getPort() + "/geklickt");
            ctx.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER);
            ctx.waitTicks(60);
            String perLeiste = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.browser.Browser.adresse());
            pruefen("Browser: Adressleiste öffnet eingetippte Adresse (" + perLeiste + ")", perLeiste.endsWith("/geklickt"));
            ctx.takeScreenshot("browser_07_per_leiste");
        } catch (Exception e) {
            pruefen("Browser-Test ohne Ausnahme (" + e + ")", false);
        } finally {
            if (server != null) {
                server.stop(0);
            }
            ctx.runOnClient(mc -> {
                mc.setScreen(null);
                de.ja45.handy.erweiterung.browser.Browser.startseite();
                HandyMod.anzeige().home();
            });
        }
    }

    private void popupTest(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> {
            if (HandyMod.anzeige().offen()) {
                HandyMod.anzeige().umschalten();
            }
        });
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Messenger", "app_messenger", "Max",
                "Kommst du gleich zum Spawn?", null));
        ctx.waitTicks(8);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Family Link", "app_familylink", "Lena",
                "Lena ist jetzt mit dir verbunden.", null));
        ctx.waitTicks(10);
        ctx.takeScreenshot("popup_01_oben_rechts");
        pruefen("Pop-up: bei geschlossenem Handy oben rechts sichtbar (2)",
                ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.HudPopups.anzahl()) == 2);
        ctx.runOnClient(mc -> HandyMod.anzeige().umschalten());
        ctx.waitTicks(5);
        pruefen("Pop-up: verschwindet, wenn das Handy offen ist",
                ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.HudPopups.anzahl()) == 0);
        ctx.runOnClient(mc -> HandyMod.anzeige().umschalten());
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.nichtStoerenUmschalten());
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.hinzufuegen("Uhr", "app_uhr", "Wecker", "test", null));
        ctx.waitTicks(3);
        pruefen("Pop-up: nicht bei „Nicht stören“", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.mitteilungen.HudPopups.anzahl()) == 0);
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.nichtStoerenUmschalten();
            if (!HandyMod.anzeige().offen()) {
                HandyMod.anzeige().umschalten();
            }
            HandyMod.anzeige().home();
        });
        ctx.waitTicks(5);
    }

    private void zaehlerTest(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> {
            ErweiterungsApps.installationen().sofortInstallieren("zaehler");
            var zl = de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler.zellen();
            zl.clear();
            var a = de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler.neu();
            var b = de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler.neu();
            de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler.neu();
            de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler.aendern(b, 7);
            var seite = new de.ja45.handy.erweiterung.werkzeuge.zaehler.ZaehlerSeite();
            seite.testUmbenennen(a, "Diamanten");
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(seite);
            HandyMod.einstellungen().bedienen = "umschalten";
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(15);
        // + der ersten Zelle mit der echten Maus: runde 18er-Fläche ganz rechts, oberste Zeile darunter
        List<float[]> f = flaechen(ctx);
        float[] plus = f.stream().filter(t -> Math.abs(t[2] - t[3]) < 0.5f && t[2] < 40)
                .min(java.util.Comparator.comparingDouble((float[] t) -> t[1]).thenComparingDouble(t -> -t[0])).orElse(null);
        if (plus != null) {
            mausKlick(ctx, plus);
            mausKlick(ctx, plus);
            mausKlick(ctx, plus);
        }
        ctx.waitTicks(5);
        ctx.takeScreenshot("zaehler_01");
        int erste = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler.zellen().get(0).wert);
        pruefen("Zähler: + mit der Maus zählt hoch (3 Klicks → " + erste + ")", erste == 3);
        pruefen("Zähler: Umbenennen", "Diamanten".equals(ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler.zellen().get(0).name)));
        pruefen("Zähler: drei Zellen, neue starten bei 0", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler.zellen().size() == 3
                && de.ja45.handy.erweiterung.werkzeuge.zaehler.Zaehler.zellen().get(2).wert == 0));
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.anzeige().home();
        });
        ctx.waitTicks(3);
    }

    private void serverListeTest(ClientGameTestContext ctx) {
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        var seite = new de.ja45.handy.erweiterung.werkzeuge.serverinfo.ServerInfoSeite();
        ctx.runOnClient(mc -> {
            ErweiterungsApps.installationen().sofortInstallieren("serverinfo");
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg();
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(seite);
            HandyMod.einstellungen().bedienen = "umschalten";
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(15);
        float faktor = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
        float[] kopf = flaechen(ctx).stream().filter(t -> Math.abs(t[3] - 22 * faktor) < 1 && t[2] > 100 * faktor).findFirst().orElse(null);
        if (kopf != null) {
            mausKlick(ctx, kopf);
        }
        ctx.waitTicks(5);
        pruefen("Server-Info: Spielerliste klappt per Maus auf", kopf != null && seite.listeOffen());
        var liste = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.serverinfo.SpielerListe.holen());
        ergebnisZeile("Server-Info: Spieler " + liste.stream().map(s -> s.name() + (s.ich() ? " (du)" : "")).toList());
        pruefen("Server-Info: Liste enthält dich", liste.stream().anyMatch(de.ja45.handy.erweiterung.werkzeuge.serverinfo.SpielerListe.Spieler::ich));
        ctx.takeScreenshot("serverinfo_spielerliste_offen");
        if (kopf != null) {
            mausKlick(ctx, kopf);
        }
        ctx.waitTicks(3);
        pruefen("Server-Info: Spielerliste klappt wieder zu", !seite.listeOffen());
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.einstellungen().bedienen = altBed;
            var a = HandyMod.anzeige();
            a.home();
            if (a.offen()) {
                a.umschalten();
            }
        });
        ctx.waitTicks(3);
    }

    private void fuchsTest(ClientGameTestContext ctx, TestSingleplayerContext welt) {
        pruefen("Fuchs-Zähler: App registriert", ErweiterungsApps.registry().app("fuchszaehler").isPresent());
        int[] chunk = ctx.computeOnClient(mc -> {
            var c = new net.minecraft.world.level.ChunkPos(mc.player.blockPosition());
            return new int[] {c.getMinBlockX(), c.getMinBlockZ(), mc.player.getBlockY()};
        });
        int y = chunk[2];
        welt.getServer().runCommand("kill @e[type=minecraft:fox]");
        String nbt = "{NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b}";
        String nbtSchnee = "{NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b,Type:\"snow\"}";
        welt.getServer().runCommand(String.format(java.util.Locale.ROOT, "summon minecraft:fox %d %d %d %s", chunk[0] + 4, y, chunk[1] + 4, nbt));
        welt.getServer().runCommand(String.format(java.util.Locale.ROOT, "summon minecraft:fox %d %d %d %s", chunk[0] + 11, y + 1, chunk[1] + 6, nbt));
        welt.getServer().runCommand(String.format(java.util.Locale.ROOT, "summon minecraft:fox %d %d %d %s", chunk[0] + 7, y + 12, chunk[1] + 12, nbtSchnee));
        // Fuchs im Nachbar-Chunk darf nicht mitzählen
        welt.getServer().runCommand(String.format(java.util.Locale.ROOT, "summon minecraft:fox %d %d %d %s", chunk[0] + 20, y, chunk[1] + 4, nbt));
        ctx.waitTicks(20);
        ctx.runOnClient(mc -> {
            var d = de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.daten();
            d.hoeheBegrenzt = false;
            d.ueberHotbar = true;
            de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.zaehlen();
        });
        var alle = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.stand());
        ergebnisZeile("Fuchs-Zähler: ganze Höhe " + alle.gesamt() + " (rot " + alle.rot() + ", Schnee " + alle.schnee() + ")");
        pruefen("Fuchs-Zähler: zählt 3 Füchse im Chunk, nicht den im Nachbar-Chunk", alle.gesamt() == 3);
        pruefen("Fuchs-Zähler: rot und Schnee getrennt", alle.rot() == 2 && alle.schnee() == 1);
        ctx.takeScreenshot("fuchs_01_hotbar");
        ctx.runOnClient(mc -> {
            var d = de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.daten();
            d.hoeheBegrenzt = true;
            d.von = y + 5;
            d.bis = y - 2;
            de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.zaehlen();
        });
        int unten = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.stand().gesamt());
        ctx.runOnClient(mc -> {
            var d = de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.daten();
            d.von = y + 10;
            d.bis = y + 20;
            de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.zaehlen();
        });
        var oben = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.stand());
        ergebnisZeile("Fuchs-Zähler: Y " + (y - 2) + "–" + (y + 5) + ": " + unten + ", Y " + (y + 10) + "–" + (y + 20) + ": " + oben.gesamt());
        pruefen("Fuchs-Zähler: Höhenbereich unten (vertauschte Grenzen) zählt 2", unten == 2);
        pruefen("Fuchs-Zähler: Höhenbereich oben zählt nur den Schneefuchs", oben.gesamt() == 1 && oben.schnee() == 1);
        ctx.waitTicks(6);
        ctx.takeScreenshot("fuchs_02_hotbar_hoehe");

        // App mit echter Maus: Schalter „Über der Hotbar anzeigen“ (unterster Schalter)
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        ctx.runOnClient(mc -> {
            ErweiterungsApps.installationen().sofortInstallieren("fuchszaehler");
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg();
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehlerSeite());
            HandyMod.einstellungen().bedienen = "umschalten";
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("fuchs_03_app");
        float faktor = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
        float[] schalter = flaechen(ctx).stream().filter(t -> Math.abs(t[2] - 32 * faktor) < 1 && Math.abs(t[3] - 22 * faktor) < 1)
                .max(java.util.Comparator.comparingDouble((float[] t) -> t[1])).orElse(null);
        if (schalter != null) {
            mausKlick(ctx, schalter);
        }
        boolean aus = ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.daten().ueberHotbar);
        pruefen("Fuchs-Zähler: Hotbar-Anzeige per Maus ausgeschaltet", schalter != null && aus);
        // „+“ bei „Von Y“ antippen
        int vonVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.daten().von);
        float[] plus = flaechen(ctx).stream().filter(t -> Math.abs(t[2] - 16 * faktor) < 1 && Math.abs(t[3] - 22 * faktor) < 1)
                .sorted(java.util.Comparator.comparingDouble((float[] t) -> t[1]).thenComparingDouble(t -> -t[0])).findFirst().orElse(null);
        if (plus != null) {
            mausKlick(ctx, plus);
        }
        int vonNachher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.daten().von);
        pruefen("Fuchs-Zähler: „+“ erhöht „Von Y“ (" + vonVorher + " → " + vonNachher + ")", vonNachher == vonVorher + 1);
        ctx.waitTicks(5);
        ctx.takeScreenshot("fuchs_04_app_nur_app");
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.einstellungen().bedienen = altBed;
            var a = HandyMod.anzeige();
            a.home();
            if (a.offen()) {
                a.umschalten();
            }
        });
        ctx.waitTicks(5);
        ctx.takeScreenshot("fuchs_05_ohne_hotbar_anzeige");
        ctx.runOnClient(mc -> {
            var d = de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.daten();
            d.hoeheBegrenzt = false;
            d.ueberHotbar = true;
            de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehler.speichern();
        });
        welt.getServer().runCommand("kill @e[type=minecraft:fox]");
        ctx.waitTicks(3);
    }

    private void visualsTest(ClientGameTestContext ctx, TestSingleplayerContext welt) {
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        pruefen("Visuals: App registriert", ErweiterungsApps.registry().app("visuals").isPresent());
        ctx.runOnClient(mc -> {
            ErweiterungsApps.installationen().sofortInstallieren("visuals");
            de.ja45.handy.erweiterung.visuals.Visuals.allesZuruecksetzen();
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg();
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.visuals.ui.VisualsSeite());
            HandyMod.einstellungen().bedienen = "umschalten";
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(15);
        ctx.takeScreenshot("vis_01_app");
        // Kategorie öffnen mit echter Maus: Zeile „Effekte“ (Text in der Zeile, volle Breite, Höhe 22)
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(
                new de.ja45.handy.erweiterung.visuals.ui.KategorieSeite(de.ja45.handy.erweiterung.visuals.Modul.Kategorie.EFFEKTE)));
        ctx.waitTicks(10);
        ctx.takeScreenshot("vis_02_kategorie");
        // erster Schalter (32×22) = Jump Circles, standardmäßig an
        List<float[]> f = flaechen(ctx);
        float faktor = ctx.computeOnClient(mc -> ((de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige()).handyErweiterung$faktor());
        float[] schalter = f.stream().filter(t -> Math.abs(t[2] - 32 * faktor) < 1 && Math.abs(t[3] - 22 * faktor) < 1)
                .min(java.util.Comparator.comparingDouble((float[] t) -> t[1])).orElse(null);
        boolean vorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.an("jumpcircles"));
        if (schalter != null) {
            mausKlick(ctx, schalter);
        }
        boolean nachher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.an("jumpcircles"));
        pruefen("Visuals: Schalter mit der Maus schaltet Jump Circles (" + vorher + " → " + nachher + ")", schalter != null && vorher != nachher);
        if (schalter != null) {
            mausKlick(ctx, schalter);
        }
        // Modulseite (Regler, Auswahl, Farbe)
        ctx.runOnClient(mc -> HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.visuals.ui.ModulSeite(
                de.ja45.handy.erweiterung.visuals.Visuals.modul("jumpcircles"))));
        ctx.waitTicks(10);
        ctx.takeScreenshot("vis_03_modul");
        // Auswahl „Stil“ mit der Maus weiterschalten: rechte Hälfte der Pille
        int stilVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.modul("jumpcircles").auswahl("stil"));
        List<float[]> f2 = flaechen(ctx);
        float[] weiter = f2.stream().filter(t -> t[3] > 20 * faktor && t[3] < 23 * faktor && t[2] < 60 * faktor && t[2] > 10 * faktor)
                .sorted(java.util.Comparator.comparingDouble((float[] t) -> t[1])).skip(1).findFirst().orElse(null);
        if (weiter != null) {
            mausKlick(ctx, weiter);
        }
        int stilNachher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.modul("jumpcircles").auswahl("stil"));
        ergebnisZeile("Visuals: Stil " + stilVorher + " → " + stilNachher);
        pruefen("Visuals: Auswahl mit der Maus ändert den Stil", stilVorher != stilNachher);
        // Suche
        ctx.runOnClient(mc -> {
            var s = new de.ja45.handy.erweiterung.visuals.ui.VisualsSeite();
            s.testSuche("hit");
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(s);
        });
        ctx.waitTicks(10);
        ctx.takeScreenshot("vis_04_suche");
        ctx.runOnClient(mc -> {
            HandyMod.anzeige().home();
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.visuals.ui.FreundeSeite());
        });
        ctx.waitTicks(8);
        ctx.takeScreenshot("vis_05_freunde");
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.einstellungen().bedienen = altBed;
            var a = HandyMod.anzeige();
            a.home();
            if (a.offen()) {
                a.umschalten();
            }
        });
        ctx.waitTicks(5);

        // ---- Im Spiel: Module an, Dummy, Treffer, Kill
        double[] startPos = ctx.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ()});
        welt.getServer().runCommand("item replace entity @a weapon.mainhand with netherite_sword");
        welt.getServer().runCommand("time set day");
        ctx.runOnClient(mc -> {
            for (String id : new String[] {"jumpcircles", "trails", "chinahat", "targetrender", "schaden", "hitpartikel", "killeffekt", "dummy",
                    "watermark", "modulliste", "targethud", "keystrokes", "spielerinfo", "ruestung", "combo", "hitmarker", "fadenkreuz", "hotbar",
                    "blockrahmen", "treffersound"}) {
                de.ja45.handy.erweiterung.visuals.Visuals.setzenAn(id, true);
            }
            de.ja45.handy.erweiterung.visuals.Visuals.setzen(de.ja45.handy.erweiterung.visuals.Visuals.modul("killeffekt"), "art", 1);
            de.ja45.handy.erweiterung.visuals.Visuals.setzen(de.ja45.handy.erweiterung.visuals.Visuals.modul("dummy"), "heilen", false);
            de.ja45.handy.erweiterung.visuals.Kampf.testZuruecksetzen();
        });
        ctx.waitTicks(10);
        boolean dummyDa = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Dummy.entity() != null
                && mc.level.getEntity(de.ja45.handy.erweiterung.visuals.Dummy.entity().getId()) != null);
        pruefen("Visuals: Trainings-Dummy erscheint (nur im Client)", dummyDa);
        boolean serverKennt = ctx.computeOnClient(mc -> mc.getSingleplayerServer() != null
                && mc.getSingleplayerServer().overworld().getEntity(de.ja45.handy.erweiterung.visuals.Dummy.entity().getId()) == null);
        pruefen("Visuals: Server kennt den Dummy nicht", serverKennt);
        long trefferVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.daten().statistik.treffer);
        long killsVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.daten().statistik.kills);
        float hpVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Dummy.entity().getHealth());
        int maxZahlen = 0;
        int maxCombo = 0;
        for (int i = 0; i < 2; i++) {
            ctx.runOnClient(mc -> mc.gameMode.attack(mc.player, de.ja45.handy.erweiterung.visuals.Dummy.entity()));
            ctx.waitTicks(2);
            maxZahlen = Math.max(maxZahlen, ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.welt.Effekte3D.anzahlZahlen()));
            maxCombo = Math.max(maxCombo, ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Kampf.combo()));
            ctx.waitTicks(11);
        }
        float hpNachher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Dummy.entity().getHealth());
        ctx.takeScreenshot("vis_10_treffer_hud");
        ergebnisZeile("Visuals: Dummy " + hpVorher + " → " + hpNachher + " HP, Combo " + maxCombo + ", Schadenszahlen " + maxZahlen);
        pruefen("Visuals: Treffer auf Dummy machen Schaden", hpNachher < hpVorher);
        pruefen("Visuals: Combo-Zähler zählt", maxCombo >= 2);
        pruefen("Visuals: Schadenszahlen erscheinen", maxZahlen >= 1);
        pruefen("Visuals: Statistik zählt Treffer", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.daten().statistik.treffer) >= trefferVorher + 2);
        pruefen("Visuals: Ziel erkannt (Target HUD/Render)", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Kampf.ziel() == de.ja45.handy.erweiterung.visuals.Dummy.entity()));
        // weiter schlagen bis zum Kill
        for (int i = 0; i < 8 && ctx.computeOnClient(mc -> !de.ja45.handy.erweiterung.visuals.Dummy.entity().isDeadOrDying()); i++) {
            ctx.runOnClient(mc -> mc.gameMode.attack(mc.player, de.ja45.handy.erweiterung.visuals.Dummy.entity()));
            ctx.waitTicks(13);
        }
        ctx.waitTicks(3);
        ctx.takeScreenshot("vis_11_kill_konfetti");
        pruefen("Visuals: Kill wird erkannt und gezählt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.daten().statistik.kills) > killsVorher);
        // Sprung → Jump Circle
        ctx.runOnClient(mc -> mc.player.jumpFromGround());
        int kreise = 0;
        for (int i = 0; i < 4; i++) {
            ctx.waitTick();
            kreise = Math.max(kreise, ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.welt.Effekte3D.anzahlKreise()));
        }
        pruefen("Visuals: Sprung erzeugt Jump Circle", kreise >= 1);
        ctx.takeScreenshot("vis_12_jumpcircle");
        // Dritte Person: China Hat + Trail + Target Render
        ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        for (int i = 0; i < 12; i++) {
            ctx.runOnClient(mc -> mc.player.setDeltaMovement(0.25, mc.player.getDeltaMovement().y, 0));
            ctx.waitTick();
        }
        ctx.waitTicks(8);
        ctx.takeScreenshot("vis_13_dritte_person");
        ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        for (int i = 0; i < 10; i++) {
            ctx.runOnClient(mc -> mc.player.setDeltaMovement(0, mc.player.getDeltaMovement().y, 0.3));
            ctx.waitTick();
        }
        ctx.takeScreenshot("vis_14_trail_vorne");
        pruefen("Visuals: Trail zeichnet Punkte auf", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.welt.Effekte3D.anzahlSpurpunkte()) > 3);
        ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));

        // HUD-Editor: Watermark mit echter Maus ziehen, Mausrad skaliert
        ctx.runOnClient(mc -> mc.setScreen(new de.ja45.handy.erweiterung.visuals.hud.HudEditor()));
        ctx.waitTicks(8);
        ctx.takeScreenshot("vis_20_hud_editor");
        int[] wm = ctx.computeOnClient(mc -> mc.screen instanceof de.ja45.handy.erweiterung.visuals.hud.HudEditor ed
                ? ed.flaechen().get("watermark") : null);
        double xVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.hud("watermark").x);
        if (wm != null) {
            double skala = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
            ctx.getInput().setCursorPos((wm[0] + 5) * skala, (wm[1] + 5) * skala);
            ctx.waitTick();
            ctx.getInput().holdMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
            ctx.waitTick();
            for (int i = 0; i < 10; i++) {
                ctx.getInput().moveCursor(20 * skala, 12 * skala);
                ctx.waitTick();
            }
            ctx.getInput().releaseMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
            ctx.waitTicks(3);
        }
        double xNachher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.hud("watermark").x);
        ergebnisZeile("Visuals: Watermark x " + String.format("%.3f", xVorher) + " → " + String.format("%.3f", xNachher));
        pruefen("Visuals: HUD-Element mit der Maus verschoben", wm != null && xNachher > xVorher + 0.05);
        double sVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.hud("watermark").skala);
        ctx.runOnClient(mc -> {
            if (mc.screen instanceof de.ja45.handy.erweiterung.visuals.hud.HudEditor ed) {
                int[] r = ed.flaechen().get("watermark");
                ed.mouseScrolled(r[0] + 3, r[1] + 3, 0, 1);
                ed.mouseScrolled(r[0] + 3, r[1] + 3, 0, 1);
            }
        });
        double sNachher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.hud("watermark").skala);
        pruefen("Visuals: Mausrad vergrößert HUD-Element", sNachher > sVorher + 0.05);
        ctx.waitTicks(3);
        ctx.takeScreenshot("vis_21_hud_editor_verschoben");
        ctx.runOnClient(mc -> mc.setScreen(null));
        ctx.waitTicks(3);

        // Welt: eigene Zeit, Wetter, Himmel
        ctx.runOnClient(mc -> {
            var vz = de.ja45.handy.erweiterung.visuals.Visuals.modul("zeit");
            de.ja45.handy.erweiterung.visuals.Visuals.setzenAn("zeit", true);
            de.ja45.handy.erweiterung.visuals.Visuals.setzen(vz, "stunde", 19.0);
            de.ja45.handy.erweiterung.visuals.Visuals.setzenAn("wetter", true);
            de.ja45.handy.erweiterung.visuals.Visuals.setzen(de.ja45.handy.erweiterung.visuals.Visuals.modul("wetter"), "art", 1);
            de.ja45.handy.erweiterung.visuals.Visuals.setzenAn("himmel", true);
            de.ja45.handy.erweiterung.visuals.Visuals.setzenAn("dummy", false);
        });
        ctx.waitTicks(20);
        long zeit = ctx.computeOnClient(mc -> mc.level.getDayTime() % 24000);
        float regen = ctx.computeOnClient(mc -> mc.level.getRainLevel(1f));
        boolean serverRegen = ctx.computeOnClient(mc -> mc.getSingleplayerServer().overworld().isRaining());
        ergebnisZeile("Visuals: Client-Zeit " + zeit + ", Regen " + regen + ", Server regnet: " + serverRegen);
        pruefen("Visuals: Eigene Zeit (19 Uhr = 13000)", Math.abs(zeit - 13000) <= 2);
        pruefen("Visuals: Eigenes Wetter nur im Client", regen > 0.99f && !serverRegen);
        ctx.takeScreenshot("vis_30_eigene_zeit_wetter");
        pruefen("Visuals: Dummy wieder weg", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.visuals.Dummy.entity() == null));

        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.visuals.Visuals.allesZuruecksetzen());
        welt.getServer().runCommand("item replace entity @a weapon.mainhand with air");
        // zurück an den Startplatz, damit spätere Tests (z. B. Schrittzähler) dieselbe Umgebung haben
        welt.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f", startPos[0], startPos[1], startPos[2]));
        ctx.waitTicks(5);
    }

    /** Eigene Videobilder direkt aufnehmen (ohne Anruf): Größe und Bilder pro Sekunde. */
    private void videoAufnahmeTest(ClientGameTestContext ctx) {
        java.util.List<String> bilder = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(true));
        for (int i = 0; i < 60; i++) {
            ctx.runOnClient(mc -> de.ja45.handy.erweiterung.messenger.Video.aufnehmen(j -> {
                bilder.add(j);
                return true;
            }));
            ctx.waitTick();
        }
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.kamera.KameraLive.setzeSelfie(false));
        int[] g = bilder.isEmpty() ? new int[2] : de.ja45.handy.erweiterung.messenger.Video.testGroesse(bilder.get(bilder.size() - 1));
        ergebnisZeile("Video-Aufnahme: " + bilder.size() + " Bilder in 3 s, " + g[0] + "×" + g[1]
                + (bilder.isEmpty() ? "" : ", " + bilder.get(bilder.size() - 1).length() * 3 / 4 / 1024 + " KB"));
        pruefen("Video-Aufnahme: Bilder in voller Größe", g[0] == 270 && g[1] == 480);
        if (!bilder.isEmpty()) {
            try {
                java.nio.file.Files.write(java.nio.file.Path.of("facetime_bild.jpg"),
                        java.util.Base64.getDecoder().decode(bilder.get(bilder.size() - 1)));
            } catch (java.io.IOException e) {
                // egal
            }
        }
    }

    private static float[] mitte(float[] f) {
        return new float[] {f[0] + f[2] / 2f - 0.5f, f[1] + f[3] / 2f - 0.5f, 1, 1};
    }

    private void seitenUndWechselTest(ClientGameTestContext ctx) {
        String altBed = ctx.computeOnClient(mc -> HandyMod.einstellungen().bedienen);
        var alteZusatz = de.ja45.handy.mod.ui.seiten.StartSeite.zusatzApps;
        ctx.runOnClient(mc -> {
            ErweiterungsApps.installationen().sofortInstallieren("rechner");
            ErweiterungsApps.installationen().sofortInstallieren("zaehler");
            HandyMod.einstellungen().bedienen = "umschalten";
            de.ja45.handy.erweiterung.mitteilungen.Zentrale.schliessen();
            de.ja45.handy.erweiterung.mitteilungen.Mitteilungen.bannerWeg(); // ein Banner läge über den Knöpfen oben
            HandyMod.anzeige().home();
            de.ja45.handy.erweiterung.ui.NeueStartSeite.nachOben();
            mc.setScreen(new de.ja45.handy.mod.ui.BedienScreen(HandyMod.anzeige()));
        });
        ctx.waitTicks(10);
        int seitenVorher = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.seitenAnzahl());
        // Bearbeiten → „+ Seite“ mit der Maus
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.bearbeitenSetzen(true));
        ctx.waitTicks(5);
        ctx.takeScreenshot("seiten_01_bearbeiten");
        // „+ Seite“-Knopf: eine der kleinen Pillen oben; wir nehmen die, nach deren Klick es eine Seite mehr gibt
        // (nicht die Felder der Statusleiste ganz oben – die öffnen Mitteilungen/Kontrollzentrum)
        float[] schirm = ctx.computeOnClient(mc -> {
            var b = HandyMod.anzeige().bildschirm();
            var zg = (de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff) (Object) HandyMod.anzeige();
            return new float[] {b.x(), b.y(), b.b(), zg.handyErweiterung$faktor()};
        });
        List<float[]> oben = flaechen(ctx).stream().filter(f -> f[3] < 20 * schirm[3] && f[2] > 20 && f[2] < 80 * schirm[3]
                && f[1] > schirm[1] + 10 * schirm[3] && f[1] < schirm[1] + 20 * schirm[3] && f[0] < schirm[0] + schirm[2] / 2).toList();
        boolean neu = false;
        for (float[] f : oben) {
            int vor = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.seitenAnzahl());
            mausKlick(ctx, mitte(f));
            ctx.waitTicks(3);
            if (ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.seitenAnzahl()) > vor) {
                neu = true;
                break;
            }
        }
        int neueSeite = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.seitenAnzahl()) - 1;
        pruefen("Startseiten: „+ Seite“ legt eine neue Seite an (" + seitenVorher + " → " + (neueSeite + 1) + ")", neu);
        pruefen("Startseiten: es wird zur neuen Seite gewechselt", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.seite()) == neueSeite);
        // zurück zur ersten Seite (Punkte unten), App auswählen, auf die neue Seite wechseln, freien Platz antippen
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.seiteSetzen(0));
        ctx.waitTicks(20);
        String app = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.appsAufSeite(0).get(0));
        List<float[]> f0 = flaechen(ctx);
        float[] ersteApp = f0.stream().filter(f -> f[2] > 25 && Math.abs(f[2] - f[3]) < 1).min(java.util.Comparator.comparingDouble((float[] f) -> f[1] * 1000 + f[0])).orElse(null);
        // Widgets können oben liegen – das erste quadratische Feld unterhalb davon ist die erste App
        if (ersteApp != null) {
            mausKlick(ctx, mitte(ersteApp));
        }
        ctx.waitTicks(3);
        String gewaehlt = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.ausgewaehlt());
        pruefen("Startseiten: App im Bearbeiten-Modus antippen wählt sie aus (" + gewaehlt + ")", gewaehlt != null);
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.seiteSetzen(neueSeite));
        ctx.waitTicks(20);
        ctx.takeScreenshot("seiten_02_neue_seite_ziel");
        float[] frei = flaechen(ctx).stream().filter(f -> f[2] > 25 && Math.abs(f[2] - f[3]) < 1)
                .min(java.util.Comparator.comparingDouble((float[] f) -> f[1] * 1000 + f[0])).orElse(null);
        if (frei != null) {
            mausKlick(ctx, mitte(frei));
        }
        ctx.waitTicks(5);
        String gewaehltApp = gewaehlt;
        pruefen("Startseiten: App auf die neue Seite verschoben",
                gewaehltApp != null && ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.appsAufSeite(neueSeite).contains(gewaehltApp)));
        ctx.takeScreenshot("seiten_03_verschoben");
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.bearbeitenSetzen(false));
        ctx.waitTicks(5);
        pruefen("Startseiten: Seite mit App bleibt nach „Fertig“", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.seitenAnzahl()) >= neueSeite + 1);
        // wieder zurück auf Seite 1 legen
        ctx.runOnClient(mc -> {
            if (gewaehltApp != null) {
                de.ja45.handy.erweiterung.ui.NeueStartSeite.verschiebenNach(gewaehltApp, 0, 0);
            }
            de.ja45.handy.erweiterung.ui.NeueStartSeite.nachOben();
        });
        ctx.waitTicks(5);
        pruefen("Startseiten: leere Seite verschwindet wieder", ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.NeueStartSeite.seitenAnzahl()) == seitenVorher);

        // ---------------- App-Übersicht
        ctx.runOnClient(mc -> {
            de.ja45.handy.erweiterung.ui.AppWechsel.alleSchliessen();
            var anz = HandyMod.anzeige();
            var apps = de.ja45.handy.erweiterung.ui.NeueStartSeite.sortiert();
            var rechnerApp = apps.stream().filter(a -> a.symbol().equals("app_rechner")).findFirst().orElseThrow();
            var zaehlerApp = apps.stream().filter(a -> a.symbol().equals("app_zaehler")).findFirst().orElseThrow();
            var r = rechnerApp.seite().get();
            de.ja45.handy.erweiterung.ui.AppWechsel.appGeoeffnet(rechnerApp, r);
            anz.oeffne(r);
            anz.home();
            var zl = zaehlerApp.seite().get();
            de.ja45.handy.erweiterung.ui.AppWechsel.appGeoeffnet(zaehlerApp, zl);
            anz.oeffne(zl);
        });
        ctx.waitTicks(10);
        de.ja45.handy.mod.ui.Seite zaehlerSeite = ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle());
        // Knopf neben dem Home-Balken: kleine Fläche ganz unten rechts der Mitte
        float[] knopf = ctx.computeOnClient(mc -> {
            var b = HandyMod.anzeige().bildschirm();
            return new float[] {b.x() + b.b() / 2f, b.y() + b.h()};
        });
        float[] wechsel = flaechen(ctx).stream().filter(f -> f[1] + f[3] >= knopf[1] - 2 && f[0] > knopf[0] && f[2] < 40)
                .findFirst().orElse(null);
        pruefen("App-Übersicht: Knopf neben dem Home-Balken", wechsel != null);
        if (wechsel != null) {
            mausKlick(ctx, mitte(wechsel));
        }
        ctx.waitTicks(15);
        ctx.takeScreenshot("wechsel_01_uebersicht");
        pruefen("App-Übersicht: öffnet sich und zeigt beide Apps (" + ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.AppWechsel.liste().size()) + ")",
                ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.ui.AppWechslerSeite
                        && de.ja45.handy.erweiterung.ui.AppWechsel.liste().size() == 2));
        // mittlere Karte (zuletzt benutzt = Zähler) antippen
        float[] mitteSchirm = ctx.computeOnClient(mc -> {
            var b = HandyMod.anzeige().bildschirm();
            return new float[] {b.x() + b.b() / 2f, b.y() + b.h() / 2f, 1, 1};
        });
        mausKlick(ctx, mitteSchirm);
        ctx.waitTicks(10);
        pruefen("App-Übersicht: Karte antippen öffnet genau dieselbe Zähler-Seite wieder",
                ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle()) == zaehlerSeite);
        // nochmal Übersicht, nach rechts blättern (Mausrad) → Rechner, antippen
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.ui.AppWechsel.uebersicht(HandyMod.anzeige()));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> HandyMod.anzeige().aktuelle().rad(-1, HandyMod.anzeige()));
        ctx.waitTicks(20);
        ctx.takeScreenshot("wechsel_02_geblaettert");
        mausKlick(ctx, mitteSchirm);
        ctx.waitTicks(10);
        pruefen("App-Übersicht: Wechsel zum Rechner",
                ctx.computeOnClient(mc -> HandyMod.anzeige().aktuelle() instanceof de.ja45.handy.erweiterung.werkzeuge.rechner.RechnerSeite));
        // App schließen
        ctx.runOnClient(mc -> de.ja45.handy.erweiterung.ui.AppWechsel.uebersicht(HandyMod.anzeige()));
        ctx.waitTicks(15);
        float[] zu = flaechen(ctx).stream().filter(f -> Math.abs(f[2] - f[3]) < 1 && f[2] < 25 && f[1] > mitteSchirm[1])
                .findFirst().orElse(null);
        int vorZu = ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.AppWechsel.liste().size());
        if (zu != null) {
            mausKlick(ctx, mitte(zu));
        }
        ctx.waitTicks(5);
        pruefen("App-Übersicht: ✕ schließt eine App (" + vorZu + " → " + ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.AppWechsel.liste().size()) + ")",
                ctx.computeOnClient(mc -> de.ja45.handy.erweiterung.ui.AppWechsel.liste().size()) == vorZu - 1);
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            HandyMod.einstellungen().bedienen = altBed;
            de.ja45.handy.mod.ui.seiten.StartSeite.zusatzApps = alteZusatz;
            HandyMod.anzeige().home();
        });
        ctx.waitTicks(5);
    }
}
