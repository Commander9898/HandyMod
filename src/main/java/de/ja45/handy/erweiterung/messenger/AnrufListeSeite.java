package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.musik.Symbole;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;

/** Anrufliste: alle Anrufe aus allen Chats, neueste oben, verpasste rot, mit Rückruf-Knöpfen. */
public final class AnrufListeSeite implements Seite {
    private static final int MAX = 100;

    record Eintrag(String schluessel, String name, MessengerDaten.Nachricht n) {
    }

    private final Rollbereich rolle = new Rollbereich();
    private boolean nurVerpasste;
    private String hinweis;
    private long hinweisBis;

    static List<Eintrag> eintraege(MessengerDaten d, boolean nurVerpasste) {
        List<Eintrag> l = new ArrayList<>();
        for (MessengerDaten.Chat c : d.chats.values()) {
            for (MessengerDaten.Nachricht n : c.nachrichten) {
                if (n.anruf != null && (!nurVerpasste || "verpasst".equals(n.anruf))) {
                    l.add(new Eintrag(c.gruppe != null ? "#" + c.gruppe : c.name, c.name, n));
                }
            }
        }
        l.sort((a, b) -> Long.compare(b.n().zeit, a.n().zeit));
        return l.size() > MAX ? new ArrayList<>(l.subList(0, MAX)) : l;
    }

    /** Verpasste Anrufe, die man noch nicht gesehen hat. */
    static int neueVerpasste() {
        int n = 0;
        for (MessengerDaten.Chat c : Relay.daten().chats.values()) {
            if (c.ungelesen == 0) {
                continue;
            }
            for (int i = c.nachrichten.size() - 1; i >= 0 && i >= c.nachrichten.size() - 30; i--) {
                MessengerDaten.Nachricht x = c.nachrichten.get(i);
                if ("verpasst".equals(x.anruf) && !x.gesehen) {
                    n++;
                }
            }
        }
        return n;
    }

    /** Liste gesehen: verpasste Anrufe zählen nicht mehr als ungelesen (die Nachrichten daneben schon). */
    private static void gesehen() {
        boolean geaendert = false;
        for (MessengerDaten.Chat c : Relay.daten().chats.values()) {
            for (MessengerDaten.Nachricht n : c.nachrichten) {
                if ("verpasst".equals(n.anruf) && !n.gesehen) {
                    n.gesehen = true;
                    c.ungelesen = Math.max(0, c.ungelesen - 1);
                    geaendert = true;
                }
            }
        }
        if (geaendert) {
            Relay.speichern();
        }
    }

    /** Freund oder Gruppe („#id“) anrufen und den Anruf-Bildschirm zeigen. */
    static void zurueckrufen(String schluessel, boolean video) {
        if (schluessel.startsWith("#")) {
            GruppenAnruf.starten(schluessel.substring(1), video);
            if (GruppenAnruf.aktiv()) {
                HandyIntegration.oeffnen(new GruppenAnrufSeite());
            } else {
                Mitteilungen.hinzufuegen("Messenger", "app_messenger", "Anruf nicht möglich", GruppenAnruf.meldung(), null);
            }
            return;
        }
        Anrufe.anrufen(schluessel, video);
        HandyIntegration.oeffnen(new AnrufSeite());
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Anrufe");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int hb = b / 2;
        z.rund(x, y0, b, 16, 8f, Farben.FLAECHE);
        z.rund(x + 2 + (nurVerpasste ? hb : 0), y0 + 2, hb - 4, 12, 6f, Farben.FLAECHE_HELL);
        z.textMitte("Alle", x + hb / 2, y0 + 4, nurVerpasste ? Farben.TEXT_GRAU : Farben.TEXT);
        z.textMitte("Verpasst", x + hb + hb / 2, y0 + 4, nurVerpasste ? Farben.TEXT : Farben.TEXT_GRAU);
        z.klickbar(x, y0, hb, 16, () -> nurVerpasste = false);
        z.klickbar(x + hb, y0, hb, 16, () -> nurVerpasste = true);
        gesehen();
        int y = rolle.beginnen(z, y0 + 20);
        List<Eintrag> l = eintraege(Relay.daten(), nurVerpasste);
        if (l.isEmpty()) {
            y = Bausteine.absatz(z, nurVerpasste ? "Keine verpassten Anrufe." : "Noch keine Anrufe. Ruf jemanden an: im Chat oben auf das "
                    + "Telefon oder die Kamera tippen.", x + 4, y + 6, b - 8, Farben.TEXT_GRAU);
        }
        if (AnrufProtokoll.da() && !nurVerpasste) {
            Bausteine.karte(z, x, y, b, 28);
            z.text(z.gekuerzt("Lief der Anruf schlecht?", b - 12), x + 8, y + 5, Farben.TEXT);
            z.text(AnrufProtokoll.knopf(), x + 8, y + 16, Farben.BLAU);
            rolle.klickbar(z, x, y, b, 28, AnrufProtokoll::kopieren);
            y += 31;
        }
        for (Eintrag e : l) {
            int h = 28;
            if (rolle.sichtbar(y, h)) {
                zeile(z, e, x, y, b);
            }
            y += h + 3;
        }
        rolle.beenden(z, y);
        if (hinweis != null && System.currentTimeMillis() < hinweisBis) {
            int w = Math.min(z.b - 12, z.font.width(hinweis) + 14);
            z.rund(z.x + (z.b - w) / 2f, z.y + z.h - 30, w, 14, 7f, 0xF02C2C2E);
            z.textMitte(z.gekuerzt(hinweis, w - 6), z.x + z.b / 2, z.y + z.h - 27, Farben.WEISS);
        }
    }

