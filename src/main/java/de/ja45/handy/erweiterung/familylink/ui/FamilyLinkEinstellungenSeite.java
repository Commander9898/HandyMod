package de.ja45.handy.erweiterung.familylink.ui;

import de.ja45.handy.erweiterung.familylink.FamilyLink;
import de.ja45.handy.erweiterung.familylink.FamilyLinkDienst;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;

/** Einstellungen: Befehl für private Nachrichten, Abgleich, Erklärung der Grenzen. */
public final class FamilyLinkEinstellungenSeite implements Seite {
    private static final String[] BEFEHLE = {"msg", "tell", "w", "whisper", "m"};
    private final Rollbereich scroll = new Rollbereich();
    private long abgleichBis;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        FamilyLinkDienst d = FamilyLink.dienst();
        int oben = Bausteine.seite(z, "Einstellungen");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = scroll.beginnen(z, oben);

        y = Bausteine.abschnitt(z, "Übertragung", y + 2);
        String server = de.ja45.handy.erweiterung.messenger.Relay.daten().server;
        String info = de.ja45.handy.erweiterung.messenger.Relay.angemeldet()
                ? "Family Link läuft über den Messenger-Server (" + server + "). Es werden keine /msg-Nachrichten verschickt."
                : "Family Link braucht den Messenger-Server. Trag ihn im Messenger ein (oben links auf dein Bitmoji tippen).";
        y = Bausteine.absatz(z, info, x + 4, y, b - 8, de.ja45.handy.erweiterung.messenger.Relay.angemeldet() ? Farben.TEXT_GRAU : Farben.ROT) + 6;

        y = Bausteine.abschnitt(z, "Verbindung", y);
        Bausteine.karte(z, x, y, b, 44);
        z.text(z.gekuerzt(b >= 140 ? "Wartende Nachrichten" : "Wartend", b - 30), x + 8, y + 6, Farben.TEXT);
        z.textRechts(String.valueOf(d.ausstehendeNachrichten()), x + b - 8, y + 6, Farben.TEXT_GRAU);
        Bausteine.linie(z, x + 8, y + 18, b - 8);
        z.text(z.gekuerzt(b >= 140 ? "Verworfene Nachrichten" : "Verworfen", b - 30), x + 8, y + 24, Farben.TEXT);
        z.textRechts(String.valueOf(d.ungueltigeNachrichten()), x + b - 8, y + 24, Farben.TEXT_GRAU);
        y += 50;
        String t = System.currentTimeMillis() < abgleichBis ? "Abgleich gestartet ✓" : "Jetzt abgleichen";
        int w = Bausteine.pille(z, x, y, t, Farben.FLAECHE_HELL, Farben.BLAU, null);
        scroll.klickbar(z, x, y, w, 14, () -> {
            d.synchronisieren();
            abgleichBis = System.currentTimeMillis() + 2000;
        });
        y += 22;

        y = Bausteine.abschnitt(z, "So funktioniert es", y);
        String[] absaetze = {
                "Nur Client-Mod: Auf dem Server wird nichts installiert. Beide Spieler brauchen nur diese Mod.",
                "Die Einschränkungen gelten nur auf dem Client der Person, die den Code eingegeben hat. "
                        + "Ein Server erzwingt nichts – wer pausiert, trennt oder die Mod entfernt, ist sofort frei.",
                "Nachrichten sind signiert, damit andere Spieler nichts fälschen können. Der Server-Betreiber kann "
                        + "private Nachrichten trotzdem mitlesen.",
                "Beide müssen gleichzeitig online sein, damit Änderungen ankommen. Bis dahin wartet die Änderung."};
        for (String a : absaetze) {
            y = Bausteine.absatz(z, "• " + a, x + 4, y, b - 8, Farben.TEXT_GRAU) + 4;
        }
        scroll.beenden(z, y + 4);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return scroll.rad(delta);
    }
}
