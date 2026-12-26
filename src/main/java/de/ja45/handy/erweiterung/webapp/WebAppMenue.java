package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.KlickOrt;
import de.ja45.handy.erweiterung.ui.MausTaste;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;

/**
 * Das Menü „⋯“ der Apps mit Webseite: von unten hereingeschobenes Blatt mit Seitenknöpfen, Lautstärke und Schaltern. Bei Discord
 * kommen mehr Schalter dazu; liegt das Handy quer, stehen sie daneben statt darunter.
 */
final class WebAppMenue {
    private static final int HOEHE = 124;
    private static final int BREITE = 168;
    /** Discord: Knöpfe, Lautstärke und Ausrichtung; dann die Schalter. */
    private static final int KOPF_CHAT = 92;
    private static final int ZEILE = 19;
    private static final int BLATT = 0xFF1C1C1F;
    private static final int KNOPF = 0xFF36363C;

    private final WebApp app;
    private boolean offen;
    private boolean zieht;

    WebAppMenue(WebApp app) {
        this.app = app;
    }

    boolean offen() {
        return offen;
    }

    void umschalten() {
        offen = !offen;
        zieht = false;
    }

    /** Zeichnet das Blatt an den unteren Rand der Fläche, {@code unten} weitere Einheiten reicht es darüber hinaus. {@code m}: Maus oder null. */
    void zeichnen(Zeichner z, int x, int y, int b, int h, int unten, double[] m) {
        float t = Bausteine.animiert("webapp-menue:" + app.id, offen ? 1 : 0, 16);
        if (t < 0.01f) {
            return;
        }
        z.g.nextStratum();
        z.rechteck(x, y, b, h, Math.round(0x88 * t) << 24);
        if (offen) {
            z.klickbar(x, y, b, h, this::umschalten); // daneben getippt
        }
        int schalter = app.chat ? 6 * ZEILE + 4 : 0;
        boolean breit = app.chat && KOPF_CHAT + schalter > h - 10;
        int hoehe = !app.chat ? HOEHE : breit ? schalter + 10 : KOPF_CHAT + schalter;
        int spalte = Math.min(breit ? b / 2 : b, BREITE);
        int bb = breit ? 2 * spalte : spalte;
        int bx = x + (b - bb) / 2;
        int by = y + h - Math.round(hoehe * t);
        z.schere(z.x, z.y, z.x + z.b, y + h + unten);
        z.rund(bx, by, bb, hoehe + unten + 12, 10, BLATT);
        if (offen) {
            z.klickbar(bx, by, bb, hoehe, () -> { });
        }
        z.rund(bx + bb / 2f - 10, by + 3, 20, 2, 1, 0x60FFFFFF);

        String[] namen = {"Zurück", "Neu laden|Laden", "Start", app.gedreht() ? "Hochkant|Drehen" : "Drehen"};
        Runnable[] was = {app::zurueck, app::neuLaden, app::startseite, app::drehen};
        int w = spalte / 4;
        for (int i = 0; i < 4; i++) {
            int cx = bx + w * i + w / 2;
            Runnable aktion = was[i];
            boolean ueber = m != null && m[0] >= cx - w / 2.0 && m[0] < cx + w / 2.0 && m[1] >= by + 8 && m[1] < by + 38;
            z.kreis(cx, by + 19, 9, ueber ? 0xFF4A4A52 : KNOPF);
            symbol(z, i, cx, by + 19);
            Bausteine.kleinMitte(z, cx, by + 31, w - 2, 0.62f, 0xFFC7C7CC, namen[i].split("\\|"));
            z.klickbar(cx - w / 2, by + 8, w, 30, () -> {
                umschalten();
                aktion.run();
            });
        }

        int zy = by + 46;
        lautstaerke(z, bx + 10, zy, spalte - 20, m);
        zy += 19;
        WebAppDaten d = WebAppDaten.get();
        if (app.chat) {
            ausrichtung(z, bx + 10, zy + 2, spalte - 20, m);
            int sx = breit ? bx + spalte + 6 : bx + 10;
            int sy = breit ? by + 10 : by + KOPF_CHAT;
            int sb = spalte - (breit ? 16 : 20);
            schalter(z, "mitteilungen", "Mitteilungen", sx, sy, sb, d.mitteilungen, () -> d.mitteilungen = !d.mitteilungen);
            schalter(z, "hintergrund", "Bleibt verbunden|Verbunden", sx, sy + ZEILE, sb, d.hintergrund, () -> d.hintergrund = !d.hintergrund);
            schalter(z, "mikrofon", "Mikrofon erlauben|Mikrofon", sx, sy + 2 * ZEILE, sb, Boolean.TRUE.equals(d.mikrofon),
                    () -> d.mikrofon = !Boolean.TRUE.equals(d.mikrofon));
            schalter(z, "klein", "Stream als Mini-Fenster|Mini-Fenster", sx, sy + 3 * ZEILE, sb, d.klein, () -> d.klein = !d.klein);
            schalter(z, "leiser-chat", "Minecraft leiser bei Streams|Minecraft leiser|Leiser", sx, sy + 4 * ZEILE, sb, d.leiserChat,
                    () -> d.leiserChat = !d.leiserChat);
            schalter(z, "pc", "PC-Ansicht", sx, sy + 5 * ZEILE, sb, app.pc(), app::pcUmschalten);
            z.schereAus();
            return;
        }
        schalter(z, "leiser", "Minecraft leiser", bx + 10, zy, bb - 20, d.leiser, () -> d.leiser = !d.leiser);
        schalter(z, "klein", "Kleines Fenster|Mini-Fenster", bx + 10, zy + 19, bb - 20, d.klein, () -> d.klein = !d.klein);
        schalter(z, "pc", "PC-Ansicht", bx + 10, zy + 38, bb - 20, app.pc(), app::pcUmschalten);
        z.schereAus();
    }

