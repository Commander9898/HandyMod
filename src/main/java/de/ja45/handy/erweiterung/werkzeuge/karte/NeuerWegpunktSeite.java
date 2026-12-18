package de.ja45.handy.erweiterung.werkzeuge.karte;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.glfw.GLFW;

/** Aktuelle Position als Wegpunkt speichern: Name und Farbe wählen. */
public final class NeuerWegpunktSeite implements Seite {
    private final Eingabe name = new Eingabe(24, "Name");
    private int farbe;
    private String fehler;

    public NeuerWegpunktSeite() {
        name.setzen(Karte.neuerName());
        name.fokus(true);
        farbe = Karte.wegpunkte().size() % Navigation.FARBEN.length;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y = Bausteine.seite(z, "Neuer Wegpunkt");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        y = Bausteine.abschnitt(z, "Name", y);
        name.zeichnen(z, x, y, b, 18);
        z.klickbar(x, y, b, 18, () -> name.fokus(true));
        y += 26;

        y = Bausteine.abschnitt(z, "Farbe", y);
        int n = Navigation.FARBEN.length;
        float abstand = (b - 16) / (float) (n - 1);
        for (int i = 0; i < n; i++) {
            float cx = x + 8 + i * abstand;
            if (i == farbe) {
                z.kreis(cx, y + 9, 8.5f, Farben.WEISS);
            }
            z.kreis(cx, y + 9, 7f, Navigation.FARBEN[i]);
            final int f = i;
            z.klickbar((int) (cx - 8), y, 16, 18, () -> farbe = f);
        }
        y += 26;

        y = Bausteine.abschnitt(z, "Position", y);
        Bausteine.karte(z, x, y, b, 30);
        z.text(p.getBlockX() + " / " + p.getBlockY() + " / " + p.getBlockZ(), x + 8, y + 6, Farben.TEXT);
        z.text(Navigation.dimensionName(Karte.dimension()), x + 8, y + 17, Farben.TEXT_GRAU);
        y += 38;

        Bausteine.karte(z, x, y, b, 18, Farben.BLAU);
        z.textMitte("Speichern", x + b / 2, y + 5, Farben.WEISS);
        z.klickbar(x, y, b, 18, this::speichern);
        y += 24;
        if (fehler != null) {
            Bausteine.absatz(z, fehler, x + 4, y, b - 8, Farben.ROT);
        }
    }

    private void speichern() {
        LocalPlayer p = Minecraft.getInstance().player;
        String n = name.text().trim();
        if (n.isEmpty()) {
            fehler = "Bitte einen Namen eingeben.";
            return;
        }
        if (!Karte.nameFrei(n)) {
            fehler = "Diesen Namen gibt es schon.";
            return;
        }
        if (p != null) {
            Karte.hinzufuegen(n, p.getBlockX(), p.getBlockY(), p.getBlockZ(), farbe);
            HandyIntegration.zurueck();
        }
    }

    /** Für Tests. */
    public void testSpeichern(String n) {
        name.setzen(n);
        speichern();
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            speichern();
            return true;
        }
        return name.fokus() && name.taste(taste, mods);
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
