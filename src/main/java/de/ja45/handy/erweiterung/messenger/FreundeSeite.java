package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import org.lwjgl.glfw.GLFW;

/** Freunde hinzufügen (per Name, der andere muss annehmen), Anfragen beantworten, Freunde entfernen. */
public final class FreundeSeite implements Seite {
    private final Eingabe name = new Eingabe(16, "Minecraft-Name");
    private final Rollbereich rolle = new Rollbereich();
    private String hinweis;
    private String entfernenFrage;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Freunde");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        y = Bausteine.abschnitt(z, "Hinzufügen", y);
        name.zeichnen(z, x, y, b - 44, 18);
        rolle.klickbar(z, x, y, b - 44, 18, () -> name.fokus(true));
        Bausteine.karte(z, x + b - 40, y, 40, 18, MessengerSeite.BLAU);
        z.textMitte("Senden", x + b - 20, y + 5, Farben.WEISS);
        rolle.klickbar(z, x + b - 40, y, 40, 18, this::anfrage);
        y += 22;
        if (hinweis != null) {
            y = Bausteine.absatz(z, hinweis, x + 2, y, b - 4, Farben.TEXT_GRAU) + 4;
        }
        if (!Relay.angemeldet()) {
            y = Bausteine.absatz(z, "Nicht mit dem Messenger-Server verbunden.", x + 2, y, b - 4, Farben.ROT) + 4;
        }
        if (!Relay.anfragen().isEmpty()) {
            y = Bausteine.abschnitt(z, "Anfragen an dich", y);
            for (Freund f : Relay.anfragen()) {
                Bausteine.karte(z, x, y, b, 24);
                Bitmoji.kopf(z, f.uuid(), f.skin(), x + 5, y + 4, 16, 0);
                z.text(z.gekuerzt(f.name(), b - 70), x + 26, y + 8, Farben.TEXT);
                float ax = x + b - 40;
                z.kreis(ax + 8, y + 12, 8f, MessengerSeite.GRUEN);
                z.textMitte("✔", Math.round(ax + 8), y + 8, Farben.WEISS);
                rolle.klickbar(z, Math.round(ax), y + 3, 17, 18, () -> Relay.annehmen(f.name()));
                z.kreis(ax + 28, y + 12, 8f, Farben.FLAECHE_HELL);
                z.textMitte("✕", Math.round(ax + 28), y + 8, Farben.TEXT);
                rolle.klickbar(z, Math.round(ax + 20), y + 3, 17, 18, () -> Relay.ablehnen(f.name()));
                y += 28;
            }
        }
        if (!Relay.gesendeteAnfragen().isEmpty()) {
            y = Bausteine.abschnitt(z, "Gesendet", y);
            for (String n : Relay.gesendeteAnfragen()) {
                z.text(n + " – wartet auf Annahme", x + 4, y + 2, Farben.TEXT_GRAU);
                y += 14;
            }
        }
        y = Bausteine.abschnitt(z, "Meine Freunde (" + Relay.freunde().size() + ")", y);
        for (Freund f : Relay.freunde()) {
            Bausteine.karte(z, x, y, b, 24);
            Bitmoji.kopf(z, f.uuid(), f.skin(), x + 5, y + 4, 16, 0);
            String angezeigt = z.gekuerzt(f.name(), b - 110);
            z.text(angezeigt, x + 26, y + 8, Farben.TEXT);
            Flammen.anzeigen(z, f.name(), x + 26 + z.font.width(angezeigt) + 4, y + 8, Farben.TEXT);
            boolean frage = f.name().equals(entfernenFrage);
            String t = frage ? "Wirklich?" : "Entfernen";
            int pb = Bausteine.pillenBreite(z, t);
            Bausteine.pille(z, x + b - 4 - pb, y + 5, t, frage ? Farben.ROT : Farben.FLAECHE_HELL, frage ? Farben.WEISS : Farben.TEXT_GRAU, () -> {
                if (frage) {
                    Relay.entfernen(f.name());
                    entfernenFrage = null;
                } else {
                    entfernenFrage = f.name();
                }
            });
            y += 28;
        }
        y = Bausteine.absatz(z, "Family-Link-Personen werden automatisch Freunde, wenn ihr euch gegenseitig in Family Link habt "
                + "und beide den Messenger benutzen.", x + 2, y + 4, b - 4, Farben.TEXT_GRAU);
        rolle.beenden(z, y + 6);
    }

    private void anfrage() {
        String n = name.text().trim();
        if (!n.matches("[A-Za-z0-9_]{1,16}")) {
            hinweis = "Bitte einen gültigen Minecraft-Namen eingeben.";
            return;
        }
        if (!Relay.angemeldet()) {
            hinweis = "Gerade keine Verbindung zum Messenger-Server – die Anfrage wurde nicht geschickt.";
            return;
        }
        if (n.equalsIgnoreCase(Relay.ich())) {
            hinweis = "Das bist du selbst.";
            return;
        }
        if (Relay.freund(n) != null) {
            hinweis = n + " ist schon dein Freund.";
            return;
        }
        Relay.anfrageSenden(n);
        hinweis = "Anfrage an " + n + " geschickt. Sobald " + n + " annimmt, seid ihr Freunde.";
        name.leeren();
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            anfrage();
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
