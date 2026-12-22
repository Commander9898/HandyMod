package de.ja45.handy.erweiterung.messenger;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.spiel.BrettSpiel;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Brettspiele gegen Freunde über den Messenger. Verschickt wird immer der ganze Zugverlauf – geht ein Zug verloren
 * (z. B. Server-Neustart), holt ihn der nächste Stand von selbst nach.
 */
public final class Spiele {
    /** Fertige Spiele werden nach 14 Tagen vergessen, nie gespielte nach 30. */
    private static final long BEHALTEN_MS = 14L * 24 * 3_600_000;

    private Spiele() {
    }

    public static MessengerDaten.Partie partie(String sid) {
        return sid == null ? null : Relay.daten().spiele.get(sid);
    }

    public static BrettSpiel brett(MessengerDaten.Partie p) {
        BrettSpiel b = p == null ? null : BrettSpiel.aus(BrettSpiel.Art.von(p.art), p.zuege);
        if (b == null && p != null && BrettSpiel.Art.von(p.art) != null) {
            b = new BrettSpiel(BrettSpiel.Art.von(p.art)); // kaputter Verlauf: lieber leer als gar nicht
        }
        return b;
    }

    static boolean vorbei(MessengerDaten.Partie p, BrettSpiel b) {
        return p.aufgegeben != null || b == null || b.vorbei();
    }

    static boolean ichBinDran(MessengerDaten.Partie p, BrettSpiel b) {
        return !vorbei(p, b) && b.amZug() == p.ichBin;
    }

    /** Neues Spiel gegen einen Freund: Einladung in den Chat; wer einlädt, fängt an. */
    public static MessengerDaten.Partie einladen(String freund, BrettSpiel.Art art) {
        MessengerDaten.Partie p = new MessengerDaten.Partie();
        p.sid = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        p.art = art.id;
        p.mit = freund;
        p.ichBin = 1;
        p.zeit = System.currentTimeMillis();
        Relay.daten().spiele.put(p.sid, p);
        aufraeumen();
        MessengerDaten.Einladung e = new MessengerDaten.Einladung();
        e.sid = p.sid;
        e.art = p.art;
        Relay.spielEinladen(freund, e, art.name);
        return p;
    }

    /** Einladung von einem Freund kam an. */
    static void eingeladen(String von, MessengerDaten.Einladung e, long zeit) {
        if (BrettSpiel.Art.von(e.art) == null || Relay.daten().spiele.containsKey(e.sid)) {
            return;
        }
        anlegen(e.sid, e.art, von, 2, zeit);
    }

    private static MessengerDaten.Partie anlegen(String sid, String art, String mit, int ichBin, long zeit) {
        MessengerDaten.Partie p = new MessengerDaten.Partie();
        p.sid = sid;
        p.art = art;
        p.mit = mit;
        p.ichBin = ichBin;
        p.zeit = zeit;
        Relay.daten().spiele.put(sid, p);
        return p;
    }

    /** Eigener Zug. Liefert false, wenn er nicht erlaubt ist. */
    public static boolean ziehen(MessengerDaten.Partie p, int zug) {
        BrettSpiel b = brett(p);
        if (b == null || !ichBinDran(p, b) || !b.ziehen(zug)) {
            return false;
        }
        p.zuege = new ArrayList<>(b.zuege());
        p.zeit = System.currentTimeMillis();
        Relay.speichern();
        senden(p);
        return true;
    }

    public static void aufgeben(MessengerDaten.Partie p) {
        if (vorbei(p, brett(p))) {
            return;
        }
        p.aufgegeben = "ich";
        p.zeit = System.currentTimeMillis();
        Relay.speichern();
        senden(p);
    }

    private static void senden(MessengerDaten.Partie p) {
        JsonObject o = Relay.obj("spiel");
        o.addProperty("an", p.mit);
        o.addProperty("sid", p.sid);
        o.addProperty("art", p.art);
        JsonArray z = new JsonArray();
        p.zuege.forEach(z::add);
        o.add("zuege", z);
        if ("ich".equals(p.aufgegeben)) {
            o.addProperty("ende", "aufgabe");
        }
        Relay.senden(o);
    }