    /** „Hochkant · Auto · Quer“: wie das Handy liegt, auch im Vollbild von Streams. */
    private void ausrichtung(Zeichner z, int x, int y, int b, double[] m) {
        String[] namen = {"Hochkant|Hoch", "Auto", "Quer"};
        WebAppDaten.Ausrichtung[] werte = {WebAppDaten.Ausrichtung.HOCHKANT, WebAppDaten.Ausrichtung.AUTO, WebAppDaten.Ausrichtung.QUER};
        int w = b / 3;
        z.rund(x, y, 3 * w, 16, 6, 0xFF2A2A30);
        for (int i = 0; i < 3; i++) {
            WebAppDaten.Ausrichtung a = werte[i];
            int kx = x + i * w;
            boolean an = app.ausrichtung() == a;
            boolean ueber = m != null && m[0] >= kx && m[0] < kx + w && m[1] >= y && m[1] < y + 16;
            if (an || ueber) {
                z.rund(kx + 1, y + 1, w - 2, 14, 5, an ? 0xFF55555F : 0xFF36363C);
            }
            Bausteine.kleinMitte(z, kx + w / 2, y + 5, w - 4, 0.8f, an ? Farben.WEISS : 0xFFC7C7CC, namen[i].split("\\|"));
            z.klickbar(kx, y, w, 16, () -> app.ausrichtung(a));
        }
    }

    private void schalter(Zeichner z, String id, String text, int x, int y, int b, boolean an, Runnable um) {
        z.text(Bausteine.passend(z, b - 28, text.split("\\|")), x, y + 3, Farben.WEISS);
        Bausteine.schalter(z, "webapp-" + id, x + b - 22, y, an, true, () -> {
            um.run();
            WebAppDaten.speichern();
        });
    }

