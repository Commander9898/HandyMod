package de.ja45.handy.erweiterung.messenger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Reine Logik: Server-Listen mit der gespeicherten Kopie zusammenführen (ohne Minecraft, gut testbar). */
public final class MessengerKopie {
    private MessengerKopie() {
    }

    /**
     * Freunde vom Server plus die Einträge der Kopie, die noch nicht wiederhergestellt sind.
     * {@code alleBehalten}: während der Wiederherstellung alle aus der Kopie behalten,
     * sonst nur die, auf die der Server noch wartet ({@code wartend}).
     */
    public static List<MessengerDaten.KopieFreund> freunde(List<MessengerDaten.KopieFreund> server, Collection<String> wartend,
            List<MessengerDaten.KopieFreund> kopie, boolean alleBehalten) {
        List<MessengerDaten.KopieFreund> l = new ArrayList<>(server);
        Set<String> da = new HashSet<>();
        for (MessengerDaten.KopieFreund f : server) {
            da.add(f.uuid.toLowerCase(Locale.ROOT));
        }
        Set<String> warte = new HashSet<>();
        for (String w : wartend) {
            warte.add(w.toLowerCase(Locale.ROOT));
        }
        for (MessengerDaten.KopieFreund f : kopie) {
            String u = f.uuid.toLowerCase(Locale.ROOT);
            if (!da.contains(u) && (alleBehalten || warte.contains(u))) {
                l.add(f);
                da.add(u);
            }
        }
        l.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return l;
    }

    /** Gruppen vom Server, während der Wiederherstellung ergänzt um die aus der Kopie. */
    public static List<MessengerDaten.KopieGruppe> gruppen(List<MessengerDaten.KopieGruppe> server, List<MessengerDaten.KopieGruppe> kopie,
            boolean alleBehalten) {
        List<MessengerDaten.KopieGruppe> l = new ArrayList<>(server);
        if (!alleBehalten) {
            return l;
        }
        Set<String> da = new HashSet<>();
        for (MessengerDaten.KopieGruppe g : server) {
            da.add(g.id);
        }
        for (MessengerDaten.KopieGruppe g : kopie) {
            if (da.add(g.id)) {
                l.add(g);
            }
        }
        return l;
    }

    /** Soll nach dem Anmelden wiederhergestellt werden? (neue Server-Daten, gleiche Adresse, Kopie vorhanden) */
    public static boolean wiederherstellen(String instanzNeu, MessengerDaten d) {
        return instanzNeu != null && !instanzNeu.isEmpty() && !instanzNeu.equals(d.instanz) && d.kopieServer.equals(d.server)
                && (!d.kopieFreunde.isEmpty() || !d.kopieGruppen.isEmpty());
    }

    static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (Exception e) {
            return new UUID(0, 0);
        }
    }
}
