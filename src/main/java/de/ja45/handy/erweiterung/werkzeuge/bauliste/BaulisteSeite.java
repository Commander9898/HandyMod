package de.ja45.handy.erweiterung.werkzeuge.bauliste;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.werkzeuge.rezepte.ItemZeichnen;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Übersicht aller Bauprojekte bzw. ein einzelnes Projekt mit Postenliste. */
public final class BaulisteSeite implements Seite {
    private static final int GRUEN = 0xFF30D158;
    private final Bauliste.Projekt projekt;
    private final Rollbereich rolle = new Rollbereich();
    private final Eingabe neu = new Eingabe(32, "Neues Projekt, z. B. Burg");
    private String loeschen;

    public BaulisteSeite() {
        this(null);
    }

    public BaulisteSeite(Bauliste.Projekt projekt) {
        this.projekt = projekt;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        if (projekt == null) {
            uebersicht(z);
        } else {
            projekt(z);
        }
    }

    private void uebersicht(Zeichner z) {
        int y0 = Bausteine.seite(z, "Bauliste");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        neu.zeichnen(z, x, y0, b - 24, 18);
        z.klickbar(x, y0, b - 24, 18, () -> neu.fokus(true));
        Bausteine.karte(z, x + b - 20, y0, 20, 18, Farben.BLAU);
        z.textMitte("+", x + b - 10, y0 + 5, Farben.WEISS);
        z.klickbar(x + b - 20, y0, 20, 18, this::anlegen);
        int y = rolle.beginnen(z, y0 + 22);
        if (Bauliste.projekte().isEmpty()) {
            y = Bausteine.absatz(z, "Lege ein Projekt an und trag ein, was du dafür brauchst. Was schon im Inventar ist, "
                    + "wird automatisch abgehakt.", x + 4, y + 4, b - 8, Farben.TEXT_GRAU);
        }
        for (Bauliste.Projekt p : Bauliste.projekte()) {
            int h = 34;
            if (rolle.sichtbar(y, h)) {
                Bausteine.karte(z, x, y, b, h);
                if (!p.posten.isEmpty()) {
                    ItemZeichnen.item(z, new ItemStack(Bauliste.item(p.posten.get(0))), x + 5, y + 9, 16);
                }
                z.text(z.gekuerzt(p.name, b - 70), x + 26, y + 6, Farben.TEXT);
                float f = Bauliste.fortschritt(p);
                int fertig = Math.round(f * p.posten.size());
                z.text(fertig + " von " + p.posten.size() + " erledigt", x + 26, y + 18, Farben.TEXT_GRAU);
                Bausteine.fortschritt(z, x + b - 44, y + 14, 36, 5, f, f >= 1f ? GRUEN : Farben.BLAU);
                rolle.klickbar(z, x, y, b, h, () -> HandyIntegration.oeffnen(new BaulisteSeite(p)));
            }
            y += h + 4;
        }
        rolle.beenden(z, y);
    }

    private void anlegen() {
        String n = neu.text().trim();
        if (n.isEmpty()) {
            neu.fokus(true);
            return;
        }
        Bauliste.Projekt p = Bauliste.neu(n);
        neu.leeren();
        neu.fokus(false);
        HandyIntegration.oeffnen(new BaulisteSeite(p));
    }

    private void projekt(Zeichner z) {
        int y0 = Bausteine.seite(z, projekt.name);
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        float f = Bauliste.fortschritt(projekt);
        Bausteine.fortschritt(z, x, y0, b, 5, f, f >= 1f ? GRUEN : Farben.BLAU);
        int y = rolle.beginnen(z, y0 + 9);
        Bausteine.karte(z, x, y, b, 18, Farben.BLAU);
        z.textMitte("+ Item hinzufügen", x + b / 2, y + 5, Farben.WEISS);
        rolle.klickbar(z, x, y, b, 18, () -> HandyIntegration.oeffnen(new ItemWahlSeite(true, (item, m) -> Bauliste.hinzufuegen(projekt, item, m))));
        y += 24;
        // Offene zuerst
        java.util.List<Bauliste.Posten> liste = new java.util.ArrayList<>(projekt.posten);
        liste.sort((a, c) -> Boolean.compare(Bauliste.erledigt(a), Bauliste.erledigt(c)));
        for (Bauliste.Posten p : liste) {
            int h = 30;
            if (rolle.sichtbar(y, h)) {
                ItemStack s = new ItemStack(Bauliste.item(p));
                boolean ok = Bauliste.erledigt(p);
                int hab = Bauliste.imInventar(s.getItem());
                Bausteine.karte(z, x, y, b, h);
                // Haken
                z.kreis(x + 11, y + 15, 7f, ok ? GRUEN : Farben.FLAECHE_HELL);
                if (ok) {
                    z.textMitte("✔", x + 11, y + 11, Farben.WEISS);
                } else {
                    z.kreis(x + 11, y + 15, 5.5f, Farben.FLAECHE);
                }
                rolle.klickbar(z, x, y, 24, h, () -> {
                    p.abgehakt = !p.abgehakt;
                    Bauliste.speichern();
                });
                ItemZeichnen.item(z, s, x + 24, y + 7, 16);
                String fehlt = !ok && p.menge > hab ? "fehlt " + (p.menge - hab) : "";
                z.text(z.gekuerzt(s.getHoverName().getString(), b - 70 - z.font.width(fehlt)), x + 44, y + 5, ok ? Farben.TEXT_GRAU : Farben.TEXT);
                String menge = Math.min(hab, p.menge) + " / " + p.menge;
                z.text(menge + "  (" + Bauliste.stacks(p.menge, s.getMaxStackSize()) + ")", x + 44, y + 17, Farben.TEXT_GRAU);
                if (!fehlt.isEmpty()) {
                    z.textRechts(fehlt, x + b - 22, y + 5, 0xFFFF9F0A);
                }
                boolean frage = p.item.equals(loeschen);
                z.textMitte(frage ? "✕?" : "✕", x + b - 10, y + 11, frage ? Farben.ROT : Farben.TEXT_GRAU);
                rolle.klickbar(z, x + b - 20, y, 20, h, () -> {
                    if (frage) {
                        projekt.posten.remove(p);
                        Bauliste.speichern();
                        loeschen = null;
                    } else {
                        loeschen = p.item;
                    }
                });
            }
            y += h + 3;
        }
        y += 6;
        boolean frage = "__projekt".equals(loeschen);
        z.textMitte(frage ? "Wirklich das ganze Projekt löschen?" : "Projekt löschen", z.x + z.b / 2, y, Farben.ROT);
        rolle.klickbar(z, x, y - 3, b, 14, () -> {
            if (frage) {
                Bauliste.projekte().remove(projekt);
                Bauliste.speichern();
                HandyIntegration.zurueck();
            } else {
                loeschen = "__projekt";
            }
        });
        rolle.beenden(z, y + 16);
    }

    /** Für Tests. */
    public void testAnlegen(String n) {
        neu.setzen(n);
        anlegen();
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (projekt == null && (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) && neu.fokus()) {
            anlegen();
            return true;
        }
        return neu.fokus() && neu.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return neu.fokus() && neu.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return neu.fokus();
    }

    @Override
    public void fokusLoesen() {
        neu.fokus(false);
    }
}