    /** Stand vom Gegner. */
    static void empfangen(JsonObject o) {
        String sid = Relay.str(o, "sid");
        String von = Relay.str(o, "von");
        BrettSpiel.Art art = BrettSpiel.Art.von(Relay.str(o, "art"));
        if (sid == null || von == null || art == null) {
            return;
        }
        List<Integer> zuege = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("zuege")) {
            zuege.add(e.getAsInt());
        }
        MessengerDaten.Partie p = partie(sid);
        boolean neu = p == null;
        if (neu) {
            // Spiel hier unbekannt (anderer PC, gelöschte Daten): aus dem Verlauf neu anlegen, wenn er stimmt
            if (BrettSpiel.aus(art, zuege) == null) {
                return;
            }
            // Der Absender hat zuletzt gezogen – daraus folgt, wer ich bin
            p = anlegen(sid, art.id, von, zuege.size() % 2 == 1 ? 2 : 1, System.currentTimeMillis());
        } else if (!p.mit.equalsIgnoreCase(von)) {
            return; // nicht der Gegner dieses Spiels
        }
        boolean gezogen = BrettSpiel.neuerZug(art, p.zuege, zuege, p.ichBin);
        if (gezogen || neu) {
            p.zuege = zuege;
            p.zeit = System.currentTimeMillis();
        }
        if ("aufgabe".equals(Relay.str(o, "ende")) && p.aufgegeben == null && !brett(p).vorbei()) {
            p.aufgegeben = "er";
            Relay.speichern();
            melden(p, "hat aufgegeben – du hast gewonnen!");
            return;
        }
        if (!gezogen && !neu) {
            if (zuege.size() < p.zuege.size()) {
                senden(p); // dem anderen fehlt mein letzter Zug
            }
            return;
        }
        Relay.speichern();
        BrettSpiel b = brett(p);
        melden(p, b.sieger() == BrettSpiel.UNENTSCHIEDEN ? "Unentschieden!" : b.vorbei() ? "hat gewonnen." : "hat gezogen – du bist dran.");
    }

    private static void melden(MessengerDaten.Partie p, String text) {
        if (!SpielSeite.offen(p.sid)) {
            BrettSpiel.Art art = BrettSpiel.Art.von(p.art);
            Mitteilungen.hinzufuegen("Messenger", "app_messenger", p.mit + " · " + art.name, text,
                    () -> HandyIntegration.oeffnen(new SpielSeite(p.sid)));
        }
    }

    /** Nach dem Anmelden: Spiele, in denen der andere dran ist, nochmal schicken – falls mein Zug unterwegs verloren ging. */
    static void verbunden() {
        aufraeumen();
        if (!Relay.serverNeu()) {
            return;
        }
        long jetzt = System.currentTimeMillis();
        int n = 0;
        for (MessengerDaten.Partie p : List.copyOf(Relay.daten().spiele.values())) {
            BrettSpiel b = brett(p);
            boolean frisch = jetzt - p.zeit < 3 * 24 * 3_600_000L;
            boolean meinZugWarLetzter = b != null && !p.zuege.isEmpty() && b.amZug() != p.ichBin || "ich".equals(p.aufgegeben);
            if (frisch && meinZugWarLetzter && n++ < 10) {
                senden(p);
            }
        }
    }

    private static void aufraeumen() {
        long jetzt = System.currentTimeMillis();
        Relay.daten().spiele.values().removeIf(p -> jetzt - p.zeit > (vorbei(p, brett(p)) ? BEHALTEN_MS : 2 * BEHALTEN_MS));
    }

    /** Kurzer Stand für die Einladung im Chat. */
    static String stand(MessengerDaten.Partie p) {
        BrettSpiel b = brett(p);
        if (p == null || b == null) {
            return "Spiel nicht mehr da";
        }
        if (p.aufgegeben != null) {
            return "ich".equals(p.aufgegeben) ? "Du hast aufgegeben" : p.mit + " hat aufgegeben";
        }
        if (b.sieger() == BrettSpiel.UNENTSCHIEDEN) {
            return "Unentschieden";
        }
        if (b.vorbei()) {
            return b.sieger() == p.ichBin ? "Du hast gewonnen!" : p.mit + " hat gewonnen";
        }
        return b.amZug() == p.ichBin ? "Du bist dran" : p.mit + " ist dran";
    }
}
