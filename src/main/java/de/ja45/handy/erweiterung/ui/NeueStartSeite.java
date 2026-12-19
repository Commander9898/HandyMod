package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Hintergruende;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.mod.ui.seiten.StartSeite;
import java.util.List;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Startbildschirm mit beliebig vielen Apps: Das App-Raster lässt sich mit dem Mausrad scrollen, rechts zeigt
 * ein schmaler Balken, wo man gerade ist. Aussehen wie vorher (3 Spalten, Hintergrundbild, Ungelesen-Zähler).
 */
public final class NeueStartSeite {
    private static final int RAND = 14;
    private static final int LUECKE = 14;
    private static float scroll;
    private static float ziel;
    private static int inhaltHoehe;
    private static int sichtHoehe;
    /** Bearbeiten-Modus (wackelnde Symbole, Minus zum Entfernen) – wie beim iPhone durch langes Drücken. */
    private static boolean bearbeiten;
    private static StartSeite.App gedrueckt;
    private static long gedruecktSeit;
    private static StartSeite.App loeschenFrage;
    private static long letztesBild;
    private static final long LANG_DRUECKEN_MS = 450;
    /** Im Bearbeiten-Modus ausgewählte App, die verschoben werden soll. */
    private static String verschieben;
    private static de.ja45.handy.erweiterung.storage.JsonDatei<StartseiteDaten> datei;
    private static StartseiteDaten daten = new StartseiteDaten();

    public static void initialisieren(java.nio.file.Path ordner) {
        datei = new de.ja45.handy.erweiterung.storage.JsonDatei<>(ordner.resolve("startseite.json"), StartseiteDaten.class,
                StartseiteDaten::new);
        daten = datei.laden().pruefen();
    }

    private static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    /** Apps in der gespeicherten Reihenfolge; neue Apps kommen hinten dazu. */
    public static List<StartSeite.App> sortiert() {
        List<StartSeite.App> alle = new java.util.ArrayList<>();
        for (StartSeite.App a : StartSeite.apps()) {
            // Die Nachrichten-App wird durch den neuen Messenger ersetzt (der alte /msg-Chat ist darin erreichbar)
            alle.add("app_nachrichten".equals(a.symbol())
                    ? new StartSeite.App("Messenger", "app_messenger", de.ja45.handy.erweiterung.messenger.MessengerSeite::new) : a);
        }
        List<String> ordnung = new java.util.ArrayList<>(daten.reihenfolge);
        int alt = ordnung.indexOf("app_nachrichten");
        if (alt >= 0 && !ordnung.contains("app_messenger")) {
            ordnung.set(alt, "app_messenger");
        }
        alle.sort(java.util.Comparator.comparingInt(a -> {
            int i = ordnung.indexOf(a.symbol());
            return i < 0 ? Integer.MAX_VALUE : i;
        }));
        return alle;
    }

    /** App {@code symbol} an die Stelle von {@code ziel} schieben. */
    public static void verschieben(String symbol, String zielSymbol) {
        List<String> liste = new java.util.ArrayList<>();
        for (StartSeite.App a : sortiert()) {
            liste.add(a.symbol());
        }
        int von = liste.indexOf(symbol);
        int nach = liste.indexOf(zielSymbol);
        if (von < 0 || nach < 0 || von == nach) {
            return;
        }
        liste.remove(von);
        liste.add(nach, symbol);
        daten.reihenfolge = liste;
        speichern();
    }

    public static boolean widgetsAn() {
        return daten.widgets;
    }

    public static void widgetsSetzen(boolean an) {
        daten.widgets = an;
        speichern();
    }

    private NeueStartSeite() {
    }

    public static void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        long jetzt = System.currentTimeMillis();
        if (jetzt - letztesBild > 600) {
            bearbeiten = false; // Startbildschirm war weg → Bearbeiten beenden
            loeschenFrage = null;
            gedrueckt = null;
            verschieben = null;
        }
        letztesBild = jetzt;
        druckPruefen(anzeige, jetzt);
        Hintergruende.zeichnen(z, HandyMod.einstellungen().hintergrundStart, z.x, z.y, z.b, z.h);
        int spalten = 3;
        int zelle = (z.b - 2 * RAND - (spalten - 1) * LUECKE) / spalten;
        int zeileH = zelle + 14;
        int oben = z.y + 28;
        int unten = z.y + z.h - 14;
        List<StartSeite.App> apps = sortiert();
        int zeilen = (apps.size() + spalten - 1) / spalten;
        int widgetH = daten.widgets ? zelle + 30 : 0;
        int widgetPlatz = daten.widgets ? widgetH + 12 : 0;
        inhaltHoehe = zeilen * zeileH + widgetPlatz;
        sichtHoehe = unten - oben;
        float max = Math.max(0, inhaltHoehe - sichtHoehe);
        ziel = Math.max(0, Math.min(max, ziel));
        scroll += (ziel - scroll) * 0.35f;
        if (Math.abs(ziel - scroll) < 0.3f) {
            scroll = ziel;
        }
        int versatz = Math.round(scroll);

