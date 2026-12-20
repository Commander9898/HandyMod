package de.ja45.handy.erweiterung.visuals.ui;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.visuals.Visuals;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;

/** Freunde: Messenger-Freunde automatisch plus eigene Liste. Freunde bekommen keine Treffer-/Kill-Effekte. */
public final class FreundeSeite implements Seite {
    private final Rollbereich rolle = new Rollbereich();
    private final Eingabe name = new Eingabe(16, "Spielername");

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Freunde");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        Visuals.Daten d = Visuals.daten();
        Zeilen.gruppe(z, x, y, b, 1);
        Zeilen.schalter(z, rolle, x, y, b, "vis.msgfreunde", "Messenger-Freunde übernehmen", d.messengerFreunde, () -> {
            d.messengerFreunde = !d.messengerFreunde;
            Visuals.speichern();
        }, null, 8);
        y += Zeilen.H + 8;

        y = Bausteine.abschnitt(z, "Hinzufügen", y);
        int kb = 46;
        name.zeichnen(z, x, y, b - kb - 4, 16);
        rolle.klickbar(z, x, y, b - kb - 4, 16, () -> name.fokus(true));
        Bausteine.karte(z, x + b - kb, y, kb, 16, Farben.BLAU);
        z.textMitte("Hinzu", x + b - kb / 2, y + 4, Farben.WEISS);
        rolle.klickbar(z, x + b - kb, y, kb, 16, this::hinzufuegen);
        y += 22;

        y = Bausteine.abschnitt(z, "Eigene Liste", y);
        List<String> eigene = new ArrayList<>(d.freunde);
        if (eigene.isEmpty()) {
            y = Bausteine.absatz(z, "Noch niemand eingetragen.", x + 4, y, b - 8, Farben.TEXT_GRAU) + 4;
        } else {
            Zeilen.gruppe(z, x, y, b, eigene.size());
            for (String n : eigene) {
                z.text(z.gekuerzt(n, b - 40), x + 8, y + 7, Farben.TEXT);
                z.textRechts("✕", x + b - 8, y + 7, Farben.ROT);
                rolle.klickbar(z, x + b - 24, y, 24, Zeilen.H, () -> Visuals.freundEntfernen(n));
                y += Zeilen.H;
            }
            y += 8;
        }
        if (d.messengerFreunde) {
            List<String> aus = new ArrayList<>(Visuals.freunde());
            aus.removeIf(n -> eigene.stream().anyMatch(e -> e.equalsIgnoreCase(n)));
            y = Bausteine.abschnitt(z, "Aus dem Messenger", y);
            if (aus.isEmpty()) {
                y = Bausteine.absatz(z, "Keine Messenger-Freunde.", x + 4, y, b - 8, Farben.TEXT_GRAU) + 4;
            } else {
                Zeilen.gruppe(z, x, y, b, aus.size());
                for (String n : aus) {
                    z.text(z.gekuerzt(n, b - 20), x + 8, y + 7, Farben.TEXT);
                    y += Zeilen.H;
                }
                y += 8;
            }
        }
        y = Bausteine.absatz(z, "Bei Freunden zeigt Visuals keine Treffer-, Kill- und Zielmarkierungen. Optional bekommen sie China Hat "
                + "und Trails, und sie stehen farbig in der Tab-Liste.", x + 4, y, b - 8, Farben.TEXT_GRAU);
        rolle.beenden(z, y + 4);
    }

    private void hinzufuegen() {
        Visuals.freundHinzufuegen(name.text());
        name.leeren();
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
            hinzufuegen();
            return true;
        }
        if (taste == GLFW.GLFW_KEY_ESCAPE) {
            name.fokus(false);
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
}
