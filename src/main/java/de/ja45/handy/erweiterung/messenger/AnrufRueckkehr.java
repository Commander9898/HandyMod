package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.seiten.StartSeite;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Zurück zum laufenden Anruf – genau in die Ansicht, in der man war (z. B. Messenger › Chat › Anruf),
 * auch nachdem das Handy zu war, man auf den Startbildschirm ging oder eine andere App öffnete.
 */
public final class AnrufRueckkehr {
    /** Seiten von unten nach oben, als der Anruf-Bildschirm zuletzt zu sehen war. */
    private static List<Seite> gemerkt;

    private AnrufRueckkehr() {
    }

    /** Läuft gerade ein Anruf (klingelt, wählt oder verbunden)? */
    public static boolean aktiv() {
        return Anrufe.zustand() != Anrufe.Zustand.KEINER;
    }

    /** Vom Anruf-Bildschirm bei jedem Bild: Ansicht merken. */
    @SuppressWarnings("unchecked")
    static void merken(HandyAnzeige a) {
        try {
            Deque<Seite> d = ((HandyAnzeigeZugriff) (Object) a).handyErweiterung$stapel();
            if (d == null || d.isEmpty() || !(d.peek() instanceof AnrufSeite)) {
                return;
            }
            List<Seite> l = new ArrayList<>(d);
            Collections.reverse(l);
            gemerkt = l;
        } catch (RuntimeException ignored) {
            // nie das Handy stören
        }
    }

    /** Zurück in die Anruf-Ansicht. Schließt dabei Mitteilungszentrale/Kontrollzentrum. */
    @SuppressWarnings("unchecked")
    public static void zurueck() {
        HandyAnzeige a = HandyMod.anzeige();
        if (a == null || !aktiv()) {
            return;
        }
        de.ja45.handy.erweiterung.mitteilungen.Zentrale.schliessen();
        if (a.aktuelle() instanceof AnrufSeite) {
            return;
        }
        if (!a.offen()) {
            a.umschalten();
        }
        Deque<Seite> d = ((HandyAnzeigeZugriff) (Object) a).handyErweiterung$stapel();
        List<Seite> l = gemerkt;
        d.clear();
        if (l == null || l.isEmpty() || !(l.get(l.size() - 1) instanceof AnrufSeite)) {
            d.push(new StartSeite());
            d.push(new AnrufSeite());
            return;
        }
        if (!(l.get(0) instanceof StartSeite)) {
            d.push(new StartSeite());
        }
        for (Seite s : l) {
            d.push(s);
        }
    }

    /** Nach dem Auflegen vergessen. */
    public static void tick() {
        if (!aktiv()) {
            gemerkt = null;
        }
    }

    /** Für Tests. */
    public static List<Seite> gemerkt() {
        return gemerkt;
    }
}