        z.schere(z.x, oben - 6, z.x + z.b, unten);
        if (daten.widgets) {
            int wy = oben - versatz;
            if (wy + widgetH > oben - 6) {
                boolean ganz = wy >= oben - 6 && wy + widgetH <= unten;
                Widgets.zeichnen(z, z.x + RAND - 4, wy, z.b - 2 * RAND + 8, widgetH, ganz && loeschenFrage == null, bearbeiten);
                if (bearbeiten && ganz) {
                    z.kreis(z.x + RAND - 2, wy + 2, 6.5f, 0xFF000000);
                    z.kreis(z.x + RAND - 2, wy + 2, 6f, 0xE08E8E93);
                    z.rund(z.x + RAND - 5.5f, wy + 1.4f, 7, 1.4f, 0.6f, Farben.WEISS);
                    z.klickbar(z.x + RAND - 10, wy - 6, 16, 16, () -> widgetsSetzen(false));
                }
            }
        }
        for (int i = 0; i < apps.size(); i++) {
            StartSeite.App app = apps.get(i);
            int ax = z.x + RAND + (i % spalten) * (zelle + LUECKE);
            int ay = oben + widgetPlatz + (i / spalten) * zeileH - versatz;
            if (ay + zeileH < oben - 6 || ay > unten) {
                continue;
            }
            boolean wackeln = bearbeiten;
            if (wackeln) {
                z.g.pose().pushMatrix();
                z.g.pose().translate(ax + zelle / 2f, ay + zelle / 2f);
                z.g.pose().rotate((float) Math.toRadians(Math.sin(jetzt / 70.0 + i * 1.7) * 2.2));
                z.g.pose().translate(-(ax + zelle / 2f), -(ay + zelle / 2f));
            }
            z.g.blit(RenderPipelines.GUI_TEXTURED, HandyMod.id("textures/gui/" + app.symbol() + ".png"), ax, ay, 0, 0, zelle, zelle, 64, 64, 64, 64);
            if (wackeln && app.symbol().equals(verschieben)) {
                z.rund(ax - 2, ay - 2, zelle + 4, zelle + 4, zelle * 0.26f, 0x70FFFFFF);
                z.g.blit(RenderPipelines.GUI_TEXTURED, HandyMod.id("textures/gui/" + app.symbol() + ".png"), ax, ay, 0, 0, zelle, zelle, 64, 64, 64, 64);
            }
            if (wackeln && entfernbar(app)) {
                z.kreis(ax + 2, ay + 2, 6.5f, 0xFF000000);
                z.kreis(ax + 2, ay + 2, 6f, 0xE08E8E93);
                z.rund(ax - 1.5f, ay + 1.4f, 7, 1.4f, 0.6f, Farben.WEISS);
            }
            if (wackeln) {
                z.g.pose().popMatrix();
            }
            boolean sichtbar = ay >= oben - 6 && ay + zelle <= unten;
            if (sichtbar && z.ueber(ax, ay, zelle, zelle)) {
                z.rund(ax, ay, zelle, zelle, zelle * 0.22f, 0x30FFFFFF);
            }
            float skala = Math.max(0.68f, Math.min(0.8f, (zelle + LUECKE - 2) / (float) Math.max(1, z.font.width(app.name()))));
            z.textKleinMitte(z.gekuerzt(app.name(), Math.round((zelle + LUECKE) / skala)), ax + zelle / 2, ay + zelle + 3, skala, Farben.WEISS);
            if ("app_messenger".equals(app.symbol()) || "app_nachrichten".equals(app.symbol())) {
                int n = HandyMod.zustand().ungelesenGesamt() + de.ja45.handy.erweiterung.messenger.MessengerSeite.ungelesenGesamt();
                if (n > 0) {
                    String t = n > 99 ? "99+" : String.valueOf(n);
                    float r = Math.max(5, z.font.width(t) / 2f + 2);
                    z.kreis(ax + zelle - 2, ay + 2, r, 0xFFFF453A);
                    z.textMitte(t, ax + zelle - 2, ay - 2, Farben.WEISS);
                }
            }
            // nur antippbar, wenn das Symbol ganz im sichtbaren Bereich liegt
            int ky0 = Math.max(ay, oben - 6);
            int ky1 = Math.min(ay + zelle, unten);
            if (ky1 - ky0 > zelle / 2) {
                if (bearbeiten) {
                    // Antippen: auswählen, dann Ziel antippen → verschieben
                    z.klickbar(ax, ky0, zelle, ky1 - ky0, () -> {
                        if (verschieben == null) {
                            verschieben = app.symbol();
                        } else {
                            verschieben(verschieben, app.symbol());
                            verschieben = null;
                        }
                    });
                    if (entfernbar(app) && ay - 6 >= oben - 6) {
                        z.klickbar(ax - 6, ay - 6, 16, 16, () -> loeschenFrage = app);
                    }
                } else {
                    z.klickbar(ax, ky0, zelle, ky1 - ky0, () -> {
                        gedrueckt = app;
                        gedruecktSeit = System.currentTimeMillis();
                    });
                }
            }
        }
        z.schereAus();

