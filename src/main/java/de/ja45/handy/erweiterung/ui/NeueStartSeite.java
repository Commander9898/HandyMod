package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Hintergruende;
import de.ja45.handy.mod.ui.Zeichner;
import de.ja45.handy.mod.ui.seiten.StartSeite;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.RenderPipelines;
import org.lwjgl.glfw.GLFW;

/**
 * Startbildschirm mit mehreren Seiten wie beim iPhone: nach links/rechts wischen (oder Mausrad, Punkte unten
 * antippen) wechselt die Seite. Langes Drücken auf eine App startet den Bearbeiten-Modus: Apps wackeln, lassen
 * sich antippen und an eine andere Stelle oder auf eine andere Seite legen, „+ Seite“ legt eine neue Seite an.
 * Volle Seiten laufen automatisch auf die nächste über. Die Widgets stehen oben auf der ersten Seite.
 */
public final class NeueStartSeite {
    private static final int RAND = 14;
    private static final int LUECKE = 14;
    private static final long LANG_DRUECKEN_MS = 450;
    /** Aktuelle Seite und die gleitende Anzeige-Position (für die Animation). */
    private static int seite;
    private static float pos;
    private static int seitenAnzahl = 1;
    private static boolean bearbeiten;
    private static StartSeite.App gedrueckt;
    private static long gedruecktSeit;
    private static StartSeite.App loeschenFrage;
    private static long letztesBild;
    /** Im Bearbeiten-Modus ausgewählte App, die verschoben werden soll. */
    private static String verschieben;
    // Wischen
    private static boolean mausWarUnten;
    private static boolean zugAktiv;
    private static int zugStartX;
    private static int zugStartY;
    private static float zugVersatz;
    private static boolean gewischt;
    private static de.ja45.handy.erweiterung.storage.JsonDatei<StartseiteDaten> datei;
    private static StartseiteDaten daten = new StartseiteDaten();
    /** Platz pro Seite vom letzten Bild (für Verschieben/Aufteilen außerhalb des Zeichnens). */
    private static int kapErste = 9;
    private static int kapWeitere = 15;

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

    private NeueStartSeite() {
    }

    // ------------------------------------------------------------------ Apps und Seiten

    /** Alle Apps, die es gerade gibt (Nachrichten durch den Messenger ersetzt), nach Symbol. */
    private static Map<String, StartSeite.App> vorhandene() {
        Map<String, StartSeite.App> m = new java.util.LinkedHashMap<>();
        for (StartSeite.App a : StartSeite.apps()) {
            StartSeite.App app = "app_nachrichten".equals(a.symbol())
                    ? new StartSeite.App("Messenger", "app_messenger", de.ja45.handy.erweiterung.messenger.MessengerSeite::new) : a;
            m.putIfAbsent(app.symbol(), app);
        }
        return m;
    }

    /** Die Seiten mit ihren Apps, aufgeräumt (neue Apps hinten, Überlauf auf die nächste Seite). */
    private static List<List<StartSeite.App>> seiten() {
        Map<String, StartSeite.App> da = vorhandene();
        // alte Daten: „app_nachrichten“ steht für den Messenger
        for (List<String> s : daten.seiten) {
            if (s != null) {
                s.replaceAll(x -> "app_nachrichten".equals(x) ? "app_messenger" : x);
            }
        }
        List<List<String>> geordnet = StartseitenAufteilung.aufteilen(daten.seiten, new ArrayList<>(da.keySet()), kapErste, kapWeitere,
                bearbeiten);
        if (!geordnet.equals(daten.seiten)) {
            daten.seiten = geordnet;
            speichern();
        }
        List<List<StartSeite.App>> aus = new ArrayList<>();
        for (List<String> s : geordnet) {
            List<StartSeite.App> l = new ArrayList<>();
            for (String sym : s) {
                StartSeite.App a = da.get(sym);
                if (a != null) {
                    l.add(a);
                }
            }
            aus.add(l);
        }
        return aus;
    }

    /** Apps in Reihenfolge über alle Seiten. */
    public static List<StartSeite.App> sortiert() {
        List<StartSeite.App> alle = new ArrayList<>();
        for (List<StartSeite.App> s : seiten()) {
            alle.addAll(s);
        }
        return alle;
    }

