package de.ja45.handy.erweiterung.werkzeuge.zaehler;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Zähler: nummerierte Zellen untereinander, jede mit Namen, Zahl und Minus/Plus.
 * Name antippen = umbenennen (dort auch auf 0 setzen und löschen). Mit gedrückter Umschalttaste zählen
 * Minus/Plus in Zehnerschritten.
 */
public final class ZaehlerSeite implements Seite {
    private static final int ORANGE = 0xFFFF9F0A;
    private final Rollbereich rolle = new Rollbereich();
    private final Eingabe name = new Eingabe(24, "Name");
    private Zaehler.Zelle bearbeitet;
    private boolean loeschenFrage;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Zähler");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        Bausteine.karte(z, x, y0, b, 18, Farben.BLAU);
        z.textMitte("+ Neue Zelle", x + b / 2, y0 + 5, Farben.WEISS);
        z.klickbar(x, y0, b, 18, this::neueZelle);
        int y = rolle.beginnen(z, y0 + 24);
        if (Zaehler.zellen().isEmpty()) {
            y = Bausteine.absatz(z, "Tippe auf „+ Neue Zelle“. Jede Zelle hat eine Nummer, einen Namen und eine Zahl, "
                    + "die du mit + und − änderst. Namen antippen zum Umbenennen.", x + 4, y + 4, b - 8, Farben.TEXT_GRAU);
        }
        int nr = 1;
        for (Zaehler.Zelle c : Zaehler.zellen()) {
            int h = c == bearbeitet ? 46 : 24;
            if (rolle.sichtbar(y, h)) {
                zelle(z, c, nr, x, y, b);
            }
            y += h + 3;
            nr++;
        }
        if (!Zaehler.zellen().isEmpty()) {
            y += 4;
            z.textRechts("Gesamt: " + Zaehler.summe(), x + b - 4, y, Farben.TEXT_GRAU);
            y += 12;
        }
        rolle.beenden(z, y);
    }

    private void zelle(Zeichner z, Zaehler.Zelle c, int nr, int x, int y, int b) {
        boolean offen = c == bearbeitet;
        Bausteine.karte(z, x, y, b, offen ? 46 : 24);
        // Nummer
        String n = String.valueOf(nr);
        int nb = Math.max(14, z.font.width(n) + 6);
        z.rund(x + 4, y + 5, nb, 14, 7f, ORANGE);
        z.textMitte(n, x + 4 + nb / 2, y + 8, Farben.WEISS);
        // Knöpfe rechts: − Zahl +
        int knopf = 18;
        int plusX = x + b - 4 - knopf;
        String wert = String.valueOf(c.wert);
        int wb = Math.max(22, z.font.width(wert) + 6);
        int wertX = plusX - 3 - wb;
        int minusX = wertX - 3 - knopf;
        rundKnopf(z, minusX, y + 3, knopf, "−", c.wert > 0, () -> Zaehler.aendern(c, -schritt()));
        z.textMitte(wert, wertX + wb / 2, y + 8, Farben.TEXT);
        rundKnopf(z, plusX, y + 3, knopf, "+", true, () -> Zaehler.aendern(c, schritt()));
        // Name
        int nameX = x + 4 + nb + 6;
        int nameB = minusX - 4 - nameX;
        if (offen) {
            z.text(z.gekuerzt(c.name, nameB), nameX, y + 8, Farben.TEXT_GRAU);
            name.zeichnen(z, x + 4, y + 26, b - 8 - 2 * 46, 16);
            rolle.klickbar(z, x + 4, y + 26, b - 8 - 2 * 46, 16, () -> name.fokus(true));
            int bx = x + b - 4 - 2 * 44;
            Bausteine.karte(z, bx, y + 26, 42, 16, Farben.FLAECHE_HELL);
            z.textMitte("auf 0", bx + 21, y + 30, Farben.TEXT);
            rolle.klickbar(z, bx, y + 26, 42, 16, () -> {
                c.wert = 0;
                Zaehler.speichern();
            });
            Bausteine.karte(z, bx + 44, y + 26, 42, 16, loeschenFrage ? Farben.ROT : Farben.FLAECHE_HELL);
            z.textMitte(loeschenFrage ? "sicher?" : "Löschen", bx + 65, y + 30, loeschenFrage ? Farben.WEISS : Farben.ROT);
            rolle.klickbar(z, bx + 44, y + 26, 42, 16, () -> {
                if (loeschenFrage) {
                    Zaehler.entfernen(c);
                    schliessen();
                } else {
                    loeschenFrage = true;
                }
            });
        } else {
            z.text(z.gekuerzt(c.name, nameB), nameX, y + 8, Farben.TEXT);
        }
        rolle.klickbar(z, nameX - 2, y, nameB + 2, 24, () -> {
            if (offen) {
                umbenennenFertig();
            } else {
                oeffnen(c);
            }
        });
    }

    private void rundKnopf(Zeichner z, int x, int y, int g, String zeichen, boolean an, Runnable aktion) {
        boolean ueber = an && rolle.ueber(z, x, y, g, g);
        z.kreis(x + g / 2f, y + g / 2f, g / 2f, !an ? Farben.FLAECHE_HELL : ueber ? 0xFF409CFF : Farben.BLAU);
        z.textMitte(zeichen, x + g / 2, y + g / 2 - 4, an ? Farben.WEISS : Farben.TEXT_GRAU);
        if (an) {
            rolle.klickbar(z, x, y, g, g, aktion);
        }
    }

    private static int schritt() {
        long f = Minecraft.getInstance().getWindow().handle();
        boolean shift = GLFW.glfwGetKey(f, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(f, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        return shift ? 10 : 1;
    }

    private void neueZelle() {
        umbenennenFertig();
        Zaehler.neu();
        rolle.nachUnten();
    }

    private void oeffnen(Zaehler.Zelle c) {
        umbenennenFertig();
        bearbeitet = c;
        loeschenFrage = false;
        name.setzen(c.name);
        name.fokus(true);
    }

    private void umbenennenFertig() {
        if (bearbeitet != null) {
            Zaehler.umbenennen(bearbeitet, name.text());
        }
        schliessen();
    }

    private void schliessen() {
        bearbeitet = null;
        loeschenFrage = false;
        name.fokus(false);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (!name.fokus()) {
            return false;
        }
        if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            umbenennenFertig();
            return true;
        }
        if (taste == GLFW.GLFW_KEY_ESCAPE) {
            schliessen();
            return true;
        }
        return name.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return name.fokus() && name.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return name.fokus();
    }

    @Override
    public void fokusLoesen() {
        name.fokus(false);
    }

    /** Für Tests. */
    public void testUmbenennen(Zaehler.Zelle c, String neu) {
        oeffnen(c);
        name.setzen(neu);
        umbenennenFertig();
    }
}
