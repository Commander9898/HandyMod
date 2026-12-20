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
import org.lwjgl.glfw.GLFW;

/** Profile (Config-Manager): aktuelle Einstellungen samt HUD-Plätzen speichern, laden, löschen. */
public final class ProfileSeite implements Seite {
    private final Rollbereich rolle = new Rollbereich();
    private final Eingabe name = new Eingabe(24, "Profilname");
    private String loeschen;
    private String geladen;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Profile");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        y = Bausteine.abschnitt(z, "Aktuelle Einstellungen speichern", y);
        int kb = 56;
        name.zeichnen(z, x, y, b - kb - 4, 16);
        rolle.klickbar(z, x, y, b - kb - 4, 16, () -> name.fokus(true));
        Bausteine.karte(z, x + b - kb, y, kb, 16, Farben.BLAU);
        z.textMitte("Speichern", x + b - kb / 2, y + 4, Farben.WEISS);
        rolle.klickbar(z, x + b - kb, y, kb, 16, this::speichern);
        y += 24;
        y = Bausteine.abschnitt(z, "Gespeichert", y);
        var namen = new ArrayList<>(Visuals.daten().profile.keySet());
        if (namen.isEmpty()) {
            y = Bausteine.absatz(z, "Noch keine Profile. Ein Profil merkt sich alle Module, Werte, Farben und HUD-Plätze.", x + 4, y,
                    b - 8, Farben.TEXT_GRAU);
        } else {
            Zeilen.gruppe(z, x, y, b, namen.size());
            for (String n : namen) {
                boolean frage = n.equals(loeschen);
                z.text(z.gekuerzt(n, b - 110), x + 8, y + 7, n.equals(geladen) ? Farben.GRUEN : Farben.TEXT);
                int lx = x + b - 104;
                Bausteine.pille(z, lx, y + 4, "Laden", Farben.BLAU, Farben.WEISS, null);
                rolle.klickbar(z, lx, y, 46, Zeilen.H, () -> {
                    Visuals.profilLaden(n);
                    geladen = n;
                    loeschen = null;
                });
                Bausteine.pille(z, lx + 50, y + 4, frage ? "Sicher?" : "Löschen", frage ? Farben.ROT : Farben.FLAECHE_HELL,
                        frage ? Farben.WEISS : Farben.ROT, null);
                rolle.klickbar(z, lx + 50, y, 54, Zeilen.H, () -> {
                    if (frage) {
                        Visuals.profilLoeschen(n);
                        loeschen = null;
                    } else {
                        loeschen = n;
                    }
                });
                y += Zeilen.H;
            }
        }
        rolle.beenden(z, y + 6);
    }

    private void speichern() {
        String n = name.text().strip();
        if (!n.isEmpty()) {
            Visuals.profilSpeichern(n);
            geladen = n;
            name.leeren();
            name.fokus(false);
        }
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
            speichern();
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