    /** App {@code symbol} an die Stelle von {@code ziel} schieben (auch über Seiten hinweg). */
    public static void verschieben(String symbol, String zielSymbol) {
        seiten();
        int[] z = StartseitenAufteilung.finden(daten.seiten, zielSymbol);
        if (z == null || symbol.equals(zielSymbol)) {
            return;
        }
        verschiebenNach(symbol, z[0], z[1]);
    }

    /** App auf Seite {@code s} an Stelle {@code index} legen. */
    public static void verschiebenNach(String symbol, int s, int index) {
        seiten();
        StartseitenAufteilung.verschieben(daten.seiten, symbol, s, index);
        daten.seiten = StartseitenAufteilung.aufteilen(daten.seiten, new ArrayList<>(vorhandene().keySet()), kapErste, kapWeitere, true);
        speichern();
    }

    /** Neue, leere Seite hinten anlegen und dorthin wechseln (nur im Bearbeiten-Modus sinnvoll). */
    public static void neueSeite() {
        seiten();
        daten.seiten.add(new ArrayList<>());
        speichern();
        seiteSetzen(daten.seiten.size() - 1);
    }

    public static int seitenAnzahl() {
        return seitenAnzahl;
    }

    public static int seite() {
        return seite;
    }

    public static void seiteSetzen(int s) {
        seite = Math.max(0, Math.min(Math.max(0, daten.seiten.size() - 1), s));
    }

    /** Symbole auf einer Seite (für Tests). */
    public static List<String> appsAufSeite(int s) {
        seiten();
        return s < 0 || s >= daten.seiten.size() ? List.of() : List.copyOf(daten.seiten.get(s));
    }

    public static boolean widgetsAn() {
        return daten.widgets;
    }

    public static void widgetsSetzen(boolean an) {
        daten.widgets = an;
        speichern();
    }

    // ------------------------------------------------------------------ Zeichnen

    public static void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        long jetzt = System.currentTimeMillis();
        if (jetzt - letztesBild > 600) {
            bearbeitenBeenden(); // Startbildschirm war weg → Bearbeiten beenden
            loeschenFrage = null;
            gedrueckt = null;
        }
        letztesBild = jetzt;
        wischen(z);
        druckPruefen(anzeige, jetzt);
        Hintergruende.zeichnen(z, HandyMod.einstellungen().hintergrundStart, z.x, z.y, z.b, z.h);
        int spalten = 3;
        int zelle = (z.b - 2 * RAND - (spalten - 1) * LUECKE) / spalten;
        int zeileH = zelle + 14;
        int oben = z.y + 28;
        int unten = z.y + z.h - 30; // Platz für Seitenpunkte und Home-Balken
        int zeilen = Math.max(1, (unten - oben) / zeileH);
        int widgetH = daten.widgets ? zelle + 30 : 0;
        int widgetPlatz = daten.widgets ? widgetH + 12 : 0;
        int widgetZeilen = daten.widgets ? (widgetPlatz + zeileH - 1) / zeileH : 0;
        kapWeitere = zeilen * spalten;
        kapErste = Math.max(spalten, (zeilen - widgetZeilen) * spalten);
        List<List<StartSeite.App>> alle = seiten();
        seitenAnzahl = alle.size();
        seite = Math.max(0, Math.min(seitenAnzahl - 1, seite));
        pos += (seite - pos) * 0.3f;
        if (Math.abs(seite - pos) < 0.002f) {
            pos = seite;
        }
        float anzeigePos = pos - zugVersatz / z.b;
        boolean ruhig = Math.abs(anzeigePos - seite) < 0.01f;

