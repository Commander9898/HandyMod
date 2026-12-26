package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.messenger.Bilder;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.renderer.RenderPipelines;

/** Eine Rückfrage über der Seite, wie am echten Handy: „… möchte auf dein Mikrofon zugreifen“. Ohne Wahl gilt sie als abgelehnt. */
final class WebAppFrage {
    /** @param haupt der naheliegende Knopf, in der Farbe der App */
    record Knopf(String text, boolean haupt, Runnable aktion) {
    }

    private static final int BREITE = 156;
    private static final int KNOPF_H = 18;

    private final String titel;
    private final String text;
    private final List<Knopf> knoepfe;
    private final Runnable sonst;
    /** Statt der Knöpfe: Bilder zum Aussuchen. */
    private final List<Path> bilder;
    private final java.util.function.Consumer<Path> bild;
    private final Rollbereich rolle = new Rollbereich();
    private final long seit = System.currentTimeMillis();
    private boolean beantwortet;
    private final float[][] orte = new float[4][];

    /** @param sonst was passiert, wenn niemand einen Knopf drückt (daneben getippt, zurück, Seite weg) */
    WebAppFrage(String titel, String text, List<Knopf> knoepfe, Runnable sonst) {
        this(titel, text, knoepfe, sonst, null, null);
    }

    /** Bilder aus der Galerie. */
    static WebAppFrage bilder(List<Path> bilder, java.util.function.Consumer<Path> bild, Runnable sonst) {
        return new WebAppFrage("Bild auswählen", "", List.of(), sonst, bilder, bild);
    }

    private WebAppFrage(String titel, String text, List<Knopf> knoepfe, Runnable sonst, List<Path> bilder, java.util.function.Consumer<Path> bild) {
        this.titel = titel;
        this.text = text;
        this.knoepfe = knoepfe;
        this.sonst = sonst;
        this.bilder = bilder;
        this.bild = bild;
    }

    void abbrechen() {
        if (!beantwortet) {
            beantwortet = true;
            sonst.run();
        }
    }

    private void waehlen(WebApp app, Runnable aktion) {
        if (!beantwortet) {
            beantwortet = true;
            if (app.frage() == this) {
                app.frage(null);
            }
            aktion.run(); // kann gleich die nächste Frage stellen
        }
    }

    boolean rad(double delta) {
        return bilder != null && rolle.rad(delta);
    }

    /** Zeichnet die Frage über den Bereich der Seite. */
    void zeichnen(Zeichner z, WebApp app, int x, int y, int b, int h) {
        float t = Bausteine.einblenden(seit, 140);
        z.g.nextStratum();
        z.rechteck(x, y, b, h, Math.round(0x99 * t) << 24);
        z.klickbar(x, y, b, h, () -> { }); // nichts dahinter anfassen
        if (bilder != null) {
            galerie(z, app, x, y, b, h);
            return;
        }
        int kb = Math.min(b - 12, BREITE);
        int kx = x + (b - kb) / 2;
        var zeilen = z.umbrechen(text, kb - 20);
        boolean nebeneinander = knoepfe.size() == 2 && knoepfe.stream().allMatch(k -> z.font.width(k.text()) < (kb - 22) / 2 - 6);
        int kh = 12 + 12 + zeilen.size() * 10 + 6 + (nebeneinander ? 1 : knoepfe.size()) * (KNOPF_H + 4) + 4;
        int ky = y + (h - kh) / 2;
        z.rund(kx, ky, kb, kh, 10, 0xFF2C2C31);
        int ty = ky + 10;
        z.textMitte(z.gekuerzt(titel, kb - 12), x + b / 2, ty, Farben.WEISS);
        ty += 14;
        for (var zeile : zeilen) {
            z.zeile(zeile, x + b / 2 - z.font.width(zeile) / 2, ty, 0xFFC7C7CC);
            ty += 10;
        }
        ty += 6;
        int breite = nebeneinander ? (kb - 20 - 4) / 2 : kb - 20;
        for (int i = 0; i < knoepfe.size(); i++) {
            Knopf k = knoepfe.get(i);
            int bx = kx + 10 + (nebeneinander ? i * (breite + 4) : 0);
            int by = ty + (nebeneinander ? 0 : i * (KNOPF_H + 4));
            orte[i] = new float[] {bx + breite / 2f, by + KNOPF_H / 2f};
            z.knopf(bx, by, breite, KNOPF_H, z.gekuerzt(k.text(), breite - 6), k.haupt() ? dunkler(app.farbe) : 0xFF48484F, () -> waehlen(app, k.aktion()));
        }
    }

    /** Weiße Schrift braucht einen dunkleren Knopf als die helle App-Farbe. */
    private static int dunkler(int f) {
        return 0xFF000000 | (f >> 16 & 255) * 3 / 4 << 16 | (f >> 8 & 255) * 3 / 4 << 8 | (f & 255) * 7 / 8;
    }

    private void galerie(Zeichner z, WebApp app, int x, int y, int b, int h) {
        z.rechteck(x, y, b, h, 0xFF1C1C1F);
        z.textMitte(titel, x + b / 2, y + 7, Farben.WEISS);
        z.text("✕", x + b - 14, y + 7, 0xFFC7C7CC);
        z.klickbar(x + b - 22, y, 22, 20, () -> waehlen(app, sonst));
        int spalten = Math.max(3, b / 56);
        int luecke = 2;
        int g = (b - 8 - (spalten - 1) * luecke) / spalten;
        int gh = Math.round(g * 0.75f);
        // der Rollbereich nimmt seine Breite aus dem Zeichner
        Zeichner f = new Zeichner(z.g, x, y, b, h, z.mausX, z.mausY, z.faktor, z.ziele());
        int oben = rolle.beginnen(f, y + 20, y + h);
        for (int i = 0; i < bilder.size(); i++) {
            Path p = bilder.get(i);
            int fx = x + 4 + i % spalten * (g + luecke);
            int fy = oben + i / spalten * (gh + luecke);
            if (rolle.sichtbar(fy, gh)) {
                Bilder.Textur t = WebAppDateien.vorschau(p);
                if (t != null) {
                    ausschnitt(f, t, fx, fy, g, gh);
                } else {
                    f.rechteck(fx, fy, g, gh, 0xFF2C2C2E);
                }
                rolle.klickbar(f, fx, fy, g, gh, () -> waehlen(app, () -> bild.accept(p)));
            }
        }
        rolle.beenden(f, oben + (bilder.size() + spalten - 1) / spalten * (gh + luecke));
    }

    /** Mittlerer Ausschnitt eines Bildes, der die Fläche genau füllt. */
    private static void ausschnitt(Zeichner z, Bilder.Textur t, int x, int y, int b, int h) {
        float s = Math.min(t.breite() / (float) b, t.hoehe() / (float) h);
        int qb = Math.round(b * s);
        int qh = Math.round(h * s);
        z.g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x, y, (t.breite() - qb) / 2f, (t.hoehe() - qh) / 2f, b, h, qb, qh, t.breite(), t.hoehe());
    }

    // für Tests
    String titel() {
        return titel;
    }

    List<Knopf> knoepfe() {
        return knoepfe;
    }

    /** Wo der Knopf zuletzt lag, in Handy-Einheiten. */
    float[] knopfMitte(int i) {
        return orte[i];
    }
}