    private void zeile(Zeichner z, Eintrag e, int x, int y, int b) {
        MessengerDaten.Nachricht n = e.n();
        boolean verpasst = "verpasst".equals(n.anruf);
        boolean gruppe = e.schluessel().startsWith("#");
        Bausteine.karte(z, x, y, b, 28);
        if (gruppe) {
            ChatSeite.gruppenBild(z, Relay.gruppe(e.schluessel().substring(1)), x + 5, y + 6, 16);
        } else {
            Freund f = Relay.freund(e.name());
            Bitmoji.kopf(z, f == null ? null : f.uuid(), f == null ? null : f.skin(), x + 5, y + 6, 16, 0);
        }
        z.text(z.gekuerzt(e.name(), b - 70), x + 26, y + 5, verpasst ? Farben.ROT : Farben.TEXT);
        // ↙ angerufen worden, ↗ selbst angerufen
        String pfeil = verpasst || "ein".equals(n.anruf) ? "↙ " : "↗ ";
        String wann = ChatZeit.gleicherTag(n.zeit, System.currentTimeMillis()) ? ChatZeit.uhrzeit(n.zeit)
                : ChatZeit.tag(n.zeit) + ", " + ChatZeit.uhrzeit(n.zeit);
        z.text(z.gekuerzt(pfeil + wann + (n.dauer > 0 ? " · " + ChatZeit.dauer(n.dauer) : ""), b - 70), x + 26, y + 16, Farben.TEXT_GRAU);
        rolle.klickbar(z, x, y, b - 42, 28, () -> HandyIntegration.oeffnen(new ChatSeite(e.schluessel())));
        int ax = x + b - 38;
        z.kreis(ax + 8, y + 14, 8f, MessengerSeite.GRUEN);
        Symbole.telefon(z, ax + 8, y + 14, 10, Farben.WEISS);
        rolle.klickbar(z, ax, y + 4, 17, 20, () -> rufen(e.schluessel(), false));
        z.kreis(ax + 27, y + 14, 8f, Farben.FLAECHE_HELL);
        z.rund(ax + 22, y + 11, 7, 6, 1.5f, Farben.WEISS);
        Symbole.dreieck(z, ax + 31, y + 14, 4f, false, Farben.WEISS);
        rolle.klickbar(z, ax + 19, y + 4, 17, 20, () -> rufen(e.schluessel(), true));
    }

    private void rufen(String schluessel, boolean video) {
        if (!Relay.angemeldet()) {
            hinweis = "Keine Verbindung zum Messenger";
            hinweisBis = System.currentTimeMillis() + 2500;
            return;
        }
        zurueckrufen(schluessel, video);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
