package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.LinkedHashSet;
import java.util.Set;

/** Neue Gruppe anlegen ({@code id == null}) oder eine bestehende ansehen: Mitglieder, hinzufügen, verlassen. */
public final class GruppenSeite implements Seite {
    private final String id;
    private final Eingabe name = new Eingabe(40, "Gruppenname");
    private final Set<String> auswahl = new LinkedHashSet<>();
    private final Rollbereich rolle = new Rollbereich();
    private boolean verlassenFrage;
    private String hinweis;

    public GruppenSeite(String id) {
        this.id = id;
        if (id == null) {
            name.fokus(true);
        } else if (Relay.gruppe(id) != null) {
            name.setzen(Relay.gruppe(id).name());
        }
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Relay.Gruppe g = id == null ? null : Relay.gruppe(id);
        int y0 = Bausteine.seite(z, id == null ? "Neue Gruppe" : g == null ? "Gruppe" : g.name());
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        if (id == null) {
            name.zeichnen(z, x, y, b, 18);
            rolle.klickbar(z, x, y, b, 18, () -> name.fokus(true));
            y += 24;
        } else if (g != null) {
            y = Bausteine.abschnitt(z, "Name", y);
            boolean anders = !name.text().isBlank() && !name.text().strip().equals(g.name());
            int nb = anders ? b - 44 : b;
            name.zeichnen(z, x, y, nb, 18);
            rolle.klickbar(z, x, y, nb, 18, () -> name.fokus(true));
            if (anders) {
                Bausteine.karte(z, x + b - 40, y, 40, 18, MessengerSeite.BLAU);
                z.textMitte("Ändern", x + b - 20, y + 5, Farben.WEISS);
                rolle.klickbar(z, x + b - 40, y, 40, 18, this::umbenennen);
            }
            y += 24;
            y = Bausteine.abschnitt(z, "Mitglieder (" + g.mitglieder().size() + ")", y);
            for (Freund f : g.mitglieder()) {
                Bausteine.karte(z, x, y, b, 22);
                Bitmoji.kopf(z, f.uuid(), f.skin(), x + 4, y + 3, 16, 0);
                z.text(f.name() + (f.name().equalsIgnoreCase(Relay.ich()) ? " (du)" : ""), x + 26, y + 7, Farben.TEXT);
                if (f.online()) {
                    z.kreis(x + b - 10, y + 11, 3f, MessengerSeite.GRUEN);
                }
                y += 25;
            }
        }
        // Freunde auswählen (bei bestehender Gruppe: wer noch nicht drin ist)
        y = Bausteine.abschnitt(z, id == null ? "Freunde auswählen" : "Hinzufügen", y);
        int angezeigt = 0;
        for (Freund f : Relay.freunde()) {
            if (g != null && g.mitglieder().stream().anyMatch(m -> m.name().equalsIgnoreCase(f.name()))) {
                continue;
            }
            angezeigt++;
            boolean an = auswahl.contains(f.name());
            Bausteine.karte(z, x, y, b, 22);
            Bitmoji.kopf(z, f.uuid(), f.skin(), x + 4, y + 3, 16, 0);
            z.text(f.name(), x + 26, y + 7, Farben.TEXT);
            z.kreis(x + b - 12, y + 11, 6f, an ? MessengerSeite.BLAU : Farben.FLAECHE_HELL);
            if (an) {
                z.textMitte("✔", x + b - 12, y + 7, Farben.WEISS);
            }
            rolle.klickbar(z, x, y, b, 22, () -> {
                if (!auswahl.remove(f.name())) {
                    auswahl.add(f.name());
                }
            });
            y += 25;
        }
        if (angezeigt == 0) {
            y = Bausteine.absatz(z, Relay.freunde().isEmpty() ? "Du hast noch keine Freunde." : "Alle Freunde sind schon drin.", x + 2, y, b - 4,
                    Farben.TEXT_GRAU) + 4;
        }
        boolean bereit = !auswahl.isEmpty() && (id != null || !name.text().isBlank());
        Bausteine.karte(z, x, y, b, 18, bereit ? MessengerSeite.BLAU : Farben.FLAECHE);
        z.textMitte(id == null ? "Gruppe erstellen" : "Hinzufügen", x + b / 2, y + 5, bereit ? Farben.WEISS : Farben.TEXT_GRAU);
        if (bereit) {
            rolle.klickbar(z, x, y, b, 18, this::fertig);
        }
        y += 24;
        if (hinweis != null) {
            y = Bausteine.absatz(z, hinweis, x + 2, y, b - 4, Farben.TEXT_GRAU) + 4;
        }
        if (g != null) {
            Bausteine.karte(z, x, y, b, 18, verlassenFrage ? Farben.ROT : Farben.FLAECHE);
            z.textMitte(verlassenFrage ? "Wirklich verlassen?" : "Gruppe verlassen", x + b / 2, y + 5, verlassenFrage ? Farben.WEISS : Farben.ROT);
            rolle.klickbar(z, x, y, b, 18, () -> {
                if (verlassenFrage && !Relay.angemeldet()) {
                    hinweis = "Gerade keine Verbindung zum Messenger-Server.";
                } else if (verlassenFrage) {
                    Relay.gruppeVerlassen(id);
                    HandyIntegration.zurueck();
                    HandyIntegration.zurueck();
                } else {
                    verlassenFrage = true;
                }
            });
            y += 24;
        }
        rolle.beenden(z, y);
    }

    private void umbenennen() {
        if (!Relay.angemeldet()) {
            hinweis = "Gerade keine Verbindung zum Messenger-Server.";
            return;
        }
        Relay.gruppeUmbenennen(id, name.text());
        name.fokus(false);
        hinweis = "Name geändert.";
    }

    private void fertig() {
        if (!Relay.angemeldet()) {
            hinweis = "Gerade keine Verbindung zum Messenger-Server.";
            return;
        }
        if (id == null) {
            if (!Relay.serverAktuell()) {
                hinweis = "Der Messenger-Server ist zu alt für Gruppen – bitte aktualisieren.";
                return;
            }
            Relay.gruppeAnlegen(name.text().strip(), new java.util.ArrayList<>(auswahl));
            HandyIntegration.zurueck();
        } else {
            for (String n : auswahl) {
                Relay.gruppeHinzufuegen(id, n);
            }
            auswahl.clear();
            hinweis = "Hinzugefügt.";
        }
    }

    /** Für Tests. */
    public void testAnlegen(String n, java.util.List<String> mitglieder) {
        name.setzen(n);
        auswahl.clear();
        auswahl.addAll(mitglieder);
        fertig();
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (id != null && name.fokus() && (taste == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || taste == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
            umbenennen();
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