    private void lautstaerke(Zeichner z, int x, int y, int b, double[] m) {
        WebAppDaten d = WebAppDaten.get();
        // Lautsprecher
        z.rund(x, y + 4, 3, 5, 0.5f, Farben.WEISS);
        for (int i = 0; i < 4; i++) {
            z.rund(x + 3 + i, y + 4 - i * 0.8f, 1, 5 + i * 1.6f, 0, Farben.WEISS);
        }
        if (d.laut <= 0) {
            z.text("×", x + 9, y + 3, 0xFFFF453A);
        } else {
            z.rund(x + 9, y + 4.5f, 1, 4, 0.5f, 0xC0FFFFFF);
            if (d.laut > 0.5f) {
                z.rund(x + 11, y + 3, 1, 7, 0.5f, 0x90FFFFFF);
            }
        }
        int sx = x + 18;
        int sb = b - 18;
        if (zieht) {
            if (m == null || !MausTaste.links()) {
                zieht = false;
                WebAppDaten.speichern();
            } else {
                setzen((float) ((m[0] - sx) / sb));
            }
        }
        z.rund(sx, y + 5, sb, 3, 1.5f, 0xFF4A4A52);
        z.rund(sx, y + 5, Math.max(3, sb * d.laut), 3, 1.5f, app.farbe);
        z.kreis(sx + sb * d.laut, y + 6.5f, 4, Farben.WEISS);
        z.klickbar(sx - 5, y, sb + 10, 13, () -> {
            zieht = true;
            setzen((KlickOrt.x() - sx) / sb);
        });
    }

    private void setzen(float v) {
        float neu = Math.max(0, Math.min(1, v));
        if (neu < 0.03f) {
            neu = 0;
        }
        if (neu != WebAppDaten.get().laut) {
            WebAppDaten.get().laut = neu;
            WebApps.alle().forEach(a -> a.laut(WebAppDaten.get().laut));
        }
    }

    private static void symbol(Zeichner z, int nr, int cx, int cy) {
        int f = Farben.WEISS;
        switch (nr) {
            case 0 -> { // Pfeil nach links
                z.rund(cx - 4, cy - 0.7f, 8, 1.4f, 0.7f, f);
                for (int i = 0; i < 4; i++) {
                    z.rund(cx - 4 + i, cy - 0.7f - i, 1.4f, 1.4f, 0, f);
                    z.rund(cx - 4 + i, cy - 0.7f + i, 1.4f, 1.4f, 0, f);
                }
            }
            case 1 -> { // Kreispfeil
                for (int i = 0; i < 26; i++) {
                    double w = Math.toRadians(-50 + i * 11.6);
                    z.kreis(cx + (float) Math.cos(w) * 4, cy + (float) Math.sin(w) * 4, 0.8f, f);
                }
                for (int i = 0; i < 4; i++) {
                    z.rund(cx + 1 + i * 0.6f, cy - 5.5f + i, 4 - i, 1.1f, 0, f);
                }
            }
            case 2 -> { // Haus
                for (int i = 0; i < 5; i++) {
                    z.rund(cx - 1 - i, cy - 5 + i, 2 + 2 * i, 1.1f, 0, f);
                }
                z.rund(cx - 3.5f, cy, 7, 4.5f, 0, f);
                z.rund(cx - 1, cy + 1.5f, 2, 3, 0, KNOPF);
            }
            default -> { // liegendes Handy mit Pfeil
                liegend(z, cx, cy, f);
            }
        }
    }

    /** Symbol „Drehen“: liegendes Handy mit Pfeil. */
    static void liegend(Zeichner z, float cx, float cy, int f) {
        z.rund(cx - 5.5f, cy - 1.5f, 11, 6, 1.5f, f);
        z.rund(cx - 4, cy - 0.5f, 8, 4, 0.5f, KNOPF);
        z.rund(cx - 3, cy - 5, 5, 1.1f, 0, f);
        for (int i = 0; i < 3; i++) {
            z.rund(cx + 2 + i * 0.9f, cy - 6.5f + i * 0.75f, 1, 4 - i * 1.5f, 0, f);
        }
    }
}
