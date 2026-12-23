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
        return Anrufe.zustand() != Anrufe.Zustand.KEINER || GruppenAnruf.aktiv();
    }

    public static boolean istAnrufSeite(Seite s) {
        return s instanceof AnrufSeite || s instanceof GruppenAnrufSeite;
    }

    private static Seite neueSeite() {
        return GruppenAnruf.aktiv() ? new GruppenAnrufSeite() : new AnrufSeite();
    }

    /** Titel für Pille/Karte: Name des Gesprächspartners oder der Gruppe. */
    public static String titel() {
        if (GruppenAnruf.aktiv()) {
            return GruppenAnruf.gruppenName() == null ? "Gruppenanruf" : GruppenAnruf.gruppenName();
        }
        return Anrufe.mit();
    }

    public static boolean klingelt() {
        return GruppenAnruf.aktiv() ? GruppenAnruf.zustand() == GruppenAnruf.Zustand.KLINGELT
                : Anrufe.zustand() == Anrufe.Zustand.KLINGELT;
    }

    public static boolean verbunden() {
        return GruppenAnruf.aktiv() ? GruppenAnruf.zustand() == GruppenAnruf.Zustand.VERBUNDEN
                : Anrufe.zustand() == Anrufe.Zustand.VERBUNDEN;
    }

    public static boolean video() {
        return GruppenAnruf.aktiv() ? GruppenAnruf.video() : Anrufe.video();
    }

    public static long dauerMs() {
        return GruppenAnruf.aktiv() ? GruppenAnruf.dauerMs() : Anrufe.dauerMs();
    }

    /** Zweite Zeile der Karte, z. B. „Anruf · 0:42“ oder „Gruppenanruf · 3 dabei · 1:10“. */
    public static String zeile() {
        if (GruppenAnruf.aktiv()) {
            if (GruppenAnruf.zustand() == GruppenAnruf.Zustand.KLINGELT) {
                return (GruppenAnruf.von() == null ? "" : GruppenAnruf.von() + " ruft die Gruppe an");
            }
            return (GruppenAnruf.video() ? "Gruppen-Video · " : "Gruppenanruf · ") + (GruppenAnruf.andere().size() + 1) + " dabei · "
                    + AnrufSeite.zeit(GruppenAnruf.dauerMs());
        }
        return switch (Anrufe.zustand()) {
            case VERBUNDEN -> (Anrufe.video() ? "FaceTime · " : "Anruf · ") + AnrufSeite.zeit(Anrufe.dauerMs());
            case KLINGELT -> Anrufe.video() ? "FaceTime-Video eingehend" : "Ruft dich an";
            default -> "Ruft an …";
        };
    }

    /** Vom Anruf-Bildschirm bei jedem Bild: Ansicht merken. */
    @SuppressWarnings("unchecked")
    static void merken(HandyAnzeige a) {
        try {
            Deque<Seite> d = ((HandyAnzeigeZugriff) (Object) a).handyErweiterung$stapel();
            if (d == null || d.isEmpty() || !istAnrufSeite(d.peek())) {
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
        if (a.offen() && istAnrufSeite(a.aktuelle())) {
            return;
        }
        if (!a.offen()) {
            a.umschalten();
        }
        Deque<Seite> d = ((HandyAnzeigeZugriff) (Object) a).handyErweiterung$stapel();
        List<Seite> l = gemerkt;
        d.clear();
        // Gemerkte Ansicht passt nicht zum laufenden Anruf (z. B. Gruppenanruf statt Einzelanruf): neu öffnen
        boolean passt = l != null && !l.isEmpty() && (GruppenAnruf.aktiv() ? l.get(l.size() - 1) instanceof GruppenAnrufSeite
                : l.get(l.size() - 1) instanceof AnrufSeite);
        if (!passt) {
            d.push(new StartSeite());
            d.push(neueSeite());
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