        z.schere(z.x, z.y + 14, z.x + z.b, unten + 2);
        for (int s = 0; s < alle.size(); s++) {
            int dx = Math.round((s - anzeigePos) * z.b);
            if (dx <= -z.b || dx >= z.b) {
                continue;
            }
            boolean aktiv = ruhig && s == seite;
            int y0 = oben;
            if (s == 0 && daten.widgets) {
                int wx = z.x + RAND - 4 + dx;
                Widgets.zeichnen(z, wx, y0, z.b - 2 * RAND + 8, widgetH, aktiv && loeschenFrage == null, bearbeiten);
                if (bearbeiten && aktiv) {
                    // Minus etwas tiefer: an der Ecke lag es über „+ Seite“ und schnappte dessen Klicks weg.
                    // Links neben dem Widget ist Platz, so bleibt die Beschriftung frei.
                    float mx = wx - 0.5f;
                    float my = y0 + 6.5f;
                    z.kreis(mx, my, 6.5f, 0xFF000000);
                    z.kreis(mx, my, 6f, 0xE08E8E93);
                    z.rund(mx - 3.5f, my - 0.6f, 7, 1.4f, 0.6f, Farben.WEISS);
                    z.klickbar(wx - 8, y0 + 1, 15, 13, () -> widgetsSetzen(false));
                }
                y0 += widgetPlatz;
            }
            List<StartSeite.App> apps = alle.get(s);
            int kap = s == 0 ? kapErste : kapWeitere;
            for (int i = 0; i < Math.max(apps.size(), bearbeiten ? kap : 0); i++) {
                int ax = z.x + RAND + (i % spalten) * (zelle + LUECKE) + dx;
                int ay = y0 + (i / spalten) * zeileH;
                if (ay + zelle > unten + 2) {
                    break;
                }
                if (i >= apps.size()) {
                    // freier Platz im Bearbeiten-Modus: hierhin kann die ausgewählte App
                    if (verschieben != null) {
                        z.rund(ax, ay, zelle, zelle, zelle * 0.22f, 0x30FFFFFF);
                        if (aktiv) {
                            int ziel = s;
                            z.klickbar(ax, ay, zelle, zelle, () -> {
                                verschiebenNach(verschieben, ziel, Integer.MAX_VALUE);
                                verschieben = null;
                            });
                        }
                    }
                    continue;
                }
                app(z, apps.get(i), ax, ay, zelle, i + s * 31, aktiv, s, i, jetzt);
            }
            if (apps.isEmpty() && !bearbeiten) {
                z.textMitte("Leere Seite", z.x + z.b / 2 + dx, oben + 40, 0x90FFFFFF);
            }
        }
        z.schereAus();

