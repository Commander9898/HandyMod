package de.ja45.handy.erweiterung.visuals.ui;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.visuals.Einstellung;
import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Bausteine im Stil der iPhone-Einstellungen: gruppierte Zeilen, Schalter, Regler, Auswahl, Farbpalette. */
public final class Zeilen {
    public static final int H = 22;

    /** Farbpalette für Farbeinstellungen (zusätzlich zu „Thema 1/2“). */
    public static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFFF453A, 0xFFFF9F0A, 0xFFFFD60A, 0xFF30D158, 0xFF64D2FF,
            0xFF0A84FF, 0xFF5E5CE6, 0xFFBF5AF2, 0xFFFF375F, 0xFFAC8E68, 0xFF8E8E93,
            0xFF00FFC6, 0xFFFF00E5, 0xFF7CFF00, 0xFF000000};

    private static String zieht;
    private static DoubleConsumer ziehAktion;
    private static int ziehX;
    private static int ziehB;

    private Zeilen() {
    }

    /** Hintergrund einer Gruppe (abgerundete Karte). */
    public static void gruppe(Zeichner z, int x, int y, int b, int zeilen) {
        Bausteine.karte(z, x, y, b, zeilen * H);
        for (int i = 1; i < zeilen; i++) {
            Bausteine.linie(z, x + 30, y + i * H, b - 30);
        }
    }

    /** Farbiges, abgerundetes Symbol links in einer Zeile. */
    public static void symbol(Zeichner z, int x, int y, int farbe, String zeichen) {
        z.rund(x + 5, y + 4, 14, 14, 4f, farbe);
        z.textMitte(zeichen, x + 12, y + 7, Farben.WEISS);
    }

    /** Zeile mit Text, rechtem Wert und Pfeil. */
    public static void link(Zeichner z, Rollbereich r, int x, int y, int b, int farbe, String zeichen, String text, String wert,
            Runnable aktion) {
        boolean ueber = r.ueber(z, x, y, b, H);
        if (ueber) {
            z.rund(x, y, b, H, 7f, Farben.mitAlpha(Farben.WEISS, 0x10));
        }
        symbol(z, x, y, farbe, zeichen);
        int wb = wert == null ? 0 : Math.min(b / 3, z.font.width(wert));
        z.text(z.gekuerzt(text, b - 30 - wb - 18), x + 26, y + 7, Farben.TEXT);
        if (wert != null) {
            z.textRechts(z.gekuerzt(wert, b / 3), x + b - 14, y + 7, Farben.TEXT_GRAU);
        }
        Bausteine.pfeil(z, x + b - 5, y + 7);
        r.klickbar(z, x, y, b, H, aktion);
    }

    /** Zeile mit Text und Schalter. Der Text kann (getrennt vom Schalter) eine eigene Aktion haben. */
    public static void schalter(Zeichner z, Rollbereich r, int x, int y, int b, String schluessel, String text, boolean an,
            Runnable umschalten, Runnable textAktion, int einzug) {
        if (textAktion != null) {
            if (r.ueber(z, x, y, b - 34, H)) {
                z.rund(x, y, b - 34, H, 7f, Farben.mitAlpha(Farben.WEISS, 0x10));
            }
            r.klickbar(z, x, y, b - 34, H, textAktion);
        }
        z.text(z.gekuerzt(text, b - einzug - 36 - (textAktion != null ? 8 : 0)), x + einzug, y + 7, Farben.TEXT);
        if (textAktion != null) {
            z.textRechts("›", x + b - 32, y + 7, Farben.TEXT_GRAU);
        }
        Bausteine.schalter(z, schluessel, x + b - 28, y + 4, an, r.sichtbar(y, H), null);
        r.klickbar(z, x + b - 32, y, 32, H, umschalten);
    }

    /** Regler: Name + Wert oben, ziehbare Leiste darunter (Höhe 2 Zeilen). */
    public static void regler(Zeichner z, Rollbereich r, int x, int y, int b, String schluessel, String name, double wert,
            double min, double max, String text, DoubleConsumer setzen) {
        z.text(z.gekuerzt(name, b - 60), x + 8, y + 6, Farben.TEXT);
        z.textRechts(text, x + b - 8, y + 6, Farben.TEXT_GRAU);
        int lx = x + 10;
        int lb = b - 20;
        int ly = y + 26;
        float t = (float) ((wert - min) / (max - min));
        t = Math.max(0, Math.min(1, t));
        z.rund(lx, ly, lb, 4, 2f, Farben.FLAECHE_HELL);
        z.rund(lx, ly, Math.max(4, lb * t), 4, 2f, Farben.BLAU);
        float kx = lx + lb * t;
        boolean aktiv = schluessel.equals(zieht);
        z.kreis(kx, ly + 2, aktiv ? 6.5f : 5.5f, 0xFF000000 | 0x202020);
        z.kreis(kx, ly + 2, aktiv ? 6f : 5f, Farben.WEISS);
        r.klickbar(z, x, y + 16, b, 20, () -> {
            zieht = schluessel;
            ziehAktion = setzen;
            ziehX = lx;
            ziehB = lb;
            ziehen(z.mausX, true);
        });
        if (aktiv) {
            ziehen(z.mausX, false);
        }
    }

    private static void ziehen(int mausX, boolean sofort) {
        long f = Minecraft.getInstance().getWindow().handle();
        boolean gedrueckt = GLFW.glfwGetMouseButton(f, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (!gedrueckt && !sofort) {
            zieht = null;
            ziehAktion = null;
            return;
        }
        if (ziehAktion != null) {
            ziehAktion.accept(Math.max(0, Math.min(1, (mausX - ziehX) / (double) Math.max(1, ziehB))));
        }
    }

    /** Für Tests und Tastaturbedienung: ein Ziehvorgang endet. */
    public static void ziehenBeenden() {
        zieht = null;
        ziehAktion = null;
    }

    /** Auswahl: Name links, „‹ Option ›“ rechts. */
    public static void auswahl(Zeichner z, Rollbereich r, int x, int y, int b, String name, int index, java.util.List<String> optionen,
            java.util.function.IntConsumer setzen) {
        String o = optionen.get(index);
        int ob = Math.min(b / 2, z.font.width(o) + 30);
        z.text(z.gekuerzt(name, b - ob - 12), x + 8, y + 7, Farben.TEXT);
        int ox = x + b - 4 - ob;
        z.rund(ox, y + 3, ob, 16, 8f, Farben.FLAECHE_HELL);
        z.textMitte("‹", ox + 7, y + 7, Farben.BLAU);
        z.textMitte("›", ox + ob - 7, y + 7, Farben.BLAU);
        z.textMitte(z.gekuerzt(o, ob - 26), ox + ob / 2, y + 7, Farben.TEXT);
        int n = optionen.size();
        r.klickbar(z, ox, y, ob / 2, H, () -> setzen.accept((index - 1 + n) % n));
        r.klickbar(z, ox + ob / 2, y, ob - ob / 2, H, () -> setzen.accept((index + 1) % n));
    }

    /** Farbzeile: Name + Farbfeld; aufgeklappt mit Palette. Liefert die belegte Höhe. */
    public static int farbe(Zeichner z, Rollbereich r, int x, int y, int b, String name, int wert, boolean offen, Runnable aufklappen,
            java.util.function.IntConsumer setzen, boolean themaErlaubt) {
        z.text(z.gekuerzt(name, b - 50), x + 8, y + 7, Farben.TEXT);
        int anzeige = wert == Visuals.FARBE_THEMA ? Visuals.thema(0) : wert == Visuals.FARBE_THEMA2 ? Visuals.thema(0.5f) : wert;
        String hinweis = wert == Visuals.FARBE_THEMA ? "Thema 1" : wert == Visuals.FARBE_THEMA2 ? "Thema 2" : "";
        z.textRechts(hinweis, x + b - 30, y + 7, Farben.TEXT_GRAU);
        z.rund(x + b - 25, y + 4, 18, 14, 4f, Farben.LINIE);
        z.rund(x + b - 24, y + 5, 16, 12, 3f, anzeige);
        r.klickbar(z, x, y, b, H, aufklappen);
        if (!offen) {
            return H;
        }
        int g = 14;
        int abstand = 4;
        int proZeile = Math.max(4, (b - 12 + abstand) / (g + abstand));
        int yy = y + H;
        int i = 0;
        int anzahl = PALETTE.length + (themaErlaubt ? 2 : 0);
        for (int k = 0; k < anzahl; k++) {
            int c;
            int wahl;
            if (themaErlaubt && k < 2) {
                wahl = k == 0 ? Visuals.FARBE_THEMA : Visuals.FARBE_THEMA2;
                c = k == 0 ? Visuals.thema(0) : Visuals.thema(0.5f);
            } else {
                wahl = PALETTE[k - (themaErlaubt ? 2 : 0)];
                c = wahl;
            }
            int px = x + 6 + (i % proZeile) * (g + abstand);
            int py = yy + (i / proZeile) * (g + abstand);
            if (wahl == wert) {
                z.kreis(px + g / 2f, py + g / 2f, g / 2f + 1.5f, Farben.WEISS);
            }
            z.kreis(px + g / 2f, py + g / 2f, g / 2f, c);
            if (themaErlaubt && k < 2) {
                z.textMitte(k == 0 ? "1" : "2", px + g / 2, py + 3, 0xFF000000);
            }
            r.klickbar(z, px, py, g, g, () -> setzen.accept(wahl));
            i++;
        }
        int zeilen = (anzahl + proZeile - 1) / proZeile;
        return H + zeilen * (g + abstand) + 4;
    }

    /** Text für einen Reglerwert. */
    public static String wertText(Einstellung e, double v) {
        String s;
        if (e.schritt >= 1) {
            s = String.valueOf(Math.round(v));
        } else if (e.schritt >= 0.1 - 1e-9 && Math.abs(e.schritt * 10 - Math.round(e.schritt * 10)) < 1e-9) {
            s = String.format(Locale.GERMAN, "%.1f", v);
        } else {
            s = String.format(Locale.GERMAN, "%.2f", v);
        }
        if (e.id.equals("stunde")) {
            int h = (int) v;
            int m = (int) Math.round((v - h) * 60);
            return String.format(Locale.GERMAN, "%02d:%02d Uhr", h, m);
        }
        return s + e.einheit;
    }

    /** Höhe einer Einstellung in der Modulseite. */
    public static int hoehe(Einstellung e) {
        return e.art == Einstellung.Art.REGLER ? 38 : H;
    }

    public static double aufRaster(Einstellung e, double t) {
        return e.min + t * (e.max - e.min);
    }

    /** Hilfsfunktion: Einstellung eines Moduls zeichnen. Liefert die Höhe. */
    public static int einstellung(Zeichner z, Rollbereich r, int x, int y, int b, Modul m, Einstellung e, boolean farbeOffen,
            Runnable farbeUmschalten) {
        Object v = Visuals.wert(m, e.id);
        switch (e.art) {
            case SCHALTER -> {
                boolean an = Boolean.TRUE.equals(v);
                schalter(z, r, x, y, b, m.id + "." + e.id, e.name, an, () -> {
                    Visuals.setzen(m, e.id, !an);
                    Visuals.speichern();
                }, null, 8);
                return H;
            }
            case REGLER -> {
                double d = ((Number) v).doubleValue();
                regler(z, r, x, y, b, m.id + "." + e.id, e.name, d, e.min, e.max, wertText(e, d),
                        t -> Visuals.setzen(m, e.id, aufRaster(e, t)));
                return 38;
            }
            case AUSWAHL -> {
                auswahl(z, r, x, y, b, e.name, ((Number) v).intValue(), e.optionen, i -> {
                    Visuals.setzen(m, e.id, i);
                    Visuals.speichern();
                });
                return H;
            }
            default -> {
                return farbe(z, r, x, y, b, e.name, ((Number) v).intValue(), farbeOffen, farbeUmschalten, c -> {
                    Visuals.setzen(m, e.id, c);
                    Visuals.speichern();
                }, true);
            }
        }
    }
}