        if (bearbeiten) {
            int pb = z.font.width("Fertig") + 14;
            z.rund(z.x + z.b - pb - 6, z.y + 15, pb, 13, 6.5f, 0xD0FFFFFF);
            z.textMitte("Fertig", z.x + z.b - pb / 2 - 6, z.y + 18, 0xFF1C1C1E);
            z.klickbar(z.x + z.b - pb - 8, z.y + 13, pb + 4, 17, () -> {
                bearbeiten = false;
                verschieben = null;
            });
            if (!daten.widgets) {
                int wb = z.font.width("+ Widgets") + 14;
                z.rund(z.x + 6, z.y + 15, wb, 13, 6.5f, 0xD0FFFFFF);
                z.textMitte("+ Widgets", z.x + 6 + wb / 2, z.y + 18, 0xFF1C1C1E);
                z.klickbar(z.x + 4, z.y + 13, wb + 4, 17, () -> widgetsSetzen(true));
            } else if (verschieben != null) {
                z.text("Ziel antippen", z.x + 8, z.y + 18, 0xE0FFFFFF);
            }
        }

        // Bildlaufleiste, nur wenn nötig
        if (max > 0) {
            float anteil = sichtHoehe / (float) inhaltHoehe;
            float balkenH = Math.max(14, sichtHoehe * anteil);
            float by = oben + (sichtHoehe - balkenH) * (scroll / max);
            z.rund(z.x + z.b - 4, by, 2.5f, balkenH, 1.2f, 0x90FFFFFF);
            // Pfeile zum Tippen (ohne Mausrad)
            if (ziel < max) {
                winkel(z, z.x + z.b / 2f, unten - 5, true);
                z.klickbar(z.x + z.b / 2 - 14, unten - 10, 28, 12, () -> blaettern(1));
            }
            if (ziel > 0) {
                winkel(z, z.x + z.b / 2f, oben - 7, false);
                z.klickbar(z.x + z.b / 2 - 14, oben - 12, 28, 10, () -> blaettern(-1));
            }
        }
        if (loeschenFrage != null) {
            dialogZeichnen(z);
        }
    }

    private static void dialogZeichnen(Zeichner z) {
        StartSeite.App app = loeschenFrage;
        z.rechteck(z.x, z.y, z.b, z.h, 0x90000000);
        z.klickbar(z.x, z.y, z.b, z.h, () -> { });
        int b = Math.min(z.b - 24, 150);
        int x = z.x + (z.b - b) / 2;
        String text = "Die App wird vom Handy entfernt. Deine Daten bleiben gespeichert – im AppStore kannst du sie jederzeit wieder laden.";
        int th = de.ja45.handy.erweiterung.ui.Bausteine.absatzHoehe(z, text, b - 16);
        int h = 44 + th + 26;
        int y = z.y + (z.h - h) / 2;
        z.rund(x, y, b, h, 12f, 0xF02C2C2E);
        z.g.blit(RenderPipelines.GUI_TEXTURED, HandyMod.id("textures/gui/" + app.symbol() + ".png"), x + b / 2 - 10, y + 8, 0, 0, 20, 20, 64, 64, 64, 64);
        z.textMitte(z.gekuerzt("„" + app.name() + "“ entfernen?", b - 8), x + b / 2, y + 32, Farben.WEISS);
        de.ja45.handy.erweiterung.ui.Bausteine.absatz(z, text, x + 8, y + 44, b - 16, 0xC0FFFFFF);
        int ky = y + h - 22;
        z.rechteck(x, ky - 1, b, 1, 0x40FFFFFF);
        z.rechteck(x + b / 2, ky, 1, 22, 0x40FFFFFF);
        z.textMitte("Abbrechen", x + b / 4, ky + 7, 0xFF0A84FF);
        z.textMitte("Entfernen", x + 3 * b / 4, ky + 7, 0xFFFF453A);
        z.klickbar(x, ky, b / 2, 22, () -> loeschenFrage = null);
        z.klickbar(x + b / 2, ky, b / 2, 22, () -> {
            entfernen(app);
            loeschenFrage = null;
        });
    }

    /** Langes Drücken erkennen: kurz = öffnen, lang (Maustaste gehalten) = Bearbeiten. */
    private static void druckPruefen(HandyAnzeige anzeige, long jetzt) {
        StartSeite.App app = gedrueckt;
        if (app == null) {
            return;
        }
        boolean gehalten = false;
        try {
            long fenster = net.minecraft.client.Minecraft.getInstance().getWindow().handle();
            gehalten = org.lwjgl.glfw.GLFW.glfwGetMouseButton(fenster, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        } catch (RuntimeException ignored) {
            // ohne Maus: wie kurzer Klick
        }
        if (gehalten && jetzt - gedruecktSeit >= LANG_DRUECKEN_MS) {
            gedrueckt = null;
            bearbeiten = true;
            try {
                de.ja45.handy.mod.Toene.spielen("tippen");
            } catch (RuntimeException ignored) {
                // Ton ist nicht wichtig
            }
        } else if (!gehalten) {
            gedrueckt = null;
            anzeige.oeffne(app.seite().get());
        }
    }

    private static String id(StartSeite.App app) {
        return app.symbol().startsWith("app_") ? app.symbol().substring(4) : app.symbol();
    }

    /** Nur Apps aus dem AppStore lassen sich entfernen (nicht Nachrichten, Kamera, Fotos, Einstellungen, AppStore). */
    public static boolean entfernbar(StartSeite.App app) {
        var inst = de.ja45.handy.erweiterung.integration.ErweiterungsApps.installationen();
        if (inst == null) {
            return false;
        }
        String id = id(app);
        return inst.installiert(id) && de.ja45.handy.erweiterung.integration.ErweiterungsApps.registry().app(id)
                .map(a -> a.entfernbar()).orElse(false);
    }

    public static boolean entfernen(StartSeite.App app) {
        String id = id(app);
        if ("musik".equals(id)) {
            de.ja45.handy.erweiterung.musik.Musik.stoppen();
        }
        return de.ja45.handy.erweiterung.integration.ErweiterungsApps.installationen().deinstallieren(id);
    }

    /** Für Tests. */
    public static void bearbeitenSetzen(boolean an) {
        bearbeiten = an;
        letztesBild = System.currentTimeMillis();
    }

    public static boolean bearbeiten() {
        return bearbeiten;
    }

    public static void loeschenFragen(StartSeite.App app) {
        loeschenFrage = app;
    }

    /** Kleiner Winkel (Pfeil) nach unten oder oben. */
    private static void winkel(Zeichner z, float cx, float cy, boolean runter) {
        for (int i = -4; i <= 4; i++) {
            float dy = (4 - Math.abs(i)) * 0.6f;
            z.kreis(cx + i * 1.1f, cy + (runter ? dy : -dy), 0.9f, 0xC0FFFFFF);
        }
    }

    /** Eine Bildschirmseite weiter (1) oder zurück (-1). */
    public static void blaettern(int richtung) {
        ziel += richtung * Math.max(20, sichtHoehe - 30);
    }

    public static boolean rad(double delta) {
        if (inhaltHoehe <= sichtHoehe) {
            return false;
        }
        ziel -= (float) delta * 26;
        return true;
    }

    /** Beim Zurück zum Startbildschirm wieder oben anfangen. */
    public static void nachOben() {
        ziel = 0;
        scroll = 0;
    }

    public static float scrollStand() {
        return scroll;
    }
}