        punkte(z, unten + 8);
        if (bearbeiten) {
            leisteBearbeiten(z, unten);
        }
        if (loeschenFrage != null) {
            dialogZeichnen(z);
        }
    }

    private static void app(Zeichner z, StartSeite.App app, int ax, int ay, int zelle, int nr, boolean aktiv, int s, int index, long jetzt) {
        boolean wackeln = bearbeiten;
        if (wackeln) {
            z.g.pose().pushMatrix();
            z.g.pose().translate(ax + zelle / 2f, ay + zelle / 2f);
            z.g.pose().rotate((float) Math.toRadians(Math.sin(jetzt / 70.0 + nr * 1.7) * 2.2));
            z.g.pose().translate(-(ax + zelle / 2f), -(ay + zelle / 2f));
        }
        if (wackeln && app.symbol().equals(verschieben)) {
            z.rund(ax - 2, ay - 2, zelle + 4, zelle + 4, zelle * 0.26f, 0x70FFFFFF);
        }
        z.g.blit(RenderPipelines.GUI_TEXTURED, HandyMod.id("textures/gui/" + app.symbol() + ".png"), ax, ay, 0, 0, zelle, zelle, 64, 64, 64, 64);
        if (wackeln && entfernbar(app)) {
            z.kreis(ax + 2, ay + 2, 6.5f, 0xFF000000);
            z.kreis(ax + 2, ay + 2, 6f, 0xE08E8E93);
            z.rund(ax - 1.5f, ay + 1.4f, 7, 1.4f, 0.6f, Farben.WEISS);
        }
        if (wackeln) {
            z.g.pose().popMatrix();
        }
        if (aktiv && z.ueber(ax, ay, zelle, zelle)) {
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
        if (!aktiv) {
            return; // während die Seite gleitet, nichts antippen
        }
        if (bearbeiten) {
            // Antippen: auswählen, dann Ziel (andere App oder freier Platz, auch auf einer anderen Seite) antippen
            z.klickbar(ax, ay, zelle, zelle, () -> {
                if (verschieben == null) {
                    verschieben = app.symbol();
                } else if (verschieben.equals(app.symbol())) {
                    verschieben = null;
                } else {
                    verschiebenNach(verschieben, s, index);
                    verschieben = null;
                }
            });
            if (entfernbar(app)) {
                z.klickbar(ax - 6, ay - 6, 16, 16, () -> loeschenFrage = app);
            }
        } else {
            z.klickbar(ax, ay, zelle, zelle, () -> {
                gedrueckt = app;
                gedruecktSeit = System.currentTimeMillis();
            });
        }
    }

    /** Unten in der Mitte: Lupe (Suche) und Seitenpunkte; ein Punkt blättert zu seiner Seite. */
    private static void punkte(Zeichner z, int y) {
        int abstand = 8;
        boolean mitPunkten = seitenAnzahl > 1 || bearbeiten;
        if (!mitPunkten) {
            // nur eine Seite: „Suchen“ ausgeschrieben
            int tb = Math.round(z.font.width("Suchen") * 0.75f);
            int pb = tb + 24;
            int px = z.x + (z.b - pb) / 2;
            z.rund(px, y - 6, pb, 12, 6f, z.ueber(px, y - 6, pb, 12) ? 0x60000000 : 0x40000000);
            lupe(z, px + 9, y - 0.5f);
            Bausteine.textSkaliert(z, "Suchen", px + 16, y - 3, 0.75f, Farben.WEISS);
            z.klickbar(px - 2, y - 7, pb + 4, 14, NeueStartSeite::suchen);
            return;
        }
        int breite = (seitenAnzahl - 1) * abstand;
        int lupenPlatz = bearbeiten ? 0 : 16;
        int x0 = z.x + z.b / 2 - (breite - lupenPlatz) / 2;
        z.rund(x0 - 7 - lupenPlatz, y - 6, breite + 14 + lupenPlatz, 12, 6f, 0x40000000);
        if (!bearbeiten) {
            if (z.ueber(x0 - 9 - lupenPlatz, y - 7, 18, 14)) {
                z.kreis(x0 - lupenPlatz + 1, y, 5.5f, 0x50FFFFFF);
            }
            lupe(z, x0 - lupenPlatz + 1, y - 0.5f);
            z.klickbar(x0 - 9 - lupenPlatz, y - 7, 18, 14, NeueStartSeite::suchen);
        }
        for (int i = 0; i < seitenAnzahl; i++) {
            z.kreis(x0 + i * abstand, y, 2.2f, i == seite ? 0xFFFFFFFF : 0x80FFFFFF);
            int s = i;
            z.klickbar(x0 + i * abstand - 4, y - 6, 8, 12, () -> seiteSetzen(s));
        }
    }

    private static void lupe(Zeichner z, float cx, float cy) {
        z.kreis(cx, cy, 3.4f, Farben.WEISS);
        z.kreis(cx, cy, 2.2f, 0xFF3A3A40);
        for (int i = 0; i < 4; i++) {
            z.kreis(cx + 2.6f + i * 0.6f, cy + 2.6f + i * 0.6f, 0.8f, Farben.WEISS);
        }
    }

    public static void suchen() {
        de.ja45.handy.erweiterung.integration.HandyIntegration.oeffnen(new SuchSeite());
    }

    private static void leisteBearbeiten(Zeichner z, int unten) {
        int pb = z.font.width("Fertig") + 14;
        z.rund(z.x + z.b - pb - 6, z.y + 15, pb, 13, 6.5f, 0xD0FFFFFF);
        z.textMitte("Fertig", z.x + z.b - pb / 2 - 6, z.y + 18, 0xFF1C1C1E);
        z.klickbar(z.x + z.b - pb - 8, z.y + 13, pb + 4, 17, NeueStartSeite::bearbeitenBeenden);
        int lx = z.x + 6;
        if (!daten.widgets && seite == 0) {
            int wb = z.font.width("+ Widgets") + 14;
            z.rund(lx, z.y + 15, wb, 13, 6.5f, 0xD0FFFFFF);
            z.textMitte("+ Widgets", lx + wb / 2, z.y + 18, 0xFF1C1C1E);
            z.klickbar(lx - 2, z.y + 13, wb + 4, 17, () -> widgetsSetzen(true));
            lx += wb + 4;
        }
        int sb = z.font.width("+ Seite") + 14;
        z.rund(lx, z.y + 15, sb, 13, 6.5f, 0xD0FFFFFF);
        z.textMitte("+ Seite", lx + sb / 2, z.y + 18, 0xFF1C1C1E);
        z.klickbar(lx - 2, z.y + 13, sb + 4, 17, NeueStartSeite::neueSeite);
        if (verschieben != null) {
            String t = "Ziel antippen";
            int tb = Math.min(z.b - 12, z.font.width(t) + 12);
            z.rund(z.x + (z.b - tb) / 2f, unten - 12, tb, 12, 6f, 0xB0000000);
            z.textMitte(z.gekuerzt(t, tb - 8), z.x + z.b / 2, unten - 10, Farben.WEISS);
        }
        // Pfeile an den Rändern, um die Seite zu wechseln (auch mit ausgewählter App)
        int my = z.y + z.h / 2;
        if (seite > 0) {
            pfeil(z, z.x + 5, my, false);
            z.klickbar(z.x, my - 14, 11, 28, () -> seiteSetzen(seite - 1));
        }
        if (seite < seitenAnzahl - 1) {
            pfeil(z, z.x + z.b - 5, my, true);
            z.klickbar(z.x + z.b - 11, my - 14, 11, 28, () -> seiteSetzen(seite + 1));
        }
    }

    private static void pfeil(Zeichner z, float cx, float cy, boolean rechts) {
        z.rund(cx - 4, cy - 10, 8, 20, 4f, 0x60000000);
        for (int i = -4; i <= 4; i++) {
            float d = (4 - Math.abs(i)) * 0.6f;
            z.kreis(cx + (rechts ? d - 1 : 1 - d), cy + i * 1.1f, 0.9f, 0xE0FFFFFF);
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

    // ------------------------------------------------------------------ Maus

    /** Waagerecht ziehen blättert (wie Wischen auf dem Handy). Ein Wisch öffnet keine App. */
    private static void wischen(Zeichner z) {
        boolean unten;
        try {
            long f = net.minecraft.client.Minecraft.getInstance().getWindow().handle();
            unten = GLFW.glfwGetMouseButton(f, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        } catch (RuntimeException e) {
            unten = false;
        }
        boolean gueltig = z.mausX >= 0 && z.mausY >= 0;
        if (!unten && !mausWarUnten) {
            gewischt = false; // ein Bild nach dem Loslassen gilt der nächste Tipp wieder als Tipp
        }
        if (unten && !mausWarUnten) {
            zugAktiv = gueltig && loeschenFrage == null && z.ueber(z.x, z.y + 28, z.b, z.h - 40);
            zugStartX = z.mausX;
            zugStartY = z.mausY;
            gewischt = false;
        }
        if (unten && zugAktiv && gueltig) {
            int dx = z.mausX - zugStartX;
            int dy = z.mausY - zugStartY;
            if (!gewischt && Math.abs(dx) > 10 && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                gewischt = true;
                gedrueckt = null; // kein Öffnen
            }
            if (gewischt) {
                zugVersatz = dx;
                if ((seite == 0 && dx > 0) || (seite == seitenAnzahl - 1 && dx < 0)) {
                    zugVersatz = dx * 0.3f;
                }
            }
        }
        if (!unten && mausWarUnten && gewischt) {
            pos = pos - zugVersatz / Math.max(1, z.b);
            if (zugVersatz < -z.b / 6f) {
                seiteSetzen(seite + 1);
            } else if (zugVersatz > z.b / 6f) {
                seiteSetzen(seite - 1);
            }
        }
        if (!unten) {
            zugVersatz = 0;
            zugAktiv = false;
        }
        mausWarUnten = unten;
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
            gehalten = GLFW.glfwGetMouseButton(fenster, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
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
            if (!gewischt) {
                var neu = app.seite().get();
                AppWechsel.appGeoeffnet(app, neu);
                anzeige.oeffne(neu);
            }
        }
    }

    private static void bearbeitenBeenden() {
        bearbeiten = false;
        verschieben = null;
    }

    // ------------------------------------------------------------------ Entfernen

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
        if (!an) {
            verschieben = null;
        }
        letztesBild = System.currentTimeMillis();
    }

    public static boolean bearbeiten() {
        return bearbeiten;
    }

    public static String ausgewaehlt() {
        return verschieben;
    }

    public static void loeschenFragen(StartSeite.App app) {
        loeschenFrage = app;
    }

    /** Eine Seite weiter (1) oder zurück (-1). */
    public static void blaettern(int richtung) {
        seiteSetzen(seite + richtung);
    }

    public static boolean rad(double delta) {
        if (seitenAnzahl <= 1) {
            return false;
        }
        int alt = seite;
        seiteSetzen(seite + (delta < 0 ? 1 : -1));
        return alt != seite;
    }

    /** Beim Zurück zum Startbildschirm auf der ersten Seite anfangen. */
    public static void nachOben() {
        seite = 0;
        pos = 0;
    }

    /** Wie weit geblättert ist (Seiten, gleitend). */
    public static float scrollStand() {
        return pos;
    }

    /** Für Tests: welche Seite die Kapazität (Apps pro Seite) hat. */
    public static int[] kapazitaet() {
        return new int[] {kapErste, kapWeitere};
    }
}
